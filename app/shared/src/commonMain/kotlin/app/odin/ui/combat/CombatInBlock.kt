@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui.combat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.combat.*
import app.odin.core.effectiveHp
import app.odin.ui.AppState
import app.odin.ui.HpBar
import app.odin.ui.HpDialog
import app.odin.ui.NumberBox
import app.odin.ui.kit.*
import app.odin.ui.termShort

/** La pelea de un bloque Encuentro, jugada ahí mismo: controles, un renglón por turno y el daño en área. */
@Composable
fun CombatInBlock(state: AppState, c: Campaign, cb: Combat) {
    val ui = state.combatUi
    // Dos encuentros pueden tener su pelea a medias; solo una está abierta.
    if (ui.current(c)?.id != cb.id) return FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        YText(cb.status.label + if (cb.round > 0) " · ronda ${cb.round}" else "", color = Yg.c.muted)
        YButton("Abrir combate", { ui.open(cb.id) }, kind = YButtonKind.FILLED)
    }
    val turns = cb.turns()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        YDivider()
        key(cb.id) { Controls(state, c, cb) }
        if (ui.selecting) { AreaBar(ui, cb.combatants.count { it.id in ui.marked }); YDivider() }
        if (turns.isEmpty()) YText("No hay nadie. Agrega criaturas o personajes.", color = Yg.c.muted)
        turns.forEach { turn -> key(turn.first().turnKey) { TurnRow(state, c, cb, turns, turn) } }
    }
    if (ui.adding) AddCombatantsDialog(state, c) { ui.adding = false }
}

@Composable
private fun Controls(state: AppState, c: Campaign, cb: Combat) {
    val ui = state.combatUi
    var deleting by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val paused = if (cb.status == CombatStatus.PAUSED) " · EN PAUSA" else ""
            YText(if (cb.round > 0) "RONDA ${cb.round}$paused" else cb.status.label.uppercase(), Modifier.weight(1f), style = Yg.type.heading, color = Yg.c.accent, maxLines = 1)
            Box {
                YIconButton(Icons.Outlined.MoreVert, "Más opciones del combate", { more = true })
                // Lo de una vez cada tanto vive aquí, para que a la vista quede solo lo de cada turno.
                YMenu(more, { more = false }) {
                    fun item(f: () -> Unit) = { more = false; f() }
                    if (cb.status == CombatStatus.ACTIVE) YMenuItem("Pausar", item { ui.change(f = CombatOps::pause) })
                    if (cb.status != CombatStatus.FINISHED) {
                        if (state.platform.multiWindow) YMenuItem("Abrir la batalla en el mapa", item { ui.open(cb.id); ui.openBattle() })
                        if (state.platform.multiWindow && ui.boardId == cb.id) YMenuItem(if (ui.boardForPlayers) "Cerrar tablero de jugadores" else "Tablero de batalla para jugadores", item { if (ui.boardForPlayers) ui.closePlayersBoard() else ui.boardForPlayers = true })
                        if (state.platform.multiWindow) YMenuItem(if (ui.playersWindow) "Cerrar pantalla de jugadores" else "Pantalla de jugadores", item { if (ui.playersWindow) ui.closePlayers() else ui.playersWindow = true })
                        if (ui.share != null) YMenuItem("Hojas en el celular", item { ui.shareOpen = true })
                        if (state.platform.multiWindow) YMenuItem(if (ui.turnsWindow) "Cerrar ventana de turnos" else "Turnos en otra ventana", item { ui.turnsWindow = !ui.turnsWindow })
                        if (cb.combatants.none { it.lair }) YTooltip("El lugar también pelea: agrega un turno en iniciativa 20 para lo que hace la guarida del jefe (derrumbes, niebla, lava…)") {
                            YMenuItem("Turno de guarida", item { ui.change(f = CombatOps::addLair) })
                        }
                    }
                    YMenuItem("Borrar combate", item { deleting = true }, icon = Icons.Outlined.Delete)
                }
            }
        }
        when (cb.status) {
            CombatStatus.PREPARING -> YText("Anota la iniciativa de los jugadores, tira la de las criaturas y pica Empezar.", style = Yg.type.small, color = Yg.c.muted)
            CombatStatus.ACTIVE -> {
                // De un grupo, el primero que sigue en pie.
                fun nameOf(turn: String?) = cb.combatants.filter { it.turnKey == turn }.let { t -> t.firstOrNull { it.stats == null || it.stats.effectiveHp() > 0 } ?: t.firstOrNull() }?.name.orEmpty()
                YText("Le toca a ${nameOf(cb.turn)} · sigue ${nameOf(CombatOps.nextTurn(cb, CombatOps.deadIn(c, cb)).turn)}", style = Yg.type.label)
            }
            else -> {}
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (cb.status) {
                CombatStatus.PREPARING -> {
                    YButton("Empezar", { ui.start() }, kind = YButtonKind.FILLED, enabled = cb.combatants.isNotEmpty())
                    // Los jugadores suelen tirar su propio dado: aquí solo tiran las criaturas.
                    YButton("Tirar por las criaturas", { ui.change { CombatOps.rollMissing(c, it, skipPlayers = true) } })
                }
                CombatStatus.ACTIVE -> {
                    YButton("Siguiente turno", { ui.turn(1) }, kind = YButtonKind.FILLED)
                    YButton("Turno anterior", { ui.turn(-1) })
                    YButton("Terminar", { ui.askToFinish(c, cb) })
                }
                CombatStatus.PAUSED -> {
                    YButton("Continuar", { ui.start() }, kind = YButtonKind.FILLED)
                    YButton("Terminar", { ui.askToFinish(c, cb) })
                }
                CombatStatus.FINISHED -> {}
            }
            if (cb.status != CombatStatus.FINISHED) {
                YButton("Agregar", { ui.adding = true }, icon = Icons.Outlined.Add)
                if (cb.status != CombatStatus.PREPARING) YTooltip("Bola de fuego o cura en grupo: marca a varios y aplica una sola vez") {
                    YButton("Varios a la vez", { ui.select(!ui.selecting) }, kind = if (ui.selecting) YButtonKind.FILLED else YButtonKind.OUTLINE)
                }
            }
        }
    }
    if (ui.rewardingId == cb.id) RewardDialog(ui, c, cb)
    if (deleting) YDialog("Borrar combate", { deleting = false }, actions = {
        YButton("Cancelar", { deleting = false })
        YButton("Borrar", { deleting = false; ui.delete(cb.id) }, kind = YButtonKind.DANGER)
    }) { YText("Se borra \"${cb.name}\". El bloque de la página se queda y se puede deshacer con Ctrl+Z.") }
}

/** Al terminar: los PX de los caídos, que se pueden cambiar, y quién ya sube de nivel con su parte. */
@Composable
private fun RewardDialog(ui: CombatUi, c: Campaign, cb: Combat) {
    val party = Rewards.party(c, cb)
    val xp = termShort("xp")
    var total by remember { mutableStateOf(Rewards.earned(cb)) }
    val each = total / party.size.coerceAtLeast(1)
    YDialog("Terminar combate", { ui.rewardingId = null }, actions = {
        YButton("Terminar sin $xp", { ui.finish(cb) })
        YButton("Repartir y terminar", { ui.finish(cb, total) }, kind = YButtonKind.FILLED, enabled = each > 0)
    }) {
        NumberBox("$xp en total", total, Modifier.width(120.dp), maxDigits = 6) { total = it }
        YText("Cayeron: ${Rewards.fallen(cb).joinToString(", ") { it.name }}. Si alguno era aliado, resta sus $xp.", style = Yg.type.small, color = Yg.c.muted)
        YText("$each $xp para cada quien: ${party.joinToString(", ") { it.name }}.")
        Rewards.levelUps(party, each).forEach { (name, level) -> YText("$name ya alcanza el nivel $level.", style = Yg.type.label, color = Yg.c.accent) }
    }
}

/** Un turno: una sola criatura o todo un grupo de esbirros con su encabezado. */
@Composable
private fun TurnRow(state: AppState, c: Campaign, cb: Combat, turns: List<List<Combatant>>, turn: List<Combatant>) {
    val ui = state.combatUi
    val colors = Yg.c
    val first = turn.first()
    val active = first.turnKey == cb.turn
    val i = turns.indexOf(turn)
    fun open(who: Combatant) = ui.inspectId?.let { it == who.id } ?: (active && who.id == first.id)
    val view = remember { BringIntoViewRequester() }
    LaunchedEffect(active) { if (active) view.bringIntoView() }
    fun ties(j: Int) = first.initiative != null && turns.getOrNull(j)?.first()?.initiative == first.initiative
    Row(
        Modifier.fillMaxWidth().bringIntoViewRequester(view).background(if (active) colors.accent.copy(alpha = 0.12f) else colors.bg, YShape)
            .border(if (active) 2.dp else 1.dp, if (active) colors.accent else colors.line, YShape).padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = if (turn.size > 1 || open(first)) Alignment.Top else Alignment.CenterVertically,
    ) {
        CommitField(first.initiative?.toString().orEmpty(), "Inic.", "Iniciativa de ${first.name}", Modifier.width(58.dp)) { t ->
            t.toIntOrNull()?.takeIf { it in -20..99 }?.let { v -> ui.change { CombatOps.setInitiative(it, first.id, v) } }
        }
        if (ties(i - 1) || ties(i + 1)) Column {
            if (ties(i - 1)) YIconButton(Icons.Outlined.ArrowUpward, "Va antes en el empate", { ui.change { CombatOps.moveTie(it, first.id, up = true) } })
            if (ties(i + 1)) YIconButton(Icons.Outlined.ArrowDownward, "Va después en el empate", { ui.change { CombatOps.moveTie(it, first.id, up = false) } })
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            turn.forEach { who ->
                key(who.id) {
                    CombatantLine(state, c, who, active, open(who)) { ui.inspectId = if (open(who)) "" else who.id }
                    if (open(who)) CombatantActions(state, c, who)
                }
            }
        }
    }
}

@Composable
internal fun CombatantLine(state: AppState, c: Campaign, who: Combatant, active: Boolean, open: Boolean, onToggle: () -> Unit) {
    val ui = state.combatUi
    val colors = Yg.c
    val stats = c.statsOf(who)
    var hpOpen by remember { mutableStateOf(false) }
    var changing by remember { mutableStateOf(false) }
    val health = stats?.health()
    val pj = c.entries.firstOrNull { it.id == who.entryId && who.stats == null }?.player
    val nameAndMarks: @Composable RowScope.() -> Unit = {
        if (stats != null && ui.selecting) Box(Modifier.semantics { contentDescription = "Marcar a ${who.name}" }) { YCheckbox(who.id in ui.marked, { ui.mark(who, it) }, "") }
        Column(
            Modifier.weight(1f).clickable(role = Role.Button, onClick = onToggle),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                YText(who.name, style = Yg.type.heading, color = if (health == Health.DOWN) colors.muted else colors.text, maxLines = 1)
                YIcon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, if (open) "Cerrar sus acciones" else "Ver sus acciones", tint = colors.muted, size = 18.dp)
                if (who.hidden) YIcon(Icons.Outlined.VisibilityOff, "Oculto para los jugadores", tint = colors.muted, size = 16.dp)
            }
            if (stats != null) HpBar(stats, Modifier.widthIn(max = 260.dp).padding(vertical = 2.dp), height = 6.dp)
            val marks = listOfNotNull(
                if (pj?.deathSaves?.isDead == true) "Muerto" else health?.takeIf { it != Health.HEALTHY }?.label,
                who.concentration.takeIf { it.isNotEmpty() }?.let { "Concentración: $it" },
                "Reacción usada".takeIf { who.reactionUsed },
                "Legendarias ${who.legendaryMax - who.legendaryUsed}/${who.legendaryMax}".takeIf { who.legendaryMax > 0 },
            ) + stats?.conditions.orEmpty().map { s -> who.timers[s]?.let { "$s ($it)" } ?: s }
            if (marks.isNotEmpty()) YText(marks.joinToString(" · "), style = Yg.type.small, color = if (health == Health.HEALTHY) colors.muted else colors.danger, maxLines = 2)
            else if (active && who.lair) YText("Acciones de guarida", style = Yg.type.small, color = colors.muted)
        }
    }
    val numbers: @Composable RowScope.() -> Unit = {
        if (stats != null) {
            val attack = ui.rolledAttack
            val reached = attack != null && attack >= stats.armorClass
            YText("${termShort("ac")} ${stats.armorClass}" + if (reached) " · le da" else "", style = Yg.type.small, color = if (reached) colors.accent else colors.muted, maxLines = 1)
            YTooltip("Daño, cura, temporales y estados") {
                YText(
                    "${stats.effectiveHp()}/${stats.hitPoints}" + if (stats.tempHp > 0) " +${stats.tempHp}" else "",
                    Modifier.widthIn(min = 64.dp).border(1.dp, if (health == Health.HEALTHY) colors.line else colors.danger, YShape)
                        .clickable(role = Role.Button) { changing = true }.padding(horizontal = 8.dp, vertical = 6.dp),
                    style = Yg.type.label, color = if (health == Health.HEALTHY) colors.text else colors.danger, maxLines = 1,
                )
            }
            // Con daño recién tirado, un clic se lo pasa a quien toque; la calculadora sigue en los PG.
            val damage = ui.rolledDamage
            if (damage != null && !ui.selecting && !ui.tookRoll(who)) {
                YButton("−$damage", { ui.applyRolled(who, damage) }, Modifier.semantics { contentDescription = "Aplicar $damage de daño a ${who.name}" }, kind = YButtonKind.DANGER)
                if (damage > 1) YTooltip("La mitad: resistencia o salvación") {
                    YButton("½", { ui.applyRolled(who, damage / 2) }, Modifier.semantics { contentDescription = "Aplicar la mitad del daño a ${who.name}" })
                }
            } else YButton("Daño / Cura", { changing = true }, Modifier.semantics { contentDescription = "Cambiar PG de ${who.name}" })
        }
    }
    // Con letra muy grande o ventana angosta el nombre no cabe junto a los PG: van en dos renglones.
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val line = Modifier.fillMaxWidth()
        val gap = Arrangement.spacedBy(8.dp)
        if (maxWidth >= 420.dp) Row(line, gap, Alignment.CenterVertically) { nameAndMarks(); numbers() }
        else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(line, gap, Alignment.CenterVertically) { nameAndMarks() }
            if (stats != null) Row(line, gap, Alignment.CenterVertically) { numbers() }
        }
    }
    if (changing && stats != null) ChangeHpDialog(who.name, stats, { changing = false }, { changing = false; hpOpen = true }) { ui.applyText(who, it) }
    if (hpOpen && stats != null) HpDialog(who.name, stats, pj, onSave = { next, saves -> ui.changeStats(who, saves) { next } }, onDismiss = { hpOpen = false })
}

/** Lo de cada golpe: una cantidad y Daño, Mitad o Curar, que se aplican al momento. Enter es daño. */
@Composable
private fun ChangeHpDialog(name: String, stats: app.odin.core.StatBlock, onDismiss: () -> Unit, onMore: () -> Unit, apply: (String) -> Unit) {
    var amount by remember { mutableStateOf("") }
    val n = amount.toIntOrNull() ?: 0
    val focus = remember { FocusRequester() }
    fun go(text: String) { apply(text); onDismiss() }
    YDialog(name, onDismiss, actions = { YButton("Temporales y estados", onMore); YButton("Cancelar", onDismiss) }) {
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } } // aquí dentro: afuera la casilla aún no existe
        YText("${stats.effectiveHp()}/${stats.hitPoints} ${termShort("hp")}", style = Yg.type.heading)
        HpBar(stats)
        YTextField(
            amount, { t -> amount = t.filter(Char::isDigit).take(4) },
            Modifier.width(140.dp).focusRequester(focus).onPreviewKeyEvent { ev ->
                (ev.type == KeyEventType.KeyDown && (ev.key == Key.Enter || ev.key == Key.NumPadEnter)).also { if (it && n > 0) go("-$n") }
            },
            label = "Cantidad",
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            YButton("Daño", { go("-$n") }, kind = YButtonKind.DANGER, enabled = n > 0)
            YButton("Mitad", { go("-${n / 2}") }, enabled = n > 1)
            YButton("Curar", { go("+$n") }, kind = YButtonKind.FILLED, enabled = n > 0)
        }
    }
}

/** Casilla que se aplica con Enter o al salir de ella, no en cada tecla (así "15" no pasa primero por "1"). */
@Composable
private fun CommitField(value: String, hint: String, description: String, modifier: Modifier, onCommit: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    fun commit() {
        val t = text.trim()
        text = value
        if (t.isNotEmpty() && t != value) onCommit(t)
    }
    YTextField(
        text, { text = it.take(5) },
        modifier.semantics { contentDescription = description }.onFocusChanged { if (!it.hasFocus) commit() }.onPreviewKeyEvent { ev ->
            (ev.type == KeyEventType.KeyDown && (ev.key == Key.Enter || ev.key == Key.NumPadEnter)).also { if (it) commit() }
        },
        placeholder = hint,
    )
}

/** Daño o curación a todos los marcados: para bolas de fuego y curas en grupo. */
@Composable
private fun AreaBar(ui: CombatUi, count: Int) {
    val rolled = ui.rolledDamage ?: 0
    var amount by remember(rolled) { mutableStateOf(rolled) }
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        YText(if (count == 0) "Marca a quiénes" else "$count ${if (count == 1) "marcado" else "marcados"}", style = Yg.type.label)
        NumberBox(null, amount) { amount = it }
        YButton("Daño", { ui.damage(amount, half = false) }, kind = YButtonKind.DANGER, enabled = count > 0 && amount > 0)
        YButton("Mitad de daño", { ui.damage(amount, half = true) }, enabled = count > 0 && amount > 1)
        YButton("Curar", { ui.heal(amount) }, enabled = count > 0 && amount > 0)
        YButton("Listo", { ui.select(false) })
    }
}
