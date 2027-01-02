package app.odin.desktop

import app.odin.core.Campaign
import app.odin.core.Span
import app.odin.core.export.Card
import app.odin.core.export.Doc
import app.odin.core.export.DocBlock
import app.odin.core.export.DocPrinter
import app.odin.core.export.Form
import app.odin.core.export.Paper
import app.odin.core.notebook.NotebookMd
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDFont
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.apache.pdfbox.pdmodel.graphics.image.JPEGFactory
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import org.apache.pdfbox.rendering.PDFRenderer
import org.apache.pdfbox.util.Matrix

internal val Paper.size: PDRectangle get() = if (this == Paper.A4) PDRectangle.A4 else PDRectangle.LETTER

/** Las letras de la app, metidas en el PDF para que se vea igual en cualquier computadora. */
internal class PdfFonts(doc: PDDocument) {
    val body = load(doc, "opensans_regular")
    val bold = load(doc, "opensans_semibold")
    val title = load(doc, "montserrat_bold")

    /** Lo que la letra no sabe dibujar (emojis, otros alfabetos) se quita; si no, el PDF no se puede hacer. */
    fun clean(text: String, font: PDFont): String = buildString {
        text.replace("\t", "    ").codePoints().forEach { cp ->
            if (cp == '\n'.code) append('\n') else if (runCatching { font.encode(String(Character.toChars(cp))) }.isSuccess) appendCodePoint(cp)
        }
    }

    companion object {
        /** Completa (sin recortar) para los campos que la gente va a llenar. */
        fun load(doc: PDDocument, name: String, subset: Boolean = true): PDType0Font =
            (Thread.currentThread().contextClassLoader.getResourceAsStream(path(name)) ?: PdfFonts::class.java.classLoader.getResourceAsStream(path(name))!!).use { PDType0Font.load(doc, it, subset) }

        private fun path(name: String) = "composeResources/app.odin.resources/font/$name.ttf"
    }
}

/** PDF e imágenes para imprimir, con PDFBox. */
class PdfPrinter : DocPrinter {
    override fun pdf(doc: Doc, c: Campaign, paper: Paper, image: (String) -> ByteArray?): ByteArray = PDDocument().use { pdf ->
        pdf.documentInformation.title = doc.title
        pdf.documentInformation.creator = "Ygdrasil"
        val w = PdfWriter(pdf, c, paper.size, image)
        w.write(doc)
        ByteArrayOutputStream().also(pdf::save).toByteArray()
    }

    override fun form(form: Form, paper: Paper): ByteArray = PDDocument().use { pdf ->
        pdf.documentInformation.title = form.title
        pdf.documentInformation.creator = "Ygdrasil"
        PdfForm(pdf, paper.size, form).write()
        ByteArrayOutputStream().also(pdf::save).toByteArray()
    }

    override fun jpg(pdf: ByteArray): List<ByteArray> = Loader.loadPDF(pdf).use { d ->
        val r = PDFRenderer(d)
        List(d.numberOfPages) { i -> ByteArrayOutputStream().also { ImageIO.write(r.renderImageWithDPI(i, 150f), "jpg", it) }.toByteArray() }
    }
}

private class Style(val size: Float, val title: Boolean = false, val gray: Float = 0f) { val leading = size * 1.42f }

/** Acomoda los bloques de arriba abajo y pasa de página cuando ya no caben. */
private class PdfWriter(val pdf: PDDocument, val c: Campaign, val size: PDRectangle, val image: (String) -> ByteArray?) {
    val fonts = PdfFonts(pdf)
    val margin = 56f
    val bottom = 58f
    val width = size.width - 2 * margin
    lateinit var out: PDPageContentStream
    var y = 0f
    /** Dónde van las rayas de los recuadros abiertos: cada renglón dibuja su pedazo, así siguen en la otra página. */
    val bars = ArrayDeque<Float>()
    val index = mutableListOf<Triple<Int, String, PDPage>>()
    val text = Style(10.5f)

    fun write(d: Doc) {
        newPage()
        if (!d.book) {
            lines(d.title, margin, width, Style(22f, title = true))
            if (d.subtitle.isNotBlank()) { y -= 2; lines(d.subtitle, margin, width, Style(11f, gray = 0.35f)) }
            y -= 6; line(margin, margin + width, y, 1.2f, 0f); y -= 14
        }
        var first = true
        d.blocks.forEachIndexed { i, b ->
            if (d.book && b is DocBlock.Heading && b.level == 1 && !first) newPage()
            first = false
            block(b, margin, width, d.book, d.blocks.getOrNull(i + 1))
        }
        out.close()
        if (d.book) front(d)
        pdf.pages.forEachIndexed { i, p ->
            if (i == 0 && d.book || d.blocks.firstOrNull() is DocBlock.Cards) return@forEachIndexed
            PDPageContentStream(pdf, p, PDPageContentStream.AppendMode.APPEND, true, true).use { s ->
                s.setNonStrokingColor(0.35f)
                val n = "${i + 1}"
                s.put(n, fonts.body, 8.5f, size.width - margin - width(n, fonts.body, 8.5f), 32f)
                s.put(fit(d.title, fonts.body, 8.5f, width - 60), fonts.body, 8.5f, margin, 32f)
            }
        }
        if (index.isNotEmpty()) outline()
    }

    /** Portada e índice. Se hacen al final, cuando ya se sabe en qué página quedó cada título. */
    private fun front(d: Doc) {
        val body = pdf.pages.toList()
        val perPage = ((size.height - 2 * margin - 50) / 18f).toInt()
        val toc = index.filter { it.first <= 2 }.takeIf { it.size > 1 }.orEmpty()
        val pages = toc.chunked(perPage)
        val offset = 1 + pages.size
        val made = mutableListOf<PDPage>()
        fun page(draw: (PDPageContentStream) -> Unit) = PDPage(size).also { p -> made += p; PDPageContentStream(pdf, p).use(draw) }
        page { s ->
            val big = Style(34f, title = true)
            val rows = wrap(d.title, width - 30, big)
            val block = rows.size * 42f
            var at = size.height / 2 + block / 2
            s.setLineWidth(1.4f); s.addRect(margin - 16, margin - 16, width + 32, size.height - 2 * margin + 32); s.stroke()
            s.setLineWidth(0.5f); s.addRect(margin - 10, margin - 10, width + 20, size.height - 2 * margin + 20); s.stroke()
            rows.forEach { row -> val t = row.joinToString("") { it.text }; s.put(t, fonts.title, 34f, (size.width - width(t, fonts.title, 34f)) / 2, at); at -= 42f }
            s.setLineWidth(1.4f); s.moveTo(size.width / 2 - 60, at + 14); s.lineTo(size.width / 2 + 60, at + 14); s.stroke()
            at -= 14
            s.setNonStrokingColor(0.3f)
            wrap(d.subtitle, width - 60, Style(13f)).take(8).forEach { row -> val t = row.joinToString("") { it.text }; s.put(t, fonts.body, 13f, (size.width - width(t, fonts.body, 13f)) / 2, at); at -= 19f }
        }
        pages.forEachIndexed { n, rows ->
            page { s ->
                var at = size.height - margin - 18
                if (n == 0) { s.put("Índice", fonts.title, 20f, margin, at) }
                at -= 34
                rows.forEach { (level, name, p) ->
                    val num = "${body.indexOf(p) + 1 + offset}"
                    val x = margin + (level - 1) * 16
                    val font = if (level == 1) fonts.bold else fonts.body
                    val label = fit(name, font, 10.5f, width - 60 - (level - 1) * 16)
                    s.put(label, font, 10.5f, x, at)
                    val end = margin + width - width(num, fonts.body, 10.5f)
                    s.put(num, fonts.body, 10.5f, end, at)
                    s.setLineWidth(0.5f); s.setLineDashPattern(floatArrayOf(1f, 3f), 0f)
                    s.moveTo(x + width(label, font, 10.5f) + 6, at + 1); s.lineTo(end - 6, at + 1); s.stroke()
                    at -= 18
                }
            }
        }
        val firstBody = body.first()
        made.forEach { pdf.pages.insertBefore(it, firstBody) }
    }

    private fun outline() {
        val root = PDDocumentOutline()
        pdf.documentCatalog.documentOutline = root
        var parent: PDOutlineItem? = null
        index.filter { it.first <= 2 }.forEach { (level, name, p) ->
            val item = PDOutlineItem().apply { title = name; setDestination(p) }
            if (level == 1 || parent == null) { root.addLast(item); parent = item } else parent!!.addLast(item)
        }
    }

    private fun newPage() {
        if (::out.isInitialized) out.close()
        val p = PDPage(size); pdf.addPage(p)
        out = PDPageContentStream(pdf, p)
        y = size.height - margin
    }

    private fun room(h: Float) { if (y - h < bottom) newPage() }

    /** Aparta [h] de alto y devuelve dónde empieza; también dibuja las rayas de los recuadros abiertos. */
    private fun take(h: Float): Float {
        room(h)
        val top = y
        y -= h
        bars.forEach { x -> out.setLineWidth(2f); out.setStrokingColor(0.45f); out.moveTo(x, top); out.lineTo(x, y); out.stroke(); out.setStrokingColor(0f) }
        return top
    }

    private fun gap(h: Float) { if (y - h > bottom) { if (bars.isEmpty()) y -= h else take(h) } }

    private fun block(b: DocBlock, x: Float, w: Float, book: Boolean, next: DocBlock?) {
        when (b) {
            is DocBlock.Heading -> {
                val st = Style(when (b.level) { 1 -> if (book) 21f else 16f; 2 -> 14.5f; 3 -> 12.5f; else -> 11f }, title = true)
                gap(if (b.level == 1) 10f else 8f)
                room(st.leading + 3 * text.leading) // un título no se queda solo al final de la página
                if (bars.isEmpty()) index += Triple(b.level, NotebookMd.spans(b.text, c).joinToString("") { it.text }, pdf.pages[pdf.numberOfPages - 1])
                lines(b.text, x, w, st)
                if (b.level <= 2) { y -= 2; line(x, x + w, y, 0.6f, 0.55f) }
                gap(6f)
            }
            is DocBlock.Text -> {
                if (b.marker.isEmpty()) { lines(b.text, x, w, text); gap(7f) }
                else {
                    val box = b.marker.startsWith("[")
                    val inset = if (box) 18f else maxOf(14f, width(b.marker, fonts.bold, text.size) + 6)
                    room(text.leading)
                    val at = y - text.size
                    if (box) { out.setLineWidth(0.8f); out.addRect(x + 1, at - 1, 9f, 9f); out.stroke(); if (b.marker == "[x]") { out.moveTo(x + 3, at + 3); out.lineTo(x + 5, at + 1); out.lineTo(x + 9, at + 6.5f); out.stroke() } }
                    else out.put(fonts.clean(b.marker, fonts.bold), fonts.bold, text.size, x + 2, at)
                    lines(b.text, x + inset, w - inset, text)
                    gap(if ((next as? DocBlock.Text)?.marker.isNullOrEmpty()) 7f else 2.5f)
                }
            }
            is DocBlock.Box -> {
                gap(3f)
                bars.addLast(x + 1)
                if (b.title.isNotBlank()) { lines(b.title, x + 12, w - 12, Style(10.5f, title = true)); gap(3f) }
                b.blocks.forEachIndexed { i, k -> block(k, x + 12, w - 12, book, b.blocks.getOrNull(i + 1)) }
                bars.removeLast()
                gap(8f)
            }
            is DocBlock.Facts -> facts(b.items, x, w)
            is DocBlock.Table -> table(b, x, w)
            is DocBlock.Image -> picture(b.path, x, w)
            is DocBlock.Cards -> cards(b.cards)
            DocBlock.PageBreak -> newPage()
        }
    }

    private fun facts(items: List<Pair<String, String>>, x: Float, w: Float) {
        val cols = when { items.size <= 4 -> items.size.coerceAtLeast(1); items.all { it.second.length <= 9 && it.first.length <= 18 } -> 6; else -> 3 }
        val cell = w / cols
        items.chunked(cols).forEach { row ->
            val texts = row.map { (n, v) -> wrap(v.ifBlank { "—" }, cell - 12, Style(10.5f)) to n }
            val h = 13f + (texts.maxOf { it.first.size }) * 14f + 4
            val top = take(h)
            texts.forEachIndexed { i, (v, n) ->
                out.setNonStrokingColor(0.35f)
                out.put(fit(n, fonts.body, 8f, cell - 12), fonts.body, 8f, x + i * cell, top - 9)
                out.setNonStrokingColor(0f)
                v.forEachIndexed { k, r -> draw(r, x + i * cell, top - 22 - k * 14f, 10.5f, bold = true) }
            }
        }
        gap(8f)
    }

    private fun table(t: DocBlock.Table, x: Float, w: Float) {
        val cols = maxOf(t.header?.size ?: 0, t.rows.maxOfOrNull { it.size } ?: 0)
        if (cols == 0) return
        val all = listOfNotNull(t.header) + t.rows
        // Cada columna según lo que lleva, con un mínimo para que ninguna quede aplastada.
        val want = List(cols) { i -> all.maxOf { r -> NotebookMd.spans(r.getOrElse(i) { "" }, c).sumOf { it.text.length }.coerceIn(4, 60) }.toFloat() }
        val widths = want.map { w * (0.35f / cols + 0.65f * it / want.sum()) }
        val st = Style(9.5f)
        fun row(r: List<String>, head: Boolean) {
            val cells = List(cols) { i -> wrap(r.getOrElse(i) { "" }, widths[i] - 10, st, bold = head) }
            val max = ((size.height - margin - bottom) / st.leading).toInt() - 1
            val parts = (cells.maxOf { it.size } + max - 1) / max
            repeat(parts) { p -> // un renglón más alto que la página se parte
                val piece = cells.map { it.drop(p * max).take(max) }
                val h = piece.maxOf { it.size } * st.leading + 8
                val top = take(h)
                if (head) { out.setNonStrokingColor(0.9f); out.addRect(x, top - h, w, h); out.fill(); out.setNonStrokingColor(0f) }
                var at = x
                piece.forEachIndexed { i, ls -> ls.forEachIndexed { k, l -> draw(l, at + 5, top - 4 - st.size - k * st.leading, st.size, bold = head) }; at += widths[i] }
                out.setStrokingColor(0.6f); out.setLineWidth(0.5f); out.addRect(x, top - h, w, h)
                at = x; widths.dropLast(1).forEach { at += it; out.moveTo(at, top); out.lineTo(at, top - h) }
                out.stroke(); out.setStrokingColor(0f)
            }
        }
        t.header?.let { room(5 * st.leading); row(it, true) }
        t.rows.forEach { row(it, false) }
        gap(9f)
    }

    private fun picture(path: String, x: Float, w: Float) {
        val bytes = image(path) ?: return
        val img = runCatching {
            val b = ImageIO.read(bytes.inputStream()) ?: return
            if (b.colorModel.hasAlpha()) LosslessFactory.createFromImage(pdf, b) else JPEGFactory.createFromImage(pdf, b, 0.88f)
        }.getOrNull() ?: return
        val scale = minOf(w / img.width, 300f / img.height, 1.2f)
        val h = img.height * scale
        val top = take(h + 2)
        out.drawImage(img, x, top - h, img.width * scale, h)
        gap(9f)
    }

    private fun cards(all: List<Card>) {
        val cw = size.width / 2; val ch = size.height / 2
        all.chunked(4).forEachIndexed { n, four ->
            newPage()
            if (n == 0) pdf.removePage(pdf.numberOfPages - 2) // la primera página era la del título
            out.setLineWidth(0.5f); out.setLineDashPattern(floatArrayOf(4f, 4f), 0f); out.setStrokingColor(0.5f)
            out.moveTo(cw, 0f); out.lineTo(cw, size.height); out.moveTo(0f, ch); out.lineTo(size.width, ch); out.stroke()
            out.setLineDashPattern(floatArrayOf(), 0f); out.setStrokingColor(0f)
            four.forEachIndexed { i, k ->
                val x = (i % 2) * cw + 24; val w = cw - 48
                var at = size.height - (i / 2) * ch - 24
                val floor = size.height - (i / 2 + 1) * ch + 24
                wrap(k.title, w, Style(14f, title = true)).take(2).forEach { at -= 14; draw(it, x, at, 14f, title = true); at -= 4 }
                out.setNonStrokingColor(0.35f); at -= 9; out.put(fit(k.subtitle, fonts.body, 8.5f, w), fonts.body, 8.5f, x, at); out.setNonStrokingColor(0f)
                at -= 6; line(x, x + w, at, 1f, 0f); at -= 4
                // Si no cabe, primero letra más chica; si ni así, se corta con puntos suspensivos.
                val space = at - floor
                val st = listOf(9.5f, 8.5f, 7.5f).map { Style(it) }.let { sizes -> sizes.firstOrNull { s -> k.lines.sumOf { l -> (wrap(l, w, s).size * s.leading + 4).toDouble() } <= space } ?: sizes.last() }
                loop@ for (l in k.lines) {
                    for (r in wrap(l, w, st)) {
                        if (at - 2 * st.leading < floor) { out.put("…", fonts.body, st.size, x, at - st.size); break@loop }
                        draw(r, x, at - st.size, st.size); at -= st.leading
                    }
                    at -= 4
                }
            }
        }
        y = bottom
    }

    private fun line(x1: Float, x2: Float, at: Float, thick: Float, gray: Float) {
        out.setStrokingColor(gray); out.setLineWidth(thick); out.moveTo(x1, at); out.lineTo(x2, at); out.stroke(); out.setStrokingColor(0f)
    }

    private fun lines(t: String, x: Float, w: Float, st: Style) {
        for (r in wrap(t, w, st)) {
            val top = take(st.leading)
            out.setNonStrokingColor(st.gray)
            draw(r, x, top - st.size, st.size, title = st.title)
            out.setNonStrokingColor(0f)
        }
    }

    private fun font(s: Span, title: Boolean, bold: Boolean = false) = if (title) fonts.title else if (s.bold || bold) fonts.bold else fonts.body

    private fun draw(row: List<Span>, x: Float, at: Float, sz: Float, title: Boolean = false, bold: Boolean = false) {
        var cx = x
        row.forEach { s -> val f = font(s, title, bold); out.put(s.text, f, sz, cx, at, s.italic && !title); cx += width(s.text, f, sz) }
    }

    /** Parte el texto en renglones que caben en [w]. Una palabra más ancha que el renglón se corta. */
    private fun wrap(t: String, w: Float, st: Style, bold: Boolean = false): List<List<Span>> {
        val rows = mutableListOf<MutableList<Span>>(mutableListOf())
        var used = 0f
        fun put(s: Span, sw: Float) {
            val last = rows.last().lastOrNull()
            if (last != null && last.bold == s.bold && last.italic == s.italic) rows.last()[rows.last().size - 1] = last.copy(text = last.text + s.text) else rows.last() += s
            used += sw
        }
        fun br() { rows += mutableListOf<Span>(); used = 0f }
        for (s in NotebookMd.spans(t, c)) {
            val f = font(s, st.title, bold)
            fonts.clean(s.text, f).split(Regex("(?<=\\s)|(?=\\n)|(?<=\\n)")).forEach { word ->
                if (word == "\n") { br(); return@forEach }
                if (word.isEmpty()) return@forEach
                if (word.isBlank()) { if (used > 0) put(s.copy(text = " "), width(" ", f, st.size)); return@forEach }
                if (used + width(word.trimEnd(), f, st.size) > w && used > 0) br()
                var rest = word.replace('\n', ' ')
                while (width(rest.trimEnd(), f, st.size) > w && rest.length > 1) {
                    var n = rest.length
                    while (n > 1 && width(rest.take(n), f, st.size) > w) n--
                    put(s.copy(text = rest.take(n)), 0f); br(); rest = rest.drop(n)
                }
                put(s.copy(text = rest), width(rest, f, st.size))
            }
        }
        return rows
    }

    private fun fit(t: String, f: PDFont, sz: Float, w: Float): String {
        val x = fonts.clean(t, f).replace('\n', ' ')
        if (width(x, f, sz) <= w) return x
        var n = x.length
        while (n > 0 && width(x.take(n) + "…", f, sz) > w) n--
        return x.take(n).trimEnd() + "…"
    }
}

internal fun width(t: String, f: PDFont, size: Float): Float = if (t.isEmpty()) 0f else f.getStringWidth(t) / 1000 * size

/** [slant]: no traemos la letra cursiva; se inclina la normal. */
internal fun PDPageContentStream.put(t: String, f: PDFont, size: Float, x: Float, y: Float, slant: Boolean = false) {
    if (t.isEmpty()) return
    beginText(); setFont(f, size)
    setTextMatrix(Matrix(1f, 0f, if (slant) 0.21f else 0f, 1f, x, y))
    showText(t); endText()
}
