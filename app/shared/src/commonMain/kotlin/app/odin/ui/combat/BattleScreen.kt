package app.odin.ui.combat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.combat.*
import app.odin.core.effectiveHp
import app.odin.ui.AppState
import app.odin.ui.kit.*
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/** Lo que se acomoda en la pantalla de batalla. [icon] es lo único que queda a la vista al plegarlo. */
@Serializable
enum class BattlePanel(val label: String, val icon: ImageVector) {
    PEOPLE("Personajes", Icons.Outlined.Groups), TURNS("Turnos", Icons.Outlined.TableRows), SHEET("Hoja", Icons.Outlined.Description),
    TOOLS("Herramientas", Icons.Outlined.Construction), MAP("Mapa", Icons.Outlined.Map),
}

@Serializable
enum class PanelMode { OPEN, FOLDED, OUT }

/** Quien dibuja el mapa; solo hay en computadora. [commands] son órdenes de la app para la página. */
interface BoardHost {
    @Composable fun Map(combatId: String, covered: Boolean, commands: Flow<String>, modifier: Modifier)
}

internal fun AppState.panelMode(p: BattlePanel): PanelMode =
    (settings.battlePanels[p] ?: PanelMode.OPEN).let { if (it == PanelMode.OUT && !platform.multiWindow) PanelMode.OPEN else it }

fun AppState.setPanel(p: BattlePanel, m: PanelMode) = changeAppSettings(settings.copy(battlePanels = settings.battlePanels + (p to m)))

private fun battle(state: AppState, c: Campaign): Combat? = c.combats.firstOrNull { it.id == state.combatUi.boardId }

/** La batalla completa dentro de la app: el mapa al centro y los paneles alrededor. Lo que se saca a una ventana deja su lugar al mapa. */
@Composable
fun BattleScreen(state: AppState, c: Campaign) {
    val cb = battle(state, c) ?: return
    val gap = Arrangement.spacedBy(8.dp)
    Column(Modifier.fillMaxSize(), verticalArrangement = gap) {
        Dock(state, BattlePanel.TURNS, Modifier.fillMaxWidth()) { TurnStrip(state, c, cb) }
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = gap) {
            Side(state, BattlePanel.PEOPLE, 250, grow = 1) { People(state, c, cb, full = false) }
            if (state.panelMode(BattlePanel.MAP) == PanelMode.OUT) Column(Modifier.weight(1f).fillMaxHeight(), Arrangement.Center, Alignment.CenterHorizontally) {
                YText("El mapa está en su propia ventana.", color = Yg.c.muted)
                Spacer(Modifier.height(8.dp))
                YButton("Regresar el mapa aquí", { state.setPanel(BattlePanel.MAP, PanelMode.OPEN) })
            } else Box(Modifier.weight(1f).fillMaxHeight().border(1.dp, Yg.c.line, YShape)) { BattleMap(state, cb) }
            Side(state, BattlePanel.SHEET, 310, grow = -1) { Sheet(state, c, cb, full = false) }
        }
        Dock(state, BattlePanel.TOOLS, Modifier.fillMaxWidth()) { Tools(state) }
    }
    if (state.combatUi.adding) AddCombatantsDialog(state, c) { state.combatUi.adding = false }
}

/** Un panel sacado a su ventana. Ahí hay espacio, así que enseña más que dentro de la app. */
@Composable
fun BattlePanelWindow(state: AppState, p: BattlePanel) {
    val c = state.campaign ?: return
    val cb = battle(state, c) ?: return
    YgTheme(state.settings, c.theme) {
        Column(Modifier.fillMaxSize().ygBackground(Yg.c.bg).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (p) {
                BattlePanel.PEOPLE -> People(state, c, cb, full = true)
                BattlePanel.TURNS -> Column(Modifier.verticalScroll(rememberScrollState())) { CombatInBlock(state, c, cb) }
                BattlePanel.SHEET -> Sheet(state, c, cb, full = true)
                BattlePanel.TOOLS -> Tools(state)
                BattlePanel.MAP -> BattleMap(state, cb)
            }
        }
    }
}

@Composable
private fun BattleMap(state: AppState, cb: Combat) {
    val host = state.platform.board() ?: return YText("El mapa solo se puede abrir en la computadora.", Modifier.padding(16.dp), color = Yg.c.muted)
    var area by remember { mutableStateOf(Rect.Zero) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { area = it.boundsInWindow() }) {
        host.Map(cb.id, FloatingLayers.covers(area), state.combatUi.boardCommands, Modifier.fillMaxSize())
    }
}

/** Panel de un lado, con un borde para estirarlo: el mapa ocupa lo que sobra. [grow]: hacia dónde crece (1 derecha, -1 izquierda). */
@Composable
private fun Side(state: AppState, p: BattlePanel, default: Int, grow: Int, content: @Composable () -> Unit) {
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    var width by remember { mutableStateOf((state.settings.battleSizes[p] ?: default).toFloat()) }
    val open = state.panelMode(p) == PanelMode.OPEN
    val grip: @Composable () -> Unit = {
        // Ancho de sobra para atinarle con el mouse; la línea es lo que se ve.
        Box(
            Modifier.width(10.dp).fillMaxHeight().pointerHoverIcon(PointerIcon.Hand).draggable(
                rememberDraggableState { width = (width + grow * it / density).coerceIn(200f, 640f) }, Orientation.Horizontal,
                onDragStopped = { state.changeAppSettings(state.settings.copy(battleSizes = state.settings.battleSizes + (p to width.toInt()))) },
            ), Alignment.Center,
        ) { Box(Modifier.width(3.dp).height(48.dp).background(Yg.c.muted, YShape)) }
    }
    Row(Modifier.fillMaxHeight()) {
        if (open && grow < 0) grip()
        Dock(state, p, Modifier.width(width.dp).fillMaxHeight(), content)
        if (open && grow > 0) grip()
    }
}

/** Marco de un panel dentro de la app: abierto, plegado a una tira con su ícono, o nada si está en su ventana. */
@Composable
private fun Dock(state: AppState, p: BattlePanel, modifier: Modifier, content: @Composable () -> Unit) {
    val row = p == BattlePanel.TURNS || p == BattlePanel.TOOLS
    val frame = Modifier.background(Yg.c.surface, YShape).border(1.dp, Yg.c.line, YShape).padding(8.dp)
    when (state.panelMode(p)) {
        PanelMode.OUT -> YIconButton(p.icon, "Regresar ${p.label} a la app", { state.setPanel(p, PanelMode.OPEN) })
        PanelMode.FOLDED -> YIconButton(p.icon, "Desplegar ${p.label}", { state.setPanel(p, PanelMode.OPEN) })
        PanelMode.OPEN -> if (row) Row(modifier.then(frame), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { content() }
            PanelButtons(state, p)
        } else Column(modifier.then(frame), Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                YText(p.label.uppercase(), Modifier.weight(1f), style = Yg.type.label, color = Yg.c.accent, maxLines = 1)
                PanelButtons(state, p)
            }
            content()
        }
    }
}

@Composable
private fun PanelButtons(state: AppState, p: BattlePanel) = Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    YIconButton(Icons.Outlined.ExpandLess, "Plegar ${p.label}", { state.setPanel(p, PanelMode.FOLDED) })
    if (state.platform.multiWindow) YIconButton(Icons.AutoMirrored.Outlined.OpenInNew, "Sacar ${p.label} a una ventana", { state.setPanel(p, PanelMode.OUT) })
}

@Composable
private fun TurnStrip(state: AppState, c: Campaign, cb: Combat) {
    val ui = state.combatUi
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        YButton("Volver", { ui.battleShown = false })
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
            cb.turns().forEach { turn ->
                val who = turn.first()
                YButton(if (turn.size > 1) "${who.name} ×${turn.size}" else who.name, { ui.inspectId = who.id }, kind = if (who.turnKey == cb.turn) YButtonKind.FILLED else YButtonKind.OUTLINE)
            }
        }
        if (cb.status == CombatStatus.ACTIVE) {
            YText("Ronda ${cb.round}", style = Yg.type.label, color = Yg.c.muted, maxLines = 1)
            YButton("Siguiente turno", { ui.turn(1) }, kind = YButtonKind.FILLED)
        } else if (cb.combatants.isNotEmpty()) YButton(if (cb.status == CombatStatus.PAUSED) "Continuar" else "Empezar", { ui.start() }, kind = YButtonKind.FILLED)
    }
}

@Composable
private fun People(state: AppState, c: Campaign, cb: Combat, full: Boolean) {
    val ui = state.combatUi
    var query by remember { mutableStateOf("") }
    val inside = cb.combatants.mapTo(HashSet()) { it.entryId }
    val options = remember(c.entries, query, inside) { fighterOptions(c, query) { true }.sortedBy { it.category != Category.PLAYER } }
    Column(Modifier.fillMaxSize(), Arrangement.spacedBy(8.dp)) {
        if (cb.combatants.isEmpty()) YText("1. Toca a quienes van a pelear.\n2. Abre «Mapa» y carga una imagen, o levanta cuartos con «Construir».\n3. Pulsa «Empezar».", style = Yg.type.small, color = Yg.c.muted)
        YTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = "Buscar personaje o criatura")
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(options, key = { it.id }) { e ->
                val here = e.id in inside
                Column(
                    Modifier.fillMaxWidth().border(1.dp, if (here) Yg.c.accent else Yg.c.line, YShape).clickable(role = Role.Button) {
                        // Un personaje pelea una sola vez; si ya está, se abre su hoja.
                        if (here && e.category == Category.PLAYER) ui.inspectId = cb.combatants.first { it.entryId == e.id }.id else ui.add(e, 1, false)
                    }.padding(8.dp),
                ) {
                    YText(e.name, maxLines = 1)
                    YText(if (here) "En la pelea" else if (e.category == Category.PLAYER) "Grupo" else e.category.singular, style = Yg.type.small, color = if (here) Yg.c.accent else Yg.c.muted)
                    if (full) e.stats?.let { s ->
                        YText("CA ${s.armorClass} · PG ${s.effectiveHp()}/${s.hitPoints} · ${s.speed} ${s.level}", style = Yg.type.small, color = Yg.c.muted)
                        if (s.attacks.isNotEmpty()) YText(s.attacks.joinToString(" · ") { it.name }, style = Yg.type.small, color = Yg.c.muted)
                        if (s.conditions.isNotEmpty()) YText(s.conditions.joinToString(", "), style = Yg.type.small, color = Yg.c.danger)
                    }
                }
            }
        }
    }
}

@Composable
private fun Sheet(state: AppState, c: Campaign, cb: Combat, full: Boolean) {
    val who = cb.combatants.firstOrNull { it.id == state.combatUi.inspectId } ?: cb.combatants.firstOrNull { it.turnKey == cb.turn }
        ?: return YText("Toca una ficha del mapa para ver su hoja.", color = Yg.c.muted)
    val player = state.entry(who.entryId)?.takeIf { full && it.category == Category.PLAYER }
    if (player != null) return app.odin.ui.PlayerSheetScreen(state, c, player)
    val s = c.statsOf(who)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
        CombatantLine(state, c, who, active = who.turnKey == cb.turn, open = true) {}
        if (full && s != null) YText(listOf(s.size, s.speed, s.level).filter { it.isNotBlank() }.joinToString(" · "), style = Yg.type.small, color = Yg.c.muted)
        CombatantActions(state, c, who)
        if (full && !s?.traits.isNullOrBlank()) YText(s!!.traits)
        if (full && who.note.isNotBlank()) YText(who.note, color = Yg.c.muted)
    }
}

private class Tool(val id: String, val label: String)
private class ToolGroup(val label: String, val icon: ImageVector, val tools: List<Tool>)
private val GROUPS = listOf(
    ToolGroup("Mover", Icons.Outlined.OpenWith, listOf(Tool("mover", "Mover"))),
    ToolGroup("Medir", Icons.Outlined.Straighten, listOf(Tool("medir", "Distancia"), Tool("area", "Área"), Tool("senalar", "Señalar"))),
    ToolGroup("Construir", Icons.Outlined.Construction, listOf(Tool("cuarto", "Cuarto"), Tool("pared", "Pared"), Tool("puerta", "Puerta"), Tool("ventana", "Ventana"), Tool("terreno", "Terreno"), Tool("zona", "Zona"))),
    ToolGroup("Mapa", Icons.Outlined.Map, listOf(Tool("mapa", "Imagen y modelos"))),
    ToolGroup("Luz y niebla", Icons.Outlined.WbSunny, listOf(Tool("niebla", "Niebla"))),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Tools(state: AppState) {
    val ui = state.combatUi
    val group = GROUPS.first { g -> g.tools.any { it.id == ui.boardTool } }
    fun use(t: Tool) { ui.boardTool = t.id; ui.command("pick('${t.id}')") }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GROUPS.forEach { g -> YButton(g.label, { use(g.tools.first()) }, icon = g.icon, kind = if (g === group) YButtonKind.FILLED else YButtonKind.OUTLINE) }
            YButton("2D / 3D", { ui.command("press('view')") }, icon = Icons.Outlined.ViewInAr)
            YButton("Deshacer", { ui.command("press('undo')") }, icon = Icons.Outlined.Undo)
            if (state.platform.multiWindow) YButton("Jugadores", { ui.boardForPlayers = !ui.boardForPlayers }, icon = Icons.Outlined.Visibility, kind = if (ui.boardForPlayers) YButtonKind.FILLED else YButtonKind.OUTLINE)
        }
        if (group.tools.size > 1 || group.label == "Luz y niebla") FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            group.tools.forEach { t -> YButton(t.label, { use(t) }, kind = if (t.id == ui.boardTool) YButtonKind.FILLED else YButtonKind.OUTLINE) }
            if (group.label == "Luz y niebla") YButton("Día / noche", { ui.command("press('night')") })
            if (group.label == "Medir" && ui.boardForPlayers) YButton("Miren aquí", { ui.command("press('pull')") })
        }
    }
}
