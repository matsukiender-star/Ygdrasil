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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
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
 * Tarjeta única para callouts / cajas de rol.
 * - Con `readOnly = true` dibuja la vista de lectura (Libro / Mesa) usando `ProsePiece(readOnly = true)`.
 * - El id `^b-xxxx` nunca se muestra y se conserva al editar título o cuerpo.
 * - No duplica el título por defecto (`Leer en voz alta`).
 * - En cajas `cd` muestra el botón «Tirar».
 * - Botón `×` accesible para eliminar el bloque (recuperable con `Ctrl+Z`).
 */
@Composable
internal fun CalloutPiece(
    segment: Segment.Callout,
    readOnly: Boolean = false,
    book: Boolean = false,
    framed: Boolean = true,
    campaign: Campaign? = null,
    onMention: (String) -> Unit = {},
    selected: Boolean = false,
    onChange: (title: String, body: String) -> Unit = { _, _ -> },
    onRoll: () -> Unit = {},
    onDelete: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = Yg.c
    if (readOnly) {
        val block = remember(segment) { calloutToBlock(segment) }
        val cardMod = if (framed) {
            modifier.fillMaxWidth().background(colors.surface, YShape).border(1.dp, colors.line, YShape).padding(12.dp)
        } else {
            modifier.fillMaxWidth().padding(4.dp)
        }
        when (segment.kind) {
            CalloutKind.READ -> Row(
                modifier.fillMaxWidth().height(IntrinsicSize.Min).let { if (framed) it.background(colors.surface, YShape) else it },
            ) {
                Box(Modifier.width(4.dp).fillMaxHeight().background(colors.accent))
                Column(Modifier.weight(1f).padding(if (framed) 12.dp else 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (segment.title.isNotBlank()) YText(segment.title, style = Yg.type.label, color = colors.accent)
                    if (segment.body.isNotBlank()) ProsePiece(segment.body, readOnly = true, campaign = campaign, onMention = onMention)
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
                        YText(if (check != null) "CD ${check.dc} · ${check.skill}" else segment.tag, style = Yg.type.heading, modifier = Modifier.weight(1f))
                        if (!book) YButton("Tirar", onRoll)
                    }
                    if (segment.body.isNotBlank()) ProsePiece(segment.body, readOnly = true, campaign = campaign, onMention = onMention)
                }
            }
            CalloutKind.SECRET -> Row(
                modifier.fillMaxWidth().let { if (framed) it.calloutDashedBorder(colors.muted).padding(12.dp) else it.padding(4.dp) },
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                YIcon(Icons.Outlined.Lock, "Secreto", tint = colors.muted, size = 18.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (segment.title.isNotBlank()) YText(segment.title, style = Yg.type.label)
                    if (segment.body.isNotBlank()) ProsePiece(segment.body, readOnly = true, campaign = campaign, onMention = onMention)
                }
            }
            CalloutKind.ENCOUNTER -> Column(cardMod, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                YText(segment.title.ifBlank { "Encuentro" }, style = Yg.type.heading)
                val c = campaign
                if (c != null) {
                    val crew = Blocks.encounterCreatures(block, c)
                    if (crew.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        crew.forEach { (n, id) ->
                            val e = c.entries.firstOrNull { it.id == id } ?: return@forEach
                            Box(
                                Modifier.border(1.dp, Yg.cat(e.category), YShape)
                                    .clickable(role = Role.Button) { onMention(id) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                YText("$n × ${e.name}", style = Yg.type.small, maxLines = 1)
                            }
                        }
                    }
                    val notes = Blocks.encounterNotes(block, c)
                    if (notes.isNotEmpty()) ProsePiece(notes, readOnly = true, campaign = campaign, onMention = onMention)
                } else if (segment.body.isNotBlank()) {
                    ProsePiece(segment.body, readOnly = true, campaign = null, onMention = onMention)
                }
            }
            CalloutKind.QUESTION -> if (!book) {
                BasicText(
                    segment.body.ifBlank { segment.title },
                    style = Yg.type.body.copy(color = colors.muted, fontStyle = FontStyle.Italic),
                    modifier = modifier.fillMaxWidth(),
                )
            }
            CalloutKind.CLIP -> Column(cardMod, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                YText(segment.title.ifBlank { "Recorte" }, style = Yg.type.label, color = colors.accent)
                val path = clipImageRegex.find(segment.body)?.groupValues?.get(1)
                val img = path?.let { LocalImageLoader.current(it) }
                if (img != null) Image(img, segment.title.ifBlank { "Recorte" }, Modifier.fillMaxWidth().heightIn(max = 360.dp), contentScale = ContentScale.Fit)
                val rest = segment.body.replace(clipImageRegex, "").trim()
                if (rest.isNotEmpty()) ProsePiece(rest, readOnly = true, campaign = campaign, onMention = onMention)
            }
            else -> Column(cardMod, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (segment.title.isNotBlank() || segment.kind == CalloutKind.OTHER) {
                    YText(segment.title.ifBlank { segment.tag }, style = Yg.type.label, color = colors.accent)
                }
                if (segment.body.isNotBlank()) ProsePiece(segment.body, readOnly = true, campaign = campaign, onMention = onMention)
            }
        }
        return
    }

    val accent = when (segment.kind) {
        CalloutKind.READ -> colors.accent
        CalloutKind.CHECK -> colors.ok
        CalloutKind.ENCOUNTER -> colors.danger
        else -> colors.muted
    }
    val label = when (segment.kind) {
        CalloutKind.READ -> "Leer en voz alta"
        CalloutKind.CHECK -> "Prueba (CD)"
        CalloutKind.SECRET -> "Secreto"
        CalloutKind.ENCOUNTER -> "Encuentro"
        CalloutKind.QUESTION -> "Pregunta"
        CalloutKind.NOTE -> "Nota"
        CalloutKind.CLIP -> "Recorte"
        CalloutKind.OTHER -> segment.tag
    }
    val titleState = remember(segment.blockId) { TextFieldState(segment.title) }
    val bodyState = remember(segment.blockId) { TextFieldState(segment.body) }
    var lastTitle by remember(segment.blockId) { mutableStateOf(segment.title) }
    var lastBody by remember(segment.blockId) { mutableStateOf(segment.body) }

    LaunchedEffect(segment.title) {
        if (segment.title != lastTitle && segment.title != titleState.text.toString()) {
            lastTitle = segment.title
            titleState.edit { replace(0, length, segment.title) }
        }
    }
    LaunchedEffect(segment.body) {
        if (segment.body != lastBody && segment.body != bodyState.text.toString()) {
            lastBody = segment.body
            bodyState.edit { replace(0, length, segment.body) }
        }
    }
    LaunchedEffect(titleState.text.toString(), bodyState.text.toString()) {
        val t = titleState.text.toString()
        val b = bodyState.text.toString()
        if (t != lastTitle || b != lastBody) {
            lastTitle = t
            lastBody = b
            onChange(t, b)
        }
    }

    Column(
        modifier
            .fillMaxWidth()
            .background(colors.surface, YShape)
            .border(if (selected) 2.dp else 1.dp, if (selected) colors.accent else accent, YShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            YText(label.uppercase(), style = Yg.type.small, color = accent)
            Box(Modifier.weight(1f)) {
                if (titleState.text.isEmpty()) {
                    YText("Título opcional…", style = Yg.type.small, color = colors.muted)
                }
                BasicTextField(
                    state = titleState,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = Yg.type.heading.copy(color = colors.text),
                    cursorBrush = SolidColor(colors.accent),
                )
            }
            if (segment.kind == CalloutKind.CHECK) {
                Box(
                    Modifier
                        .focusProperties { canFocus = false }
                        .border(1.dp, accent, YShape)
                        .clickable(role = Role.Button, onClick = onRoll)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    YText("Tirar", style = Yg.type.small, color = accent)
                }
            }
            Box(
                Modifier
                    .focusProperties { canFocus = false }
                    .border(1.dp, colors.line, YShape)
                    .clickable(role = Role.Button, onClick = onDelete)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                YText("×", style = Yg.type.small, color = colors.danger)
            }
        }
        BasicTextField(
            state = bodyState,
            modifier = Modifier.fillMaxWidth(),
            textStyle = Yg.type.body.copy(color = colors.text),
            cursorBrush = SolidColor(colors.accent),
        )
    }
}

private fun Modifier.calloutDashedBorder(color: Color): Modifier = drawBehind {
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(4.dp.toPx()),
        style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
    )
}
