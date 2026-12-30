package app.odin.ui.session

import app.odin.ui.kit.floatsOverEditor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import app.odin.ui.AppState
import app.odin.ui.kit.EscapeEffect
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg

/** Ctrl+Shift+N: una capa dentro de la ventana con un campo de una línea. Enter guarda, Esc cierra. */
@Composable
fun QuickNoteOverlay(state: AppState) {
    val ui = state.sessionUi
    if (!ui.quickNoteOpen || ui.mesaShown) return // en Mesa se escribe en su panel
    val colors = Yg.c
    EscapeEffect(true) { ui.quickNoteOpen = false }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Box(
        Modifier.fillMaxSize().floatsOverEditor().background(Color.Black.copy(alpha = 0.45f)).clickable(remember { MutableInteractionSource() }, null) { ui.quickNoteOpen = false }.padding(top = 96.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier.widthIn(max = 560.dp).background(colors.surface, YShape).border(1.dp, colors.accent, YShape)
                .clickable(remember { MutableInteractionSource() }, null) {}.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val target = ui.activeSessionId()?.let { id -> state.campaign?.sessions?.firstOrNull { it.id == id }?.let { "a la sesión ${it.number}" } } ?: "al bloc de notas"
            YText("NOTA RÁPIDA · $target", style = Yg.type.label, color = colors.muted)
            YTextField(
                ui.quickText, { ui.quickText = it },
                Modifier.focusRequester(focus).onPreviewKeyEvent { ev ->
                    (ev.type == KeyEventType.KeyDown && ev.key == Key.Enter && !ev.isCtrlPressed).also { if (it) ui.addQuickNote(ui.quickText) }
                },
                placeholder = "Escribe y pulsa Enter",
            )
            YText("Enter guarda · Esc cierra", style = Yg.type.small, color = colors.muted)
        }
    }
}
