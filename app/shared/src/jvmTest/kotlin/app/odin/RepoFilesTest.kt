package app.odin

import app.odin.core.SampleCampaign
import app.odin.core.notebook.Page
import app.odin.core.notebook.PageFile
import app.odin.data.FolderCampaignStore
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Los métodos de archivos sueltos, historial y plantillas del repositorio (Tarea 12). */
class RepoFilesTest {
    private val root: File = Files.createTempDirectory("campanas").toFile()
    private val s = FolderCampaignStore(root)

    @Test
    fun writeTextIsAtomicAndReadTextReadsIt() {
        val c = SampleCampaign.build("Prueba", 1L).also { s.save(it) }
        assertNull(s.readText(c.id, "biblioteca/x.marcas.json"))
        s.writeText(c.id, "biblioteca/x.marcas.json", "{\"a\":1}")
        s.writeText(c.id, "biblioteca/x.marcas.json", "{\"a\":2}")
        assertEquals("{\"a\":2}", s.readText(c.id, "biblioteca/x.marcas.json"))
        assertEquals(emptyList(), File(root, "${c.id}/biblioteca").listFiles()!!.filter { it.name.endsWith(".tmp") })
        assertFails { s.writeText(c.id, "../fuera.txt", "no") }
    }

    @Test
    fun historyAndRestoreGoThroughTheRepository() {
        val c0 = SampleCampaign.build("Prueba", 1L)
        val p = Page(id = "pg-1", path = "A.md", title = "A", body = "primera")
        val c = c0.copy(pages = listOf(p)).also { s.save(it) }
        s.save(c.copy(pages = listOf(p.copy(body = "segunda"))))
        val h = s.pageHistory(c.id, "pg-1")
        assertEquals(1, h.size)
        val text = s.pageVersion(c.id, "pg-1", h[0])!!
        assertEquals("primera", PageFile.parse("A.md", text) { "x" }.body.trim())
        assertNull(s.pageVersion(c.id, "pg-1", 12345L))
    }

    @Test
    fun campaignTemplatesAndRecortesFolder() {
        val c = SampleCampaign.build("Prueba", 1L).also { s.save(it) }
        File(root, "${c.id}/plantillas").mkdirs()
        File(root, "${c.id}/plantillas/Mi plantilla.md").writeText("## Hola")
        assertEquals(mapOf("Mi plantilla" to "## Hola"), s.campaignTemplates(c.id))
        val rel = s.storeFile(c.id, "imagenes/recortes", "r.png", byteArrayOf(1, 2, 3))
        assertEquals("imagenes/recortes/r.png", rel)
        // Plantillas y recortes viajan en el .ygd.
        val back = FolderCampaignStore(Files.createTempDirectory("otra").toFile()).importYgd(s.exportYgd(c.id))
        assertTrue(back.id.isNotEmpty())
    }
}
