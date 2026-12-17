package app.odin

import app.odin.core.LibraryItem
import app.odin.core.LibraryKind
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Hallazgos de la revisión final de la etapa 0. */
class ReviewFixesTest {
    private val root: File = Files.createTempDirectory("campanas").toFile()

    private fun store() = FolderCampaignStore(root)

    private fun sample() = SampleCampaign.build("Prueba", 1L)

    @Test
    fun unreadableEntryIsKeptOnDiskAndReported() {
        val s = store()
        val c = sample()
        s.save(c)
        val victim = c.entries.first { e -> c.relations.none { it.sourceId == e.id || it.targetId == e.id } }
        File(root, "${c.id}/fichas/${victim.id}.json").writeText("")
        val fresh = FolderCampaignStore(root)
        val loaded = fresh.load(c.id)!!
        assertTrue(fresh.lastWarnings.any { it.contains("${victim.id}.json") }, fresh.lastWarnings.toString())
        fresh.save(loaded)
        assertTrue(File(root, "${c.id}/fichas/${victim.id}.json").exists())
    }

    @Test
    fun brokenCampaignFileIsReported() {
        val c = sample()
        store().save(c)
        File(root, "${c.id}/campana.json").writeText("{ roto")
        val fresh = FolderCampaignStore(root)
        assertTrue(fresh.list().isEmpty())
        assertTrue(fresh.lastWarnings.any { it.contains(c.id) }, fresh.lastWarnings.toString())
    }

    @Test
    fun longFileNamesFitAndTravelInTheBackup() {
        val s = store()
        val c = sample()
        s.save(c)
        val name = "manual-".repeat(20) + ".pdf"
        val a = s.storeFile(c.id, "biblioteca", name, byteArrayOf(1))
        val b = s.storeFile(c.id, "biblioteca", name, byteArrayOf(2))
        assertTrue(a.substringAfter('/').length <= 80 && b.substringAfter('/').length <= 80, "$a / $b")
        val other = FolderCampaignStore(Files.createTempDirectory("otra").toFile())
        val back = other.importYgd(s.exportYgd(c.id))
        assertContentEquals(byteArrayOf(2), File(other.absolutePath(back.id, b)).readBytes())
    }

    @Test
    fun exportFailsInsteadOfSkippingAFile() {
        val s = store()
        val c = sample()
        s.save(c)
        File(root, "${c.id}/imagenes").mkdirs()
        File(root, "${c.id}/imagenes/mal nombre.png").writeBytes(byteArrayOf(1))
        assertFailsWith<IllegalArgumentException> { s.exportYgd(c.id) }
    }

    @Test
    fun filesTooBigToRestoreAreRejectedWhenAdded() {
        val s = store().apply { maxFileBytes = 10 }
        val c = sample()
        s.save(c)
        assertFailsWith<IllegalArgumentException> { s.storeFile(c.id, "biblioteca", "grande.pdf", ByteArray(20)) }
    }

    @Test
    fun importedBackupCannotPointOutsideTheCampaign() {
        val a = store()
        val base = sample()
        val c = base.copy(
            library = listOf(
                LibraryItem("l1", LibraryKind.FILE, "red", "\\\\host\\share\\x.exe"),
                LibraryItem("l2", LibraryKind.PDF, "disco", "C:\\x.pdf"),
                LibraryItem("l3", LibraryKind.LINK, "web", "https://nivel20.com"),
                LibraryItem("l4", LibraryKind.LINK, "archivo", "file:///etc/passwd"),
            ),
            entries = base.entries.mapIndexed { i, e -> if (i == 0) e.copy(portraitPath = "/etc/x.png") else e },
        )
        a.save(c)
        val back = FolderCampaignStore(Files.createTempDirectory("otra").toFile()).importYgd(a.exportYgd(c.id))
        assertEquals(listOf("https://nivel20.com"), back.library.map { it.location })
        assertNull(back.entries[0].portraitPath)
    }

    @Test
    fun executablesInTheBackupAreRejected() {
        val a = store()
        val c = sample()
        a.save(c)
        val campaignJson = File(root, "${c.id}/campana.json").readText()
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            for ((n, t) in listOf("campana.json" to campaignJson, "biblioteca/abrir.exe" to "MZ")) {
                z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry()
            }
        }
        assertFailsWith<IllegalArgumentException> { FolderCampaignStore(Files.createTempDirectory("otra").toFile()).importYgd(out.toByteArray()) }
    }
}
