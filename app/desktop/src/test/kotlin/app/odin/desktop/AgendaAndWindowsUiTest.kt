package app.odin.desktop

import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.SessionLog
import app.odin.core.StatBlock
import app.odin.core.notebook.SessionStatus
import app.odin.data.FolderCampaignStore
import app.odin.ui.App
import app.odin.ui.AppState
import app.odin.ui.DiceWindow
import app.odin.ui.Tab
import app.odin.ui.TurnsWindow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class AgendaAndWindowsUiTest {
    private val store = FolderCampaignStore(Files.createTempDirectory("ygd-agenda-ui").toFile().apply { deleteOnExit() })
    private fun state() = AppState(store, DesktopPlatform(), CoroutineScope(Dispatchers.Main))

    @Test fun theAgendaOpensTheSessionThatFollows() = runComposeUiTest {
        store.save(Campaign("a", "Cronos", nextSession = "Viernes 9 p. m.", sessions = listOf(SessionLog("s1", 1, status = SessionStatus.PLAYED), SessionLog("s2", 2))))
        store.save(Campaign("b", "Lumen", nextSessionDate = "15/01/2099", sessions = listOf(SessionLog("s7", 7, status = SessionStatus.READY))))
        val s = state()
        setContent { App(s) }
        waitForIdle()
        onNodeWithText("Agenda").performClick()
        waitForIdle()
        shot("agenda")
        onNodeWithText("LISTAS PARA JUGAR").assertExists()
        onNodeWithText("Sesión 2").performClick()
        waitForIdle()
        assertEquals("a", s.campaign?.id)
        assertEquals(Tab.SESSIONS, s.tab)
        assertEquals("s2", s.sessionUi.selectedId)
    }

    @Test fun theTurnsWindowMovesTheFight() = runComposeUiTest {
        val s = state()
        s.openCampaign(Campaign("c", "Prueba", entries = listOf(Entry("wolf", Category.CREATURE, "Lobo", stats = StatBlock(hitPoints = 11)))))
        s.combatUi.create("Lobos", listOf(2 to "wolf"))
        s.combatUi.start()
        s.combatUi.turnsWindow = true
        setContent { TurnsWindow(s) }
        waitForIdle()
        shot("ventana-turnos")
        val before = s.combatUi.current(s.campaign!!)!!.turn
        onNodeWithText("Siguiente turno").performClick()
        waitForIdle()
        assertNotEquals(before, s.combatUi.current(s.campaign!!)!!.turn)
        onNodeWithText("Siempre encima").performClick()
        assertFalse(s.floatOnTop)
        s.closeCampaign()
        assertFalse(s.combatUi.turnsWindow) // no se queda abierta sin campaña
    }

    @Test fun diceMoveToTheirOwnWindow() = runComposeUiTest {
        val s = state()
        setContent { App(s) }
        s.diceRollerOpen = true
        waitForIdle()
        onNodeWithText("Sacar a una ventana").performClick()
        waitForIdle()
        assertTrue(s.diceWindow && !s.diceRollerOpen)
    }

    @Test fun theDiceWindowRolls() = runComposeUiTest {
        val s = state()
        setContent { DiceWindow(s) }
        waitForIdle()
        onNodeWithText("d20").performClick()
        waitForIdle()
        shot("ventana-dados")
        assertEquals(1, s.rollLog.size)
    }

    private fun ComposeUiTest.shot(name: String) = System.getProperty("ygd.shots")?.let { dir ->
        val img = onAllNodes(isRoot()).let { it[it.fetchSemanticsNodes().lastIndex] }.captureToImage().asSkiaBitmap()
        java.io.File(dir).mkdirs()
        java.io.File(dir, "$name.png").writeBytes(org.jetbrains.skia.Image.makeFromBitmap(img).encodeToData()!!.bytes)
    }
}
