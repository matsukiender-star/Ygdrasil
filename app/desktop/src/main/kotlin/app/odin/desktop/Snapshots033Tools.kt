package app.odin.desktop

import app.odin.core.CampaignOps
import app.odin.core.LibraryItem
import app.odin.core.LibraryKind
import app.odin.core.api.CampaignApi
import app.odin.core.notebook.PageMode
import app.odin.core.notebook.PdfMarks
import app.odin.core.notebook.PdfMarksFile
import app.odin.core.nowMillis
import app.odin.core.update.Asset
import app.odin.core.update.Release
import app.odin.ui.AppState
import app.odin.ui.Tab
import app.odin.ui.api
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts
import java.io.ByteArrayOutputStream

/** Escenas de la Tarea 12 (0.3.3): panel PDF, versiones anteriores y diálogo de actualización. */
internal fun toolScenes(state: AppState, opened: () -> Unit, entryId: String): List<Pair<String, () -> Unit>> {
    val title = "Sesión 3: La cripta bajo el faro"
    fun page(): String {
        opened(); state.sessionUi.reset(); state.toast = null
        state.update { it.copy(pages = it.pages.filter { p -> p.title != title }) }
        val name = state.entry(entryId)!!.name
        state.api { c, now -> CampaignApi.createPage(c, title, "Campañas", PageMode.BLOCKS, SAMPLE_PAGE.replace("@[V]", "@[$name]($entryId)"), now) }
        val id = state.campaign!!.pages.first { it.title == title }.id
        state.tab = Tab.NOTEBOOK
        state.notebook.open(id)
        state.notebook.inspectEntryId = null
        return id
    }
    fun samplePdf(): ByteArray {
        val out = ByteArrayOutputStream()
        PDDocument().use { d ->
            val lines = listOf("Manual del Director", "Capítulo 2: La cripta del faro", "Apéndice: tablas de botín")
            lines.forEachIndexed { i, l ->
                val p = PDPage(); d.addPage(p)
                PDPageContentStream(d, p).use { c ->
                    c.beginText(); c.setFont(PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD), 26f)
                    c.newLineAtOffset(60f, 700f); c.showText(l); c.endText()
                    c.beginText(); c.setFont(PDType1Font(Standard14Fonts.FontName.HELVETICA), 14f)
                    c.newLineAtOffset(60f, 660f); c.showText("Pagina ${i + 1}: el faro de Puerto Gris guarda una cripta."); c.endText()
                }
            }
            d.save(out)
        }
        return out.toByteArray()
    }
    return listOf(
        "39-pdf-panel" to {
            page()
            val c = state.campaign!!
            val rel = state.repo.storeFile(c.id, "biblioteca", "manual-del-director.pdf", samplePdf())
            val item = LibraryItem("lib-snap-pdf", LibraryKind.PDF, "Manual del Director", rel)
            state.update { CampaignOps.upsertLibrary(it, item, nowMillis()) }
            state.repo.writeText(c.id, "biblioteca/${item.id}.marcas.json", PdfMarksFile.write(PdfMarks(pages = listOf(1))))
            state.notebook.openPdf(item.id, 1)
        },
        "40-historial" to {
            val id = page()
            state.flush()
            state.api { c, now -> CampaignApi.updatePage(c, c.pages.first { it.id == id }.let { it.copy(body = it.body.replace("lámpara apagada", "lámpara encendida") + "\n\nEl farero huye por la escalera.") }, now) }
            state.flush()
            state.notebook.historyOpen = true
        },
        "41-actualizacion" to {
            opened(); state.sessionUi.reset(); state.toast = null
            state.tab = Tab.NOTEBOOK
            state.updates.release = Release(
                "v0.3.4", false,
                "## Novedades\n- La Libreta recuerda la última página abierta.\n- Los recortes de PDF se pueden mover.\n- Arreglos en la Mesa.",
                listOf(Asset("Ygdrasil-0.3.4-x86_64.AppImage", "https://ejemplo.test/a.AppImage", 1L), Asset("SHA256SUMS", "https://ejemplo.test/SHA256SUMS", 1L)),
            )
        },
    )
}
