package app.odin

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.Key
import app.odin.core.AppSettings
import app.odin.core.Campaign
import app.odin.core.CampaignRepository
import app.odin.core.Category
import app.odin.core.CurrencyOps
import app.odin.core.InventoryItem
import app.odin.core.InventoryOps
import app.odin.core.history
import app.odin.core.Platform
import app.odin.core.PlayerOps
import app.odin.core.PlayerProfile
import app.odin.core.RelationKind
import app.odin.core.RelationOps
import app.odin.core.SampleCampaign
import app.odin.core.Spellcasting
import app.odin.core.TrashedCampaign
import app.odin.core.UiScale
import app.odin.ui.AppState
import app.odin.ui.choosePortrait
import app.odin.ui.GiveDraft
import app.odin.ui.RelationDraft
import app.odin.ui.ShortcutAction
import app.odin.ui.Shortcuts
import app.odin.ui.Tab
import app.odin.ui.kit.BaseTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Repositorio en memoria para probar AppState sin disco. */
class FakeRepo : CampaignRepository {
    val saved = mutableMapOf<String, Campaign>()
    var failSave = false
    override fun list() = saved.values.toList()
    override fun load(id: String) = saved[id]
    override fun save(campaign: Campaign) { if (failSave) error("Disco lleno"); saved[campaign.id] = campaign }
    val trash = mutableMapOf<String, Pair<Campaign, Long>>()
    val deletedFiles = mutableListOf<String>()
    override fun trash(id: String, now: Long) { saved.remove(id)?.let { trash["$id-$now"] = it to now } }
    override fun listTrash() = trash.map { (k, v) -> TrashedCampaign(k, v.first.name, v.second) }
    override fun restore(trashId: String) = trash.remove(trashId)!!.first.also { saved[it.id] = it }
    override fun deleteForever(trashId: String) { trash.remove(trashId) }
    override fun purgeTrash(now: Long, days: Int) = 0
    override fun deleteFile(campaignId: String, relative: String) { deletedFiles += relative }
    override fun exportYgd(id: String) = id.toByteArray()
    override fun importYgd(bytes: ByteArray) = saved.getValue(bytes.decodeToString())
    override fun importLegacyJson(text: String) = saved.getValue(text)
    var failStore = false
    override fun storeFile(campaignId: String, folder: String, name: String, bytes: ByteArray) = if (failStore) error("Imagen muy pesada") else "$folder/$name"
    override fun absolutePath(campaignId: String, relative: String) = "/campanas/$campaignId/$relative"
}

class FakePlatform : Platform {
    /** Lo que "elige" el usuario en el siguiente selector de archivos. */
    var nextPick: String? = null
    override fun pickOpenFile(title: String, extensions: List<String>, onPicked: (String?) -> Unit) = onPicked(nextPick)
    override fun pickSaveFile(title: String, defaultName: String, onPicked: (String?) -> Unit) = onPicked(null)
    override fun readText(path: String) = ""
    override fun writeText(path: String, text: String) {}
    override fun readBytes(path: String) = byteArrayOf(7)
    override fun writeBytes(path: String, bytes: ByteArray) {}
    override fun open(location: String) = false
    override fun loadImage(path: String): ImageBitmap? = null
}

fun stateWithSample(saved: MutableList<AppSettings>? = null): AppState {
    val st = AppState(FakeRepo(), FakePlatform(), CoroutineScope(Dispatchers.Unconfined), AppSettings()) { saved?.add(it) }
    st.openCampaign(SampleCampaign.build("Prueba", 1L))
    return st
}

class AppStateTest {
    @Test
    fun shortcutLookup() {
        assertEquals(ShortcutAction.REDO, Shortcuts.find(Shortcuts.defaults, Key.Y, ctrl = true, shift = false))
        assertEquals(ShortcutAction.UNDO, Shortcuts.find(Shortcuts.defaults, Key.Z, ctrl = true, shift = false))
        assertEquals(ShortcutAction.CLOSE, Shortcuts.find(Shortcuts.defaults, Key.Escape, ctrl = false, shift = false))
        assertNull(Shortcuts.find(Shortcuts.defaults, Key.Z, ctrl = false, shift = false))
    }

    @Test
    fun entriesReopenAfterClosingFromTheSnowflake() {
        val st = stateWithSample()
        val ids = st.campaign!!.entries.map { it.id }.take(2)
        repeat(2) {
            st.openEntryId = ids[0]; assertEquals(ids[0], st.openEntryId)
            st.openEntryId = null // la X
            st.openEntryId = ids[1]; assertEquals(ids[1], st.openEntryId)
            assertTrue(st.onKey(Key.Escape, false, false)); assertNull(st.openEntryId)
            st.openEntryId = ids[1]; assertEquals(ids[1], st.openEntryId) // la misma otra vez
            st.openEntryId = null
        }
    }

    @Test
    fun escClosesDialogBeforeEntry() {
        val st = stateWithSample()
        st.openEntryId = st.campaign!!.entries.first().id
        var dialogOpen = true
        st.escape.push { dialogOpen = false }
        assertTrue(st.onKey(Key.Escape, false, false)); assertFalse(dialogOpen); assertNotNull(st.openEntryId)
        assertTrue(st.onKey(Key.Escape, false, false)); assertNull(st.openEntryId)
        assertFalse(st.onKey(Key.Escape, false, false))
    }

    @Test
    fun undoThenRedoRestoresChange() {
        val st = stateWithSample()
        val before = st.campaign!!
        st.update { it.copy(name = "Otra") }
        st.undoLast(); assertEquals(before, st.campaign)
        st.redoLast(); assertEquals("Otra", st.campaign!!.name)
        st.undoLast(); st.update { it.copy(summary = "x") }
        assertFalse(st.canRedo())
    }

    @Test
    fun appearanceChangesAreSaved() {
        val saved = mutableListOf<AppSettings>()
        val st = stateWithSample(saved)
        st.setBase(BaseTheme.LIGHT); st.setScale(UiScale.XLARGE)
        assertEquals(AppSettings(BaseTheme.LIGHT, UiScale.XLARGE), st.settings)
        assertEquals(st.settings, saved.last())
    }

    @Test
    fun choosePortraitCopiesIntoCampaign() {
        val platform = FakePlatform().apply { nextPick = "/home/x/Retrato de Varn.png" }
        val st = AppState(FakeRepo(), platform, CoroutineScope(Dispatchers.Unconfined))
        st.openCampaign(SampleCampaign.build("Prueba", 1L))
        val id = st.campaign!!.entries.first().id
        st.choosePortrait(id)
        assertEquals("imagenes/Retrato de Varn.png", st.entry(id)!!.portraitPath)
    }

    @Test
    fun filePathResolvesOnlyRelativePaths() {
        val st = stateWithSample()
        val id = st.campaign!!.id
        assertEquals("/campanas/$id/imagenes/a.png", st.filePath("imagenes/a.png"))
        assertEquals("/home/x/viejo.png", st.filePath("/home/x/viejo.png"))
        assertEquals("C:\\x\\viejo.pdf", st.filePath("C:\\x\\viejo.pdf"))
        assertEquals("https://nivel20.com", st.filePath("https://nivel20.com"))
    }

    @Test
    fun closingKeepsTheCampaignWhenSavingFails() {
        val repo = FakeRepo()
        val st = AppState(repo, FakePlatform(), CoroutineScope(Dispatchers.Unconfined))
        st.openCampaign(SampleCampaign.build("Prueba", 1L))
        st.update { it.copy(name = "Cambio sin guardar") }
        repo.failSave = true
        assertFalse(st.flush())
        st.closeCampaign()
        assertEquals("Cambio sin guardar", st.campaign?.name)
        assertNotNull(st.unsavedPrompt)
        repo.failSave = false
        st.retryUnsaved()
        assertNull(st.campaign)
        assertEquals("Cambio sin guardar", repo.saved.values.single().name)
    }

    @Test
    fun newPlayerHasProfileAndSheet() {
        val state = stateWithSample()
        val e = state.newEntry(Category.PLAYER)
        assertNotNull(e.player)
        assertNotNull(e.stats)
        assertNull(e.npc)
        assertEquals("Personaje sin nombre", e.name)
    }

    @Test
    fun typingInAnItemIsOneUndoStep() {
        val st = stateWithSample()
        val pj = st.newEntry(Category.PLAYER)
        val item = InventoryItem("inv_1", "", 1)
        st.update { InventoryOps.addItem(it, pj.id, item, 10L) }
        val key = "inv:${pj.id}:${item.id}"
        st.update(key) { InventoryOps.updateItem(it, pj.id, item.copy(name = "P"), 11L) }
        st.update(key) { InventoryOps.updateItem(it, pj.id, item.copy(name = "Po"), 12L) }
        st.update(key) { InventoryOps.updateItem(it, pj.id, item.copy(name = "Poción"), 13L) }
        st.undoLast()
        assertEquals("", st.entry(pj.id)!!.inventory.items.single().name)
    }

    @Test
    fun droppingASingleItemGivesItAtOnce() {
        val st = stateWithSample()
        val from = st.newEntry(Category.PLAYER, name = "Liriel")
        val to = st.newEntry(Category.PLAYER, name = "Bram")
        st.update { InventoryOps.addItem(it, from.id, InventoryItem("i1", "Daga", 1), 10L) }
        st.dropItem(from.id, "i1", to.id)
        assertNull(st.giveDraft)
        assertTrue(st.entry(from.id)!!.inventory.items.isEmpty())
        assertEquals(listOf("Daga"), st.entry(to.id)!!.inventory.items.map { it.name })
    }

    @Test
    fun droppingAStackAsksHowMany() {
        val st = stateWithSample()
        val from = st.newEntry(Category.PLAYER, name = "Liriel")
        val to = st.newEntry(Category.PLAYER, name = "Bram")
        st.update { InventoryOps.addItem(it, from.id, InventoryItem("i1", "Poción", 3), 10L) }
        st.dropItem(from.id, "i1", to.id)
        assertEquals(GiveDraft(from.id, "i1", to.id), st.giveDraft)
        assertEquals(3, st.entry(from.id)!!.inventory.items.single().quantity)
        assertTrue(st.entry(to.id)!!.inventory.items.isEmpty())
    }

    @Test
    fun droppingOnAPlaceOnlyWarns() {
        val st = stateWithSample()
        val from = st.newEntry(Category.PLAYER, name = "Liriel")
        val place = st.newEntry(Category.PLACE, name = "Puerto")
        st.update { InventoryOps.addItem(it, from.id, InventoryItem("i1", "Poción", 3), 10L) }
        val before = st.campaign
        st.dropItem(from.id, "i1", place.id)
        assertNull(st.giveDraft)
        assertEquals(before, st.campaign)
        assertTrue(st.toast?.contains("no lleva inventario") == true)
    }

    @Test
    fun undoAfterGivingRestoresBothEntries() {
        val st = stateWithSample()
        val from = st.newEntry(Category.PLAYER, name = "Liriel")
        val to = st.newEntry(Category.PLAYER, name = "Bram")
        st.update { InventoryOps.addItem(it, from.id, InventoryItem("i1", "Poción", 3), 10L) }
        st.giveItem(from.id, "i1", to.id, 2)
        assertEquals(1, st.entry(from.id)!!.inventory.items.single().quantity)
        assertEquals(2, st.entry(to.id)!!.inventory.items.single().quantity)
        st.undoLast()
        assertEquals(3, st.entry(from.id)!!.inventory.items.single().quantity)
        assertTrue(st.entry(to.id)!!.inventory.items.isEmpty())
    }

    @Test
    fun escapeClosesTheGiveDialog() {
        val st = stateWithSample()
        st.giveDraft = GiveDraft("a", "b", null)
        assertTrue(st.onKey(Key.Escape, false, false))
        assertNull(st.giveDraft)
    }

    @Test
    fun renamingACurrencyKeepsEveryonesMoney() {
        val st = stateWithSample()
        val a = st.newEntry(Category.PLAYER, name = "Liriel")
        val b = st.newEntry(Category.CHARACTER, name = "Varn")
        st.update { InventoryOps.setMoney(it, a.id, "Oro", 120, 10L) }
        st.update { InventoryOps.setMoney(it, b.id, "Oro", 45, 11L) }
        st.update { CurrencyOps.rename(it, "Oro", "Coronas", 12L) }
        assertTrue("Coronas" in st.campaign!!.currencies)
        assertFalse("Oro" in st.campaign!!.currencies)
        assertEquals(120, st.entry(a.id)!!.inventory.money["Coronas"])
        assertEquals(45, st.entry(b.id)!!.inventory.money["Coronas"])
        assertNull(st.entry(a.id)!!.inventory.money["Oro"])
        st.undoLast()
        assertEquals(120, st.entry(a.id)!!.inventory.money["Oro"])
        assertEquals(45, st.entry(b.id)!!.inventory.money["Oro"])
    }

    @Test
    fun pastedListAddsRowsInOneUndoStep() {
        val st = stateWithSample()
        val pj = st.newEntry(Category.PLAYER, name = "Liriel")
        st.update { InventoryOps.addFromText(it, pj.id, "Mochila, 3 pociones\n* Daga x2", 10L) }
        val items = st.entry(pj.id)!!.inventory.items
        assertEquals(listOf("Mochila" to 1, "pociones" to 3, "Daga" to 2), items.map { it.name to it.quantity })
        st.undoLast()
        assertTrue(st.entry(pj.id)!!.inventory.items.isEmpty())
    }

    @Test
    fun spendingFromTheDialogLogsOneUndoableMove() {
        val st = stateWithSample()
        val pj = st.newEntry(Category.PLAYER, name = "Liriel")
        st.update { InventoryOps.setMoneyExact(it, pj.id, "Oro", 50, 10L) }
        st.update { InventoryOps.moveMoney(it, pj.id, "Oro", -15, "Posada", 20L) }
        assertEquals(35, st.entry(pj.id)!!.inventory.money["Oro"])
        val last = st.entry(pj.id)!!.inventory.history("Oro").first()
        assertEquals(-15, last.delta)
        assertEquals("Posada", last.note)

        // Gastar de más avisa y no cambia nada
        val beforeFail = st.campaign
        st.update { InventoryOps.moveMoney(it, pj.id, "Oro", -100, "Caro", 30L) }
        assertEquals(beforeFail, st.campaign)
        assertTrue(st.toast?.contains("solo tiene 35 Oro") == true)

        // Un solo Ctrl+Z revierte dinero y registro
        st.undoLast()
        assertEquals(50, st.entry(pj.id)!!.inventory.money["Oro"])
        assertTrue(st.entry(pj.id)!!.inventory.history("Oro").none { it.note == "Posada" })
    }

    @Test
    fun openingAnEntryCollapsesTheBoardFilters() {
        val st = stateWithSample()
        st.boardFiltersOpen = true
        st.openEntryId = st.campaign!!.entries.first().id
        assertFalse(st.boardFiltersOpen)
    }

    @Test
    fun openingTheFullSheetAndEscGoesBackToTheList() {
        val st = stateWithSample()
        val pj = st.newEntry(Category.PLAYER, name = "Liriel")
        st.openPlayerSheet(pj.id)
        assertEquals(Tab.PLAYERS, st.tab)
        assertEquals(pj.id, st.fullPlayerSheetId)
        assertNull(st.openEntryId)
        assertTrue(st.onKey(Key.Escape, false, false))
        assertNull(st.fullPlayerSheetId)
    }

    @Test
    fun spendingASlotFromTheSheetIsOneUndoStep() {
        val st = stateWithSample()
        val pj = st.newEntry(Category.PLAYER, name = "Liriel")
        val withSlots = pj.copy(player = (pj.player ?: PlayerProfile()).copy(spellcasting = Spellcasting(slots = mapOf(1 to 2))))
        st.saveEntry(withSlots)
        st.update { PlayerOps.useSlot(it, pj.id, 1, 10L) }
        assertEquals(1, st.entry(pj.id)!!.player!!.spellcasting!!.used[1])
        st.undoLast()
        assertNull(st.entry(pj.id)!!.player!!.spellcasting!!.used[1])
    }

    @Test
    fun droppingOnACardOpensTheRelationDialog() {
        val st = stateWithSample()
        val a = st.campaign!!.entries[0]
        val b = st.campaign!!.entries[1]
        st.dropRelation(a.id, a.id)
        assertNull(st.relationDraft)
        assertTrue(st.toast?.contains("distintas") == true)

        st.dropRelation(a.id, b.id)
        assertEquals(RelationDraft(a.id, b.id), st.relationDraft)
    }

    @Test
    fun savingADraftCreatesOneUndoStep() {
        val st = stateWithSample()
        val a = st.campaign!!.entries[0]
        val b = st.campaign!!.entries[1]
        val beforeCount = st.campaign!!.relations.size
        st.saveRelationDraft(
            sourceId = a.id,
            targetId = b.id,
            kind = RelationKind.FAMILY,
            label = "Hermanos",
            level = 4,
            mutual = true,
            note = "Gemelos",
            secret = false,
        )
        assertEquals(beforeCount + 1, st.campaign!!.relations.size)
        val created = st.campaign!!.relations.last()
        assertEquals("Hermanos", created.label)
        assertEquals(4, created.level)
        assertTrue(created.mutual)
        assertEquals("Gemelos", created.note)
        st.undoLast()
        assertEquals(beforeCount, st.campaign!!.relations.size)
    }

    @Test
    fun movingARelationUpdatesOnlyThatEntrysRanking() {
        val st = stateWithSample()
        val a = st.newEntry(Category.PLAYER, name = "Liriel")
        val b = st.newEntry(Category.CHARACTER, name = "Bram")
        val c = st.newEntry(Category.CHARACTER, name = "Nira")
        var r1 = ""
        var r2 = ""
        st.update { camp ->
            val (c1, id1) = RelationOps.save(camp, a.id, b.id, RelationKind.FRIEND, "", 1, false, "", false, 10L)
            val (c2, id2) = RelationOps.save(c1, a.id, c.id, RelationKind.ENEMY, "", 1, false, "", false, 11L)
            r1 = id1; r2 = id2
            c2
        }
        assertEquals(listOf(r1, r2), RelationOps.ranked(st.campaign!!, a.id).map { it.relation.id })
        st.update { RelationOps.move(it, a.id, r2, 0, 12L) }
        assertEquals(listOf(r2, r1), RelationOps.ranked(st.campaign!!, a.id).map { it.relation.id })
        assertTrue(st.entry(b.id)!!.relationOrder.isEmpty())
        assertTrue(st.entry(c.id)!!.relationOrder.isEmpty())
        st.undoLast()
        assertEquals(listOf(r1, r2), RelationOps.ranked(st.campaign!!, a.id).map { it.relation.id })
    }
}
