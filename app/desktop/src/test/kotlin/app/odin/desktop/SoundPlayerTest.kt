package app.odin.desktop

import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SoundPlayerTest {
    private fun sample(name: String) = File(javaClass.getResource("/sonidos/$name")!!.toURI())

    /** Los tres son el mismo la de 0.4 segundos en estéreo a 22050. */
    @Test
    fun mp3OggAndWavAreRead() {
        for (name in listOf("la.mp3", "la.ogg", "la.wav")) DesktopSoundPlayer.open(sample(name)).use { s ->
            assertEquals(16, s.format.sampleSizeInBits, name)
            var loud = 0
            val seconds = DesktopSoundPlayer.pump(s) { b, n ->
                for (i in 0 until n - 1 step 2) loud = maxOf(loud, abs((b[i + 1].toInt() shl 8) or (b[i].toInt() and 0xFF)))
                true
            } / (s.format.frameRate * s.format.frameSize)
            assertTrue(seconds in 0.35f..0.6f, "$name dura $seconds")
            assertTrue(loud > 1000, "$name suena a $loud")
        }
    }

    @Test
    fun theVolumeMovesLittleByLittle() {
        val b = byteArrayOf(0, 64, 0, 64, 0, 64) // tres muestras de 16384
        assertEquals(0.5f, DesktopSoundPlayer.scale(b, 6, 0f, 0.5f, 0.25f))
        assertEquals(listOf(4096, 8192, 8192), (0 until 6 step 2).map { (b[it + 1].toInt() shl 8) or (b[it].toInt() and 0xFF) })
    }

    @Test
    fun aFileThatIsNotSoundSaysSo() {
        val f = File.createTempFile("nada", ".mp3").apply { writeText("hola"); deleteOnExit() }
        val done = java.util.concurrent.LinkedBlockingQueue<String>()
        DesktopSoundPlayer().play("x", f.path, false, 1f) { done.add(it ?: "bien") }
        assertEquals("el archivo no es un audio que se pueda leer", done.poll(10, java.util.concurrent.TimeUnit.SECONDS))
    }
}
