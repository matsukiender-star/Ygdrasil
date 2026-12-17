package app.odin

import app.odin.core.CampaignOps
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.Relation
import app.odin.core.SampleCampaign
import app.odin.data.FolderCampaignStore
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class FolderStoreTest {
    private val root: File = Files.createTempDirectory("campanas").toFile()

    private fun store() = FolderCampaignStore(root)

    private fun sample() = SampleCampaign.build("Prueba", 1L)

    @Test
    fun roundTrip() {
        val s = store()
        val c = sample()
        s.save(c)
        assertEquals(c, s.load(c.id))
        assertEquals(c, FolderCampaignStore(root).load(c.id))
    }

    @Test
    fun savesOnlyWhatChanged() {
        val s = store()
        val c = sample()
        s.save(c)
        val e = c.entries.first()
        s.save(c.copy(entries = c.entries.map { if (it.id == e.id) it.copy(summary = "nuevo") else it }))
        assertEquals(listOf("fichas/${e.id}.json"), s.lastWrites)
    }

    @Test
    fun deletedEntryFileIsRemoved() {
        val s = store()
        val c = sample()
        s.save(c)
        val gone = c.entries.last()
        s.save(CampaignOps.deleteEntry(c, gone.id, 2L))
        assertFalse(File(root, "${c.id}/fichas/${gone.id}.json").exists())
    }

    @Test
    fun danglingRelationIsKeptAndReported() {
        val s = store()
        val c = sample()
        s.save(c)
        val victim = c.relations.first().targetId
        File(root, "${c.id}/fichas/$victim.json").delete()
        val fresh = FolderCampaignStore(root)
        val loaded = fresh.load(c.id)!!
        assertEquals(c.relations, loaded.relations)
        assertEquals(1, fresh.lastWarnings.size)
    }

    @Test
    fun interruptedSaveNeverLosesTheEntryOfARelation() {
        val s = store()
        val c = sample()
        s.save(c)
        val nuevo = Entry(id = "e_nuevo", category = Category.CHARACTER, name = "Nuevo")
        val next = c.copy(entries = c.entries + nuevo, relations = c.relations + Relation("r_n", nuevo.id, c.entries.first().id, app.odin.core.RelationKind.FRIEND))
        s.failAfterWrites = 1
        assertFails { s.save(next) }
        assertTrue(File(root, "${c.id}/fichas/e_nuevo.json").exists())
        // Al abrir, la ficha nueva aparece aunque campana.json no alcanzó a guardarse.
        assertTrue(FolderCampaignStore(root).load(c.id)!!.entries.any { it.id == "e_nuevo" })
    }

    @Test
    fun leftoverTmpIsIgnored() {
        val s = store()
        val c = sample()
        s.save(c)
        File(root, "${c.id}/fichas/medio.json.tmp").writeText("{ roto")
        assertEquals(c, FolderCampaignStore(root).load(c.id))
    }

    @Test
    fun rejectsBadId() {
        assertFailsWith<IllegalArgumentException> { store().load("../x") }
    }

    @Test
    fun relationsOfSkipsMissingEntries() {
        val c = sample()
        val r = c.relations.first()
        val broken = c.copy(entries = c.entries.filter { it.id != r.targetId })
        assertTrue(CampaignOps.relationsOf(broken, r.sourceId).none { it.id == r.id })
    }

    @Test
    fun storedFileNamesAreSafeAndUnique() {
        val s = store()
        val c = sample()
        s.save(c)
        val a = s.storeFile(c.id, "imagenes", "../../Mi retrato ñ.png", byteArrayOf(1))
        val b = s.storeFile(c.id, "imagenes", "../../Mi retrato ñ.png", byteArrayOf(2))
        assertTrue(a.startsWith("imagenes/") && !a.contains(".."), a)
        assertEquals("imagenes/Mi-retrato-n.png", a)
        assertNotEquals(a, b)
        assertTrue(File(s.absolutePath(c.id, b)).canonicalPath.startsWith(File(root, c.id).canonicalPath))
    }

    @Test
    fun absolutePathRejectsEscapes() {
        val s = store()
        val c = sample()
        s.save(c)
        assertFailsWith<IllegalArgumentException> { s.absolutePath(c.id, "../otra/campana.json") }
        assertFailsWith<IllegalArgumentException> { s.absolutePath(c.id, "/etc/passwd") }
        assertFailsWith<IllegalArgumentException> { s.absolutePath(c.id, "\\etc\\passwd") }
    }

    @Test
    fun unknownFolderIsRejected() {
        val s = store()
        val c = sample()
        s.save(c)
        assertFailsWith<IllegalArgumentException> { s.storeFile(c.id, "otra", "x.png", byteArrayOf(1)) }
    }
}
