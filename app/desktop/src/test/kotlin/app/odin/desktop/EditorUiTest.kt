package app.odin.desktop

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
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
    private fun state(body: String, mode: PageMode, entries: List<app.odin.core.Entry> = emptyList()): AppState {
        val root = Files.createTempDirectory("ygd-ui").toFile().apply { deleteOnExit() }
        val s = AppState(FolderCampaignStore(root), DesktopPlatform(), CoroutineScope(Dispatchers.Main))
        s.changeAppSettings(s.settings.copy(useNativeEditor = true))
        s.openCampaign(Campaign(id = "c1", name = "Prueba", pages = listOf(Page("pg-1", "Prueba.md", "Prueba", mode = mode, body = body)), entries = entries))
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

    private val table = "| A | B |\n| --- | --- |\n| 1 | 2 |"

    @Test fun tableAddRowAndRemoveColumn() = runComposeUiTest {
        val s = state("Antes\n\n$table\n\nDespués", PageMode.BLOCKS)
        setContent { App(s) }
        onNodeWithText("+ Fila").performClick()
        waitForIdle()
        onNodeWithText("− Col").performClick()
        assertEquals("Antes\n\n| A |\n| --- |\n| 1 |\n|  |\n\nDespués", s.bodyAfterSave(this))
    }

    @Test fun tableDeleteKeepsNeighbours() = runComposeUiTest {
        val s = state("Antes\n\n$table\n\nDespués", PageMode.BLOCKS)
        setContent { App(s) }
        onNodeWithText("Eliminar").performClick()
        assertEquals("Antes\n\nDespués", s.bodyAfterSave(this))
        // y Ctrl+Z (el deshacer de la app) la regresa
        runOnIdle { s.undoLast() }
        assertTrue(table in s.campaign!!.pages.first().body, s.campaign!!.pages.first().body)
    }

    @Test fun blockMoveUpAndDelete() = runComposeUiTest {
        val s = state("Uno\n\nDos\n\nTres", PageMode.BLOCKS)
        setContent { App(s) }
        onAllNodesWithContentDescription("Subir bloque")[2].performClick()
        assertEquals("Uno\n\nTres\n\nDos", s.bodyAfterSave(this))
        onAllNodesWithContentDescription("Borrar bloque")[0].performClick()
        assertEquals("Tres\n\nDos", s.bodyAfterSave(this))
    }

    @Test fun tableMovesUpOverParagraph() = runComposeUiTest {
        val s = state("Antes\n\n$table", PageMode.BLOCKS)
        setContent { App(s) }
        onAllNodesWithContentDescription("Subir bloque")[1].performClick()
        assertEquals("$table\n\nAntes", s.bodyAfterSave(this).trimEnd())
    }

    @Test fun tableDeleteInFreeMode() = runComposeUiTest {
        val s = state("Antes\n\n$table\n\nDespués", PageMode.FREE)
        setContent { App(s) }
        onNodeWithText("Eliminar").performClick()
        assertEquals("Antes\n\nDespués", s.bodyAfterSave(this))
    }

    @Test fun tableDeleteAtEndInBlocks() = runComposeUiTest {
        val s = state("Antes\n\n$table", PageMode.BLOCKS)
        setContent { App(s) }
        // La ventana de prueba mide 1024 px y el editor queda angosto: el botón tiene que seguir teniendo ancho.
        assertTrue(onNodeWithText("Eliminar").fetchSemanticsNode().boundsInRoot.width > 20f)
        onNodeWithText("Eliminar").performClick()
        assertEquals("Antes", s.bodyAfterSave(this))
    }

    @Test fun calloutBodyAndTitleEdit() = runComposeUiTest {
        val s = state("Antes\n\n> [!leer] Entrada\n> La puerta cruje\n\nDespués", PageMode.BLOCKS)
        setContent { App(s) }
        val body = editorField("La puerta cruje")
        body.performClick(); body.performKeyInput { pressKey(Key.MoveEnd) }
        body.performTextInput(" fuerte")
        val title = editorField("Entrada")
        title.performClick(); title.performKeyInput { pressKey(Key.MoveEnd) }
        title.performTextInput(" norte")
        assertEquals("Antes\n\n> [!leer] Entrada norte\n> La puerta cruje fuerte\n\nDespués", s.bodyAfterSave(this).noIds())
    }

    @Test fun codeBlockEdit() = runComposeUiTest {
        val s = state("Antes\n\n```kotlin\nval x = 1\n```\n\nDespués", PageMode.BLOCKS)
        setContent { App(s) }
        val code = editorField("val x = 1")
        code.performClick(); code.performKeyInput { pressKey(Key.MoveEnd) }
        code.performTextInput("0")
        assertEquals("Antes\n\n```kotlin\nval x = 10\n```\n\nDespués", s.bodyAfterSave(this))
    }

    @Test fun switchingModesKeepsText() = runComposeUiTest {
        val md = "# T\n\nUno\n\n> [!leer] Entrada\n> Cuerpo\n\n$table\n\n- [ ] tarea"
        val s = state(md, PageMode.BLOCKS)
        setContent { App(s) }
        onNodeWithText("Libre").performClick(); waitForIdle()
        onNodeWithText("Libro").performClick(); waitForIdle()
        onNodeWithText("Bloques").performClick(); waitForIdle()
        assertEquals(md, s.bodyAfterSave(this).noIds())
    }

    /** Las cajas reciben su id `^b-…` al guardarse (para enlazarlas); aquí no cuenta. */
    private fun String.noIds() = replace(Regex(" \\^b-[a-z0-9]+"), "")

    private fun androidx.compose.ui.test.ComposeUiTest.rightClickMenu(onText: String, focusFirst: Boolean = true) {
        val f = editorField(onText)
        if (focusFirst) f.performClick()
        f.performMouseInput { rightClick(center) }
        waitForIdle()
    }

    @Test fun rightClickMakesList() = runComposeUiTest {
        val s = state("Uno", PageMode.BLOCKS)
        setContent { App(s) }
        rightClickMenu("Uno")
        onNodeWithText("Párrafo").performClick(); waitForIdle()
        onNodeWithText("Lista con viñetas").performClick()
        assertEquals("- Uno", s.bodyAfterSave(this))
    }

    @Test fun rightClickInsertsReadAloud() = runComposeUiTest {
        val s = state("Uno", PageMode.FREE)
        setContent { App(s) }
        rightClickMenu("Uno")
        onNodeWithText("Insertar").performClick(); waitForIdle()
        onNodeWithText("Leer en voz alta").performClick()
        assertTrue("> [!leer]" in s.bodyAfterSave(this), s.bodyAfterSave(this))
    }

    @Test fun rightClickSelectAllThenCut() = runComposeUiTest {
        val s = state("Uno dos\n\nTres", PageMode.BLOCKS)
        setContent { App(s) }
        rightClickMenu("Uno dos")
        onNodeWithText("Seleccionar todo").performClick(); waitForIdle()
        rightClickMenu("Uno dos", focusFirst = false) // el clic derecho no quita la selección
        onNodeWithText("Cortar").performClick()
        assertEquals("Tres", s.bodyAfterSave(this).trim())
    }

    @Test fun rightClickCutsKeyboardSelection() = runComposeUiTest {
        val s = state("Uno dos\n\nTres", PageMode.BLOCKS)
        setContent { App(s) }
        val f = editorField("Uno dos")
        f.performClick()
        f.performKeyInput { pressKey(Key.MoveEnd); withKeyDown(Key.ShiftLeft) { pressKey(Key.MoveHome) } }
        waitForIdle()
        rightClickMenu("Uno dos", focusFirst = false)
        onNodeWithText("Cortar").performClick()
        waitForIdle()
        assertEquals("Tres", s.bodyAfterSave(this).trim())
    }

    @Test fun deletingWholeParagraphSticks() = runComposeUiTest {
        val s = state("Uno dos\n\nTres", PageMode.BLOCKS)
        setContent { App(s) }
        val f = editorField("Uno dos")
        f.performClick()
        f.performKeyInput { pressKey(Key.MoveEnd); withKeyDown(Key.ShiftLeft) { pressKey(Key.MoveHome) }; pressKey(Key.Delete) }
        assertEquals("Tres", s.bodyAfterSave(this).trim())
    }

    @Test fun arrowDownLeavesCallout() = runComposeUiTest {
        val s = state("> [!leer] Entrada\n> Cuerpo\n\nDespués", PageMode.BLOCKS)
        setContent { App(s) }
        val body = editorField("Cuerpo")
        body.performClick()
        body.performKeyInput { pressKey(Key.MoveEnd); pressKey(Key.DirectionDown) }
        waitForIdle()
        onNode(isFocused()).performTextInput("Y ")
        assertTrue("Y Después" in s.bodyAfterSave(this) || "DespuésY " in s.bodyAfterSave(this), s.bodyAfterSave(this))
    }

    @Test fun arrowDownEntersTableAndLeavesIt() = runComposeUiTest {
        val s = state("Antes\n\n$table\n\nDespués", PageMode.BLOCKS)
        setContent { App(s) }
        val f = editorField("Antes")
        f.performClick()
        f.performKeyInput { pressKey(Key.MoveEnd); pressKey(Key.DirectionDown) }
        waitForIdle()
        onNode(isFocused()).performTextInput("X")
        assertTrue(Regex("\\| (XA|AX) \\|").containsMatchIn(s.bodyAfterSave(this)), s.bodyAfterSave(this))
        // Desde la última celda, ↓ sale al párrafo de abajo.
        val last = editorField("2")
        last.performClick()
        last.performKeyInput { pressKey(Key.DirectionDown) }
        waitForIdle()
        onNode(isFocused()).performTextInput("Z")
        assertTrue("Z" in s.bodyAfterSave(this).substringAfterLast("|"), s.bodyAfterSave(this))
    }

    @Test fun arrowUpLeavesCode() = runComposeUiTest {
        val s = state("Antes\n\n```\nval x = 1\n```", PageMode.BLOCKS)
        setContent { App(s) }
        val code = editorField("val x = 1")
        code.performClick()
        code.performKeyInput { pressKey(Key.DirectionUp) }
        waitForIdle()
        onNode(isFocused()).performTextInput("!")
        assertTrue(s.bodyAfterSave(this).startsWith("Antes!") || s.bodyAfterSave(this).startsWith("!Antes"), s.bodyAfterSave(this))
    }

    /** Una mención al final de un párrafo sin foco se ve como `@Nombre`, no como `@[Nombre](id)` (plantillas). */
    @Test fun mentionAtEndOfUnfocusedParagraphIsHidden() = runComposeUiTest {
        val s = state("Arriba\n\nLugar: @[Ciudad hundida](e_x)", PageMode.BLOCKS)
        setContent { App(s) }
        waitForIdle()
        val shown = onAllNodes(hasSetTextAction() and hasText("Lugar", substring = true)).fetchSemanticsNodes()
            .flatMap { n -> n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.EditableText) { null }?.text?.let { listOf(it) } ?: emptyList<String>() }
        assertTrue(shown.isNotEmpty() && shown.none { "](e_x)" in it }, "Se ve en crudo: $shown")
    }

    /** `---` se dibuja como línea (el renglón queda como espacio de ancho cero) y el Markdown no cambia. */
    @Test fun horizontalRuleIsDrawnNotShown() = runComposeUiTest {
        val s = state("Arriba\n\n---\n\nAbajo", PageMode.BLOCKS)
        setContent { App(s) }
        waitForIdle()
        val shown = onAllNodes(hasSetTextAction()).fetchSemanticsNodes()
            .mapNotNull { n -> n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.EditableText) { null }?.text }
        assertTrue(shown.none { it.trim() == "---" } && shown.any { it == "\u200B" }, "Se ve: $shown")
        assertEquals("Arriba\n\n---\n\nAbajo", s.bodyAfterSave(this))
    }

    @Test fun quoteShowsBarMarkNotPrefix() = runComposeUiTest {
        val s = state("Arriba\n\n> Dijo el sabio\n\nAbajo", PageMode.BLOCKS)
        setContent { App(s) }
        waitForIdle()
        val shown = onAllNodes(hasSetTextAction()).fetchSemanticsNodes()
            .mapNotNull { n -> n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.EditableText) { null }?.text }
        assertTrue(shown.any { it == "\u200CDijo el sabio" }, "Se ve: $shown")
        assertEquals("Arriba\n\n> Dijo el sabio\n\nAbajo", s.bodyAfterSave(this))
    }

    private val nyra = listOf(app.odin.core.Entry("e_nyra", app.odin.core.Category.CHARACTER, "Nyra"))

    @Test fun atInCalloutBodyInsertsMention() = runComposeUiTest {
        val s = state("> [!leer] Entrada\n> Llega", PageMode.BLOCKS, nyra)
        setContent { App(s) }
        val body = editorField("Llega")
        body.performClick(); body.performKeyInput { pressKey(Key.MoveEnd) }
        body.performTextInput(" @Ny"); waitForIdle()
        body.performKeyInput { pressKey(Key.Enter) }
        assertEquals("> [!leer] Entrada\n> Llega @[Nyra](e_nyra)", s.bodyAfterSave(this).noIds())
    }

    @Test fun atInTableCellInsertsMention() = runComposeUiTest {
        val s = state("| A |\n| --- |\n| x |", PageMode.BLOCKS, nyra)
        setContent { App(s) }
        val cell = editorField("x")
        cell.performClick(); cell.performKeyInput { pressKey(Key.MoveEnd) }
        cell.performTextInput(" @ny"); waitForIdle()
        cell.performKeyInput { pressKey(Key.Enter) }
        assertEquals("| A |\n| --- |\n| x @[Nyra](e_nyra)  |", s.bodyAfterSave(this).trimEnd())
    }

    @Test fun mentionInCellAndCalloutShowsName() = runComposeUiTest {
        val s = state("> [!leer] T\n> Ve a @[Nyra](e_nyra)\n\n| A |\n| --- |\n| con @[Nyra](e_nyra) |", PageMode.BLOCKS, nyra)
        setContent { App(s) }
        waitForIdle()
        val shown = onAllNodes(hasSetTextAction()).fetchSemanticsNodes()
            .mapNotNull { n -> n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.EditableText) { null }?.text }
        assertTrue(shown.none { "](e_nyra)" in it } && shown.any { it == "con @Nyra" }, "Se ve: $shown")
    }

    @Test fun emptyPageShowsSlashAndMentionHint() = runComposeUiTest {
        val s = state("", PageMode.BLOCKS)
        setContent { App(s) }
        onNodeWithText("/ para insertar", substring = true).assertExists()
    }

    @Test fun rightClickInsertsHorizontalRule() = runComposeUiTest {
        val s = state("Uno", PageMode.BLOCKS)
        setContent { App(s) }
        rightClickMenu("Uno")
        onNodeWithText("Insertar").performClick(); waitForIdle()
        onNodeWithText("Regla horizontal").performClick()
        assertTrue("---" in s.bodyAfterSave(this), s.bodyAfterSave(this))
    }
}
