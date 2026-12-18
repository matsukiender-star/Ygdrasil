package app.odin.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import app.odin.core.BoardLayout
import app.odin.ui.AppState
import app.odin.ui.toSkin
import app.odin.ui.kit.YCheckbox
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

@Composable
internal fun BoardSettings(state: AppState) {
    val settings = state.settings
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        YPicker(
            "Vista del tablero",
            settings.boardLayout.label,
            BoardLayout.entries,
            { it.label },
            onPick = { layout ->
                state.boardSkin = layout.toSkin()
                state.changeAppSettings(settings.copy(boardLayout = layout))
            },
        )
        YCheckbox(settings.boardShowSecrets, {
            state.changeAppSettings(settings.copy(boardShowSecrets = it))
        }, "Mostrar relaciones secretas")
        YCheckbox(settings.boardShowMembership, {
            state.changeAppSettings(settings.copy(boardShowMembership = it))
        }, "Mostrar hilos de pertenencia")
        YCheckbox(settings.boardShowAllRelations, {
            state.changeAppSettings(settings.copy(boardShowAllRelations = it))
        }, "Ver todas las relaciones en el Copo")
        YText("Estos valores también se pueden cambiar desde Filtros y leyenda del tablero.", style = Yg.type.small, color = Yg.c.muted)
    }
}
