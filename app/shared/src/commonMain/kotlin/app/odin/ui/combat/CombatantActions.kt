@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui.combat

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import app.odin.core.combat.Combatant
import app.odin.core.combat.statsOf
import app.odin.core.system.rules
import app.odin.core.toggleCondition
import app.odin.ui.*
import app.odin.ui.kit.*

private enum class Section(val label: String) { STATES("Estados"), TRAITS("Rasgos"), MORE("Más") }

/** Lo que puede hacer el del renglón abierto: sus tiradas a la mano y lo demás plegado. */
@Composable
internal fun CombatantActions(state: AppState, c: Campaign, who: Combatant) {
    val ui = state.combatUi
    val colors = Yg.c
    val stats = c.statsOf(who)
    var section by remember { mutableStateOf<Section?>(null) }
    val gap = Arrangement.spacedBy(8.dp)
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp), verticalArrangement = gap) {
        state.entry(who.entryId)?.let { app.odin.ui.session.DeathSavesRow(state, it) }
        if (stats != null) {
            // Ficha prestada solo para dibujar y tirar: nada de aquí la guarda.
            val sheet = Entry(who.id, Category.CREATURE, who.name, stats = stats)
            AttacksRead(state, sheet, stats)
            AbilitiesRead(state, sheet, stats)
        }
        FlowRow(horizontalArrangement = gap, verticalArrangement = gap) {
            Section.entries.filter { it == Section.MORE || (stats != null && (it != Section.TRAITS || stats.traits.isNotBlank())) }.forEach { s ->
                YButton(s.label, { section = if (section == s) null else s }, kind = if (section == s) YButtonKind.FILLED else YButtonKind.OUTLINE)
            }
            if (state.entry(who.entryId) != null) YButton("Ver ficha", { state.openEntryId = who.entryId })
        }
        when (section) {
            Section.STATES -> if (stats != null) {
                FlowRow {
                    c.rules.combate.estados.forEach { s ->
                        val on = s.nombre in stats.conditions
                        Seal(s.nombre, if (on) colors.danger else colors.muted, selected = on) { ui.changeStats(who) { it.toggleCondition(s.nombre) } }
                    }
                }
                FlowRow(horizontalArrangement = gap, verticalArrangement = gap) {
                    stats.conditions.forEach { s ->
                        NumberBox("$s: rondas", who.timers[s] ?: 0, Modifier.width(130.dp), maxDigits = 2) { n ->
                            ui.changeOne(who, "timer:$s") { it.copy(timers = if (n > 0) it.timers + (s to n) else it.timers - s) }
                        }
                    }
                }
                if (stats.conditions.isNotEmpty()) YText("Con rondas, el estado se quita solo al terminar su turno. En 0 dura hasta que lo quites.", style = Yg.type.small, color = colors.muted)
                c.rules.combate.estados.filter { it.nombre in stats.conditions && it.texto.isNotBlank() }.forEach { YText("${it.nombre}: ${it.texto}", style = Yg.type.small) }
            }
            Section.TRAITS -> if (stats != null) TraitsRead(stats)
            Section.MORE -> {
                YCheckbox(who.reactionUsed, { on -> ui.changeOne(who) { it.copy(reactionUsed = on) } }, "Ya usó su reacción")
                YCheckbox(who.hidden, { on -> ui.changeOne(who) { it.copy(hidden = on) } }, "Oculto para los jugadores")
                if (stats != null) {
                    YTextField(who.concentration, { v -> ui.changeOne(who, "conc") { it.copy(concentration = v) } }, Modifier.fillMaxWidth(), label = "Concentración", placeholder = "Conjuro que mantiene")
                    YText("ACCIONES LEGENDARIAS", style = Yg.type.small, color = colors.muted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = gap) {
                        NumberStepper("Por ronda", who.legendaryMax, 0, 9) { n -> ui.changeOne(who) { it.copy(legendaryMax = n, legendaryUsed = it.legendaryUsed.coerceAtMost(n)) } }
                        if (who.legendaryMax > 0) NumberStepper("Usadas", who.legendaryUsed, 0, who.legendaryMax) { n -> ui.changeOne(who) { it.copy(legendaryUsed = n) } }
                    }
                }
                YTextField(who.note, { v -> ui.changeOne(who, "note") { it.copy(note = v) } }, Modifier.fillMaxWidth(), label = "Nota", singleLine = false)
                YButton("Sacar del combate", { ui.mark(who, false); ui.inspectId = null; ui.remove(who) })
            }
            null -> {}
        }
    }
}

/** Quién puede pelear: las fichas de la campaña que pasan [keep] y las del SRD que no estén ya, con id `srd:<nombre>`. */
internal fun fighterOptions(c: Campaign, query: String, keep: (Entry) -> Boolean): List<Entry> {
    val own = c.entries.filter { !it.archived && it.category in FIGHTERS && keep(it) }
    val names = own.mapTo(HashSet()) { it.name.lowercase() }
    val srd = SrdCreatures.all.filter { it.name.lowercase() !in names }.map { it.toEntry(0).copy(id = "$SRD_ID${it.name}") }
    return (own + srd).filter { it.name.contains(query.trim(), ignoreCase = true) }
}

private val FIGHTERS = setOf(Category.PLAYER, Category.CHARACTER, Category.CREATURE)
internal const val SRD_ID = "srd:"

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
    // Las del SRD no se guardan como ficha: el combate se queda con su copia. El id fijo sirve para numerarlas.
    val options = remember(c.entries, query, inside) { fighterOptions(c, query) { e -> e.category != Category.PLAYER || inside.none { it.entryId == e.id } } }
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
                    YText(if (e.id.startsWith(SRD_ID)) "SRD" else e.category.singular, style = Yg.type.small, color = colors.muted)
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
