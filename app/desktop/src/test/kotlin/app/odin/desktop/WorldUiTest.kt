package app.odin.desktop

import androidx.compose.ui.test.*
import app.odin.core.*
import app.odin.core.table.RandomTable
import app.odin.core.table.TableRow
import app.odin.core.world.*
import app.odin.ui.App
import app.odin.ui.Tab
import app.odin.ui.tools.PackDraft
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Relojes y pistas, calendario, carriles, árbol familiar, glosario y paquetes, como los usa una persona. */
@OptIn(ExperimentalTestApi::class)
class WorldUiTest {
    private fun p(id: String, name: String) = Entry(id, Category.CHARACTER, name, familyId = "f").withCategory(Category.CHARACTER)
    private val world = Campaign(
        id = "c1", name = "Puerto Bruma",
        entries = listOf(
            Entry("f", Category.FAMILY, "Casa Varn", summary = "Dueños del puerto"), p("ab", "Odelia Varn"), p("pa", "Teo Varn"), p("ma", "Inés Lago"), p("hi", "Nadia Varn"), p("h2", "Ciro Varn"),
            Entry("g", Category.NOTE, "Éter", summary = "El aire de las islas altas", tags = listOf("glosario")), Entry("cu", Category.FACTION, "Culto del Fondo", summary = "Adoran lo que duerme"),
        ),
        relations = listOf(Relation("1", "ab", "pa", RelationKind.FAMILY, "Padre o madre de"), Relation("2", "pa", "ma", RelationKind.ROMANCE, "Esposos", mutual = true), Relation("3", "pa", "hi", RelationKind.FAMILY, "Padre o madre de"), Relation("4", "ma", "hi", RelationKind.FAMILY, "Padre o madre de"), Relation("5", "pa", "h2", RelationKind.FAMILY, "Padre o madre de")),
        clocks = listOf(Clock("k", "El ritual se completa", 6, 4, "cu", "Despierta la ballena", everyDays = 1)),
        mysteries = listOf(Mystery("m", "El alcalde le vende gente al culto", listOf(Clue("p", "El libro de cuentas", "cu", found = true), Clue("q", "Una carta sin firma")))),
        calendarEvents = listOf(CalendarEvent("ev", "Feria del mar", 1492, 0, 10)),
        timelines = listOf(
            Timeline("t", "Historia", listOf(Era("e1", "Fundación", listOf(TimelineItem("a", "Se funda el puerto", "1200"), TimelineItem("b", "La gran marea", "1350", "f"))), Era("e2", "Hoy", listOf(TimelineItem("c", "Llega el culto", "1490", "cu"))))),
            Timeline("r", "Y si el culto gana", listOf(Era("e3", "", listOf(TimelineItem("d", "El puerto se hunde", "1493")))), branchOf = "t", branchAt = "c"),
        ),
        tables = listOf(RandomTable("ta", "Rumores", listOf(TableRow("Nada", 1)))),
    )

    @Test fun clocksCluesCalendarAndLanes() = runDesktopComposeUiTest(1280, 900) {
        val s = uiState(world)
        s.tab = Tab.THREATS
        setContent { App(s) }
        onNodeWithText("Avanzar").performClick()
        waitForIdle(); s.toast = null
        assertEquals(5, s.campaign!!.clocks[0].filled)
        shot("reloj")
        onNodeWithText("El alcalde le vende gente al culto").performClick()
        onNodeWithText("Le falta 1 pista para llegar a tres.").assertExists()
        shot("pistas")
        s.tab = Tab.TIME
        waitForIdle()
        onNodeWithText("+1 día").performClick()
        waitForIdle()
        assertTrue(s.campaign!!.clocks[0].done); assertTrue("Despierta la ballena" in s.toast.orEmpty())
        shot("calendario")
        s.toast = null; s.tab = Tab.TIMELINE
        waitForIdle()
        shot("eras")
        onAllNodesWithContentDescription("Abrir una rama desde aquí")[0].performClick()
        waitForIdle()
        assertEquals("a", s.campaign!!.timelines.last().branchAt)
        onNodeWithText("Ver en carriles").performClick()
        shot("carriles")
        onNodeWithText("Y si el culto gana").performClick()
        onNodeWithText("Rama de «Historia», desde «Llega el culto»").assertExists()
    }

    @Test fun familyTreeGlossaryAndPacks() = runDesktopComposeUiTest(1280, 900) {
        val s = uiState(world)
        s.tab = Tab.GLOSSARY
        setContent { App(s) }
        onNodeWithText("El aire de las islas altas").assertExists()
        s.openEntryId = "f"
        waitForIdle(); s.toast = null
        shot("familia")
        s.openEntryId = null; s.packDraft = PackDraft(setOf("f", "pa", "g"), setOf("ta"))
        waitForIdle()
        shot("compartir")
        val code = ContentPacks.code(ContentPacks.make(s.campaign!!, "Casa Varn", setOf("f", "pa"), emptySet(), false, false, "Ana", "CC-BY-4.0"))
        s.packDraft = null; s.packImport = true
        waitForIdle()
        onAllNodes(hasSetTextAction() and hasAnyAncestor(isPopup()))[0].performTextInput(code)
        waitForIdle()
        shot("traer")
        onNodeWithText("Agregar a la campaña").performClick()
        waitForIdle()
        assertEquals(world.entries.size + 2, s.campaign!!.entries.size)
    }
}
