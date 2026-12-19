package app.odin.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

/** Opción del menú desplegable de menciones de [YMentionField]. */
data class YMentionOption(val id: String, val name: String, val subtitle: String, val color: Color)

private object BelowMentionAnchor : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = anchorBounds.left.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val below = anchorBounds.bottom
        val y = if (below + popupContentSize.height <= windowSize.height) below
        else (anchorBounds.top - popupContentSize.height).coerceAtLeast(0)
        return IntOffset(x, y)
    }
}

/** Asa para que quien usa [YMentionField] lea el cursor y le ponga un texto con cursor (menú `/` de la Libreta). */
class MentionFieldHandle {
    var cursor by mutableIntStateOf(0)
    var selStart by mutableIntStateOf(0)
    var selEnd by mutableIntStateOf(0)
    internal var apply: ((String, Int) -> Unit)? = null
    fun set(text: String, cursor: Int) { apply?.invoke(text, cursor) }
}

/**
 * Campo de texto con autocompletado de menciones (`@`). Usa [TextFieldValue] para conocer la posición del cursor
 * sin tocar [YTextField]. Flechas arriba/abajo mueven la selección, Enter o clic insertan y Esc cierra la lista
 * sin cerrar la ficha.
 */
@Composable
fun YMentionField(
    value: String,
    onChange: (String) -> Unit,
    suggest: (text: String, cursor: Int) -> List<YMentionOption>,
    complete: (text: String, cursor: Int, option: YMentionOption) -> Pair<String, Int>,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    singleLine: Boolean = false,
    bare: Boolean = false,
    minLines: Int = 3,
    textStyle: TextStyle? = null,
    handle: MentionFieldHandle? = null,
    focusRequester: FocusRequester? = null,
    initialCursor: Int? = null,
    guardMentions: Boolean = true,
    transformation: @Composable (TextFieldValue) -> VisualTransformation = { MentionTransformation },
) {
    val c = Yg.c
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    var tfv by remember { mutableStateOf(TextFieldValue(value, TextRange((initialCursor ?: value.length).coerceIn(0, value.length)))) }

    if (tfv.text != value) {
        val start = tfv.selection.start.coerceIn(0, value.length)
        val end = tfv.selection.end.coerceIn(0, value.length)
        tfv = TextFieldValue(value, TextRange(start, end))
    }

    if (handle != null) {
        val change by rememberUpdatedState(onChange)
        SideEffect {
            handle.cursor = tfv.selection.end
            handle.selStart = tfv.selection.min
            handle.selEnd = tfv.selection.max
            handle.apply = { t, cur -> tfv = TextFieldValue(t, TextRange(cur.coerceIn(0, t.length))); change(t) }
        }
    }

    var dismissedKey by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var selected by remember { mutableIntStateOf(0) }
    val cursor = tfv.selection.end
    val options = if (focused && tfv.selection.collapsed) suggest(tfv.text, cursor) else emptyList()
    val showMenu = focused && options.isNotEmpty() && dismissedKey != (tfv.text to cursor)
    if (selected >= options.size) selected = 0

    fun pick(option: YMentionOption) {
        val (nextText, nextCursor) = complete(tfv.text, tfv.selection.end, option)
        val clamped = nextCursor.coerceIn(0, nextText.length)
        tfv = TextFieldValue(nextText, TextRange(clamped))
        dismissedKey = null
        selected = 0
        onChange(nextText)
    }

    EscapeEffect(showMenu) { dismissedKey = tfv.text to cursor }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (label != null) YText(label, style = Yg.type.small, color = c.muted)
        Box {
            BasicTextField(
                value = tfv,
                visualTransformation = transformation(tfv),
                onValueChange = { raw ->
                    val next = if (guardMentions) dropBrokenMention(tfv.text, raw) else raw
                    tfv = next
                    if (dismissedKey != (next.text to next.selection.end)) dismissedKey = null
                    selected = 0
                    if (next.text != value) onChange(next.text)
                },
                modifier = Modifier.fillMaxWidth().let { if (focusRequester != null) it.focusRequester(focusRequester) else it }.onPreviewKeyEvent { ev ->
                    if (!showMenu || ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (ev.key) {
                        Key.DirectionDown -> {
                            selected = (selected + 1) % options.size
                            true
                        }
                        Key.DirectionUp -> {
                            selected = (selected - 1 + options.size) % options.size
                            true
                        }
                        Key.Enter, Key.NumPadEnter, Key.Tab -> {
                            pick(options[selected.coerceIn(0, options.lastIndex)])
                            true
                        }
                        Key.Escape -> {
                            dismissedKey = tfv.text to cursor
                            true
                        }
                        else -> false
                    }
                },
                textStyle = (textStyle ?: Yg.type.body).copy(color = c.text),
                singleLine = singleLine,
                minLines = if (singleLine) 1 else minLines,
                cursorBrush = SolidColor(c.accent),
                interactionSource = src,
                decorationBox = { inner ->
                    Box(
                        if (bare) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().background(c.bg, YShape)
                            .border(1.dp, if (focused) c.accent else c.line, YShape)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        if (tfv.text.isEmpty() && placeholder != null) {
                            YText(placeholder, color = c.muted, maxLines = if (singleLine) 1 else 2)
                        }
                        inner()
                    }
                },
            )
            if (showMenu) {
                Popup(
                    popupPositionProvider = BelowMentionAnchor,
                    onDismissRequest = { dismissedKey = tfv.text to cursor },
                    properties = PopupProperties(focusable = false),
                ) {
                    Column(
                        Modifier.widthIn(min = 220.dp, max = 380.dp).heightIn(max = 280.dp)
                            .background(c.surface, YShape).border(1.dp, c.line, YShape)
                            .verticalScroll(rememberScrollState()).padding(vertical = 4.dp),
                    ) {
                        options.forEachIndexed { idx, opt ->
                            MentionRow(opt, idx == selected) { pick(opt) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MentionRow(option: YMentionOption, active: Boolean, onClick: () -> Unit) {
    val c = Yg.c
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    Row(
        Modifier.fillMaxWidth().background(if (active || hovered) c.line else Color.Transparent)
            .hoverable(src).clickable(src, null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(option.color))
        YText(option.name, color = if (active) c.accent else c.text, maxLines = 1, modifier = Modifier.weight(1f))
        YText(option.subtitle, style = Yg.type.small, color = c.muted, maxLines = 1)
    }
}
