package app.odin.desktop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runComposeUiTest
import app.odin.core.Campaign
import app.odin.core.notebook.Page
import app.odin.core.notebook.PageMode
import app.odin.data.FolderCampaignStore
import app.odin.ui.App
import app.odin.ui.AppState
import app.odin.ui.Tab
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.nio.file.Files
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/** Bug 19: al hacer clic en un párrafo de una página larga, la vista no debe brincar. */
@OptIn(ExperimentalTestApi::class)
class EditorScrollUiTest {
    private fun state(body: String, mode: PageMode): AppState {
        val root = Files.createTempDirectory("ygd-ui").toFile().apply { deleteOnExit() }
        val s = AppState(FolderCampaignStore(root), DesktopPlatform(), CoroutineScope(Dispatchers.Main))
        s.changeAppSettings(s.settings.copy(useNativeEditor = true))
        s.openCampaign(Campaign(id = "c1", name = "Prueba", pages = listOf(Page("pg-1", "Prueba.md", "Prueba", mode = mode, body = body))))
        s.tab = Tab.NOTEBOOK
        s.notebook.open("pg-1")
        return s
    }

    private fun clickDoesNotJump(mode: PageMode) = runComposeUiTest {
        val lines = (1..60).joinToString("\n") { "Línea $it" }
        setContent { App(state("$lines\n\n| A |\n| --- |\n| x |\n\n$lines", mode)) }
        waitForIdle()
        val field = onAllNodes(hasSetTextAction() and hasText("Línea 30", substring = true))[0]
        repeat(10) { field.performMouseInput { moveTo(Offset(30f, 30f)); scroll(10f) }; mainClock.advanceTimeBy(300) }
        waitForIdle()
        val before = field.fetchSemanticsNode().positionInRoot.y
        field.performMouseInput { click(Offset(30f, 100f)) }
        mainClock.advanceTimeBy(1500)
        waitForIdle()
        val after = field.fetchSemanticsNode().positionInRoot.y
        assertTrue(before < -50f, "No se bajó: $before")
        assertTrue(abs(after - before) < 5f, "La vista brincó de $before a $after")
    }

    /** Como la página donde Matsuki lo vio: títulos, listas, tareas, cita, tabla e imagen. */
    private val mixed = buildString {
        append("**Negritas**\nTexto\n\n# Título\n\n## Otro\n### Menor\n\nPárrafo largo\notra línea\n\n- uno\n- dos\n\n")
        repeat(6) { append("- [ ] tarea $it\n") }
        append("\n> una cita larga que ocupa bastante para partirse en dos renglones en una ventana normal de la app\n> segunda\n")
        append("Línea A\nLínea B\nLínea C\n\n| C1 | C2 | C3 |\n| --- | --- | --- |\n| ${"a".repeat(150)} |  | x |\n|  |  |  |\n\n")
        append("Comentario\n\n![](imagenes/no-existe.png)\n\nFinal")
    }

    private fun mixedClickDoesNotJump(mode: PageMode) = runComposeUiTest {
        setContent { App(state(mixed, mode)) }
        waitForIdle()
        val field = onAllNodes(hasSetTextAction() and hasText("Línea B", substring = true))[0]
        repeat(2) { field.performMouseInput { moveTo(Offset(30f, 30f)); scroll(10f) }; mainClock.advanceTimeBy(300) }
        waitForIdle()
        val before = field.fetchSemanticsNode().positionInRoot.y
        field.performMouseInput { click(Offset(30f, 100f)) }
        mainClock.advanceTimeBy(1500)
        waitForIdle()
        val after = field.fetchSemanticsNode().positionInRoot.y
        assertTrue(abs(after - before) < 5f, "La vista brincó de $before a $after")
    }

    @Test fun mixedPageKeepsScrollFree() = mixedClickDoesNotJump(PageMode.FREE)

    @Test fun clickInLongParagraphKeepsScrollFree() = clickDoesNotJump(PageMode.FREE)
    @Test fun clickInLongParagraphKeepsScrollBlocks() = clickDoesNotJump(PageMode.BLOCKS)
}
