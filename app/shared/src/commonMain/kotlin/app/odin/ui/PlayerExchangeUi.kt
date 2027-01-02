package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.CampaignOps
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.PlayerDiff
import app.odin.core.PlayerExchange
import app.odin.core.PlayerFile
import app.odin.core.nowMillis
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

/** El DM le da al jugador su archivo de personaje (.ygpj). */
fun exportForPlayer(state: AppState, e: Entry) {
    val c = state.campaign ?: return
    state.platform.pickSaveFile("Archivo para el jugador", e.name.replace(Regex("[^\\p{L}\\p{N} _-]"), "") + ".${PlayerFile.EXTENSION}") { path ->
        if (path == null) return@pickSaveFile
        runCatching { state.platform.writeText(path, PlayerExchange.export(e, c.name, nowMillis(), rules = c)) }
            .onSuccess { state.notify("Listo. Pásale el archivo a quien juega a ${e.name}.") }
            .onFailure { state.notify("No se pudo guardar: ${it.message}") }
    }
}

/** El DM recibe el archivo del jugador: se enseña qué cambió y se guarda solo si lo confirma. */
fun importFromPlayer(state: AppState, e: Entry) {
    state.platform.pickOpenFile("Archivo del jugador (.${PlayerFile.EXTENSION})", listOf(PlayerFile.EXTENSION, "json")) { path ->
        if (path == null) return@pickOpenFile
        try {
            val f = PlayerExchange.read(state.platform.readText(path))
            val current = state.entry(e.id) ?: e
            val after = PlayerExchange.merge(current, f.entry, nowMillis())
            val other = f.entry.id != current.id
            val changes = (if (other) listOf(app.odin.core.Change("Ojo", current.name, "el archivo es de otro personaje (${f.entry.name})")) else emptyList()) + PlayerDiff.diff(current, after)
            if (changes.isEmpty()) state.notify("El archivo no trae cambios para ${current.name}")
            else state.pendingChanges = PendingChanges("Cambios de ${current.name} (del jugador)", current.id, after, changes)
        } catch (ex: Exception) {
            state.notify(ex.message ?: "No se pudo leer el archivo")
        }
    }
}

/** Modo jugador: abre un archivo de personaje solo, sin campaña; lo que se cambie se guarda en el mismo archivo. */
fun openPlayerFile(state: AppState) {
    state.platform.pickOpenFile("Mi personaje (.${PlayerFile.EXTENSION})", listOf(PlayerFile.EXTENSION, "json")) { path ->
        if (path == null) return@pickOpenFile
        try {
            val f = PlayerExchange.read(state.platform.readText(path))
            state.playerFilePath = path
            state.openCampaign(Campaign(id = "jugador", name = f.campaignName.ifBlank { f.entry.name }, systemId = f.systemId, ownSystem = f.ownSystem, entries = listOf(f.entry)))
            state.openPlayerSheet(f.entry.id)
        } catch (ex: Exception) {
            state.playerFilePath = null
            state.notify(ex.message ?: "No se pudo abrir el archivo")
        }
    }
}

/** Ventana "Esto cambia": antes, después, y Guardar o Cancelar. */
@Composable
fun ChangesDialog(state: AppState, p: PendingChanges) {
    val colors = Yg.c
    val close = { state.pendingChanges = null }
    YDialog(title = p.title, onDismiss = close, actions = {
        YButton("Cancelar", onClick = close)
        YButton("Guardar cambios", {
            state.upsert(p.after)
            state.notify("Se guardaron ${p.changes.size} cambio(s)")
            close()
        }, kind = YButtonKind.FILLED)
    }) {
        YText("Revisa lo que cambia antes de guardar. Las notas del DM, etiquetas y relaciones no se tocan.", style = Yg.type.small, color = colors.muted)
        Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            p.changes.forEach { ch ->
                Row(
                    Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape).padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    YText(ch.label, style = Yg.type.label, color = colors.text, modifier = Modifier.width(150.dp))
                    YText(ch.before, style = Yg.type.small, color = colors.muted, modifier = Modifier.weight(1f))
                    YText("→", style = Yg.type.label, color = colors.muted)
                    YText(ch.after, style = Yg.type.small, color = colors.accent, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
