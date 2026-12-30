package app.odin.desktop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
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

/** Arrastrar bloques por su manita en modo Bloques: dos tablas juntas no se enciman ni se mezclan. */
@OptIn(ExperimentalTestApi::class)
class BlockDragUiTest {
    private val short = "| corta | x |\n| --- | --- |\n| 1 | 2 |"
    private val long = "| larga | y |\n| --- | --- |\n| 3 | 4 |\n| 5 | 6 |\n| 7 | 8 |"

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

    private fun ComposeUiTest.top(text: String) =
        onAllNodes(hasSetTextAction() and hasText(text)).fetchSemanticsNodes().last().positionInRoot.y

    /** Arrastra la manita del bloque [index] como una mano: muchos pasos cortos. */
    private fun ComposeUiTest.dragHandle(index: Int, dy: Float) {
        val h = onAllNodesWithContentDescription("Arrastrar bloque").fetchSemanticsNodes()[index]
        val from = h.positionInRoot + Offset(h.size.width / 2f, h.size.height / 2f)
        val root = onAllNodes(isRoot())[0]
        root.performMouseInput { moveTo(from); press() }
        val steps = 40
        for (i in 1..steps) {
            root.performMouseInput { moveTo(from + Offset(0f, dy * i / steps)) }
            waitForIdle()
        }
        root.performMouseInput { release() }
        waitForIdle()
    }

    /** Al soltar, lo dibujado debe quedar igual que si la página se abriera ya en ese orden: nada corrido ni encimado. */
    private fun ComposeUiTest.assertSettled(start: Float, height: Float) {
        assertEquals(start, top("larga"), 1f, "la primera quedó corrida")
        assertEquals(start + height, top("corta"), 1f, "la segunda quedó corrida")
    }

    private fun ComposeUiTest.rowHeight(index: Int) =
        onAllNodesWithContentDescription("Arrastrar bloque").fetchSemanticsNodes().let { it[index + 1].positionInRoot.y - it[index].positionInRoot.y }

    @Test fun draggingATableUpOverAnotherSwapsThem() = runComposeUiTest {
        val s = state("$short\n\n$long")
        setContent { App(s) }
        waitForIdle()
        val start = top("corta")
        dragHandle(1, top("corta") - top("larga"))
        assertEquals("$long\n\n$short", s.body(this).trimEnd())
        assertSettled(start, rowHeight(0))
    }

    @Test fun draggingATableDownOverAnotherSwapsThem() = runComposeUiTest {
        val s = state("$short\n\n$long")
        setContent { App(s) }
        waitForIdle()
        val start = top("corta")
        dragHandle(0, top("larga") - top("corta") + 60f)
        assertEquals("$long\n\n$short", s.body(this).trimEnd())
        assertSettled(start, rowHeight(0))
    }

    /** Lo escrito antes de arrastrar no se pierde: el arrastre usa el texto actual y no el del primer dibujo. */
    @Test fun draggingKeepsWhatWasTypedBelow() = runComposeUiTest {
        val s = state("Uno\n\nDos\n\nTres")
        setContent { App(s) }
        waitForIdle()
        onAllNodes(hasSetTextAction() and hasText("Tres"))[0].performTextInput("nuevo ")
        waitForIdle()
        dragHandle(0, 40f)
        val body = s.body(this)
        assertTrue("nuevo" in body, "se perdió lo escrito: «$body»")
        assertTrue(body.startsWith("Dos\n\nUno"), "quedó: «$body»")
    }

    /** Entre dos tablas no hay texto donde dar Enter: el botón abre un bloque nuevo justo ahí, también después de moverlas. */
    @Test fun aBlockCanBeAddedBetweenTwoTables() = runComposeUiTest {
        val s = state("$short\n\n$long")
        setContent { App(s) }
        waitForIdle()
        dragHandle(1, top("corta") - top("larga"))
        onAllNodesWithContentDescription("Agregar bloque abajo")[0].performClick()
        waitForIdle()
        onNode(isFocused() and hasSetTextAction()).performTextInput("en medio")
        assertEquals("$long\n\nen medio\n\n$short", s.body(this).trimEnd())
    }
}
