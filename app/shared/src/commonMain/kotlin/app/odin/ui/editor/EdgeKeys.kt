package app.odin.ui.editor

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

/**
 * Flechas en las orillas de un campo de varias líneas (cajas, código): ↑ en el primer renglón llama [onUp] y ↓ en el
 * último llama [onDown], para salir al bloque vecino como en Obsidian. Con Mayús o con texto seleccionado no hace nada.
 */
internal fun Modifier.exitOnEdges(state: TextFieldState, onUp: (() -> Unit)?, onDown: (() -> Unit)?): Modifier =
    onPreviewKeyEvent { ev ->
        if (ev.type != KeyEventType.KeyDown || ev.isShiftPressed) return@onPreviewKeyEvent false
        val t = state.text.toString()
        val sel = state.selection
        if (!sel.collapsed) return@onPreviewKeyEvent false
        when (ev.key) {
            Key.DirectionUp -> onUp?.takeIf { '\n' !in t.substring(0, sel.start.coerceIn(0, t.length)) }?.let { it(); true } ?: false
            Key.DirectionDown -> onDown?.takeIf { '\n' !in t.substring(sel.end.coerceIn(0, t.length)) }?.let { it(); true } ?: false
            else -> false
        }
    }
