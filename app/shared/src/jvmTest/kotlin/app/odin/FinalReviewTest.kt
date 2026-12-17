package app.odin

import androidx.compose.ui.input.key.Key
import app.odin.core.CalendarEvent
import app.odin.core.Category
import app.odin.core.DiceFormula
import app.odin.core.Entry
import app.odin.core.Nivel20Import
import app.odin.core.PlayerDiff
import app.odin.core.Relation
import app.odin.core.RelationKind
import app.odin.core.RelationOps
import app.odin.core.StatBlock
import app.odin.core.TableView
import app.odin.core.withNivel20
import app.odin.ui.ShortcutAction
import app.odin.ui.Shortcuts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Pruebas de los hallazgos de la revisión final (una por hallazgo). */
class FinalReviewTest {
    @Test
    fun tableViewCannotEdit() {
        val st = stateWithSample()
        val before = st.campaign!!
        st.toggleTableView()
        st.update { it.copy(name = "Cambiada") }
        st.saveRelationDraft(before.entries[0].id, before.entries[1].id, RelationKind.ENEMY, "", 1, false, "", false)
        assertEquals(before, st.campaign)
    }

    @Test
    fun tableViewHidesSecretEvents() {
        val c = app.odin.core.SampleCampaign.build("x", 1L).copy(
            calendarEvents = listOf(CalendarEvent("a", "Boda", 1, 1, 1), CalendarEvent("b", "Traición", 1, 1, 2, secret = true)),
        )
        assertEquals(listOf("Boda"), TableView.mask(c).calendarEvents.map { it.title })
    }

    @Test
    fun mergingASecretIntoAnOpenRelationKeepsItSecret() {
        val merged = RelationOps.mergeSlots(listOf(
            Relation("1", "a", "b", RelationKind.ALLY, mutual = true),
            Relation("2", "a", "b", RelationKind.OTHER, mutual = true, note = "Es su espía", secret = true),
        ))
        assertTrue(merged.single().secret)
    }

    @Test
    fun playerDiffShowsHpStateAndSheetContent() {
        val a = Entry("p", Category.PLAYER, "Kael", stats = StatBlock(hitPoints = 40, currentHp = 12, conditions = setOf("Envenenado")))
        val b = a.copy(stats = a.stats!!.copy(currentHp = null, conditions = emptySet()))
        val labels = PlayerDiff.diff(a, b).map { it.label }
        assertTrue("PG actuales" in labels, labels.toString())
        assertTrue("Estados" in labels, labels.toString())
    }

    @Test
    fun nivel20ReimportKeepsTheHpState() {
        val json = """{"printable_hash":{"info":{"name":"Kael","hit_points":40},"ability":{"fue":10,"des":10,"con":10,"int":10,"sab":10,"car":10}}}"""
        val e = Entry("p", Category.PLAYER, "Kael", stats = StatBlock(hitPoints = 40, currentHp = 12, tempHp = 3, conditions = setOf("Aturdido"), hpNotes = "Mordida de lobo"))
        val s = e.withNivel20(Nivel20Import.parse(json), "", 2L).stats!!
        assertEquals(12, s.currentHp); assertEquals(3, s.tempHp)
        assertEquals(setOf("Aturdido"), s.conditions); assertEquals("Mordida de lobo", s.hpNotes)
    }

    @Test
    fun hugeNumbersAreNotAFormula() {
        assertNull(DiceFormula.parse("99999999999"))
        assertNull(DiceFormula.find("1d99999999999"))
        assertNull(DiceFormula.parse("1d6+99999999999"))
    }

    @Test
    fun shortcutsNeedCtrlAndCannotRepeat() {
        val st = stateWithSample()
        st.capturingShortcut = ShortcutAction.UNDO
        st.onKey(Key.Z, ctrl = false, shift = false)
        assertEquals(Shortcuts.defaults[ShortcutAction.UNDO], Shortcuts.bindings(st.settings.shortcuts)[ShortcutAction.UNDO])
        st.capturingShortcut = ShortcutAction.UNDO
        st.onKey(Key.K, ctrl = true, shift = false) // Ctrl+K ya es Buscar
        assertEquals(Shortcuts.defaults[ShortcutAction.UNDO], Shortcuts.bindings(st.settings.shortcuts)[ShortcutAction.UNDO])
        st.capturingShortcut = ShortcutAction.UNDO
        st.onKey(Key.U, ctrl = true, shift = false)
        assertEquals(Key.U, Shortcuts.bindings(st.settings.shortcuts)[ShortcutAction.UNDO]!!.key)
    }
}
