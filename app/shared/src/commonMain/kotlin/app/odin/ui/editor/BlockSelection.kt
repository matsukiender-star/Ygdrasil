package app.odin.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import app.odin.ui.kit.YShape
import kotlin.math.abs

/**
 * Bug 18: cada pieza del editor es un campo aparte y la selección de texto no puede cruzarlas. En su lugar se
 * seleccionan **bloques enteros**, como en Notion: arrastrando de una pieza a otra, o con Ctrl+A dos veces (la primera
 * selecciona el texto de la pieza). Con bloques marcados: Ctrl+C copia su Markdown, Ctrl+X lo corta, Supr y Retroceso
 * lo borran, Esc o un clic quitan la selección.
 */
internal class BlockSelection {
    var range by mutableStateOf<IntRange?>(null)
    val focus = FocusRequester()
    private val bounds = mutableMapOf<Int, ClosedFloatingPointRange<Float>>()
    private var ctrlAOnce = false

    /** La pieza bajo [y] (coordenadas del contenido), o la más cercana. */
    fun indexAt(y: Float, last: Int): Int? = bounds.filterKeys { it <= last }.entries
        .minByOrNull { (_, b) -> if (y in b) 0f else minOf(abs(y - b.start), abs(y - b.endInclusive)) }?.key

    fun selectAll(last: Int) {
        if (last < 0) return
        range = 0..last
        focus.requestFocus()
    }

    /** Mide la pieza [idx] y la tiñe si está seleccionada. */
    fun piece(idx: Int, tint: Color): Modifier = Modifier
        .onGloballyPositioned { c -> c.boundsInParent().let { bounds[idx] = it.top..it.bottom } }
        .then(if (range?.contains(idx) == true) Modifier.background(tint.copy(alpha = 0.16f), YShape) else Modifier)

    /** Teclas del editor entero; true si la usó. */
    fun onKey(ev: KeyEvent, last: Int, copy: (IntRange) -> Boolean, delete: (IntRange) -> Unit): Boolean {
        if (ev.type != KeyEventType.KeyDown) return false
        if (ev.isCtrlPressed && ev.key == Key.A) {
            if (range != null || ctrlAOnce) { ctrlAOnce = false; selectAll(last); return true }
            ctrlAOnce = true
            return false
        }
        if (ev.key !in modifierKeys) ctrlAOnce = false
        val r = range ?: return false
        return when {
            ev.isCtrlPressed && ev.key == Key.C -> { copy(r); true }
            ev.isCtrlPressed && ev.key == Key.X -> { if (copy(r)) delete(r); true }
            ev.key == Key.Delete || ev.key == Key.Backspace -> { delete(r); true }
            ev.key == Key.Escape -> { range = null; true }
            else -> false
        }
    }

    private val modifierKeys = setOf(Key.CtrlLeft, Key.CtrlRight, Key.ShiftLeft, Key.ShiftRight, Key.AltLeft, Key.AltRight, Key.MetaLeft, Key.MetaRight)
}

/**
 * Mira el arrastre sin quitárselo a las piezas: si el puntero pasa a otra pieza, se marcan los bloques de en medio.
 * [busy] es true mientras se mueve un bloque con su manija (eso no es seleccionar).
 */
internal fun Modifier.blockDrag(sel: BlockSelection, last: () -> Int, busy: () -> Boolean): Modifier = pointerInput(sel) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (!currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
        sel.range = null
        val from = sel.indexAt(down.position.y, last()) ?: return@awaitEachGesture
        while (true) {
            val ch = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
            if (!ch.pressed) break
            if (busy()) { sel.range = null; return@awaitEachGesture }
            val to = sel.indexAt(ch.position.y, last()) ?: continue
            sel.range = if (to == from) null else minOf(from, to)..maxOf(from, to)
        }
        // Al soltar, el foco pasa al editor: se apaga la selección de texto del campo y las teclas llegan aquí.
        if (sel.range != null) sel.focus.requestFocus()
    }
}
