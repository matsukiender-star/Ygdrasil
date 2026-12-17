package app.odin

import app.odin.core.SampleCampaign
import app.odin.data.FolderCampaignStore
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BackupFolderTest {
    private val root: File = Files.createTempDirectory("campanas").toFile()

    @Test
    fun backupGoesToChosenFolderAndListsNewestFirst() {
        val s = FolderCampaignStore(root)
        val c = SampleCampaign.build("Prueba", 1L).also { s.save(it) }
        assertTrue(s.backupFolder.endsWith("respaldos"))
        assertTrue(s.listBackups(c.id).isEmpty())

        val drive = Files.createTempDirectory("drive").toFile()
        s.setBackupFolder(drive.path)
        assertEquals(drive.path, s.backupFolder)
        val old = File(s.backup(c.id)).apply { setLastModified(1_000_000L) }
        val fresh = File(drive, "${c.id}/2099-01-01_00-00-00.ygd").apply { writeBytes(old.readBytes()) }
        assertEquals(listOf(fresh.path, old.path), s.listBackups(c.id).map { it.path })

        s.setBackupFolder(null)
        assertTrue(s.listBackups(c.id).isEmpty())
    }

    @Test
    fun importingABackupOfAnExistingCampaignMakesACopy() {
        val s = FolderCampaignStore(root)
        val c = SampleCampaign.build("Prueba", 1L).also { s.save(it) }
        val copy = s.importYgd(File(s.backup(c.id)).readBytes())
        assertTrue(copy.id != c.id)
        assertEquals(2, s.list().size)
    }
}
