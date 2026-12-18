package app.odin.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import app.odin.ui.AppState
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

@Composable
internal fun TableViewSettings(state: AppState) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        YText(
            "Para proyectar la app a los jugadores: se ocultan los secretos y se desactivan las ediciones.",
            style = Yg.type.body,
        )
        YButton(
            if (state.tableView) "Salir de la vista para la mesa" else "Entrar a la vista para la mesa",
            {
                state.settingsOpen = false
                state.toggleTableView()
            },
        )
    }
}
