package app.odin.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.ui.AppState
import app.odin.ui.ShortcutAction
import app.odin.ui.Shortcuts
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

@Composable
internal fun ShortcutsSettings(state: AppState) {
    val settings = state.settings
    val bindings = Shortcuts.bindings(settings.shortcuts)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ShortcutAction.entries.forEach { action ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                YText(action.label, style = Yg.type.body, color = Yg.c.text, modifier = Modifier.weight(1f))
                val capturing = state.capturingShortcut == action
                YText(
                    if (capturing) "Presiona la tecla…" else Shortcuts.describe(bindings.getValue(action)),
                    style = Yg.type.label,
                    color = if (capturing) Yg.c.accent else Yg.c.text,
                )
                YButton(if (capturing) "Cancelar" else "Cambiar", {
                    state.capturingShortcut = if (capturing) null else action
                })
            }
        }
        if (settings.shortcuts.isNotEmpty()) {
            YButton("Volver a los de fábrica", {
                state.capturingShortcut = null
                state.changeAppSettings(settings.copy(shortcuts = emptyMap()))
            })
        }
    }
}
