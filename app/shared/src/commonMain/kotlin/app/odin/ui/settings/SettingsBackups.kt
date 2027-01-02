package app.odin.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import app.odin.ui.AppState
import app.odin.ui.BackupSection
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

@Composable
internal fun BackupsSettings(state: AppState) {
    val campaign = state.campaign
    if (campaign != null) {
        BackupSection(state, campaign)
        return
    }
    val colors = Yg.c
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        YText("Abre una campaña para crear o restaurar sus respaldos.", style = Yg.type.body)
        state.repo.dataFolder?.let { YText("Campañas: $it", style = Yg.type.small, color = colors.muted) }
        state.repo.backupFolder?.let { YText("Respaldos: $it", style = Yg.type.small, color = colors.muted) }
        if (!state.platform.isMobile) {
            YButton("Elegir carpeta de respaldos", {
                state.platform.pickFolder("Carpeta de respaldos") { folder ->
                    if (folder != null) state.setBackupFolder(folder)
                }
            })
            if (state.settings.backupFolder != null) YButton("Usar la de fábrica", { state.setBackupFolder(null) })
            state.repo.backupFolder?.let { folder -> YButton("Abrir carpeta de respaldos", { state.platform.open(folder) }) }
        }
        if (!state.platform.isMobile) {
            YText("Enlaces", style = Yg.type.label)
            YText("Cada ficha y página tiene un enlace ygdrasil:// para ponerlo en otra parte. Con este botón, al darle clic se abre en la app.", style = Yg.type.small, color = colors.muted)
            YButton("Abrir los enlaces con Ygdrasil", { state.notify(state.platform.registerLinks()?.let { "No se pudo: $it" } ?: "Listo: los enlaces ygdrasil:// se abren aquí") })
        }
        state.repo.dataFolder?.let { folder -> YButton("Abrir carpeta de campañas", { state.platform.open(folder) }) }
    }
}
