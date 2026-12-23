package app.odin

import app.odin.core.SampleCampaign
import app.odin.core.notebook.Page
import app.odin.core.notebook.PageFile
import app.odin.data.FolderCampaignStore
import app.odin.data.NotebookFolder
import app.odin.data.fileNameFor
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class NotebookFolderTest {
    private val root: File = Files.createTempDirectory("campanas").toFile()
    private fun store() = FolderCampaignStore(root)
    private fun sample() = SampleCampaign.build("Prueba", 1L)
    private fun page(id: String, title: String, body: String = "Texto de $title", path: String = "$title.md") =
        Page(id = id, path = path, title = title, body = body)
    private fun libreta(id: String) = File(root, "$id/libreta")

    @Test
    fun createsFilesAndSavesOnlyChanges() {
        val s = store()
        val c = sample().let { it.copy(pages = listOf(page("pg-1", "Uno"), page("pg-2", "Dos"))) }
        s.save(c)
        assertTrue(File(libreta(c.id), "Uno.md").isFile)
        assertTrue(File(libreta(c.id), "Dos.md").isFile)
        s.save(c)
        assertEquals(emptyList(), s.lastWrites)
        s.save(c.copy(pages = listOf(c.pages[0].copy(body = "otro"), c.pages[1])))
        assertEquals(listOf("libreta/Uno.md"), s.lastWrites)
    }

    @Test
    fun renamesOnTitleChangeAndKeepsDuplicates() {
        val s = store()
        val c = sample().copy(pages = listOf(page("pg-1", "Muelle"), page("pg-2", "Muelle")))
        s.save(c)
        val dir = libreta(c.id)
        assertTrue(File(dir, "Muelle.md").isFile && File(dir, "Muelle (2).md").isFile)
        s.save(c.copy(pages = listOf(c.pages[0].copy(title = "Puerto"), c.pages[1])))
        assertFalse(File(dir, "Muelle.md").exists() && PageFile.parse("x", File(dir, "Muelle.md").readText()) { "n" }.id == "pg-1")
        assertTrue(File(dir, "Puerto.md").readText().contains("id: pg-1"))
        val back = FolderCampaignStore(root).load(c.id)!!
        assertEquals(setOf("pg-1", "pg-2"), back.pages.map { it.id }.toSet())
    }

    @Test
    fun weirdTitlesGetValidNames() {
        val n = fileNameFor("Sesión 1: ¿y/o?", emptySet())
        assertTrue(n.none { it in "<>:\"/\\|?*" } && n.endsWith(".md"))
        assertNotEquals("CON.md", fileNameFor("CON", emptySet()))
        assertTrue(fileNameFor("a".repeat(200), emptySet()).length <= 125)
        assertEquals("Hola (2).md", fileNameFor("Hola", setOf("hola.md")))
        assertTrue(fileNameFor("", emptySet()).length > 3)
        assertTrue(fileNameFor("🐉 Dragón", emptySet()).startsWith("🐉"))
    }

    @Test
    fun handMadeMdInSubfolderIsReadIntact() {
        val s = store()
        val c = sample()
        s.save(c)
        val text = "Línea uno\n\nLínea dos con @[Ilse]\n"
        File(libreta(c.id), "Mundo").mkdirs()
        File(libreta(c.id), "Mundo/Reino.md").writeText(text)
        File(libreta(c.id), ".historial/x").mkdirs()
        File(libreta(c.id), ".historial/x/1.md").writeText("no")
        val p = FolderCampaignStore(root).load(c.id)!!.pages.single()
        assertEquals("Mundo/Reino.md", p.path)
        assertEquals("Reino", p.title)
        assertEquals(text, p.body)
        // el id nuevo se queda: otra lectura da el mismo
        assertEquals(p.id, FolderCampaignStore(root).load(c.id)!!.pages.single().id)
    }

    @Test
    fun conflictKeepsBothVersions() {
        val s = store()
        val c = sample().copy(pages = listOf(page("pg-1", "Nota")))
        s.save(c)
        val f = File(libreta(c.id), "Nota.md")
        f.writeText(f.readText() + "\nEscrito en Obsidian con más texto")
        s.save(c.copy(pages = listOf(c.pages[0].copy(body = "Escrito en la app"))))
        assertTrue(f.readText().contains("Obsidian"))
        val copy = libreta(c.id).listFiles()!!.single { it.name.contains("conflicto") }
        assertTrue(copy.readText().contains("Escrito en la app"))
        assertTrue(s.lastWarnings.any { it.contains("Nota") })
    }

    @Test
    fun cutMidSaveKeepsOldFile() {
        val s = store()
        val c = sample().copy(pages = listOf(page("pg-1", "Uno", "viejo")))
        s.save(c)
        s.failAfterWrites = 0
        assertFails { s.save(c.copy(pages = listOf(c.pages[0].copy(body = "nuevo")))) }
        val f = File(libreta(c.id), "Uno.md")
        assertTrue(f.readText().contains("viejo"))
        assertEquals(emptyList(), libreta(c.id).listFiles()!!.filter { it.name.endsWith(".tmp") })
    }

    @Test
    fun v5CampaignWithoutLibretaOpens() {
        val s = store()
        val c = sample()
        s.save(c)
        libreta(c.id).deleteRecursively()
        assertEquals(emptyList(), FolderCampaignStore(root).load(c.id)!!.pages)
    }

    @Test
    fun deleteMovesToBorradasAndHistoryIsKept() {
        val dir = Files.createTempDirectory("lib").toFile()
        val nb = NotebookFolder(dir)
        val a = page("pg-1", "A", "v1")
        nb.write(emptyList(), listOf(a), 1_000L)
        val a2 = a.copy(body = "v2")
        nb.write(listOf(a), listOf(a2), 1_000L + 11 * 60_000)
        val a3 = a2.copy(body = "v3")
        nb.write(listOf(a2), listOf(a3), 1_000L + 12 * 60_000) // < 10 min desde la copia: sin copia nueva
        val h = nb.history("pg-1")
        assertEquals(1, h.size)
        assertTrue(nb.restore("pg-1", h[0].first).contains("v1"))
        nb.write(listOf(a3), emptyList(), 5_000_000L)
        assertFalse(File(dir, "libreta/A.md").exists())
        assertEquals(1, File(dir, "libreta/.borradas").listFiles()!!.size)
    }

    @Test
    fun historyKeepsAtMost30() {
        val dir = Files.createTempDirectory("lib").toFile()
        val nb = NotebookFolder(dir)
        var cur = page("pg-1", "A", "0")
        nb.write(emptyList(), listOf(cur), 0L)
        for (i in 1..40) {
            val next = cur.copy(body = "$i")
            nb.write(listOf(cur), listOf(next), i * 11 * 60_000L)
            cur = next
        }
        assertEquals(30, nb.history("pg-1").size)
    }

    @Test
    fun templatesAreRead() {
        val dir = Files.createTempDirectory("lib").toFile()
        File(dir, "plantillas").mkdirs()
        File(dir, "plantillas/Mi plantilla.md").writeText("hola")
        assertEquals(mapOf("Mi plantilla" to "hola"), NotebookFolder(dir).templates())
    }

    @Test
    fun ygdExportImportKeepsPages() {
        val s = store()
        val c = sample().copy(pages = listOf(page("pg-1", "Sesión 1: ¿y/o?", "cuerpo", "Mundo/x.md")))
        s.save(c)
        val back = s.importYgd(s.exportYgd(c.id))
        assertEquals(1, back.pages.size)
        assertEquals("cuerpo", back.pages[0].body)
        assertTrue(back.pages[0].path.startsWith("Mundo/"))
    }

    /** Una carpeta vacía (una idea sin páginas todavía) no se pierde al cerrar, y las que se crean en Obsidian aparecen. */
    @Test
    fun emptyFoldersSurviveReload() {
        val c = sample().copy(notebookFolders = listOf("Ideas/Arco 2", "../fuera", ".oculta"))
        store().save(c)
        assertTrue(File(libreta(c.id), "Ideas/Arco 2").isDirectory)
        assertFalse(File(root, "${c.id}/fuera").exists())
        File(libreta(c.id), "Desde Obsidian").mkdirs()
        val back = store().load(c.id)!!.notebookFolders
        assertTrue("Ideas/Arco 2" in back && "Desde Obsidian" in back, back.toString())
        assertTrue(back.none { it.startsWith(".historial") || it.startsWith(".borradas") }, back.toString())
    }
}
