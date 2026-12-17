package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import app.odin.core.Category
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTooltip
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat
import kotlin.math.roundToInt

/** Qué se está arrastrando sobre las tarjetas de fichas: un objeto del inventario o un enlace "Unir". */
sealed interface DragPayload {
    data class Item(val itemId: String, val label: String) : DragPayload
}

/** Arrastre activo hacia otra tarjeta de ficha. */
data class ActiveItemDrag(
    val fromId: String,
    val payload: DragPayload,
    val pointerInWindow: Offset,
)

/** Estado compartido del arrastre sobre tarjetas: renglón o enlace "Unir" en curso y rectángulos destino. */
class ItemDragState {
    var active by mutableStateOf<ActiveItemDrag?>(null)
        private set

    val targets = mutableStateMapOf<String, Rect>()

    val hoveredTargetId: String?
        get() = active?.pointerInWindow?.let { p -> targets.entries.firstOrNull { (_, r) -> r.contains(p) }?.key }

    fun start(fromId: String, itemId: String, label: String, pointerInWindow: Offset) {
        active = ActiveItemDrag(fromId, DragPayload.Item(itemId, label), pointerInWindow)
    }

    fun moveBy(delta: Offset) {
        active = active?.let { it.copy(pointerInWindow = it.pointerInWindow + delta) }
    }

    fun cancel() {
        active = null
    }

    fun end(state: AppState) {
        val d = active ?: return
        val targetId = hoveredTargetId
        active = null
        if (targetId == null) return
        when (val p = d.payload) {
            is DragPayload.Item -> state.dropItem(d.fromId, p.itemId, targetId)
        }
    }

    fun clear() {
        active = null
        targets.clear()
    }
}

/** Registra una tarjeta de ficha como destino donde soltar objetos o enlaces y la resalta al pasar encima. */
fun Modifier.itemDropTarget(state: AppState, entryId: String): Modifier = composed {
    DisposableEffect(state, entryId) {
        onDispose { state.itemDrag.targets.remove(entryId) }
    }
    val hovered = state.itemDrag.hoveredTargetId == entryId
    this
        .onGloballyPositioned { coords ->
            if (coords.isAttached) state.itemDrag.targets[entryId] = coords.boundsInWindow()
        }
        .then(if (hovered) Modifier.border(2.dp, Yg.c.accent, YShape) else Modifier)
}

/** Asa de arrastre (mínimo 24 dp) para pasar un renglón del inventario a otra tarjeta. */
@Composable
fun ItemDragHandle(state: AppState, ownerId: String, itemId: String, label: String) {
    val currentLabel by rememberUpdatedState(label)
    var topLeft by remember { mutableStateOf(Offset.Zero) }
    val colors = Yg.c

    YTooltip("Arrastrar a otra ficha") {
        Box(
            Modifier
                .size(28.dp)
                .clip(YShape)
                .onGloballyPositioned { coords ->
                    if (coords.isAttached) topLeft = coords.positionInWindow()
                }
                .pointerInput(ownerId, itemId) {
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            state.itemDrag.start(ownerId, itemId, currentLabel, topLeft + startOffset)
                        },
                        onDragEnd = { state.itemDrag.end(state) },
                        onDragCancel = { state.itemDrag.cancel() },
                        onDrag = { change, amount ->
                            change.consume()
                            state.itemDrag.moveBy(amount)
                        },
                    )
                }
                .semantics { contentDescription = "Arrastrar objeto" },
            contentAlignment = Alignment.Center,
        ) {
            YIcon(Icons.Outlined.DragIndicator, null, tint = colors.muted, size = 24.dp)
        }
    }
}

/** Fantasma que sigue al puntero encima de toda la pantalla durante el arrastre de objeto o enlace. */
@Composable
fun ItemDragGhost(state: AppState) {
    val drag = state.itemDrag.active ?: return
    val colors = Yg.c
    val provider = remember(drag.pointerInWindow) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val x = (drag.pointerInWindow.x.roundToInt() + 12)
                    .coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
                val y = (drag.pointerInWindow.y.roundToInt() + 12)
                    .coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0))
                return IntOffset(x, y)
            }
        }
    }
    Popup(popupPositionProvider = provider, properties = PopupProperties(focusable = false)) {
        Box(
            Modifier
                .clip(YShape)
                .background(colors.surface)
                .padding(start = 4.dp, top = 4.dp),
        ) {
            when (val p = drag.payload) {
                is DragPayload.Item -> Seal(p.label.ifBlank { "Objeto" }, Yg.cat(Category.ITEM), selected = true)
            }
        }
    }
}
