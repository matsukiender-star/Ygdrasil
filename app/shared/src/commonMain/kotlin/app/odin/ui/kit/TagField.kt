@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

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
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

private object BelowTagAnchor : PopupPositionProvider {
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

/**
 * Campo de etiquetas en cuadritos: cada etiqueta tiene botón ×; Espacio, coma o Enter agregan la escrita;
 * Backspace en vacío borra la última; debajo muestra sugerencias navegables con flechas + Enter o clic.
 */
@Composable
fun YTagField(
    tags: List<String>,
    onAdd: (List<String>) -> Unit,
    onRemove: (String) -> Unit,
    suggest: (query: String) -> List<String>,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "Añadir etiqueta… (Espacio, coma o Enter)",
) {
    val c = Yg.c
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    var draft by remember { mutableStateOf("") }
    var dismissedFor by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableIntStateOf(0) }

    val suggestions = if (focused && draft.isNotBlank()) suggest(draft) else emptyList()
    val showMenu = focused && suggestions.isNotEmpty() && dismissedFor != draft
    if (selected >= suggestions.size) selected = 0

    fun commitText(raw: String) {
        val t = raw.trim()
        if (t.isNotEmpty()) onAdd(listOf(t))
        draft = ""
        dismissedFor = null
        selected = 0
    }

    EscapeEffect(showMenu) { dismissedFor = draft }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (label != null) YText(label, style = Yg.type.small, color = c.muted)
        Box {
            FlowRow(
                Modifier.fillMaxWidth().background(c.bg, YShape)
                    .border(1.dp, if (focused) c.accent else c.line, YShape)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                tags.forEach { tag ->
                    TagChip(tag) { onRemove(tag) }
                }
                BasicTextField(
                    value = draft,
                    onValueChange = { next ->
                        if (next.any { it == ' ' || it == ',' || it == '\n' }) {
                            val parts = next.split(' ', ',', '\n')
                            val endsWithSep = next.last() == ' ' || next.last() == ',' || next.last() == '\n'
                            val toAdd = if (endsWithSep) parts else parts.dropLast(1)
                            toAdd.map { it.trim() }.filter { it.isNotEmpty() }.takeIf { it.isNotEmpty() }?.let(onAdd)
                            draft = if (endsWithSep) "" else parts.last()
                            dismissedFor = null
                            selected = 0
                        } else {
                            draft = next
                            if (dismissedFor != next) dismissedFor = null
                            selected = 0
                        }
                    },
                    modifier = Modifier.widthIn(min = 120.dp).weight(1f, fill = false).onPreviewKeyEvent { ev ->
                        if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (ev.key) {
                            Key.DirectionDown -> if (showMenu) {
                                selected = (selected + 1) % suggestions.size
                                true
                            } else false
                            Key.DirectionUp -> if (showMenu) {
                                selected = (selected - 1 + suggestions.size) % suggestions.size
                                true
                            } else false
                            Key.Enter, Key.NumPadEnter -> {
                                if (showMenu) {
                                    commitText(suggestions[selected.coerceIn(0, suggestions.lastIndex)])
                                    true
                                } else if (draft.isNotBlank()) {
                                    commitText(draft)
                                    true
                                } else false
                            }
                            Key.Backspace -> if (draft.isEmpty() && tags.isNotEmpty()) {
                                onRemove(tags.last())
                                true
                            } else false
                            Key.Escape -> if (showMenu) {
                                dismissedFor = draft
                                true
                            } else false
                            else -> false
                        }
                    },
                    textStyle = Yg.type.body.copy(color = c.text),
                    singleLine = true,
                    cursorBrush = SolidColor(c.accent),
                    interactionSource = src,
                    decorationBox = { inner ->
                        Box(Modifier.padding(horizontal = 2.dp, vertical = 2.dp)) {
                            if (draft.isEmpty() && tags.isEmpty()) {
                                YText(placeholder, style = Yg.type.small, color = c.muted, maxLines = 1)
                            }
                            inner()
                        }
                    },
                )
            }

            if (showMenu) {
                Popup(
                    popupPositionProvider = BelowTagAnchor,
                    onDismissRequest = { dismissedFor = draft },
                    properties = PopupProperties(focusable = false),
                ) {
                    Column(
                        Modifier.widthIn(min = 180.dp, max = 320.dp).heightIn(max = 220.dp)
                            .background(c.surface, YShape).border(1.dp, c.line, YShape)
                            .verticalScroll(rememberScrollState()).padding(vertical = 4.dp),
                    ) {
                        suggestions.forEachIndexed { idx, s ->
                            TagSuggestionRow(s, idx == selected) { commitText(s) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TagChip(tag: String, onRemove: () -> Unit) {
    val c = Yg.c
    Row(
        Modifier.clip(YShape).background(c.surface).border(1.dp, c.line, YShape)
            .padding(start = 8.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        YText(tag, style = Yg.type.small, color = c.text, maxLines = 1)
        Box(
            Modifier.clip(YShape).clickable(role = Role.Button, onClick = onRemove).padding(2.dp),
            contentAlignment = Alignment.Center,
        ) {
            YIcon(Icons.Outlined.Close, "Quitar $tag", tint = c.muted, size = 14.dp)
        }
    }
}

@Composable
private fun TagSuggestionRow(text: String, active: Boolean, onClick: () -> Unit) {
    val c = Yg.c
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    Row(
        Modifier.fillMaxWidth().background(if (active || hovered) c.line else Color.Transparent)
            .hoverable(src).clickable(src, null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        YText(text, color = if (active) c.accent else c.text, maxLines = 1)
    }
}
