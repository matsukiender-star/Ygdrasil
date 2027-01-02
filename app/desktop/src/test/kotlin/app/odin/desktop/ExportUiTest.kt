package app.odin.desktop

import androidx.compose.ui.test.*
import app.odin.core.*
import app.odin.core.notebook.Page
import app.odin.ui.App
import app.odin.ui.Tab
import org.apache.pdfbox.Loader
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ExportUiTest {
    @Test fun aStoryIsMadeAndExportedFromTheNotebook() = runDesktopComposeUiTest(1280, 860) {
        val c = Campaign(id = "c1", name = "Prueba", pages = listOf(Page("a", "Nota.md", "Nota", body = "Hola")), entries = listOf(Entry("p", Category.PLAYER, "Bruna", stats = StatBlock(), player = PlayerProfile())))
        val out = File.createTempFile("ygd", ".pdf").also { it.deleteOnExit() }
        val s = uiState(c, object : Platform by DesktopPlatform() {
            override fun pickSaveFile(title: String, defaultName: String, onPicked: (String?) -> Unit) = onPicked(out.path)
            override fun open(location: String) = true
        })
        s.repo.save(c); s.tab = Tab.NOTEBOOK
        setContent { App(s) }
        waitForIdle()
        onNodeWithText("Historia larga").performClick(); waitForIdle(); shot("historia")
        onNode(hasSetTextAction() and hasText("Historia", substring = true)).performTextInput("La marea")
        onNodeWithText("Crear").performClick(); waitForIdle()
        assertEquals(10, s.campaign!!.pages.size); shot("historia-creada")
        onNodeWithContentDescription("Exportar la carpeta La marea").performClick(); waitForIdle(); s.toast = null; shot("exportar")
        onNodeWithText("Guardar").performClick()
        waitUntil(timeoutMillis = 20_000) { s.exportDraft == null }
        assertTrue(Loader.loadPDF(out).use { it.numberOfPages } >= 4)
        s.exportDraft = app.odin.ui.tools.ExportWhat.OneEntry("p"); waitForIdle(); shot("exportar-pj")
        onNodeWithText("Para llenar, compacta").performClick(); waitForIdle(); onNodeWithText("Guardar").performClick()
        waitUntil(timeoutMillis = 20_000) { s.exportDraft == null }
        assertTrue(Loader.loadPDF(out).use { it.documentCatalog.acroForm.fields.size } > 40)
    }
}
