package app.odin.ui.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.editor.Segment
import app.odin.core.notebook.Block
import app.odin.core.notebook.Blocks
import app.odin.core.notebook.CalloutKind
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

/** Etiqueta visible de un callout (compartida por Libre, Bloques, Libro y Mesa). */
internal fun calloutLabel(kind: CalloutKind, tag: String): String = when (kind) {
    CalloutKind.READ -> "Leer en voz alta"
    CalloutKind.CHECK -> "Prueba (CD)"
    CalloutKind.SECRET -> "Secreto"
    CalloutKind.ENCOUNTER -> "Encuentro"
    CalloutKind.QUESTION -> "Pregunta"
    CalloutKind.NOTE -> "Nota"
    CalloutKind.CLIP -> "Recorte"
    CalloutKind.OTHER -> tag
}

/**
 * Tarjeta única para callouts / cajas de rol.
 * Libre, Bloques, Libro y Mesa comparten exactamente el mismo marco, etiqueta de color
 * (`LEER EN VOZ ALTA`, `PRUEBA (CD)`, `SECRETO`, `ENCUENTRO`, etc.) y botón `Tirar` en CD.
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
    bodyFocusRequester: FocusRequester? = null,
    onChange: (title: String, body: String) -> Unit = { _, _ -> },
    onRoll: (() -> Unit)? = null,
    onDelete: () -> Unit = {},
    /** Flecha ↑ en el título o ↓ en el último renglón del cuerpo: salir al bloque vecino. */
    onExitUp: (() -> Unit)? = null,
    onExitDown: (() -> Unit)? = null,
    /** Debajo del texto; lo usa el Encuentro para su dificultad y su pelea. */
    footer: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (readOnly && book && segment.kind == CalloutKind.QUESTION) return
    val colors = Yg.c
    val accent = when (segment.kind) {
        CalloutKind.READ -> colors.accent
        CalloutKind.CHECK -> colors.ok
        CalloutKind.ENCOUNTER -> colors.danger
        else -> colors.muted
    }
    val label = calloutLabel(segment.kind, segment.tag)
    val block = remember(segment) { calloutToBlock(segment) }

    val containerMod = if (framed) {
        modifier
            .fillMaxWidth()
            .background(colors.surface, YShape)
            .border(if (selected) 2.dp else 1.dp, if (selected) colors.accent else accent, YShape)
            .padding(12.dp)
    } else {
        modifier.fillMaxWidth().padding(4.dp)
    }

    // Qué se tira y contra cuánto: sin esto, en la mesa no se sabe qué pedir.
    val check = Blocks.check(block)?.let { "CD ${it.dc} ${it.skill}" }
    if (readOnly) {
        val displayTitle = segment.title.takeUnless { check != null && check.endsWith(it.trim()) }.orEmpty()
        Column(containerMod, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (segment.kind == CalloutKind.SECRET) {
                    YIcon(Icons.Outlined.Lock, "Secreto", tint = accent, size = 16.dp)
                }
                YText((check ?: label).uppercase(), style = Yg.type.small, color = accent)
                if (displayTitle.isNotBlank()) {
                    YText(displayTitle, style = Yg.type.heading, color = colors.text, modifier = Modifier.weight(1f))
                } else {
                    Box(Modifier.weight(1f))
                }
                if (segment.kind == CalloutKind.CHECK && onRoll != null) {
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
            }
            when (segment.kind) {
                CalloutKind.ENCOUNTER -> {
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
                CalloutKind.CLIP -> {
                    val path = clipImageRegex.find(segment.body)?.groupValues?.get(1)
                    val img = path?.let { LocalImageLoader.current(it) }
                    if (img != null) Image(img, segment.title.ifBlank { "Recorte" }, Modifier.fillMaxWidth().heightIn(max = 360.dp), contentScale = ContentScale.Fit)
                    val rest = segment.body.replace(clipImageRegex, "").trim()
                    if (rest.isNotEmpty()) ProsePiece(rest, readOnly = true, campaign = campaign, onMention = onMention)
                }
                else -> if (segment.body.isNotBlank()) {
                    ProsePiece(segment.body, readOnly = true, campaign = campaign, onMention = onMention)
                }
            }
            if (segment.kind == CalloutKind.READ && !book) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(16.dp).border(1.dp, colors.muted, YShape))
                    YText("Leído", style = Yg.type.small, color = colors.muted)
                }
            }
            footer()
        }
        return
    }

    val titleFocus = remember { FocusRequester() }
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

    Column(containerMod, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (segment.kind == CalloutKind.SECRET) {
                YIcon(Icons.Outlined.Lock, "Secreto", tint = accent, size = 16.dp)
            }
            YText((check ?: label).uppercase(), style = Yg.type.small, color = accent)
            Box(Modifier.weight(1f)) {
                if (titleState.text.isEmpty()) {
                    YText("Título opcional…", style = Yg.type.small, color = colors.muted)
                }
                BasicTextField(
                    state = titleState,
                    modifier = Modifier.fillMaxWidth().focusRequester(titleFocus)
                        .exitOnEdges(titleState, onExitUp, { bodyFocusRequester?.requestFocus() }),
                    textStyle = Yg.type.heading.copy(color = colors.text),
                    cursorBrush = SolidColor(colors.accent),
                )
            }
            if (segment.kind == CalloutKind.CHECK && onRoll != null) {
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
        val bodyMentions = mentionAssist(bodyState)
        BasicTextField(
            state = bodyState,
            modifier = bodyMentions.modifier.fillMaxWidth().let { if (bodyFocusRequester != null) it.focusRequester(bodyFocusRequester) else it }
                .exitOnEdges(bodyState, { titleFocus.requestFocus() }, onExitDown),
            textStyle = Yg.type.body.copy(color = colors.text),
            cursorBrush = SolidColor(colors.accent),
            onTextLayout = bodyMentions.onTextLayout,
            outputTransformation = bodyMentions.output,
            decorator = { inner -> Box { inner(); bodyMentions.Popup() } },
        )
        footer()
    }
}
