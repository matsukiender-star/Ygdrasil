package app.odin

import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.NpcField
import app.odin.core.NpcProfile
import app.odin.core.Relation
import app.odin.core.RelationKind
import app.odin.core.SampleCampaign
import app.odin.core.TableView
import app.odin.data.FolderCampaignStore
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsStageTest {
    @Test
    fun tableViewHidesSecrets() {
        val base = SampleCampaign.build("Mesa", 1L)
        val secret = Entry("e_s", Category.CHARACTER, "La espía", summary = "Trabaja para el gremio", isPrivate = true)
        val open = Entry("e_o", Category.CHARACTER, "Tabernero", npc = NpcProfile(fields = mapOf(NpcField.SECRET.key to "Es un dragón", NpcField.FEAR.key to "Ratas")))
        val c = base.copy(
            entries = base.entries + secret + open,
            relations = listOf(Relation("r1", "e_s", "e_o", RelationKind.ALLY, secret = true), Relation("r2", "e_o", base.entries[0].id, RelationKind.FRIEND)),
        )
        val m = TableView.mask(c)
        val s = m.entries.single { it.id == "e_s" }
        assertEquals("???", s.name); assertEquals("", s.summary)
        val o = m.entries.single { it.id == "e_o" }
        assertFalse(NpcField.SECRET.key in o.npc!!.fields)
        assertEquals("Ratas", o.npc!!.fields[NpcField.FEAR.key])
        assertEquals(listOf("r2"), m.relations.map { it.id })
    }

    @Test
    fun oldDataFolderIsCopiedOnceAndKept() {
        val base = Files.createTempDirectory("datos").toFile()
        File(base, "OdinApp/campanas/camp_x").mkdirs()
        File(base, "OdinApp/campanas/camp_x/campana.json").writeText("{}")
        File(base, "OdinApp/ajustes.json").writeText("{}")
        val dir = FolderCampaignStore.migrateDataDir(base)
        assertEquals(File(base, "Ygdrasil"), dir)
        assertTrue(File(dir, "campanas/camp_x/campana.json").isFile)
        assertTrue(File(dir, "ajustes.json").isFile)
        assertTrue(File(base, "OdinApp/ajustes.json").isFile, "la vieja se queda")
        // La segunda vez no se vuelve a copiar encima.
        File(dir, "ajustes.json").writeText("nuevo")
        FolderCampaignStore.migrateDataDir(base)
        assertEquals("nuevo", File(dir, "ajustes.json").readText())
    }

    @Test
    fun backupsKeepOnlyTheNewest() {
        val root = File(Files.createTempDirectory("datos").toFile(), "campanas")
        val store = FolderCampaignStore(root)
        val c = SampleCampaign.build("Respaldo", 1L)
        store.save(c)
        val dir = File(store.backupFolder, c.id).apply { mkdirs() }
        repeat(12) { i -> File(dir, "2020-01-${"%02d".format(i + 1)}_00-00-00.ygd").writeText("viejo") }
        val path = store.backup(c.id)
        val left = dir.listFiles().orEmpty().map { it.name }.sorted()
        assertEquals(FolderCampaignStore.KEEP_BACKUPS, left.size)
        assertTrue(File(path).length() > 100)
        assertEquals(c.name, FolderCampaignStore(Files.createTempDirectory("otra").toFile()).importYgd(File(path).readBytes()).name)
    }
}
