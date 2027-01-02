@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.odin.core.DistanceUnit
import app.odin.core.pickableColors
import app.odin.ui.AppState
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

@Composable
internal fun DiceSettings(state: AppState) {
    val settings = state.settings
    val colors = Yg.c
    YText("Color de los dados", style = Yg.type.heading)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SettingsSwatch(colors.accent, "Acento", settings.diceColor == null) {
            state.changeAppSettings(settings.copy(diceColor = null))
        }
        pickableColors.forEach { value ->
            SettingsSwatch(Color(value), null, settings.diceColor == value, small = true) {
                state.changeAppSettings(settings.copy(diceColor = value))
            }
        }
    }
    YPicker("Distancias", settings.distance.label, DistanceUnit.entries, { it.label }, onPick = {
        state.changeAppSettings(settings.copy(distance = it))
    })
    YText("Las distancias se guardan en pies; 1 casilla = 5 pies y 1 pie = 0.3 m.", style = Yg.type.small, color = colors.muted)
    app.odin.ui.kit.YCheckbox(settings.celebrate, { state.changeAppSettings(settings.copy(celebrate = it)) }, "Festejar un 20 natural")
    YText("La bandeja 3D aparece automáticamente después de cada tirada.", style = Yg.type.small, color = colors.muted)
}
