package app.odin.desktop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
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

/** Bug 18: seleccionar bloques enteros (Ctrl+A dos veces o arrastrando de una pieza a otra) y borrarlos. */
@OptIn(ExperimentalTestApi::class)
class BlockSelectionUiTest {
    private val page = "Uno\n\n| a | b |\n| --- | --- |\n| 1 | 2 |\n\nDos\n\nTres"

    private fun state(mode: PageMode): AppState {
        val root = Files.createTempDirectory("ygd-ui").toFile().apply { deleteOnExit() }
        val s = AppState(FolderCampaignStore(root), DesktopPlatform(), CoroutineScope(Dispatchers.Main))
        s.changeAppSettings(s.settings.copy(useNativeEditor = true))
        s.openCampaign(Campaign(id = "c1", name = "Prueba", pages = listOf(Page("pg-1", "Prueba.md", "Prueba", mode = mode, body = page))))
        s.tab = Tab.NOTEBOOK
        s.notebook.open("pg-1")
        return s
    }

    private fun AppState.body(t: ComposeUiTest): String {
        t.mainClock.advanceTimeBy(1500)
        t.waitForIdle()
        return campaign!!.pages.first { it.id == "pg-1" }.body
    }

    private fun ComposeUiTest.field(text: String): SemanticsNodeInteraction =
        onAllNodes(hasSetTextAction() and hasText(text, substring = true)).let { it[it.fetchSemanticsNodes().size - 1] }

    private fun ComposeUiTest.root() = onAllNodes(isRoot())[0]

    private fun SemanticsNodeInteraction.center(): Offset = fetchSemanticsNode().let { it.positionInRoot + Offset(20f, it.size.height / 2f) }

    @Test fun ctrlATwiceThenDeleteClearsThePage() = runComposeUiTest {
        val s = state(PageMode.FREE)
        setContent { App(s) }
        val f = field("Uno")
        f.performClick()
        f.performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.A) } }
        f.performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.A) } }
        waitForIdle()
        root().performKeyInput { pressKey(Key.Delete) }
        assertTrue(s.body(this).isBlank(), "quedó: «${s.body(this)}»")
    }

    @Test fun oneCtrlAStaysInsideTheParagraph() = runComposeUiTest {
        val s = state(PageMode.FREE)
        setContent { App(s) }
        val f = field("Uno")
        f.performClick()
        f.performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.A) } }
        f.performKeyInput { pressKey(Key.Delete) }
        val body = s.body(this)
        assertTrue("Uno" !in body && "| 1 | 2 |" in body && "Dos\n\nTres" in body, "quedó: «$body»")
    }

    @Test fun dragFromParagraphOverTableSelectsBlocks() = runComposeUiTest {
        val s = state(PageMode.BLOCKS)
        setContent { App(s) }
        val from = field("Uno").center()
        val to = field("Dos").center()
        root().performMouseInput { moveTo(from); press(); moveTo(Offset(from.x, (from.y + to.y) / 2)); moveTo(to); release() }
        waitForIdle()
        root().performKeyInput { pressKey(Key.Delete) }
        assertEquals("Tres", s.body(this).trim().replace(Regex(" \\^b-[a-z0-9]+"), ""))
    }

    @Test fun escapeDropsTheBlockSelection() = runComposeUiTest {
        val s = state(PageMode.FREE)
        setContent { App(s) }
        val f = field("Uno")
        f.performClick()
        f.performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.A) } }
        f.performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.A) } }
        waitForIdle()
        root().performKeyInput { pressKey(Key.Escape) }
        root().performKeyInput { pressKey(Key.Delete) }
        assertEquals(page, s.body(this))
    }

    /** Abajo de una tabla que cierra la página, un clic en el espacio vacío abre un párrafo nuevo (también en Bloques). */
    @Test fun clickBelowTrailingTableAddsAParagraph() = runComposeUiTest {
        val root = Files.createTempDirectory("ygd-ui").toFile().apply { deleteOnExit() }
        val s = AppState(FolderCampaignStore(root), DesktopPlatform(), CoroutineScope(Dispatchers.Main))
        s.changeAppSettings(s.settings.copy(useNativeEditor = true))
        s.openCampaign(Campaign(id = "c1", name = "Prueba", pages = listOf(Page("pg-1", "Prueba.md", "Prueba", mode = PageMode.BLOCKS, body = "Uno\n\n| a | b |\n| --- | --- |\n| 1 | 2 |\n"))))
        s.tab = Tab.NOTEBOOK
        s.notebook.open("pg-1")
        setContent { App(s) }
        waitForIdle()
        val table = onAllNodes(hasSetTextAction() and hasText("2")).fetchSemanticsNodes().last()
        val below = table.positionInRoot + Offset(20f, table.size.height + 150f)
        root().performMouseInput { click(below) }
        waitForIdle()
        onNode(isFocused() and hasSetTextAction()).performTextInput("fin")
        val body = s.body(this)
        assertTrue(body.trimEnd().endsWith("| 1 | 2 |\n\nfin"), "quedó: «$body»")
    }
}
