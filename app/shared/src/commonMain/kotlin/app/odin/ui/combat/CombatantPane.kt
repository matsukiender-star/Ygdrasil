@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui.combat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.SrdCreatures
import app.odin.core.combat.CombatOps
import app.odin.core.combat.statsOf
import app.odin.core.system.rules
import app.odin.core.toggleCondition
import app.odin.ui.*
import app.odin.ui.kit.*

/** La hoja del que tiene el turno, o del que se tocó en la lista. */
@Composable
fun CombatantPane(state: AppState, c: Campaign) {
    val ui = state.combatUi
    val colors = Yg.c
    val cb = ui.current(c)
    val who = cb?.combatants?.firstOrNull { it.id == ui.inspectId } ?: cb?.combatants?.firstOrNull { cb.turn != null && it.turnKey == cb.turn }
    Column(Modifier.fillMaxSize().background(colors.surface).verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (who == null) return@Column YText("Toca a alguien de la lista para ver su hoja.", color = colors.muted)
        val stats = c.statsOf(who)
        YText(who.name, style = Yg.type.title)
        YCheckbox(who.reactionUsed, { on -> ui.changeOne(who) { it.copy(reactionUsed = on) } }, "Ya usó su reacción")
        YCheckbox(who.hidden, { on -> ui.changeOne(who) { it.copy(hidden = on) } }, "Oculto para los jugadores")
        if (stats != null) {
            YTextField(who.concentration, { v -> ui.changeOne(who, "conc") { it.copy(concentration = v) } }, Modifier.fillMaxWidth(), label = "Concentración", placeholder = "Conjuro que mantiene")
            YText("ACCIONES LEGENDARIAS", style = Yg.type.small, color = colors.muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberStepper("Por ronda", who.legendaryMax, 0, 9) { n -> ui.changeOne(who) { it.copy(legendaryMax = n, legendaryUsed = it.legendaryUsed.coerceAtMost(n)) } }
                if (who.legendaryMax > 0) NumberStepper("Usadas", who.legendaryUsed, 0, who.legendaryMax) { n -> ui.changeOne(who) { it.copy(legendaryUsed = n) } }
            }
            YText("ESTADOS", style = Yg.type.small, color = colors.muted)
            FlowRow {
                c.rules.combate.estados.forEach { s ->
                    val on = s.nombre in stats.conditions
                    Seal(s.nombre, if (on) colors.danger else colors.muted, selected = on) { ui.changeStats(who) { it.toggleCondition(s.nombre) } }
                }
            }
            YDivider()
            // Ficha prestada solo para dibujar y tirar: nada de aquí la guarda.
            val sheet = Entry(who.id, Category.CREATURE, who.name, stats = stats)
            AttacksRead(state, sheet, stats)
            TraitsRead(stats)
            AbilitiesRead(state, sheet, stats)
        }
        YTextField(who.note, { v -> ui.changeOne(who, "note") { it.copy(note = v) } }, Modifier.fillMaxWidth(), label = "Nota", singleLine = false)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.entry(who.entryId) != null) YButton("Ver ficha", { state.openEntryId = who.entryId })
            YButton("Sacar del combate", { ui.mark(who, false); ui.inspectId = null; ui.change { CombatOps.remove(it, who.id) } })
        }
    }
}

/** Agregar gente: fichas de la campaña, criaturas del SRD o alguien hecho al momento. */
@Composable
internal fun AddCombatantsDialog(state: AppState, c: Campaign, onDismiss: () -> Unit) {
    val ui = state.combatUi
    val colors = Yg.c
    var query by remember { mutableStateOf("") }
    var count by remember { mutableStateOf(1) }
    var grouped by remember { mutableStateOf(false) }
    var hp by remember { mutableStateOf(10) }
    var ac by remember { mutableStateOf(10) }
    val inside = ui.current(c)?.combatants.orEmpty()
    val options = remember(c.entries, query, inside) {
        val own = c.entries.filter { e ->
            !e.archived && when (e.category) {
                Category.PLAYER -> inside.none { it.entryId == e.id }
                Category.CHARACTER, Category.CREATURE -> true
                else -> false
            }
        }
        val names = own.mapTo(HashSet()) { it.name.lowercase() }
        // Las del SRD no se guardan como ficha: el combate se queda con su copia. El id fijo sirve para numerarlas.
        val srd = SrdCreatures.all.filter { it.name.lowercase() !in names }.map { it.toEntry(0).copy(id = "srd:${it.name}") }
        (own + srd).filter { it.name.contains(query.trim(), ignoreCase = true) }
    }
    YDialog("Agregar al combate", onDismiss, actions = { YButton("Listo", onDismiss, kind = YButtonKind.FILLED) }) {
        YTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = "Buscar o escribir un nombre nuevo")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            NumberStepper("Cantidad", count, 1, 20) { count = it }
            if (count > 1) YCheckbox(grouped, { grouped = it }, "En grupo: un solo turno para todos")
        }
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(options, key = { it.id }) { e ->
                Row(
                    Modifier.fillMaxWidth().border(1.dp, colors.line, YShape).clickable(role = Role.Button) {
                        ui.add(e, count, grouped)
                        state.notify(if (count > 1 && e.category != Category.PLAYER) "$count × ${e.name} al combate" else "${e.name} al combate")
                    }.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    YText(e.name, Modifier.weight(1f), maxLines = 1)
                    YText(if (e.id.startsWith("srd:")) "SRD" else e.category.singular, style = Yg.type.small, color = colors.muted)
                    e.stats?.let { YText("${termShort("ac")} ${it.armorClass} · ${termShort("hp")} ${it.hitPoints}", style = Yg.type.small, color = colors.muted) }
                }
            }
        }
        if (query.isNotBlank() && options.none { it.name.equals(query.trim(), true) }) {
            YDivider()
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.Bottom) {
                NumberBox(termShort("hp"), hp) { hp = it }
                NumberBox(termShort("ac"), ac, maxDigits = 2) { ac = it }
                YButton("Agregar a \"${query.trim()}\" sin ficha", { ui.change { CombatOps.addQuick(it, query.trim(), hp, ac) }; query = "" })
            }
        }
    }
}
