package app.odin.desktop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import app.odin.core.*
import app.odin.core.notebook.SessionStatus
import app.odin.core.world.Clock
import app.odin.ui.App
import app.odin.ui.Tab
import app.odin.ui.kit.Accent
import kotlin.test.*

/** La portada, el tema propio, la repisa acomodable, el candado y las fiestas de dados. */
@OptIn(ExperimentalTestApi::class)
class CoverUiTest {
    private val campaign = Campaign(
        id = "c1", name = "La corona rota", summary = "Cinco reinos y una corona", description = "El rey murió **sin heredero**.", nextSession = "Viernes 8 pm", openOnCover = true,
        entries = listOf(
            Entry("pj", Category.PLAYER, "Brunilda", updatedAt = 5).withCategory(Category.PLAYER), Entry("m1", Category.QUEST, "Encontrar la corona", updatedAt = 9),
            Entry("m2", Category.QUEST, "El traidor", isPrivate = true, updatedAt = 8), Entry("cr", Category.CREATURE, "Lobo huargo", updatedAt = 2, stats = StatBlock(armorClass = 13, hitPoints = 37, level = "VD 1")),
        ),
        sessions = listOf(SessionLog("s1", 1, summary = "Llegaron al valle.", openThreads = "¿Quién avisó?", status = SessionStatus.PLAYED)), clocks = listOf(Clock("k", "El sitio", 6, 2)),
    )

    @Test fun coverShowsAndArranges() = runDesktopComposeUiTest(1280, 900) {
        val s = uiState(campaign)
        setContent { App(s) }
        s.openCampaign(s.campaign!!); s.toast = null; waitForIdle()
        assertEquals(Tab.HOME, s.tab)
        listOf("Llegaron al valle.", "Brunilda", "Viernes 8 pm").forEach { onAllNodesWithText(it, substring = true).onFirst().assertExists() }
        shot("portada")
        onAllNodesWithContentDescription("Tablero").assertCountEquals(1)
        s.changeAppSettings(s.settings.copy(base = app.odin.ui.kit.BaseTheme.LIGHT, scale = UiScale.XLARGE)); waitForIdle(); shot("portada-blanco-xl")
        s.changeAppSettings(s.settings.copy(base = app.odin.ui.kit.BaseTheme.DARK, scale = UiScale.NORMAL)); waitForIdle()
        onNodeWithText("Acomodar").performClick(); waitForIdle()
        onNodeWithText("Agregar un bloque…").performClick(); waitForIdle(); onNodeWithText("Texto").performClick(); waitForIdle()
        onNodeWithText("Solo para el DM").performScrollTo().performClick(); waitForIdle()
        onAllNodesWithContentDescription("Subir").onLast().performScrollTo().performClick(); waitForIdle()
        assertEquals(7, s.campaign!!.cover!!.size); assertTrue(s.campaign!!.cover!![5].dmOnly); shot("portada-editar")
        onNodeWithText("Listo").performScrollTo().performClick()
        s.tableView = true; waitForIdle()
        onAllNodesWithText("El traidor").assertCountEquals(0); onAllNodesWithText("???").assertCountEquals(0); onAllNodesWithText("Con «Acomodar» se escribe el texto.").assertCountEquals(0); onAllNodesWithText("Acomodar").assertCountEquals(0)
        s.tableView = false; waitForIdle()
        onAllNodesWithText("Encontrar la corona").onFirst().performScrollTo().performClick(); waitForIdle(); assertEquals("m1", s.openEntryId)
        s.openEntryId = null; s.campaignInfoOpen = true; waitForIdle()
        onNodeWithText("Armar un tema propio").performScrollTo().performClick(); waitForIdle()
        onNodeWithContentDescription("Turquesa").performClick(); waitForIdle(); shot("tema-propio")
        assertEquals(Accent.CYAN, s.campaign!!.ownTheme!!.accent)
    }

    @Test fun shelfMovesAndTheBeastsComeOut() = runDesktopComposeUiTest(1280, 900) {
        val s = uiState(campaign)
        s.repo.save(campaign.copy(id = "c2", name = "Otra mesa", entries = emptyList())); s.repo.save(campaign.copy(id = "c3", name = "Tercera", entries = emptyList()))
        setContent { App(s) }
        s.closeCampaign(); s.refresh(); waitForIdle()
        val before = Shelf.sorted(s.campaigns, s.settings.shelfSort, emptyList()).map { it.id }
        fun book(id: String) = onAllNodesWithText(s.campaigns.first { it.id == id }.name).onFirst()
        val from = book(before[0]).fetchSemanticsNode().boundsInRoot.center; val to = book(before[2]).fetchSemanticsNode().boundsInRoot.center
        book(before[0]).performMouseInput { moveTo(center); press(); moveBy(Offset(30f, 0f)); moveBy(Offset(to.x - from.x - 30f, 0f)); release() }
        waitForIdle()
        assertEquals(listOf(before[1], before[2], before[0]), s.settings.shelfOrder)
        onNodeWithContentDescription("Un candado").performClick(); waitForIdle(); assertFalse(s.settings.beastsFree)
        s.changeAppSettings(s.settings.copy(oldKey = true)); onNodeWithContentDescription("Un candado").performClick(); waitForIdle(); assertTrue(s.settings.beastsFree)
        shot("repisa-bestias")
        onNodeWithText("LIBRO DE MONSTRUOS").performClick(); waitForIdle(); onNodeWithText("LOBO HUARGO").assertExists(); shot("bestias")
        onNodeWithText("Copiar a otra campaña…").performClick(); waitForIdle(); onAllNodesWithText("Tercera").onLast().performClick(); waitForIdle()
        assertEquals(listOf("Lobo huargo"), s.repo.load("c3")!!.entries.map { it.name })
    }

    @Test fun dicePartiesEndByThemselves() = runDesktopComposeUiTest(1280, 900) {
        val s = uiState(campaign.copy(openOnCover = false)); s.tab = Tab.NPCS
        mainClock.autoAdvance = false
        setContent { App(s) }
        for ((f, said) in listOf("67d6" to "Six seven", "101d4" to "Lluvia de dados")) {
            s.roll("" to f); repeat(70) { mainClock.advanceTimeByFrame() }
            onAllNodesWithContentDescription(said).onFirst().assertExists(); shot("dados-$f")
            mainClock.advanceTimeBy(5_000); onAllNodesWithContentDescription(said).assertCountEquals(0)
        }
        s.changeAppSettings(s.settings.copy(reduceMotion = true)); s.roll("" to "67d6"); repeat(20) { mainClock.advanceTimeByFrame() }; shot("dados-quieto")
        s.tableView = true; s.rollAll(listOf("" to "67d6"), hidden = true); repeat(40) { mainClock.advanceTimeByFrame() }
        onAllNodesWithContentDescription("Six seven").assertCountEquals(0)
        while (s.rolls.single().total != 20) s.rollAll(listOf("" to "1d20"), hidden = false)
        mainClock.advanceTimeBy(1_900); onAllNodesWithContentDescription("¡20 natural!").onFirst().assertExists(); shot("dados-20")
    }
}
