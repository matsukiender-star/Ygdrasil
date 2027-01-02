package app.odin.desktop

import app.odin.core.sound.SoundPlayer
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.LineUnavailableException
import javax.sound.sampled.UnsupportedAudioFileException
import kotlin.concurrent.thread

/** Toca los sonidos con Java Sound: WAV, AIFF y AU de fábrica, MP3 con mp3spi y OGG con [OggStream]. Un hilo por sonido. */
class DesktopSoundPlayer : SoundPlayer {
    private class Voice(@Volatile var volume: Float) { @Volatile var stopping = false }

    private val voices = ConcurrentHashMap<String, Voice>()

    override fun play(id: String, file: String, loop: Boolean, volume: Float, onEnd: (String?) -> Unit) {
        stop(id)
        val voice = Voice(volume)
        voices[id] = voice
        thread(isDaemon = true, name = "sonido") {
            val error = runCatching { run(File(file), loop, voice) }.exceptionOrNull()
            if (voices.remove(id, voice)) onEnd(error?.let(::reason))
        }
    }

    override fun setVolume(id: String, volume: Float) { voices[id]?.volume = volume }

    override fun stop(id: String) { voices.remove(id)?.stopping = true }

    private fun run(file: File, loop: Boolean, voice: Voice) {
        var gain = 0f // entra y sale poco a poco, sin tronar
        open(file).use { first ->
            AudioSystem.getSourceDataLine(first.format).use { line ->
                line.open(first.format)
                line.start()
                val step = 1f / (first.format.frameRate * FADE_SECONDS) / first.format.channels
                fun pass(sound: AudioInputStream): Long = pump(sound) { buffer, n ->
                    gain = scale(buffer, n, gain, if (voice.stopping) 0f else voice.volume, step)
                    line.write(buffer, 0, n)
                    !(voice.stopping && gain == 0f)
                }
                var length = pass(first)
                while (loop && length > 0 && !voice.stopping) length = open(file).use(::pass)
                if (voice.stopping) line.flush() else line.drain()
            }
        }
    }

    internal companion object {
        private const val FADE_SECONDS = 0.5f

        /** El archivo como PCM de 16 bits, lo que sea que traiga. */
        fun open(file: File): AudioInputStream {
            if (file.extension.equals("ogg", ignoreCase = true)) return OggStream.open(file)
            val raw = AudioSystem.getAudioInputStream(file)
            val f = raw.format
            val rate = f.sampleRate
            return AudioSystem.getAudioInputStream(AudioFormat(AudioFormat.Encoding.PCM_SIGNED, rate, 16, f.channels, f.channels * 2, rate, false), raw)
        }

        /** Lee todo [sound] y lo pasa a [out] hasta que diga false. Devuelve cuántos bytes leyó. */
        fun pump(sound: AudioInputStream, out: (ByteArray, Int) -> Boolean): Long {
            val buffer = ByteArray(8192 / sound.format.frameSize * sound.format.frameSize)
            var total = 0L
            while (true) {
                val n = sound.read(buffer)
                if (n <= 0) return total
                total += n
                if (!out(buffer, n)) return total
            }
        }

        /** Multiplica las muestras por el volumen, que se acerca a [target] de a [step]. Devuelve en cuánto quedó. */
        fun scale(buffer: ByteArray, n: Int, from: Float, target: Float, step: Float): Float {
            var gain = from
            for (i in 0 until n - 1 step 2) {
                gain = if (gain < target) minOf(target, gain + step) else maxOf(target, gain - step)
                val v = (((buffer[i + 1].toInt() shl 8) or (buffer[i].toInt() and 0xFF)) * gain).toInt()
                buffer[i] = v.toByte()
                buffer[i + 1] = (v shr 8).toByte()
            }
            return gain
        }

        fun reason(e: Throwable): String = when (e) {
            is UnsupportedAudioFileException -> "el archivo no es un audio que se pueda leer"
            is java.io.FileNotFoundException -> "falta el archivo"
            is LineUnavailableException, is IllegalArgumentException -> "no hay salida de audio libre"
            else -> e.message ?: "error de audio"
        }
    }
}
