package app.odin.desktop

import app.odin.core.export.Form
import app.odin.core.export.FormGroup
import org.apache.pdfbox.cos.COSName
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.PDResources
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.interactive.form.PDAcroForm
import org.apache.pdfbox.pdmodel.interactive.form.PDTextField

/** Hoja de personaje con campos que se llenan en cualquier lector de PDF, o a mano ya impresa. */
internal class PdfForm(private val pdf: PDDocument, private val size: PDRectangle, private val form: Form) {
    private val fonts = PdfFonts(pdf)
    private val fill = PdfFonts.load(pdf, "opensans_regular", subset = false)
    private val acro = PDAcroForm(pdf).also { a ->
        pdf.documentCatalog.acroForm = a
        a.defaultResources = PDResources().apply { put(COSName.getPDFName("OpenSans"), fill) }
        a.defaultAppearance = "/OpenSans 0 Tf 0 g"
    }
    private val margin = if (form.compact) 36f else 48f
    private val width = size.width - 2 * margin
    private val cols = if (form.compact) 6 else 3
    private val cellH = if (form.compact) 25f else 34f
    private val fieldSize = if (form.compact) 8.5f else 11f
    private lateinit var page: PDPage
    private lateinit var out: PDPageContentStream
    private var y = 0f
    private var n = 0

    fun write() {
        newPage()
        form.groups.forEach(::group)
        out.close()
    }

    private fun newPage() {
        if (::out.isInitialized) out.close()
        page = PDPage(size); pdf.addPage(page)
        out = PDPageContentStream(pdf, page)
        y = size.height - margin
    }

    private fun group(g: FormGroup) {
        val text = g.text
        // Los datos del principio llevan pocas columnas: ahí van nombres largos.
        val columns = if (g.title.isEmpty()) 3 else cols
        val lineH = fieldSize * 1.4f
        val boxH = if (text == null) 0f else minOf(g.lines * lineH + 8, size.height - 2 * margin - 24)
        val rows = g.fields.chunked(columns)
        // Junto si cabe en una página; si no, por renglones.
        val whole = (if (g.title.isEmpty()) 0f else 20f) + if (text != null) boxH else rows.size * cellH
        if (y - minOf(whole, size.height - 2 * margin) < margin) newPage()
        if (g.title.isNotEmpty()) {
            y -= 13
            out.put(fonts.clean(g.title, fonts.title), fonts.title, if (form.compact) 10f else 12f, margin, y)
            y -= 4; out.setLineWidth(1f); out.moveTo(margin, y); out.lineTo(margin + width, y); out.stroke(); y -= 3
        }
        if (text != null) {
            box(margin, y - boxH, width, boxH)
            field(g.title, text, margin + 2, y - boxH + 2, width - 4, boxH - 4, many = true)
            y -= boxH + 8
            return
        }
        val cw = width / columns
        rows.forEach { row ->
            if (y - cellH < margin) newPage()
            row.forEachIndexed { i, (name, value) ->
                val x = margin + i * cw
                box(x, y - cellH + 2, cw - 4, cellH - 4)
                out.setNonStrokingColor(0.3f)
                var label = fonts.clean(name, fonts.body)
                val ls = if (form.compact) 6.5f else 8f
                while (width(label, fonts.body, ls) > cw - 12 && label.length > 1) label = label.dropLast(1)
                out.put(label, fonts.body, ls, x + 4, y - 2 - ls)
                out.setNonStrokingColor(0f)
                field(name, value, x + 2, y - cellH + 3, cw - 8, cellH - 7 - ls)
            }
            y -= cellH
        }
        y -= 6
    }

    private fun box(x: Float, at: Float, w: Float, h: Float) { out.setStrokingColor(0.5f); out.setLineWidth(0.6f); out.addRect(x, at, w, h); out.stroke(); out.setStrokingColor(0f) }

    private fun field(name: String, value: String, x: Float, at: Float, w: Float, h: Float, many: Boolean = false) {
        val f = PDTextField(acro)
        f.partialName = "campo${++n}"
        f.alternateFieldName = name
        f.isMultiline = many
        // Un dato largo baja de tamaño hasta caber en su recuadro.
        val clean = fonts.clean(value, fill).let { if (many) it else it.replace('\n', ' ') }
        var sz = fieldSize
        while (!many && sz > 5f && width(clean, fill, sz) > w - 6) sz -= 0.5f
        f.defaultAppearance = "/OpenSans $sz Tf 0 g"
        acro.fields.add(f)
        val widget = f.widgets[0]
        widget.rectangle = PDRectangle(x, at, w, h)
        widget.page = page
        widget.isPrinted = true
        page.annotations.add(widget)
        if (clean.isNotEmpty()) f.value = clean
    }
}
