package app.odin

import app.odin.core.Campaign
import app.odin.core.SampleCampaign
import app.odin.data.FolderCampaignStore
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class YgdTest {
    private val root: File = Files.createTempDirectory("campanas").toFile()

    private fun store() = FolderCampaignStore(root)

    private fun zipOf(vararg files: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z -> files.forEach { (name, text) -> z.putNextEntry(ZipEntry(name)); z.write(text.toByteArray()); z.closeEntry() } }
        return out.toByteArray()
    }

    /** El campana.json de una campaña real, para armar zips de prueba. */
    private fun minimalCampaignJson(): String {
        val other = FolderCampaignStore(Files.createTempDirectory("otra").toFile())
        val c = SampleCampaign.build("Mínima", 1L).copy(entries = emptyList(), relations = emptyList(), board = emptyList(), sessions = emptyList())
        other.save(c)
        return File(other.absolutePath(c.id, "campana.json")).readText()
    }

    private fun leftovers() = root.listFiles().orEmpty().filter { it.name.contains("importando") }

    @Test
    fun ygdRoundTrip() {
        val a = store()
        val c = SampleCampaign.build("P", 1L)
        a.save(c)
        val rel = a.storeFile(c.id, "imagenes", "r.png", byteArrayOf(9))
        val b = FolderCampaignStore(Files.createTempDirectory("otra").toFile())
        val back = b.importYgd(a.exportYgd(c.id))
        assertEquals(c, back)
        assertContentEquals(byteArrayOf(9), File(b.absolutePath(back.id, rel)).readBytes())
    }

    @Test
    fun importingTheSameCampaignTwiceGivesANewId() {
        val s = store()
        val c = SampleCampaign.build("P", 1L)
        s.save(c)
        val again = s.importYgd(s.exportYgd(c.id))
        assertNotEquals(c.id, again.id)
        assertEquals("P (importada)", again.name)
        assertEquals(again, FolderCampaignStore(root).load(again.id))
    }

    @Test
    fun ygdWithEscapingPathIsRejected() {
        val evil = zipOf("campana.json" to minimalCampaignJson(), "../fuera.txt" to "x")
        assertFailsWith<IllegalArgumentException> { store().importYgd(evil) }
        assertFalse(File(root.parentFile, "fuera.txt").exists())
        assertTrue(leftovers().isEmpty())
    }

    @Test
    fun ygdWithoutCampaignIsRejected() {
        val e = assertFailsWith<IllegalArgumentException> { store().importYgd(zipOf("fichas/a.json" to "{}")) }
        assertTrue(e.message!!.contains("campana.json"))
    }

    @Test
    fun ygdBadNamesAreRejected() {
        for (n in listOf("/etc/x", "C:\\x.json", "fichas\\..\\x.json", "fichas/a/b.json", "otra/x.json", "imagenes/../x.png", "libreta/../x.md", "libreta/./x.md", "libreta/a/../../x.md", "libreta\\..\\x.md")) {
            assertFailsWith<IllegalArgumentException>(n) { store().importYgd(zipOf("campana.json" to minimalCampaignJson(), n to "x")) }
        }
        assertTrue(leftovers().isEmpty())
    }

    @Test
    fun ygdDuplicateEntryIsRejected() {
        // Java no deja escribir dos entradas iguales: se escribe "b.json" y luego se cambia por "a.json" en los bytes.
        val raw = zipOf("campana.json" to minimalCampaignJson(), "fichas/a.json" to "{}", "fichas/b.json" to "{}")
        val bytes = String(raw, Charsets.ISO_8859_1).replace("fichas/b.json", "fichas/a.json").toByteArray(Charsets.ISO_8859_1)
        assertFailsWith<IllegalArgumentException> { store().importYgd(bytes) }
    }

    @Test
    fun ygdTooBigIsRejected() {
        val s = store().apply { maxTotalBytes = 1000 }
        val bytes = zipOf("campana.json" to minimalCampaignJson(), "imagenes/grande.png" to "x".repeat(5000))
        assertFailsWith<IllegalArgumentException> { s.importYgd(bytes) }
        assertTrue(leftovers().isEmpty())
    }

    /** El mapa de una batalla va en `tableros/`: con uno, la campaña no se podía respaldar ni exportar. */
    @Test
    fun aCampaignWithABattleMapCanBeBackedUpAndComesBack() {
        val store = store()
        val c = Campaign("mapa", "Con mapa")
        store.save(c)
        store.writeText(c.id, "tableros/pel_1.json", """{"walls":[]}""")
        val sound = store.storeFile(c.id, "sonidos", "Lluvia fuerte.ogg", byteArrayOf(1, 2, 3))
        assertTrue(File(store.backup(c.id)).isFile)
        val back = store.importYgd(store.exportYgd(c.id))
        assertEquals("""{"walls":[]}""", store.readText(back.id, "tableros/pel_1.json"))
        assertEquals(3, File(store.absolutePath(back.id, sound)).length())
    }
}
