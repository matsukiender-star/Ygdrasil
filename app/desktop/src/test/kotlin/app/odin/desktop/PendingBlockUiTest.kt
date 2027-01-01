package app.odin.desktop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** El bloque vacío que abre «+» todavía no existe en el Markdown: nada de lo que se le haga puede tocar a sus vecinos. */
@OptIn(ExperimentalTestApi::class)
class PendingBlockUiTest {
    private val page = "Uno\n\nDos\n\nTres"
    private val tables = "| a | b |\n| --- | --- |\n| 1 | 2 |\n\n| c | d |\n| --- | --- |\n| 3 | 4 |"

    private fun state(body: String): AppState {
        val root = Files.createTempDirectory("ygd-ui").toFile().apply { deleteOnExit() }
        val s = AppState(FolderCampaignStore(root), DesktopPlatform(), CoroutineScope(Dispatchers.Main))
        s.changeAppSettings(s.settings.copy(useNativeEditor = true))
        s.openCampaign(Campaign(id = "c1", name = "Prueba", pages = listOf(Page("pg-1", "Prueba.md", "Prueba", mode = PageMode.BLOCKS, body = body))))
        s.tab = Tab.NOTEBOOK
        s.notebook.open("pg-1")
        return s
    }

    private fun AppState.body(t: ComposeUiTest): String {
        t.mainClock.advanceTimeBy(1500)
        t.waitForIdle()
        return campaign!!.pages.first { it.id == "pg-1" }.body
    }

    private fun ComposeUiTest.count(description: String) = onAllNodesWithContentDescription(description).fetchSemanticsNodes().size
    private fun ComposeUiTest.root() = onAllNodes(isRoot())[0]
    private fun ComposeUiTest.handleY(i: Int) = onAllNodesWithContentDescription("Arrastrar bloque").fetchSemanticsNodes()[i].positionInRoot
    private fun ComposeUiTest.addBelow(i: Int) {
        waitForIdle()
        onAllNodesWithContentDescription("Agregar bloque abajo")[i].performClick()
        waitForIdle()
        root().performMouseInput { moveTo(Offset(5f, 5f)) } // la ayuda de «+» tapa los botones de la fila de abajo
        waitForIdle()
    }

    private fun ComposeUiTest.dragHandle(index: Int, dy: Float) {
        val from = handleY(index) + Offset(9f, 9f)
        root().performMouseInput { moveTo(from); press() }
        for (i in 1..40) {
            root().performMouseInput { moveTo(from + Offset(0f, dy * i / 40)) }
            waitForIdle()
        }
        root().performMouseInput { release() }
        waitForIdle()
    }

    private fun closingKeepsTheNeighbors(body: String, blocks: Int) = runComposeUiTest {
        val s = state(body)
        setContent { App(s) }
        addBelow(0)
        assertEquals(blocks + 1, count("Arrastrar bloque"))
        onAllNodesWithContentDescription("Borrar bloque")[1].performClick()
        waitForIdle()
        assertEquals(blocks, count("Arrastrar bloque"), "el bloque vacío sigue ahí")
        assertEquals(body, s.body(this))
    }

    @Test fun closingItKeepsTheParagraphAbove() = closingKeepsTheNeighbors(page, 3)

    @Test fun closingItBetweenTablesTakesItAway() = closingKeepsTheNeighbors(tables, 2)

    @Test fun itHasNoArrowsToMoveTheBlockAbove() = runComposeUiTest {
        val s = state(page)
        setContent { App(s) }
        addBelow(0)
        assertEquals(3, count("Subir bloque"))
        assertEquals(3, count("Bajar bloque"))
    }

    @Test fun draggingItsHandleMovesNothing() = runComposeUiTest {
        val s = state(page)
        setContent { App(s) }
        addBelow(0)
        dragHandle(1, handleY(3).y - handleY(1).y)
        assertEquals(page, s.body(this))
    }

    @Test fun aBlockDraggedAcrossItLandsOnTheOtherSide() = runComposeUiTest {
        val s = state(page)
        setContent { App(s) }
        addBelow(0)
        dragHandle(0, handleY(2).y - handleY(0).y)
        assertEquals("Dos\n\nUno\n\nTres", s.body(this))
    }

    @Test fun theLastBlockDraggedUpAcrossIt() = runComposeUiTest {
        val s = state("Uno\n\nDos")
        setContent { App(s) }
        addBelow(0)
        dragHandle(2, handleY(0).y - handleY(2).y)
        assertEquals("Dos\n\nUno", s.body(this))
        assertEquals(2, count("Arrastrar bloque"))
    }

    @Test fun selectingItWithTheNextOneDoesNotGlueTheRest() = runComposeUiTest {
        val s = state(page)
        setContent { App(s) }
        addBelow(0)
        val from = handleY(1) + Offset(60f, 9f)
        val to = onAllNodes(hasSetTextAction() and hasText("Dos")).fetchSemanticsNodes().last().let { it.positionInRoot + Offset(20f, it.size.height / 2f) }
        root().performMouseInput { moveTo(from); press(); moveTo(Offset(from.x, (from.y + to.y) / 2)); moveTo(to); release() }
        waitForIdle()
        root().performKeyInput { pressKey(Key.Delete) }
        assertEquals("Uno\n\nTres", s.body(this))
    }

    /** Los atajos usan los bloques de ahora, no los de cuando se abrió la página. */
    @Test fun altDownMovesTheRightBlockAfterTyping() = runComposeUiTest {
        val s = state(page)
        setContent { App(s) }
        waitForIdle()
        onAllNodes(hasSetTextAction() and hasText("Uno"))[0].performTextInput("un texto bastante largo ")
        waitForIdle()
        onAllNodes(hasSetTextAction() and hasText("Dos"))[0].performClick()
        waitForIdle()
        s.notebook.moveBlock(1)
        val body = s.body(this)
        assertTrue(body.endsWith("Tres\n\nDos"), "quedó: «$body»")
    }

    @Test fun undoWithAnEmptyBlockOpenDoesNotLeaveItBehind() = runComposeUiTest {
        val s = state(page)
        setContent { App(s) }
        waitForIdle()
        onAllNodes(hasSetTextAction() and hasText("Tres"))[0].performTextInput("un texto bastante largo ")
        waitForIdle()
        addBelow(2)
        s.notebook.format(app.odin.ui.ShortcutAction.UNDO)
        waitForIdle()
        assertEquals(3, count("Arrastrar bloque"))
        assertEquals(page, s.body(this))
    }
}
