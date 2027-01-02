package app.odin.desktop

import androidx.compose.ui.test.*
import app.odin.core.*
import app.odin.core.agent.*
import app.odin.ui.App
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts
import java.io.File
import kotlin.test.*

/** De un PDF de verdad a fichas en la campaña, sin IA y con IA. */
@OptIn(ExperimentalTestApi::class)
class PdfImportUiTest {
    private fun pdf(vararg pages: String) = File.createTempFile("Libro", ".pdf").apply {
        deleteOnExit()
        PDDocument().use { d ->
            pages.forEach { t ->
                val p = PDPage(); d.addPage(p)
                PDPageContentStream(d, p).use { s ->
                    s.beginText(); s.setFont(PDType1Font(Standard14Fonts.FontName.HELVETICA), 11f); s.setLeading(15f); s.newLineAtOffset(50f, 740f)
                    t.lines().forEach { s.showText(it); s.newLine() }; s.endText()
                }
            }
            d.save(this)
        }
    }
    private val wolf = "LOBO GRIS\nBestia Mediana, sin alineamiento\nClase de armadura 13\nPuntos de golpe 11 (2d8 + 2)\nVelocidad 40 pies\nFUE DES CON INT SAB CAR\n12 (+1) 15 (+2) 12 (+1) 3 (-4) 12 (+1) 6 (-2)\nDesafío 1/4\nAcciones\nMordisco. +4 al ataque. Impacto: 7 (2d4 + 2) de daño."

    private class TestPlatform(val file: File, val reply: String, base: DesktopPlatform = DesktopPlatform()) : Platform by base {
        val sent = mutableListOf<String>()
        override fun pickOpenFile(title: String, extensions: List<String>, onPicked: (String?) -> Unit) = onPicked(file.path)
        override fun secrets() = object : SecretStore { override fun get(id: String): String? = null; override fun set(id: String, value: String?) = "" }
        override suspend fun httpJson(url: String, headers: Map<String, String>, body: String?): HttpReply {
            sent += body.orEmpty()
            return HttpReply(200, """{"choices":[{"finish_reason":"stop","message":{"role":"assistant","content":${kotlinx.serialization.json.JsonPrimitive(reply)}}}]}""")
        }
    }

    @Test fun bringsCreaturesAndWhatAModelFinds() = runDesktopComposeUiTest(1280, 900) {
        val p = TestPlatform(pdf("Portada", "Lía vive en Valle Hondo.", wolf), """[{"nombre":"Lía","tipo":"personaje","resumen":"Vive en Valle Hondo","texto":"Casa junto al río.","pagina":2},{"nombre":"Valle Hondo","tipo":"lugar","resumen":"Un pueblo","pagina":2}]""")
        val s = uiState(Campaign(id = "c1", name = "Prueba", entries = listOf(Entry("mia", Category.CHARACTER, "Lia", summary = "Ya la tenía"))), p)
        setContent { App(s) }
        s.pdfImport = true; waitForIdle()
        onNodeWithText("Abrir un PDF").performClick()
        waitUntil(timeoutMillis = 15_000) { onAllNodesWithText("Buscar criaturas").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Leer con IA").assertIsNotEnabled()
        onNodeWithText("Buscar criaturas").performClick()
        waitUntil(timeoutMillis = 15_000) { onAllNodesWithText("Traer 1").fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = 15_000) { onAllNodesWithContentDescription("Página 3 del PDF").fetchSemanticsNodes().isNotEmpty() }
        shot("pdf-criatura")
        onNodeWithText("Traer 1").performClick(); waitForIdle()
        assertEquals(13, s.campaign!!.entries.single { it.name == "Lobo gris" }.stats!!.armorClass)

        s.agent.change { AgentSettings(listOf(AiProvider("p", "Local", Wire.OPENAI, "http://localhost:1/v1", "m")), "p") }
        s.pdfImport = true; waitForIdle(); onNodeWithText("Abrir un PDF").performClick()
        waitUntil(timeoutMillis = 15_000) { onAllNodesWithText("Leer con IA").fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(hasSetTextAction() and hasAnyAncestor(isPopup())).onFirst().performTextInput("2"); waitForIdle(); s.toast = null; shot("pdf-elegir")
        onNodeWithText("Leer con IA").performClick()
        runCatching { waitUntil(timeoutMillis = 15_000) { onAllNodesWithText("Traer 1").fetchSemanticsNodes().isNotEmpty() } }.onFailure { shot("pdf-falla-${System.nanoTime()}"); throw it }
        waitForIdle(); shot("pdf-ia")
        assertTrue("Valle Hondo" in p.sent.last()); assertFalse("LOBO" in p.sent.last(), "solo viajan las páginas pedidas")
        onNodeWithText("Traer 1").performClick(); waitForIdle()
        assertEquals(listOf("Lia", "Lobo gris", "Valle Hondo"), s.campaign!!.entries.map { it.name })
        assertEquals("Ya la tenía", s.entry("mia")!!.summary)
        s.undoLast(); assertEquals(2, s.campaign!!.entries.size)
    }
}
