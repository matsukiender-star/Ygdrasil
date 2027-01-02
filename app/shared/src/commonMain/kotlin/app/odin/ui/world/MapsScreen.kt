package app.odin.ui.world

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.newId
import app.odin.core.nowMillis
import app.odin.core.world.*
import app.odin.ui.AppState
import app.odin.ui.undoKey
import app.odin.ui.combat.ShowToPlayers
import app.odin.ui.kit.*
import app.odin.ui.tools.ToolButtons
import app.odin.ui.tools.ToolRow

internal enum class MapTool(val label: String) { MOVE("Mover"), PIN("Poner pin"), ROUTE("Ruta del grupo") }

/** Mapas con pines: la imagen al centro, los mapas a la izquierda y el pin elegido a la derecha. */
@Composable
fun MapsScreen(state: AppState, c: Campaign) {
    val colors = Yg.c
    val map = c.maps.firstOrNull { it.id == state.mapId } ?: c.maps.firstOrNull()
    var tool by remember(map?.id) { mutableStateOf(MapTool.MOVE) }
    var pinId by remember(map?.id) { mutableStateOf<String?>(null) }
    var options by remember(map?.id) { mutableStateOf(false) }
    val edit = !state.tableView
    fun save(m: WorldMap) = state.update("map:${m.id}") { x -> x.copy(maps = x.maps.map { if (it.id == m.id) m else it }) }
    fun go(id: String) { state.mapId = id }
    val panel = Modifier.background(colors.surface, YShape).border(1.dp, colors.line, YShape)

    val list: @Composable ColumnScope.() -> Unit = {
        YText("MAPAS", style = Yg.type.title)
        c.maps.filter { m -> m.floorOf == null || c.maps.none { it.id == m.floorOf } }.forEach { m ->
            val mine = m.id == map?.id || map?.floorOf == m.id
            ToolRow(m.name.ifBlank { "Sin nombre" }, if (m.pins.size == 1) "1 pin" else "${m.pins.size} pines", mine) { go(m.id) }
        }
        if (edit) YButton("Mapa", { state.addMap() }, icon = Icons.Outlined.Add)
    }
    if (map == null) return Column(Modifier.fillMaxSize().then(panel).padding(16.dp), Arrangement.spacedBy(10.dp)) {
        list()
        YText(if (edit) "Carga la imagen de un mapa (una región, una ciudad, una mazmorra) y ponle pines: salas, trampas, tesoros, gente o la entrada a otro mapa." else "No hay mapas a la vista.", color = colors.muted)
    }
    val pin = map.pins.firstOrNull { it.id == pinId }
    val center: @Composable (Modifier) -> Unit = { mod ->
        Column(mod.then(panel).padding(12.dp), Arrangement.spacedBy(8.dp)) {
            ToolButtons {
                YText(map.name.uppercase(), style = Yg.type.title)
                Maps.above(c, map).forEach { up -> YButton("Salir a ${up.name}", { go(up.id) }) }
                Maps.floors(c, map).takeIf { it.isNotEmpty() }?.let { f -> YPicker(null, floorName(map), f.reversed(), { floorName(it) }, { go(it.id) }) }
                if (edit) {
                    MapTool.entries.forEach { t -> YButton(t.label, { tool = t }, kind = if (t == tool) YButtonKind.FILLED else YButtonKind.OUTLINE) }
                    YButton("Opciones", { options = !options; pinId = null })
                }
            }
            MapCanvas(state, map, tool, pinId, edit, Modifier.weight(1f).fillMaxWidth(), onPin = { p -> pinId = p.id; options = false; if (p.mapId != null && !edit) go(p.mapId) },
                onTap = { at ->
                    when (tool) {
                        MapTool.MOVE -> pinId = null
                        MapTool.PIN -> { val p = MapPin(newId("pin"), at.x, at.y); save(map.copy(pins = map.pins + p)); pinId = p.id; options = false; tool = MapTool.MOVE }
                        MapTool.ROUTE -> save(map.copy(route = map.route + at))
                    }
                }, onMove = { p, at -> save(map.copy(pins = map.pins.map { if (it.id == p.id) it.copy(x = at.x, y = at.y) else it })) })
            val image = state.pageImage(map.image)
            val far = image?.let { Maps.distance(map, it.height.toFloat() / it.width) }
            if (tool == MapTool.ROUTE || map.route.size > 1) ToolButtons {
                YText(if (map.route.size < 2) "Toca el mapa para marcar por dónde pasa el grupo." else if (far == null) "Ruta de ${map.route.size} puntos" else "Ruta: ${number(far)} ${map.unit}", style = Yg.type.small, color = colors.muted)
                if (edit && map.route.isNotEmpty()) {
                    YButton("Quitar el último", { save(map.copy(route = map.route.dropLast(1))) })
                    YButton("Borrar ruta", { save(map.copy(route = emptyList())) })
                }
            }
        }
    }
    val side: (@Composable ColumnScope.() -> Unit)? = when {
        !edit -> null
        pin != null -> ({ PinEditor(state, c, map, pin, { p -> save(map.copy(pins = map.pins.map { if (it.id == p.id) p else it })) }, { save(map.copy(pins = map.pins - pin)); pinId = null }, { pinId = null }, ::go) })
        options -> ({ MapOptions(state, c, map, ::save) { options = false } })
        else -> null
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val gap = Arrangement.spacedBy(10.dp)
        if (maxWidth < 800.dp) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), gap) {
            Column(panel.fillMaxWidth().padding(12.dp), Arrangement.spacedBy(6.dp), content = list)
            center(Modifier.fillMaxWidth().height(460.dp))
            if (side != null) Column(panel.fillMaxWidth().padding(12.dp), gap, content = side)
        } else Row(Modifier.fillMaxSize(), gap) {
            Column(panel.width(200.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(12.dp), Arrangement.spacedBy(6.dp), content = list)
            center(Modifier.weight(1f).fillMaxHeight())
            if (side != null) Column(panel.width(300.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(12.dp), gap, content = side)
        }
    }
}

private fun number(f: Float): String = if (f >= 100) "${f.toInt()}" else "${(f * 10).toInt() / 10f}"

private fun floorName(m: WorldMap) = when { m.floor == 0 -> "Planta baja"; m.floor < 0 -> "Sótano ${-m.floor}"; else -> "Piso ${m.floor}" }

@Composable
private fun PinEditor(state: AppState, c: Campaign, map: WorldMap, p: MapPin, save: (MapPin) -> Unit, delete: () -> Unit, close: () -> Unit, go: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        YText("PIN", Modifier.weight(1f), style = Yg.type.title)
        YIconButton(Icons.Outlined.Close, "Cerrar el pin", close)
    }
    YTextField(p.name, { save(p.copy(name = it)) }, Modifier.fillMaxWidth(), label = "Nombre")
    YPicker("Qué es", p.kind.label, PinKind.entries, { it.label }, { save(p.copy(kind = it)) })
    val entry = c.entries.firstOrNull { it.id == p.entryId }
    val entries = remember(c.entries) { listOf(null) + c.entries.filter { !it.archived }.sortedBy { it.name.lowercase() } }
    YPicker("Ficha", entry?.name ?: "Ninguna", entries, { it?.name ?: "Ninguna" }, { e -> save(p.copy(entryId = e?.id, name = p.name.ifBlank { e?.name.orEmpty() })) })
    if (entry != null) YButton("Abrir ${entry.name}", { state.openEntryId = entry.id })
    val others = c.maps.filter { it.id != map.id }
    val target = others.firstOrNull { it.id == p.mapId }
    if (others.isNotEmpty()) YPicker("Lleva al mapa", target?.name ?: "Ninguno", listOf(null) + others, { it?.name ?: "Ninguno" }, { m -> save(p.copy(mapId = m?.id, kind = if (m != null) PinKind.PORTAL else p.kind, name = p.name.ifBlank { m?.name.orEmpty() })) })
    if (target != null) YButton("Ir a ${target.name}", { go(target.id) }, kind = YButtonKind.FILLED)
    YTextField(p.note, { save(p.copy(note = it)) }, Modifier.fillMaxWidth(), label = "Notas (solo las ves tú)", singleLine = false)
    YCheckbox(!p.secret, { save(p.copy(secret = !it)) }, "Los jugadores ven este pin")
    YCheckbox(p.done, { save(p.copy(done = it)) }, "Ya pasó (se ve apagado)")
    YButton("Borrar pin", delete)
}

@Composable
private fun MapOptions(state: AppState, c: Campaign, m: WorldMap, save: (WorldMap) -> Unit, close: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        YText("OPCIONES", Modifier.weight(1f), style = Yg.type.title)
        YIconButton(Icons.Outlined.Close, "Cerrar opciones", close)
    }
    YTextField(m.name, { save(m.copy(name = it)) }, Modifier.fillMaxWidth(), label = "Nombre")
    YPicker("Capa", m.layer.label, MapLayer.entries, { it.label }, { save(m.copy(layer = it)) })
    YPicker("Cuadrícula", if (m.grid == 0) "Sin cuadrícula" else "${m.grid} casillas a lo ancho", listOf(0, 10, 15, 20, 25, 30, 40, 50, 60, 80), { if (it == 0) "Sin cuadrícula" else "$it a lo ancho" }, { save(m.copy(grid = it)) })
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        var across by remember(m.id) { mutableStateOf(if (m.across == 0f) "" else number(m.across)) }
        YTextField(across, { t -> across = t; save(m.copy(across = t.replace(',', '.').toFloatOrNull()?.coerceAtLeast(0f) ?: 0f)) }, Modifier.weight(1f), label = "Mide a lo ancho")
        YTextField(m.unit, { save(m.copy(unit = it)) }, Modifier.width(90.dp), label = "Unidad")
    }
    val bases = c.maps.filter { it.id != m.id && it.floorOf == null }
    if (c.maps.none { it.floorOf == m.id } && bases.isNotEmpty()) {
        YPicker("Es un piso de", bases.firstOrNull { it.id == m.floorOf }?.name ?: "Ninguno", listOf(null) + bases, { it?.name ?: "Ninguno" }, { save(m.copy(floorOf = it?.id, floor = if (it == null) 0 else m.floor.takeIf { f -> f != 0 } ?: 1)) })
        if (m.floorOf != null) YPicker("Piso", floorName(m), (-5..10).filter { it != 0 }.reversed(), { floorName(m.copy(floor = it)) }, { save(m.copy(floor = it)) })
    }
    YCheckbox(m.public, { save(m.copy(public = it)) }, "Los jugadores ven este mapa en la vista para la mesa")
    YText("Solo ven los pines que marques como visibles, sin tus notas.", style = Yg.type.small, color = Yg.c.muted)
    ShowToPlayers(state, m.image, "Enseñar la imagen sola")
    YButton("Cambiar la imagen", { state.pickMapImage { save(m.copy(image = it)) } })
    YButton("Borrar mapa", { state.update { Maps.delete(it, m.id) }; state.notify("Mapa borrado. ${state.undoKey()} para deshacer.") }, kind = YButtonKind.DANGER)
}

/** Copia una imagen de la computadora a la campaña. */
internal fun AppState.pickMapImage(use: (String) -> Unit) {
    val c = campaign ?: return
    platform.pickOpenFile("Imagen del mapa", listOf("png", "jpg", "jpeg", "webp")) { path ->
        if (path == null) return@pickOpenFile
        if (runCatching { platform.loadImage(path) }.getOrNull() == null) return@pickOpenFile notify("No se pudo abrir esa imagen")
        runCatching { repo.storeFile(c.id, "imagenes", "${nowMillis()}-${platform.displayName(path)}", platform.readBytes(path)) }
            .onSuccess(use).onFailure { notify("No se pudo copiar la imagen: ${it.message}") }
    }
}

private fun AppState.addMap() = pickMapImage { rel ->
    val m = WorldMap(newId("map"), rel.substringAfterLast('/').substringAfter('-').substringBeforeLast('.').ifBlank { "Mapa" }, rel)
    update { it.copy(maps = it.maps + m) }
    mapId = m.id
}
