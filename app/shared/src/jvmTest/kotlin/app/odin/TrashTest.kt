package app.odin

import app.odin.core.Campaign
import app.odin.core.CampaignStatus
import app.odin.core.SampleCampaign
import app.odin.core.TrashedCampaign
import app.odin.data.FolderCampaignStore
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TrashTest {
    private val root: File = Files.createTempDirectory("campanas").toFile()
    private val day = 24L * 60 * 60 * 1000
    private val now = 100 * day

    private fun store() = FolderCampaignStore(root)

    private fun saved(s: FolderCampaignStore, name: String = "Prueba"): Campaign =
        SampleCampaign.build(name, 1L).also { s.save(it) }

    @Test
    fun trashMovesFolderAndHidesFromList() {
        val s = store()
        val c = saved(s)
        s.trash(c.id, now)
        assertTrue(s.list().none { it.id == c.id })
        assertFalse(File(root, c.id).exists())
        val t = s.listTrash().single()
        assertEquals("Prueba", t.name)
        assertEquals(now, t.deletedAt)
    }

    @Test
    fun restoreBringsItBack() {
        val s = store()
        val c = saved(s)
        val img = s.storeFile(c.id, "imagenes", "caratula.png", byteArrayOf(1, 2, 3))
        s.save(c.copy(coverPath = img))
        s.trash(c.id, now)
        val back = s.restore(s.listTrash().single().trashId)
        assertEquals(c.id, back.id)
        assertEquals(c.entries.size, back.entries.size)
        assertEquals(c.relations.size, back.relations.size)
        assertEquals(img, back.coverPath)
        assertTrue(File(s.absolutePath(back.id, img)).isFile)
        assertTrue(s.listTrash().isEmpty())
        assertFalse(File(root, "${c.id}/borrada.json").exists())
    }

    @Test
    fun restoreWithClashGetsNewId() {
        val s = store()
        val c = saved(s)
        s.trash(c.id, now)
        s.save(c.copy(name = "La copia importada"))
        val back = s.restore(s.listTrash().single().trashId)
        assertNotEquals(c.id, back.id)
        assertEquals("Prueba", back.name)
        val all = store().list()
        assertEquals(setOf("Prueba", "La copia importada"), all.map { it.name }.toSet())
        assertEquals(c.entries.size, all.first { it.id == back.id }.entries.size)
    }

    @Test
    fun deleteForeverRemovesFolder() {
        val s = store()
        val c = saved(s)
        s.trash(c.id, now)
        s.deleteForever(s.listTrash().single().trashId)
        assertTrue(s.listTrash().isEmpty())
        assertTrue(File(root, "papelera").listFiles().orEmpty().isEmpty())
    }

    @Test
    fun purgeRemovesOnlyOlderThan15Days() {
        val s = store()
        val old = saved(s, "Vieja")
        val recent = saved(s, "Reciente")
        s.trash(old.id, now - 16 * day)
        s.trash(recent.id, now - 14 * day)
        assertEquals(1, s.purgeTrash(now))
        assertEquals(listOf("Reciente"), s.listTrash().map(TrashedCampaign::name))
    }

    @Test
    fun purgeUsesFolderDateWhenMarkerBroken() {
        val s = store()
        val c = saved(s)
        s.trash(c.id, now)
        val dir = File(root, "papelera").listFiles()!!.single()
        File(dir, "borrada.json").writeText("{basura")
        dir.setLastModified(now - 20 * day)
        assertEquals("Prueba", s.listTrash().single().name)
        assertEquals(1, s.purgeTrash(now))
    }

    @Test
    fun restoreOfBrokenCampaignKeepsItInTrashWithItsDate() {
        val s = store()
        val c = saved(s)
        s.trash(c.id, now)
        val t = s.listTrash().single()
        File(root, "papelera/${t.trashId}/campana.json").writeText("{roto")
        kotlin.test.assertFails { s.restore(t.trashId) }
        assertEquals(now, s.listTrash().single().deletedAt)
        assertEquals("Prueba", s.listTrash().single().name)
    }

    @Test
    fun reservedFolderNamesAreNotCampaignIds() {
        kotlin.test.assertFailsWith<IllegalArgumentException> { store().load("papelera") }
    }

    @Test
    fun deleteFileRemovesOldCover() {
        val s = store()
        val c = saved(s)
        val rel = s.storeFile(c.id, "imagenes", "caratula.png", byteArrayOf(9))
        s.deleteFile(c.id, rel)
        assertFalse(File(s.absolutePath(c.id, rel)).exists())
        s.deleteFile(c.id, rel) // ya no existe: no truena
    }

    @Test
    fun v3FolderOpensWithNewDefaults() {
        val s = store()
        val c = saved(s)
        val meta = File(root, "${c.id}/campana.json")
        meta.writeText(
            meta.readText()
                .replace(Regex("\"version\": \\d+"), "\"version\": 3")
                .replace(Regex(",\\s*\"coverPath\": null"), "")
                .replace(Regex(",\\s*\"status\": \"ACTIVE\""), "")
                .replace(Regex(",\\s*\"description\": \"\""), "")
                .replace(Regex(",\\s*\"privateNotes\": \"\""), ""),
        )
        assertFalse("status" in meta.readText())
        val loaded = store().load(c.id)!!
        assertEquals(6, loaded.version)
        assertEquals(CampaignStatus.ACTIVE, loaded.status)
        assertNull(loaded.coverPath)
        assertEquals("", loaded.description)
        assertEquals(c.entries, loaded.entries)
        assertEquals(c.relations, loaded.relations)
    }
}
