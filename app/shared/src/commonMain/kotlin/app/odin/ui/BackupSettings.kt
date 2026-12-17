@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.BackupInfo
import app.odin.core.Campaign
import app.odin.core.backupLabel
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

/** Carpeta de respaldos, "Respaldar ahora" y la lista para restaurar por fecha. Va dentro de Configuración. */
@Composable
fun BackupSection(state: AppState, c: Campaign) {
    val colors = Yg.c
    var refresh by remember { mutableStateOf(0) }
    var confirm by remember { mutableStateOf<BackupInfo?>(null) }
    val backups = remember(c.id, refresh, state.settings.backupFolder) { runCatching { state.repo.listBackups(c.id) }.getOrDefault(emptyList()) }

    YText("Cada vez que abres una campaña se guarda un respaldo (.ygd) y se quedan los 10 más nuevos.", style = Yg.type.small, color = colors.muted)
    state.repo.dataFolder?.let { YText("Campañas: $it", style = Yg.type.small, color = colors.text) }
    state.repo.backupFolder?.let { YText("Respaldos: $it" + if (state.settings.backupFolder == null) " (la de fábrica)" else "", style = Yg.type.small, color = colors.text) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        YButton("Respaldar ahora", {
            runCatching { state.repo.backup(c.id) }
                .onSuccess { state.notify(if (it == null) "En este equipo no hay respaldos" else "Respaldo guardado"); refresh++ }
                .onFailure { state.notify("No se pudo respaldar: ${it.message}") }
        })
        if (!state.platform.isMobile && state.repo.backupFolder != null) {
            YButton("Elegir carpeta de respaldos", {
                state.platform.pickFolder("Carpeta de respaldos") { p -> if (p != null) { state.setBackupFolder(p); refresh++ } }
            })
            if (state.settings.backupFolder != null) YButton("Usar la de fábrica", { state.setBackupFolder(null); refresh++ })
        }
        state.repo.backupFolder?.let { f -> YButton("Abrir respaldos", { state.platform.open(f) }) }
        state.repo.dataFolder?.let { f -> YButton("Abrir carpeta de campañas", { state.platform.open(f) }) }
    }

    if (state.repo.backupFolder != null) {
        YText("Restaurar por fecha", style = Yg.type.label, color = colors.text)
        if (backups.isEmpty()) YText("Esta campaña todavía no tiene respaldos en esa carpeta.", style = Yg.type.small, color = colors.muted)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            backups.forEach { b ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    YText(backupLabel(b.name), style = Yg.type.body, color = colors.text, modifier = Modifier.weight(1f))
                    YButton("Restaurar", { confirm = b })
                }
            }
        }
    }

    confirm?.let { b ->
        YDialog("Restaurar respaldo", onDismiss = { confirm = null }, actions = {
            YButton("Cancelar", { confirm = null })
            YButton("Restaurar", { confirm = null; state.settingsOpen = false; state.restoreBackup(b) }, kind = YButtonKind.FILLED)
        }) {
            YText("Se va a restaurar el respaldo del ${backupLabel(b.name)}.", color = colors.text)
            YText("No se reemplaza la campaña actual: se crea una copia en la repisa llamada \"${c.name} (restaurada ${backupLabel(b.name)})\" y la campaña de ahora queda como está. Revisen la copia y, si les sirve, borren la otra.", color = colors.muted)
        }
    }
}
