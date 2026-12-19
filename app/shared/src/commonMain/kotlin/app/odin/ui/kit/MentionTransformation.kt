package app.odin.ui.kit

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import app.odin.core.Campaign

/** Campaña con la que se resuelven los nombres de las menciones al leer (la pone `App`). */
val LocalMentionCampaign = compositionLocalOf<Campaign?> { null }

private val link = Regex("@\\[([^\\]]{1,80})]\\(([^)\\s]{1,60})\\)")

/** Una mención `@[Nombre](id)` en `[start, end)`; el nombre ocupa `[start+2, start+2+nameLen)`. */
private class Seg(val start: Int, val end: Int, val nameLen: Int)

private fun segs(text: String): List<Seg> =
    link.findAll(text).map { Seg(it.range.first, it.range.last + 1, it.groupValues[1].length) }.toList()

/** Esconde `[` y `](id)` de `@[Nombre](id)`: se ve `@Nombre`. El texto guardado no cambia. */
object MentionTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val s = text.text
        val list = segs(s)
        if (list.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val out = StringBuilder()
        var last = 0
        list.forEach { g ->
            out.append(s, last, g.start).append('@').append(s, g.start + 2, g.start + 2 + g.nameLen)
            last = g.end
        }
        out.append(s, last, s.length)
        val map = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                var shift = 0
                for (g in list) {
                    if (offset <= g.start) break
                    val nameEnd = g.start + 2 + g.nameLen
                    shift += when {
                        offset < g.start + 2 -> offset - g.start - 1
                        offset < nameEnd -> 1
                        offset < g.end -> 1 + (offset - nameEnd)
                        else -> 1 + (g.end - nameEnd)
                    }
                }
                return offset - shift
            }

            override fun transformedToOriginal(offset: Int): Int {
                var hidden = 0
                for (g in list) {
                    val t = g.start - hidden // dónde queda la @ en el texto mostrado
                    if (offset <= t) break
                    // dentro del nombre: salta el `[`; al final del nombre o después: salta el `](id)` entero
                    hidden += if (offset < t + 1 + g.nameLen) 1 else g.end - g.start - 1 - g.nameLen
                    if (offset < t + 1 + g.nameLen) break
                }
                return offset + hidden
            }
        }
        return TransformedText(AnnotatedString(out.toString()), map)
    }
}

/**
 * Si el cambio fue borrar un solo carácter de la parte escondida de una mención (o su `@`), borra la mención
 * entera en vez de dejar `@[Nombre](id` a medias.
 */
fun dropBrokenMention(old: String, new: TextFieldValue): TextFieldValue {
    if (new.text.length != old.length - 1) return new
    for (g in segs(old)) {
        val nameEnd = g.start + 2 + g.nameLen
        val hidden = (g.start..g.start + 1) + (nameEnd until g.end)
        if (hidden.any { old.removeRange(it, it + 1) == new.text }) {
            return TextFieldValue(old.removeRange(g.start, g.end), TextRange(g.start))
        }
    }
    return new
}

/** Texto para mostrar: `@[Nombre](id)` se ve como `@NombreActual`. */
@androidx.compose.runtime.Composable
fun mentionDisplay(text: String): String =
    LocalMentionCampaign.current?.let { app.odin.core.Mentions.display(text, it) } ?: text
