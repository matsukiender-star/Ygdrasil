package app.odin.ui.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import app.odin.core.Campaign
import app.odin.core.editor.InlineKind
import app.odin.core.editor.InlineMarkdown
import app.odin.core.editor.MarkdownCodec
import app.odin.core.editor.Segment
import app.odin.core.notebook.Block
import app.odin.core.notebook.Blocks
import app.odin.core.notebook.CalloutKind
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat
import app.odin.ui.notebook.LocalImageLoader

private val clipImageRegex = Regex("!\\[[^\\]]*]\\(([^)\\s]+)\\)")

/** Convierte un [Segment.Callout] al modelo [Block.Callout] para reutilizar [Blocks.check], [Blocks.encounterCreatures] y [Blocks.encounterNotes]. */
internal fun calloutToBlock(seg: Segment.Callout): Block.Callout = Block.Callout(
    kind = seg.kind,
    tag = seg.tag,
    title = seg.title,
    content = seg.body,
    id = seg.blockId,
    start = seg.start,
    end = seg.endExclusive,
)

/**
 * Vista unificada de solo lectura usando las piezas del editor nativo (`Prose`, `Table`, `Callout`, `Image`, `CodeBlock`).
 * Reutilizada por `BookView`, `MesaView` y `SettingsUpdates` para que todas las vistas compartan un solo dibujo.
 */
@Composable
fun ReadOnlyDocumentView(
    markdown: String,
    campaign: Campaign?,
    onMention: (String) -> Unit,
    onRoll: () -> Unit = {},
    book: Boolean = false,
    framed: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val doc = remember(markdown) { MarkdownCodec.parse(markdown) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        doc.segments.forEach { seg ->
            when (seg) {
                is Segment.Prose -> {
                    val trimmed = seg.raw.trim('\n')
                    if (trimmed.isNotEmpty()) ReadOnlyProsePiece(trimmed, campaign, onMention)
                }
                is Segment.Table -> ReadOnlyTablePiece(seg, campaign, onMention)
                is Segment.Callout -> ReadOnlyCalloutPiece(seg, campaign, onMention, onRoll, book, framed)
                is Segment.Image -> ReadOnlyImagePiece(seg)
                is Segment.CodeBlock -> ReadOnlyCodeBlockPiece(seg)
            }
        }
    }
}

@Composable
internal fun ReadOnlyProsePiece(
    text: String,
    campaign: Campaign?,
    onMention: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Yg.c
    val entryColors = campaign?.entries?.associate { it.id to Yg.cat(it.category) }.orEmpty()
    val annotated = remember(text, colors, entryColors) {
        buildAnnotatedString {
            val lines = text.split('\n')
            lines.forEachIndexed { lineIdx, line ->
                if (lineIdx > 0) append('\n')
                val spans = InlineMarkdown.parse(line)
                val lineStart = length
                append(line)
                for (span in spans) {
                    val cStart = (lineStart + span.contentRange.first).coerceIn(lineStart, length)
                    val cEnd = (lineStart + span.contentRange.last + 1).coerceIn(cStart, length)
                    if (cEnd > cStart) {
                        when (span.kind) {
                            InlineKind.BOLD -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), cStart, cEnd)
                            InlineKind.ITALIC -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), cStart, cEnd)
                            InlineKind.STRIKE -> addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), cStart, cEnd)
                            InlineKind.CODE -> addStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = colors.accent), cStart, cEnd)
                            InlineKind.LINK -> addStyle(SpanStyle(color = colors.accent), cStart, cEnd)
                            InlineKind.MENTION -> {
                                val targetId = span.target
                                val chipColor = targetId?.let { entryColors[it] } ?: colors.accent
                                addStyle(SpanStyle(color = chipColor, fontWeight = FontWeight.SemiBold), cStart, cEnd)
                                if (targetId != null) {
                                    addLink(LinkAnnotation.Clickable("mention:$targetId") { onMention(targetId) }, cStart, cEnd)
                                }
                            }
                            InlineKind.HEADING -> {
                                val level = span.target?.toIntOrNull() ?: 1
                                val scale = when (level) { 1 -> 1.6f; 2 -> 1.35f; 3 -> 1.2f; else -> 1.1f }
                                addStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = scale.em), cStart, cEnd)
                            }
                            InlineKind.QUOTE -> addStyle(SpanStyle(fontStyle = FontStyle.Italic, color = colors.muted), cStart, cEnd)
                            InlineKind.TASK_DONE -> addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = colors.muted), cStart, cEnd)
                            else -> Unit
                        }
                    }
                }
            }
        }
    }
    BasicText(
        text = annotated,
        style = Yg.type.body.copy(color = colors.text),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun ReadOnlyTablePiece(
    seg: Segment.Table,
    campaign: Campaign?,
    onMention: (String) -> Unit,
) {
    val colors = Yg.c
    Column(Modifier.fillMaxWidth().border(1.dp, colors.line, YShape)) {
        Row(Modifier.fillMaxWidth().background(colors.surface).height(IntrinsicSize.Min)) {
            seg.headers.forEachIndexed { col, header ->
                if (col > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(colors.line))
                Box(Modifier.weight(1f).padding(8.dp)) {
                    YText(header, style = Yg.type.body.copy(fontWeight = FontWeight.Bold), color = colors.text)
                }
            }
        }
        seg.rows.forEach { row ->
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                seg.headers.indices.forEach { col ->
                    if (col > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(colors.line))
                    Box(Modifier.weight(1f).padding(8.dp)) {
                        ReadOnlyProsePiece(row.getOrElse(col) { "" }, campaign, onMention)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadOnlyCalloutPiece(
    seg: Segment.Callout,
    campaign: Campaign?,
    onMention: (String) -> Unit,
    onRoll: () -> Unit,
    book: Boolean,
    framed: Boolean,
) {
    val colors = Yg.c
    val block = remember(seg) { calloutToBlock(seg) }
    val cardMod = if (framed) Modifier.fillMaxWidth().background(colors.surface, YShape).border(1.dp, colors.line, YShape).padding(12.dp)
    else Modifier.fillMaxWidth().padding(4.dp)

    when (seg.kind) {
        CalloutKind.READ -> Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).let { if (framed) it.background(colors.surface, YShape) else it }) {
            Box(Modifier.width(4.dp).fillMaxHeight().background(colors.accent))
            Column(Modifier.weight(1f).padding(if (framed) 12.dp else 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (seg.title.isNotBlank()) YText(seg.title, style = Yg.type.label, color = colors.accent)
                if (seg.body.isNotBlank()) ReadOnlyProsePiece(seg.body, campaign, onMention)
                if (!book) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(18.dp).border(1.dp, colors.muted, YShape))
                    YText("Leído", style = Yg.type.small, color = colors.muted)
                }
            }
        }
        CalloutKind.CHECK -> {
            val check = Blocks.check(block)
            Column(cardMod, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    YText(if (check != null) "CD ${check.dc} · ${check.skill}" else seg.tag, style = Yg.type.heading, modifier = Modifier.weight(1f))
                    if (!book) YButton("Tirar", onRoll)
                }
                if (seg.body.isNotBlank()) ReadOnlyProsePiece(seg.body, campaign, onMention)
            }
        }
        CalloutKind.SECRET -> Row(
            Modifier.fillMaxWidth().let { if (framed) it.roDashedBorder(colors.muted).padding(12.dp) else it.padding(4.dp) },
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            YIcon(Icons.Outlined.Lock, "Secreto", tint = colors.muted, size = 18.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (seg.title.isNotBlank()) YText(seg.title, style = Yg.type.label)
                if (seg.body.isNotBlank()) ReadOnlyProsePiece(seg.body, campaign, onMention)
            }
        }
        CalloutKind.ENCOUNTER -> Column(cardMod, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            YText(seg.title.ifBlank { "Encuentro" }, style = Yg.type.heading)
            val c = campaign
            if (c != null) {
                val crew = Blocks.encounterCreatures(block, c)
                if (crew.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    crew.forEach { (n, id) ->
                        val e = c.entries.firstOrNull { it.id == id } ?: return@forEach
                        Box(Modifier.border(1.dp, Yg.cat(e.category), YShape).clickable(role = Role.Button) { onMention(id) }.padding(horizontal = 8.dp, vertical = 4.dp)) {
                            YText("$n × ${e.name}", style = Yg.type.small, maxLines = 1)
                        }
                    }
                }
                val notes = Blocks.encounterNotes(block, c)
                if (notes.isNotEmpty()) ReadOnlyProsePiece(notes, campaign, onMention)
            } else if (seg.body.isNotBlank()) {
                ReadOnlyProsePiece(seg.body, null, onMention)
            }
        }
        CalloutKind.QUESTION -> if (!book) {
            BasicText(seg.body.ifBlank { seg.title }, style = Yg.type.body.copy(color = colors.muted, fontStyle = FontStyle.Italic))
        }
        CalloutKind.CLIP -> Column(cardMod, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            YText(seg.title.ifBlank { "Recorte" }, style = Yg.type.label, color = colors.accent)
            val path = clipImageRegex.find(seg.body)?.groupValues?.get(1)
            val img = path?.let { LocalImageLoader.current(it) }
            if (img != null) Image(img, seg.title.ifBlank { "Recorte" }, Modifier.fillMaxWidth().heightIn(max = 360.dp), contentScale = ContentScale.Fit)
            val rest = seg.body.replace(clipImageRegex, "").trim()
            if (rest.isNotEmpty()) ReadOnlyProsePiece(rest, campaign, onMention)
        }
        else -> Column(cardMod, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (seg.title.isNotBlank() || seg.kind == CalloutKind.OTHER) YText(seg.title.ifBlank { seg.tag }, style = Yg.type.label, color = colors.accent)
            if (seg.body.isNotBlank()) ReadOnlyProsePiece(seg.body, campaign, onMention)
        }
    }
}

@Composable
private fun ReadOnlyImagePiece(seg: Segment.Image) {
    val img = LocalImageLoader.current(seg.path)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        if (img != null) {
            val w = seg.widthPx
            Image(
                bitmap = img,
                contentDescription = seg.alt,
                contentScale = ContentScale.Fit,
                modifier = if (w != null) Modifier.width(w.dp) else Modifier.fillMaxWidth().heightIn(max = 420.dp),
            )
        } else {
            YText(seg.alt.ifBlank { seg.path }, style = Yg.type.small, color = Yg.c.muted)
        }
    }
}

@Composable
private fun ReadOnlyCodeBlockPiece(seg: Segment.CodeBlock) {
    val colors = Yg.c
    Column(
        Modifier.fillMaxWidth().background(colors.surface, YShape).border(1.dp, colors.line, YShape).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (seg.lang.isNotBlank()) YText(seg.lang, style = Yg.type.small, color = colors.muted)
        BasicText(seg.code, style = Yg.type.body.copy(fontFamily = FontFamily.Monospace, color = colors.text))
    }
}

private fun Modifier.roDashedBorder(color: Color): Modifier = drawBehind {
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(4.dp.toPx()),
        style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
    )
}
