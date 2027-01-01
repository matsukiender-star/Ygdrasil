package app.odin.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.editor.MarkdownCodec
import app.odin.core.editor.Segment

/**
 * Vista de solo lectura que reutiliza exactamente las 5 piezas reales del editor nativo
 * (`ProsePiece`, `TablePiece`, `CalloutPiece`, `ImagePiece`, `CodeBlockPiece`) con `readOnly = true`.
 * Sirve para Libro, Mesa y notas de actualización sin duplicar el dibujo.
 */
@Composable
fun ReadOnlyDocumentView(
    markdown: String,
    campaign: Campaign?,
    onMention: (String) -> Unit,
    onRoll: (() -> Unit)? = null,
    book: Boolean = false,
    framed: Boolean = true,
    calloutFooter: @Composable (Segment.Callout) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val doc = remember(markdown) { MarkdownCodec.parse(markdown) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        doc.segments.forEach { seg ->
            when (seg) {
                is Segment.Prose -> {
                    val trimmed = seg.raw.trim('\n')
                    if (trimmed.isNotEmpty()) {
                        ProsePiece(
                            text = trimmed,
                            readOnly = true,
                            campaign = campaign,
                            onMention = onMention,
                        )
                    }
                }
                is Segment.Table -> TablePiece(
                    segment = seg,
                    readOnly = true,
                    campaign = campaign,
                    onMention = onMention,
                )
                is Segment.Callout -> CalloutPiece(
                    segment = seg,
                    readOnly = true,
                    book = book,
                    framed = framed,
                    campaign = campaign,
                    onMention = onMention,
                    onRoll = onRoll,
                    footer = { calloutFooter(seg) },
                )
                is Segment.Image -> ImagePiece(
                    segment = seg,
                    readOnly = true,
                )
                is Segment.CodeBlock -> CodeBlockPiece(
                    segment = seg,
                    readOnly = true,
                )
            }
        }
    }
}
