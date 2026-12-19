package app.odin.ui.notebook

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.sp

/** Colores del editor Libre (salen del tema). */
@Immutable
data class LiveStyle(val accent: Color, val muted: Color, val box: Color, val titleFont: FontFamily? = null)

/**
 * Rangos del texto original que no se ven o se cambian por otro texto ([lens] = largo del reemplazo; 0 = escondido).
 * Un cursor dentro de uno cae al final de él: nunca queda en lo escondido.
 */
internal class HiddenMap(private val starts: IntArray, private val ends: IntArray, private val lens: IntArray = IntArray(starts.size)) : OffsetMapping {
    /** cum[i] = lo que cambia el largo el texto por los primeros i rangos (negativo si esconden). */
    private val cum = IntArray(starts.size + 1).also { for (i in starts.indices) it[i + 1] = it[i] + lens[i] - (ends[i] - starts[i]) }

    override fun originalToTransformed(offset: Int): Int {
        var lo = 0
        var hi = starts.size
        while (lo < hi) { val m = (lo + hi) / 2; if (starts[m] < offset) lo = m + 1 else hi = m }
        if (lo > 0 && ends[lo - 1] > offset) return starts[lo - 1] + cum[lo - 1] + lens[lo - 1]
        return offset + cum[lo]
    }

    override fun transformedToOriginal(offset: Int): Int {
        // k = rangos que terminan (ya transformados) en o antes de offset
        var lo = 0
        var hi = starts.size
        while (lo < hi) { val m = (lo + hi) / 2; if (starts[m] + cum[m] + lens[m] <= offset) lo = m + 1 else hi = m }
        if (lo < starts.size && starts[lo] + cum[lo] < offset) return ends[lo] // dentro de un reemplazo
        return offset - cum[lo]
    }
}

/** Esconde los símbolos de Markdown de todos los renglones menos el del cursor ([cursorLine], desde 0) y da estilo. */
data class LiveTransformation(val cursorLine: Int, val style: LiveStyle) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText = LivePreview.transform(text.text, cursorLine, style)
}

object LivePreview {
    private val heading = Regex("^(#{1,6})[ \t]+")
    private val quote = Regex("^> ?")
    private val bullet = Regex("^[ \t]*([-*+]|\\d+[.)])[ \t]+")
    private val idTail = Regex("[ \t]\\^b-[A-Za-z0-9]+[ \t]*$")
    private val inline = Regex("@\\[([^\\]\\n]{1,80})]\\(([^)\\s]{1,60})\\)|\\*\\*([^*\\n]+)\\*\\*|\\*(?!\\s)([^*\\n]*[^*\\s\\n])\\*")

    private val checkTag = Regex("^cd[ \\t]+(\\d+)[ \\t]+(.+)$", RegexOption.IGNORE_CASE)

    /** Etiqueta legible del encabezado de un callout (`[!leer]` -> "LEER EN VOZ ALTA"); null si no se reconoce. */
    private fun calloutLabel(tag: String): String? = when (tag.substringBefore(' ').lowercase()) {
        "leer" -> "LEER EN VOZ ALTA"
        "secreto" -> "SECRETO"
        "encuentro" -> "ENCUENTRO"
        "pregunta" -> "PREGUNTA"
        "cd" -> checkTag.matchEntire(tag)?.let { "CD ${it.groupValues[1]} · ${it.groupValues[2].trim()}" }
        else -> null
    }

    fun lineOf(text: String, cursor: Int): Int {
        var n = 0
        for (i in 0 until cursor.coerceIn(0, text.length)) if (text[i] == '\n') n++
        return n
    }

    fun transform(text: String, cursorLine: Int, st: LiveStyle): TransformedText {
        val hs = ArrayList<Int>()
        val he = ArrayList<Int>()
        val hr = ArrayList<String>()
        val styles = ArrayList<Triple<SpanStyle, Int, Int>>()
        fun swap(s: Int, e: Int, with: String) { if (e > s) { hs += s; he += e; hr += with } }
        fun hide(s: Int, e: Int, raw: Boolean) { if (!raw) swap(s, e, "") }
        var pos = 0
        var n = 0
        while (pos <= text.length) {
            val nl = text.indexOf('\n', pos).let { if (it < 0) text.length else it }
            val line = text.substring(pos, nl)
            val raw = n == cursorLine
            var from = 0
            var tail = line.length
            var idAt = -1
            heading.find(line)?.let { m ->
                val level = m.groupValues[1].length
                hide(pos, pos + m.value.length, raw)
                from = m.value.length
                styles += Triple(SpanStyle(fontFamily = st.titleFont, fontWeight = FontWeight.Bold, fontSize = (23 - 2 * level).sp), pos + from, nl)
                if (raw) styles += Triple(SpanStyle(color = st.muted), pos, pos + from)
            }
            val q = if (from == 0) quote.find(line) else null
            if (q != null) q.let { m ->
                val blank = line.length <= m.value.length
                if (!blank) hide(pos, pos + m.value.length, raw) else styles += Triple(SpanStyle(color = st.accent), pos, nl)
                from = m.value.length
                styles += Triple(SpanStyle(background = st.box), pos, nl)
                if (raw) styles += Triple(SpanStyle(color = st.muted), pos, pos + from)
                idTail.find(line)?.let { t -> tail = t.range.first; idAt = pos + t.range.first }
                Regex("^\\[!([^\\]]+)]").find(line.substring(from))?.let { t ->
                    val label = if (raw) null else calloutLabel(t.groupValues[1].trim())
                    if (label != null) swap(pos + from, pos + from + t.value.length, if (line.substring(from + t.value.length, tail).isBlank()) label else "$label ·")
                    styles += Triple(SpanStyle(color = st.accent, fontWeight = FontWeight.Bold), pos + from, pos + from + t.value.length)
                }
            } else if (from == 0 && !raw && line.trimStart().startsWith("|") && line.count { it == '|' } >= 2) {
                // tabla: las barras y el renglón |---| pasan a segundo plano para que las celdas se lean
                val sep = line.all { it in "|-: \t" } && '-' in line
                for ((i, ch) in line.withIndex()) if (sep || ch == '|') styles += Triple(SpanStyle(color = st.muted), pos + i, pos + i + 1)
            } else if (from == 0) bullet.find(line)?.let { m ->
                styles += Triple(SpanStyle(color = st.accent, fontWeight = FontWeight.Bold), pos, pos + m.value.length)
                from = m.value.length
            }
            for (m in inline.findAll(line.substring(0, tail), from)) {
                val s = pos + m.range.first
                val e = pos + m.range.last + 1
                when {
                    m.groups[1] != null -> {
                        val nameEnd = s + 2 + m.groupValues[1].length
                        hide(s + 1, s + 2, raw); hide(nameEnd, e, raw)
                        if (raw) swap(nameEnd + 1, e, "") // el id nunca se ve, ni en el renglón del cursor
                        styles += Triple(SpanStyle(color = st.accent, fontWeight = FontWeight.SemiBold), s, nameEnd)
                    }
                    m.groups[3] != null -> {
                        hide(s, s + 2, raw); hide(e - 2, e, raw)
                        styles += Triple(SpanStyle(fontWeight = FontWeight.Bold), s + 2, e - 2)
                    }
                    else -> {
                        hide(s, s + 1, raw); hide(e - 1, e, raw)
                        styles += Triple(SpanStyle(fontStyle = FontStyle.Italic), s + 1, e - 1)
                    }
                }
            }
            if (idAt >= 0) hide(idAt, nl, raw)
            pos = nl + 1
            n++
        }
        val map = HiddenMap(hs.toIntArray(), he.toIntArray(), IntArray(hr.size) { hr[it].length })
        val out = StringBuilder(text.length)
        var last = 0
        for (i in hs.indices) { out.append(text, last, hs[i]).append(hr[i]); last = he[i] }
        out.append(text, last, text.length)
        val result = AnnotatedString.Builder(out.toString())
        for ((style, s, e) in styles) {
            val ts = map.originalToTransformed(s)
            val te = map.originalToTransformed(e)
            if (te > ts) result.addStyle(style, ts, te)
        }
        return TransformedText(result.toAnnotatedString(), if (hs.isEmpty()) OffsetMapping.Identity else map)
    }
}
