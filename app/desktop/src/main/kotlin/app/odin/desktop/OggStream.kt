package app.odin.desktop

import com.jcraft.jogg.Packet
import com.jcraft.jogg.Page
import com.jcraft.jogg.StreamState
import com.jcraft.jogg.SyncState
import com.jcraft.jorbis.Block
import com.jcraft.jorbis.Comment
import com.jcraft.jorbis.DspState
import com.jcraft.jorbis.Info
import java.io.File
import java.io.InputStream
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.UnsupportedAudioFileException

/**
 * Un OGG Vorbis como PCM de 16 bits, leído con JOrbis conforme se toca. No se usa vorbisspi porque deja mudos los
 * efectos muy cortos: pierde el audio que viene en la última página.
 */
internal class OggStream private constructor(file: File) : InputStream() {
    private val source = file.inputStream().buffered()
    private val sync = SyncState().apply { init() }
    private val page = Page()
    private val packet = Packet()
    private val stream = StreamState()
    private val info = Info().apply { init() }
    private val dsp = DspState()
    private val block = Block(dsp)
    private var ready = ByteArray(0)
    private var at = 0

    init {
        try {
            if (!nextPage()) unreadable()
            stream.init(page.serialno())
            stream.reset()
            stream.pagein(page)
            val comment = Comment().apply { init() }
            repeat(3) { if (!nextPacket() || info.synthesis_headerin(comment, packet) < 0) unreadable() }
            dsp.synthesis_init(info)
            block.init(dsp)
        } catch (e: Throwable) {
            source.close()
            throw e
        }
    }

    val format get() = AudioFormat(AudioFormat.Encoding.PCM_SIGNED, info.rate.toFloat(), 16, info.channels, info.channels * 2, info.rate.toFloat(), false)

    private fun unreadable(): Nothing = throw UnsupportedAudioFileException("No es un OGG Vorbis")

    private fun nextPage(): Boolean {
        while (sync.pageout(page) != 1) {
            val offset = sync.buffer(CHUNK)
            val n = source.read(sync.data, offset, CHUNK)
            if (n <= 0) return false
            sync.wrote(n)
        }
        return true
    }

    private fun nextPacket(): Boolean {
        while (stream.packetout(packet) != 1) if (nextPage()) stream.pagein(page) else return false
        return true
    }

    /** Decodifica hasta que haya algo que tocar; false al final. */
    private fun fill(): Boolean {
        val pcm = arrayOfNulls<Array<FloatArray>>(1)
        val index = IntArray(info.channels)
        while (nextPacket()) {
            if (block.synthesis(packet) != 0) continue
            dsp.synthesis_blockin(block)
            val out = java.io.ByteArrayOutputStream()
            while (true) {
                val n = dsp.synthesis_pcmout(pcm, index)
                if (n <= 0) break
                val samples = pcm[0]!!
                for (i in 0 until n) for (c in 0 until info.channels) {
                    val v = (samples[c][index[c] + i] * 32767).toInt().coerceIn(-32768, 32767)
                    out.write(v); out.write(v shr 8)
                }
                dsp.synthesis_read(n)
            }
            if (out.size() > 0) { ready = out.toByteArray(); at = 0; return true }
        }
        return false
    }

    override fun read(): Int = ByteArray(1).let { if (read(it, 0, 1) < 0) -1 else it[0].toInt() and 0xFF }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (at >= ready.size && !fill()) return -1
        val n = minOf(len, ready.size - at)
        ready.copyInto(b, off, at, at + n)
        at += n
        return n
    }

    override fun close() = source.close()

    companion object {
        private const val CHUNK = 4096

        fun open(file: File): AudioInputStream = OggStream(file).let { AudioInputStream(it, it.format, AudioSystem.NOT_SPECIFIED.toLong()) }
    }
}
