package app.odin.ui.combat

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.unit.dp
import app.odin.ui.AppState
import app.odin.ui.kit.*
import kotlinx.coroutines.delay

private class Tool(val id: String, val label: String)
private class ToolGroup(val label: String, val icon: ImageVector, val tools: List<Tool>)
private val GROUPS = listOf(
    ToolGroup("Mover", Icons.Outlined.OpenWith, listOf(Tool("mover", "Mover"))),
    ToolGroup("Medir", Icons.Outlined.Straighten, listOf(Tool("medir", "Distancia"), Tool("area", "Área"), Tool("senalar", "Señalar"))),
    ToolGroup("Construir", Icons.Outlined.Construction, listOf(Tool("cuarto", "Cuarto"), Tool("pared", "Pared"), Tool("puerta", "Puerta"), Tool("ventana", "Ventana"), Tool("terreno", "Terreno"), Tool("zona", "Zona"))),
    ToolGroup("Mapa", Icons.Outlined.Map, listOf(Tool("mapa", "Imagen y modelos"))),
    ToolGroup("Luz y niebla", Icons.Outlined.WbSunny, listOf(Tool("niebla", "Niebla"))),
)

private fun kind(on: Boolean) = if (on) YButtonKind.FILLED else YButtonKind.OUTLINE

/** Herramientas del tablero: primero los grupos, luego las del grupo elegido con sus opciones. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Tools(state: AppState) {
    val ui = state.combatUi
    val group = GROUPS.firstOrNull { g -> g.tools.any { it.id == ui.boardTool } } ?: GROUPS.first()
    val gap = Arrangement.spacedBy(8.dp)
    Column(Modifier.fillMaxWidth(), gap) {
        FlowRow(horizontalArrangement = gap, verticalArrangement = gap) {
            GROUPS.forEach { g -> YButton(g.label, { ui.pickTool(g.tools.first().id) }, icon = g.icon, kind = kind(g === group)) }
            YButton(if (ui.boardOptions.view3d) "Ver en 2D" else "Ver en 3D", { ui.command("press('view')") }, icon = Icons.Outlined.ViewInAr)
            YButton("Deshacer", { ui.command("press('undo')") }, icon = Icons.Outlined.Undo)
            if (state.platform.multiWindow) {
                YButton("Jugadores", { if (ui.boardForPlayers) ui.closePlayersBoard() else ui.boardForPlayers = true }, icon = Icons.Outlined.Visibility, kind = kind(ui.boardForPlayers))
                if (ui.shownImage != null && ui.playersLook) YButton("Dejar de enseñar", { ui.showImage(null) }, icon = Icons.Outlined.Image, kind = YButtonKind.FILLED)
                else YButton("Enseñar imagen", { state.pickImageForPlayers() }, icon = Icons.Outlined.Image)
                if (ui.share != null) YButton("Celulares", { ui.shareOpen = true }, icon = Icons.Outlined.QrCode2)
            }
        }
        if (group.tools.size > 1 || ui.boardTool in WITH_OPTIONS) FlowRow(horizontalArrangement = gap, verticalArrangement = gap, itemVerticalAlignment = Alignment.CenterVertically) {
            if (group.tools.size > 1) group.tools.forEach { t -> YButton(t.label, { ui.pickTool(t.id) }, kind = kind(t.id == ui.boardTool)) }
            if (group.label == "Medir" && ui.boardForPlayers) YButton("Miren aquí", { ui.command("press('pull')") }, icon = Icons.Outlined.Visibility)
            ToolOptions(ui)
        }
    }
}

private val WITH_OPTIONS = setOf("area", "cuarto", "pared", "puerta", "ventana", "terreno", "zona", "niebla", "mapa")

/** Lo que se le puede cambiar a la herramienta elegida. Los valores son los de la página ([CombatUi.boardOptions]). */
@Composable
private fun ToolOptions(ui: CombatUi) {
    val o = ui.boardOptions
    when (ui.boardTool) {
        "area" -> Choice(ui, "shape", o.shape, listOf("esfera" to "Esfera", "cono" to "Cono", "línea" to "Línea", "cubo" to "Cubo"))
        "cuarto", "pared", "puerta", "ventana" -> Choice(ui, "style", o.style, listOf("bloque" to "Levantada", "trazo" to "Trazo sobre el mapa"))
        "terreno" -> Choice(ui, "boxmode", o.boxmode, listOf("poner" to "Poner", "quitar" to "Quitar"))
        "zona" -> {
            Choice(ui, "boxmode", o.boxmode, listOf("poner" to "Poner", "quitar" to "Quitar"))
            if (o.boxmode == "poner") {
                var name by remember { mutableStateOf(o.zonename) }
                YTextField(name, { name = it.take(40); ui.setBoard("zonename", name) }, Modifier.width(220.dp), placeholder = "Nombre, ej. Trampa")
            }
        }
        "niebla" -> {
            Choice(ui, "fogmode", o.fogmode, listOf("revelar" to "Revelar", "tapar" to "Tapar"))
            YButton("Revelar todo", { ui.command("press('fogall')") })
            YButton("Tapar todo", { ui.command("press('fognone')") })
            MapNumber("Ven hasta (casillas)", o.sight.toDouble()) { ui.setBoard("sight", it) }
            YButton(if (o.night) "Es de noche" else "Es de día", { ui.command("press('night')") }, icon = if (o.night) Icons.Outlined.DarkMode else Icons.Outlined.WbSunny)
        }
        "mapa" -> {
            YButton(if (o.map) "Cambiar imagen" else "Cargar imagen", { ui.command("press('file')") }, icon = Icons.Outlined.Image)
            YButton("Traer modelo 3D", { ui.command("press('model')") }, icon = Icons.Outlined.ViewInAr)
            if (o.map) {
                MapNumber("Casillas de ancho", o.width) { ui.setBoard("map-width", it) }
                MapNumber("Recorrer a lo ancho", o.x) { ui.setBoard("map-x", it) }
                MapNumber("Recorrer a lo alto", o.y) { ui.setBoard("map-y", it) }
            }
            YCheckbox(o.grid, { ui.setBoard("grid", it) }, "Cuadrícula")
        }
    }
}

@Composable
private fun Choice(ui: CombatUi, id: String, now: String, options: List<Pair<String, String>>) = Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    options.forEach { (value, label) -> YButton(label, { ui.setBoard(id, value) }, kind = kind(value == now)) }
}

/**
 * Número con decimales. Se aplica con Enter, al salir del campo o al dejar de escribir, nunca a medias: camino a 24 se pasa por 2,
 * y un mapa de 2 casillas amontona a todos en la esquina.
 */
@Composable
private fun MapNumber(label: String, value: Double, onChange: (String) -> Unit) {
    val shown = value.toString().removeSuffix(".0")
    var text by remember { mutableStateOf(shown) }
    var pending by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    fun apply() { if (pending) { pending = false; text.toDoubleOrNull()?.let { onChange(it.toString()) } } }
    // Al salir queda lo que aceptó el mapa.
    LaunchedEffect(shown, focused) { if (!focused) { apply(); text = shown } }
    LaunchedEffect(text) { delay(900); apply() }
    YTextField(text, { t -> text = t.replace(',', '.').filter { it.isDigit() || it == '.' || it == '-' }.take(7); pending = true },
        Modifier.width(150.dp).onFocusChanged { focused = it.hasFocus }.onPreviewKeyEvent { (it.key == Key.Enter && it.type == KeyEventType.KeyDown).also { enter -> if (enter) apply() } }, label = label)
}
