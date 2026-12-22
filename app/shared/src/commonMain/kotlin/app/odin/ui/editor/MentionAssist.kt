package app.odin.ui.editor

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import app.odin.core.Entry
import app.odin.ui.kit.EscapeEffect
import app.odin.ui.kit.LocalMentionCampaign
import app.odin.ui.kit.Yg

/** El `@` que se está escribiendo justo antes del cursor, o null. Sin `|` para no romper una celda de tabla. */
internal fun mentionTriggerAt(text: String, cursor: Int): MentionTrigger? {
    val c = cursor.coerceIn(0, text.length)
    return Regex("@([^\\n@\\[\\]()|]*)$").find(text.substring(0, c))?.let { MentionTrigger(it.range.first, c, it.groupValues[1]) }
}

/**
 * `@` en campos sueltos (cuerpo de una caja, celda de tabla): la misma lista de fichas que en el párrafo, con ↑/↓, Enter y Esc (por la pila de Esc de la app).
 * El campo usa las tres piezas: [MentionAssist.modifier] **primero** (para ganarle las flechas), [MentionAssist.onTextLayout]
 * y [MentionAssist.Popup] dentro de su `decorator`, así la lista sale junto al cursor.
 */
internal class MentionAssist(
    val modifier: Modifier,
    val onTextLayout: Density.(() -> TextLayoutResult?) -> Unit,
    val Popup: @Composable () -> Unit,
    /** `@[Nombre](id)` se ve `@Nombre` (en color) salvo con el cursor encima, como en el párrafo. */
    val output: OutputTransformation? = null,
)

private val noAssist = MentionAssist(Modifier, {}, {})
private val MENTION = Regex("@\\[([^\\]]{1,80})]\\(([^)\\s]{1,60})\\)")

@Composable
internal fun mentionAssist(state: TextFieldState): MentionAssist {
    val campaign = LocalMentionCampaign.current ?: return noAssist
    // Se guarda la función, no el layout: pedirlo en cada dibujo colgaba las tablas. La lista lo pide al abrirse.
    val layout = remember { arrayOfNulls<() -> TextLayoutResult?>(1) }
    val onLayout: Density.(() -> TextLayoutResult?) -> Unit = remember { { getResult -> layout[0] = getResult } }
    var focused by remember { mutableStateOf(false) }
    var dismissedAt by remember { mutableIntStateOf(-1) }
    val trig = mentionTriggerAt(state.text.toString(), state.selection.end)
    if (trig == null && dismissedAt >= 0) dismissedAt = -1
    val active = trig?.takeIf { focused && state.selection.collapsed && it.start != dismissedAt }
    var highlight by remember(active?.query) { mutableIntStateOf(0) }
    val items = remember(campaign.entries, active?.query) { active?.let { filterMentionCandidates(campaign, it.query) }.orEmpty() }

    fun pick(e: Entry) {
        val t = active ?: return
        val insert = "@[${e.name}](${e.id}) "
        state.edit { replace(t.start, t.end, insert); placeCursorBeforeCharAt(t.start + insert.length) }
    }
    EscapeEffect(active != null) { active?.let { dismissedAt = it.start } }
    val popup: @Composable () -> Unit = {
        if (active != null) {
            val r = layout[0]?.invoke()?.takeIf { active.end <= it.layoutInput.text.length }?.getCursorRect(active.end)
            MentionSearchPopup(
                campaign, active.query, highlight,
                anchorOffsetPx = r?.let { IntOffset(it.left.toInt(), it.top.toInt()) } ?: IntOffset.Zero,
                onPick = ::pick, onDismiss = { dismissedAt = active.start },
            )
        }
    }
    val modifier = Modifier
        .onFocusChanged { focused = it.isFocused }
        .onPreviewKeyEvent { ev ->
            if (active == null || ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (ev.key) {
                Key.DirectionUp -> highlight = (highlight - 1).coerceAtLeast(0)
                Key.DirectionDown -> highlight = (highlight + 1).coerceAtMost((items.size - 1).coerceAtLeast(0))
                Key.Enter, Key.NumPadEnter, Key.Tab -> items.getOrNull(highlight)?.let(::pick) ?: return@onPreviewKeyEvent false
                else -> return@onPreviewKeyEvent false
            }
            true
        }
    val accent = Yg.c.accent
    val output = remember(focused, accent) {
        OutputTransformation {
            val cur = if (focused) selection.start else -1
            for (m in MENTION.findAll(toString()).toList().asReversed()) {
                val s = m.range.first
                val e = m.range.last + 1
                if (cur in s..e) continue
                val nameEnd = s + 2 + m.groupValues[1].length
                addStyle(SpanStyle(color = accent), s, e)
                replace(nameEnd, e, "")
                replace(s + 1, s + 2, "")
            }
        }
    }
    return MentionAssist(modifier, onLayout, popup, output)
}
