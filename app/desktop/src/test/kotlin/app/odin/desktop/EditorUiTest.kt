package app.odin.desktop

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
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

/**
 * Pruebas de pantalla del editor de la Libreta: se abre la app de verdad, se escribe con el teclado simulado y se
 * revisa el Markdown que queda en la página. Así un «ya quedó» se puede comprobar sin que Matsuki pruebe a mano.
 */
@OptIn(ExperimentalTestApi::class)
class EditorUiTest {
    private fun state(body: String, mode: PageMode): AppState {
        val root = Files.createTempDirectory("ygd-ui").toFile().apply { deleteOnExit() }
        val s = AppState(FolderCampaignStore(root), DesktopPlatform(), CoroutineScope(Dispatchers.Main))
        s.changeAppSettings(s.settings.copy(useNativeEditor = true))
        s.openCampaign(Campaign(id = "c1", name = "Prueba", pages = listOf(Page("pg-1", "Prueba.md", "Prueba", mode = mode, body = body))))
        s.tab = Tab.NOTEBOOK
        s.notebook.open("pg-1")
        return s
    }

    /** Lo que el editor escribió: el cuerpo vivo del editor se guarda en la página al cambiar de página o a los 1 s. */
    private fun AppState.bodyAfterSave(t: androidx.compose.ui.test.ComposeUiTest): String {
        t.mainClock.advanceTimeBy(1500)
        t.waitForIdle()
        return campaign!!.pages.first { it.id == "pg-1" }.body
    }

    /** Los campos de texto del editor (sin el del título). */
    private fun androidx.compose.ui.test.ComposeUiTest.editorField(containing: String): SemanticsNodeInteraction =
        onAllNodes(hasSetTextAction() and hasText(containing, substring = true)).fetchSemanticsNodes().let {
            assertTrue(it.isNotEmpty(), "No hay campo de texto con «$containing»")
            onAllNodes(hasSetTextAction() and hasText(containing, substring = true))[it.size - 1]
        }

    @Test fun freeModeTypesIntoParagraph() = runComposeUiTest {
        val s = state("Hola", PageMode.FREE)
        setContent { App(s) }
        val f = editorField("Hola")
        f.performClick()
        f.performKeyInput { pressKey(Key.MoveEnd) }
        f.performTextInput(" mundo")
        assertEquals("Hola mundo", s.bodyAfterSave(this))
    }

    @Test fun blocksEnterMakesNewBlock() = runComposeUiTest {
        val s = state("Uno", PageMode.BLOCKS)
        setContent { App(s) }
        val f = editorField("Uno")
        f.performClick()
        f.performKeyInput { pressKey(Key.MoveEnd); pressKey(Key.Enter) }
        waitForIdle()
        onNode(isFocused()).performTextInput("Dos")
        assertEquals("Uno\n\nDos", s.bodyAfterSave(this))
    }

    @Test fun blocksShiftEnterIsLineBreak() = runComposeUiTest {
        val s = state("Uno", PageMode.BLOCKS)
        setContent { App(s) }
        val f = editorField("Uno")
        f.performClick()
        f.performKeyInput { pressKey(Key.MoveEnd); withKeyDown(Key.ShiftLeft) { pressKey(Key.Enter) } }
        f.performTextInput("dos")
        // El salto final que queda es el salto normal de fin de archivo; no aparece como renglón vacío.
        assertEquals("Uno\ndos\n", s.bodyAfterSave(this))
    }

    @Test fun blocksShiftEnterInMiddleOfPage() = runComposeUiTest {
        val s = state("Uno\n\nTres", PageMode.BLOCKS)
        setContent { App(s) }
        val f = editorField("Uno")
        f.performClick()
        f.performKeyInput { pressKey(Key.MoveEnd); withKeyDown(Key.ShiftLeft) { pressKey(Key.Enter) } }
        f.performTextInput("dos")
        assertEquals("Uno\ndos\n\nTres", s.bodyAfterSave(this))
    }

    @Test fun tableCellTyping() = runComposeUiTest {
        val s = state("| A | B |\n| --- | --- |\n| 1 | 2 |", PageMode.BLOCKS)
        setContent { App(s) }
        val cell = editorField("2")
        cell.performClick()
        cell.performKeyInput { pressKey(Key.MoveEnd) }
        cell.performTextInput("5")
        assertEquals("| A | B |\n| --- | --- |\n| 1 | 25 |", s.bodyAfterSave(this))
    }

    @Test fun freeModeEnterIsLineBreak() = runComposeUiTest {
        val s = state("Uno", PageMode.FREE)
        setContent { App(s) }
        val f = editorField("Uno")
        f.performClick()
        f.performKeyInput { pressKey(Key.MoveEnd); pressKey(Key.Enter) }
        f.performTextInput("dos")
        assertEquals("Uno\ndos", s.bodyAfterSave(this))
    }

    @Test fun blocksShiftEnterOnly() = runComposeUiTest {
        val s = state("Uno", PageMode.BLOCKS)
        setContent { App(s) }
        val f = editorField("Uno")
        f.performClick()
        f.performKeyInput { pressKey(Key.MoveEnd); withKeyDown(Key.ShiftLeft) { pressKey(Key.Enter) } }
        assertEquals("Uno\n", s.bodyAfterSave(this))
    }
}
