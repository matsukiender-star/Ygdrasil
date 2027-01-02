package app.odin.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.DmButton
import app.odin.core.DmButtonKind
import app.odin.core.DmButtons
import app.odin.core.newId
import app.odin.ui.AppState
import app.odin.ui.kit.*

/** La barra del DM: tiradas guardadas, tablas, fichas fijadas y sonidos a un clic. No sale en la vista para la mesa. */
@Composable
internal fun DmBar(state: AppState) {
    val c = state.campaign ?: return
    if (state.playerFilePath != null || state.tableView) return
    val tools = state.tools
    var editing by remember { mutableStateOf<DmButton?>(null) }
    var arranging by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            YText("TUS BOTONES", Modifier.weight(1f), style = Yg.type.label, color = Yg.c.muted)
            if (c.buttons.isNotEmpty()) YIconButton(if (arranging) Icons.Outlined.Check else Icons.Outlined.Edit, if (arranging) "Terminar de cambiar botones" else "Cambiar botones", { arranging = !arranging })
            YIconButton(Icons.Outlined.Add, "Agregar un botón", { editing = DmButton(newId("bot"), "") })
        }
        if (c.buttons.isEmpty()) YText("Guarda aquí las tiradas, tablas, fichas y sonidos que más usas.", style = Yg.type.small, color = Yg.c.muted)
        else ToolButtons {
            c.buttons.forEach { b ->
                key(b.id) {
                    val on = b.kind == DmButtonKind.SOUND && state.sounds.isPlaying(b.value)
                    YButton(b.name, { if (arranging) editing = b else tools.press(b) }, kind = if (on) YButtonKind.FILLED else YButtonKind.OUTLINE, icon = if (arranging) Icons.Outlined.Edit else b.kind.icon)
                }
            }
        }
        // Lo que dio la última tabla, aquí mismo: sin eso el botón no enseñaría nada.
        tools.tableLog.firstOrNull()?.takeIf { c.buttons.any { b -> b.kind == DmButtonKind.TABLE } }?.let { r ->
            Column(Modifier.fillMaxWidth().background(Yg.c.surface, YShape).padding(8.dp)) {
                YText("${r.table} · ${r.number}", style = Yg.type.small, color = Yg.c.muted)
                YText(r.text)
            }
        }
    }
    editing?.let { ButtonDialog(state, c, it) { editing = null } }
}

private val DmButtonKind.icon
    get() = when (this) {
        DmButtonKind.ROLL -> Icons.Outlined.Casino
        DmButtonKind.TABLE -> Icons.Outlined.TableRows
        DmButtonKind.ENTRY -> Icons.Outlined.Description
        DmButtonKind.SOUND -> Icons.AutoMirrored.Outlined.VolumeUp
    }

@Composable
private fun ButtonDialog(state: AppState, c: Campaign, start: DmButton, onDismiss: () -> Unit) {
    var b by remember(start.id) { mutableStateOf(start) }
    val known = c.buttons.any { it.id == b.id }
    val at = c.buttons.indexOfFirst { it.id == b.id }
    // Sin nombre propio, el de lo que abre.
    val fallback = when (b.kind) {
        DmButtonKind.ROLL -> b.value
        DmButtonKind.TABLE -> c.tables.firstOrNull { it.id == b.value }?.name
        DmButtonKind.ENTRY -> c.entries.firstOrNull { it.id == b.value }?.name
        DmButtonKind.SOUND -> c.sounds.firstOrNull { it.id == b.value }?.name
    }.orEmpty()
    val problem = DmButtons.problem(c, b)
    YDialog(if (known) "Cambiar botón" else "Botón nuevo", onDismiss, actions = {
        if (known) {
            YIconButton(Icons.Outlined.ArrowBack, "Moverlo antes", { state.tools.moveButton(b.id, at - 1) })
            YIconButton(Icons.Outlined.ArrowForward, "Moverlo después", { state.tools.moveButton(b.id, at + 1) })
            YButton("Quitar", { onDismiss(); state.tools.deleteButton(b.id) }, kind = YButtonKind.DANGER)
        }
        YButton("Cancelar", onDismiss)
        YButton("Guardar", { onDismiss(); state.tools.saveButton(b.copy(name = b.name.trim().ifBlank { fallback })) }, kind = YButtonKind.FILLED, enabled = problem == null)
    }) {
        YPicker("Qué hace", b.kind.label, DmButtonKind.entries.toList(), { it.label }, { k -> if (k != b.kind) b = b.copy(kind = k, value = "", hidden = false) })
        YTextField(b.name, { b = b.copy(name = it) }, Modifier.fillMaxWidth(), label = "Nombre", placeholder = fallback.ifBlank { "Lo que dice el botón" })
        when (b.kind) {
            DmButtonKind.ROLL -> {
                YTextField(b.value, { b = b.copy(value = it) }, Modifier.fillMaxWidth(), label = "Tirada", placeholder = "1d20+5; Daño: 2d6+3")
                YText("Separa con ; para tirar varias a la vez.", style = Yg.type.small, color = Yg.c.muted)
                YCheckbox(b.hidden, { b = b.copy(hidden = it) }, "Oculta: la mesa no ve el resultado")
            }
            DmButtonKind.TABLE -> Choose(c.tables.map { it.id to it.name }, b.value, "Primero crea una tabla en Generadores › Mis tablas.") { b = b.copy(value = it) }
            DmButtonKind.SOUND -> Choose(c.sounds.map { it.id to it.name }, b.value, "Primero agrega un sonido en Herramientas › Sonidos.") { b = b.copy(value = it) }
            DmButtonKind.ENTRY -> Choose(c.entries.filter { !it.archived }.map { it.id to it.name }, b.value, "La campaña no tiene fichas.") { b = b.copy(value = it) }
        }
        if (problem != null && b.value.isNotBlank()) YText(problem, style = Yg.type.small, color = Yg.c.danger)
    }
}

/** Elegir uno de una lista con buscador. */
@Composable
internal fun Choose(options: List<Pair<String, String>>, chosen: String, empty: String, onPick: (String) -> Unit) {
    if (options.isEmpty()) return YText(empty, color = Yg.c.muted)
    var query by remember { mutableStateOf("") }
    if (options.size > 8) YTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = "Buscar")
    val found = options.filter { it.second.contains(query.trim(), ignoreCase = true) }.sortedBy { it.second.lowercase() }
    if (found.isEmpty()) YText("Nada coincide con \"${query.trim()}\".", color = Yg.c.muted)
    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 240.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items(found, key = { it.first }) { (id, name) -> ToolRow(name, "", id == chosen) { onPick(id) } }
    }
}
