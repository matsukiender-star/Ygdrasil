package app.odin.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runDesktopComposeUiTest
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.LibraryItem
import app.odin.core.LibraryKind
import app.odin.core.PlayerProfile
import app.odin.core.SessionLog
import app.odin.core.StatBlock
import app.odin.core.combat.BoardAction
import app.odin.core.notebook.Page
import app.odin.data.FolderCampaignStore
import app.odin.ui.App
import app.odin.ui.AppState
import app.odin.ui.Tab
import app.odin.ui.combat.BoardHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** La pantalla de batalla con un mapa de mentiras que solo apunta las órdenes que le llegan. */
@OptIn(ExperimentalTestApi::class)
class BattleUiTest {
    private val sent = mutableListOf<String>()
    private val state = AppState(FolderCampaignStore(Files.createTempDirectory("ygd-battle").toFile().apply { deleteOnExit() }), DesktopPlatform().apply {
        boardHost = object : BoardHost {
            @Composable override fun Map(combatId: String, covered: Boolean, commands: Flow<String>, modifier: Modifier) {
                LaunchedEffect(Unit) { commands.collect { sent += it.removePrefix("window.ygdrasil?.") } }
                Box(modifier.testTag("mapa"))
            }
        }
    }, CoroutineScope(Dispatchers.Main)).apply {
        openCampaign(Campaign(
            "c1", "Prueba",
            entries = listOf(Entry("nyra", Category.PLAYER, "Nyra", stats = StatBlock(hitPoints = 20), player = PlayerProfile()), Entry("troll", Category.CREATURE, "Troll viejo", stats = StatBlock(hitPoints = 84, size = "Grande"))),
            pages = listOf(Page("pg", "Faro.md", "El faro")), sessions = listOf(SessionLog("s1", 1), SessionLog("s2", 2, summary = "Subieron al faro")),
            library = listOf(LibraryItem("l1", LibraryKind.LINK, "Plano del faro", "https://example.com"), LibraryItem("l2", LibraryKind.LINK, "Otra cosa", "https://example.com")),
        ))
    }
    init { state.tab = Tab.NOTEBOOK } // Relaciones, la pestaña inicial, se anima sin parar y la prueba esperaría para siempre
    private fun fighters() = state.campaign!!.combats.single().combatants

    /** El renglón de [name] en la lista; el mismo nombre también sale en los turnos (arriba) y en la hoja (a la derecha). */
    private fun ComposeUiTest.row(name: String) = onAllNodesWithText(name).let { all ->
        all[all.fetchSemanticsNodes().indexOfFirst { it.boundsInRoot.left < 200f && it.boundsInRoot.top > 180f }]
    }

    /** Arrastra del renglón [name] a la mitad del mapa, o a [dx] de ella en anchos del mapa. */
    private fun ComposeUiTest.dragToMap(name: String, dx: Float = 0f) {
        val row = row(name).fetchSemanticsNode().boundsInRoot
        val map = onNodeWithTag("mapa").fetchSemanticsNode().boundsInRoot
        val end = Offset(map.center.x + dx * map.width, map.center.y) - row.topLeft
        row(name).performMouseInput { moveTo(center); press(); moveTo(center + Offset(30f, 0f)); moveTo(end); moveTo(end + Offset(1f, 0f)); release() }
        waitForIdle()
    }

    @Test fun draggingFromTheListPutsThemOnTheMap() = runDesktopComposeUiTest(1500, 900) {
        setContent { App(state) }
        state.combatUi.openBattle(); waitForIdle()
        val before = fighters().size
        dragToMap("Troll viejo")
        assertTrue(sent.any { it.startsWith("over(") && it.endsWith("2, \"Troll viejo\")") }, sent.toString())
        assertEquals(before + 1, fighters().size)
        val troll = fighters().last()
        val put = Regex("""put\("(.+)", ([\d.]+), ([\d.]+)\)""").matchEntire(sent.last())!!.groupValues
        assertEquals(troll.id, put[1]); assertEquals(.5f, put[2].toFloat(), .01f); assertEquals(.5f, put[3].toFloat(), .01f)

        // Un personaje que ya pelea solo cambia de lugar.
        dragToMap("Nyra")
        assertEquals(before + 1, fighters().size)
        assertTrue(sent.last().startsWith("put(\"${fighters().first { it.entryId == "nyra" }.id}\""))

        // Soltar fuera del mapa no hace nada.
        sent.clear(); dragToMap("Troll viejo", dx = -.7f)
        assertEquals(before + 1, fighters().size); assertTrue(sent.none { it.startsWith("put(") })
        // Y el clic de siempre sigue metiendo a alguien.
        row("Troll viejo").performClick(); waitForIdle()
        assertEquals(before + 2, fighters().size)
    }

    @Test fun mapOptionsAreDrawnByTheApp() = runDesktopComposeUiTest(1500, 900) {
        setContent { App(state) }
        state.combatUi.openBattle(); waitForIdle()
        onNodeWithText("Mapa").performClick(); waitForIdle()
        assertEquals("pick('mapa')", sent.last())
        onNodeWithText("Casillas de ancho").assertDoesNotExist()
        onNodeWithText("Cargar imagen").performClick(); waitForIdle(); assertEquals("press('file')", sent.last())
        state.combatUi.onBoard(BoardAction("options", text = """{"tool":"mapa","map":true,"width":24.5,"grid":true}""")); waitForIdle()
        // Lo que se va escribiendo no llega al mapa a medias; con Enter, sí.
        mainClock.autoAdvance = false
        sent.clear(); onNodeWithText("24.5").performTextReplacement("3"); mainClock.advanceTimeBy(200)
        onNodeWithText("3").performTextReplacement("30"); mainClock.advanceTimeBy(200)
        assertTrue(sent.isEmpty(), sent.toString())
        onNodeWithText("30").performKeyInput { pressKey(Key.Enter) }; mainClock.advanceTimeBy(100)
        assertEquals(listOf("set('map-width', \"30.0\")"), sent.toList())
        mainClock.autoAdvance = true
        onNodeWithText("Cuadrícula").performClick(); waitForIdle(); assertEquals("set('grid', false)", sent.last())
        onNodeWithText("Construir").performClick(); waitForIdle(); onNodeWithText("Trazo sobre el mapa").performClick(); waitForIdle()
        assertEquals("set('style', \"trazo\")", sent.last())
    }

    @Test fun searchReachesNotebookSessionsAndLibrary() = runDesktopComposeUiTest(1500, 900) {
        setContent { App(state) }
        fun find(text: String) {
            assertTrue(state.onKey(Key.K, ctrl = true, shift = false)); waitForIdle()
            onNodeWithText("Fichas, Libreta, sesiones y Biblioteca…").performTextInput("faro"); waitForIdle()
            onNodeWithText(text).performClick(); waitForIdle(); assertFalse(state.searchOpen)
        }
        state.combatUi.openBattle(); waitForIdle()
        find("El faro"); assertEquals(Tab.NOTEBOOK to "pg", state.tab to state.notebook.openPageId); assertFalse(state.combatUi.battleShown)
        find("Sesión 2"); assertEquals(Tab.SESSIONS to "s2", state.tab to state.sessionUi.selectedId)
        find("Plano del faro"); assertEquals(Tab.LIBRARY, state.tab); onNodeWithText("Otra cosa").assertDoesNotExist()
    }
}
