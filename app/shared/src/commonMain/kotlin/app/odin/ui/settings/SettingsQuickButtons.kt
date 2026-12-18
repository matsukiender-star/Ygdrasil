package app.odin.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import app.odin.core.QuickButtonAction
import app.odin.ui.AppState
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

@Composable
internal fun QuickButtonsSettings(state: AppState) {
    val settings = state.settings
    val configured = settings.quickButtons.take(4).let { it + List(4 - it.size) { QuickButtonAction.EMPTY } }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        YText("El d20 se queda al centro; estas acciones ocupan dos espacios a cada lado.", style = Yg.type.small, color = Yg.c.muted)
        listOf("Izquierda · exterior", "Izquierda · interior", "Derecha · interior", "Derecha · exterior").forEachIndexed { index, label ->
            YPicker(
                label,
                configured[index].label,
                QuickButtonAction.entries,
                { it.label },
                onPick = { selected ->
                    val updated = configured.toMutableList().also { it[index] = selected }
                    state.changeAppSettings(settings.copy(quickButtons = updated))
                },
            )
        }
    }
}
