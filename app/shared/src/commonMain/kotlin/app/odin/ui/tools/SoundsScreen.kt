package app.odin.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.sound.Sound
import app.odin.ui.AppState
import app.odin.ui.NumberStepper
import app.odin.ui.kit.*

/** Mesa de sonido: ambientes que se repiten y efectos de una vez, juntados por escena. */
@Composable
internal fun SoundsScreen(state: AppState, c: Campaign) {
    val desk = state.sounds
    val colors = Yg.c
    var editing by remember { mutableStateOf<String?>(null) }
    Column(
        Modifier.fillMaxSize().background(colors.surface, YShape).border(1.dp, colors.line, YShape).verticalScroll(rememberScrollState()).padding(14.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        YText("SONIDOS", style = Yg.type.title)
        if (!desk.available) YText("Aquí no se pueden tocar. Abre la campaña en la computadora.", color = colors.muted)
        ToolButtons {
            YButton("Agregar sonido", { desk.add() }, icon = Icons.Outlined.Add)
            YButton("Silencio", { desk.stopAll() }, icon = Icons.Outlined.Stop, enabled = desk.anyPlaying)
            NumberStepper("Volumen general", desk.master, 0, 100) { desk.changeMaster(it) }
        }
        if (c.sounds.isEmpty()) YText("Agrega música, ambientes o efectos en MP3, OGG o WAV. Se copian a la campaña y suenan sin internet.", color = colors.muted)
        c.sounds.groupBy { it.scene.trim() }.toList().sortedBy { it.first.lowercase() }.forEach { (scene, sounds) ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                YText(scene.ifBlank { "Sin escena" }.uppercase(), style = Yg.type.label, color = colors.muted)
                if (scene.isNotBlank() && sounds.any { it.loop }) YButton("Poner escena", { desk.playScene(scene) })
            }
            sounds.sortedBy { it.name.lowercase() }.forEach { s -> key(s.id) { SoundRow(desk, s) { editing = s.id } } }
        }
    }
    c.sounds.firstOrNull { it.id == editing }?.let { SoundDialog(desk, it, c.sounds.map { s -> s.scene.trim() }.filter { s -> s.isNotBlank() }.distinct()) { editing = null } }
}

@Composable
private fun SoundRow(desk: SoundDesk, s: Sound, onEdit: () -> Unit) {
    val colors = Yg.c
    val on = desk.isPlaying(s.id)
    Row(
        Modifier.fillMaxWidth().background(colors.bg, YShape).border(1.dp, if (on) colors.accent else colors.line, YShape).padding(8.dp),
        Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
    ) {
        YIconButton(if (on) Icons.Outlined.Stop else Icons.Outlined.PlayArrow, if (on) "Parar ${s.name}" else "Tocar ${s.name}", { desk.toggle(s) })
        Column(Modifier.weight(1f)) {
            YText(s.name, maxLines = 1)
            YText(listOfNotNull("Sonando".takeIf { on }, if (s.loop) "Se repite" else "Una vez", "${s.volume} %").joinToString(" · "), style = Yg.type.small, color = if (on) colors.accent else colors.muted)
        }
        NumberStepper(null, s.volume, 0, 100) { desk.save(s.copy(volume = it)) }
        YIconButton(Icons.Outlined.Edit, "Cambiar ${s.name}", onEdit)
    }
}

@Composable
private fun SoundDialog(desk: SoundDesk, s: Sound, scenes: List<String>, onDismiss: () -> Unit) {
    YDialog("Sonido", onDismiss, actions = {
        YButton("Quitar", { onDismiss(); desk.delete(s.id) }, kind = YButtonKind.DANGER)
        YButton("Listo", onDismiss, kind = YButtonKind.FILLED)
    }) {
        YTextField(s.name, { desk.save(s.copy(name = it)) }, Modifier.fillMaxWidth(), label = "Nombre")
        YTextField(s.scene, { desk.save(s.copy(scene = it)) }, Modifier.fillMaxWidth(), label = "Escena", placeholder = "Taberna, bosque, combate…")
        if (scenes.isNotEmpty()) ToolButtons { scenes.forEach { YButton(it, { desk.save(s.copy(scene = it)) }) } }
        YCheckbox(s.loop, { desk.save(s.copy(loop = it)) }, "Se repite hasta que lo pares")
    }
}
