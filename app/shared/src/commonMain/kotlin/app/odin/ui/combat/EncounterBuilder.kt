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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.SrdCreatures
import app.odin.core.combat.*
import app.odin.core.notebook.Block
import app.odin.core.notebook.Blocks
import app.odin.core.notebook.Page
import app.odin.core.nowMillis
import app.odin.ui.AppState
import app.odin.ui.NumberStepper
import app.odin.ui.kit.*
import app.odin.ui.termShort
import app.odin.ui.upsert

/** Pie de un Encuentro en la Libreta: su dificultad, armarlo y pelearlo (o seguir la pelea en pausa). [onBody] null = solo lectura. */
@Composable
internal fun EncounterFooter(state: AppState, c: Campaign, page: Page, block: Block.Callout, flush: () -> Unit, onBody: ((String) -> Unit)?) {
    if (state.tableView) return
    val ui = state.combatUi
    val crew = Blocks.encounterCreatures(block, c)
    val fight = state.combatUi.ofBlock(c, block.id)
    if (Encounters.applies(c) && crew.isNotEmpty()) RatingLine(Encounters.rate(c, crew))
    if (fight != null) YText(fight.summary(), style = Yg.type.small, color = Yg.c.accent)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (onBody != null) YButton("Armar encuentro", { ui.build(page, block, flush) })
        YButton(if (fight != null) "Seguir el combate" else "Iniciar combate", { state.combatUi.playFromPage(page, block, flush) })
    }
    if (onBody != null && block.id != null && ui.buildingId == block.id) EncounterDialog(state, c, block.title, crew, { ui.buildingId = null }) { next ->
        ui.buildingId = null
        saveCrew(state, block.content, next, onBody)
    }
}

private fun Combat.summary(): String = listOfNotNull(
    status.label,
    "ronda $round".takeIf { round > 0 },
    combatants.firstOrNull { it.turnKey == turn }?.let { "le toca a ${it.name}" },
).joinToString(" · ")

/** Las del SRD que se eligieron se vuelven fichas del bestiario: el bloque las menciona por id. */
private fun saveCrew(state: AppState, content: String, crew: List<Pair<Int, String>>, onBody: (String) -> Unit) {
    val ready = crew.mapNotNull { (n, id) ->
        if (!id.startsWith(SRD_ID)) return@mapNotNull n to id
        val e = SrdCreatures.all.firstOrNull { it.name == id.removePrefix(SRD_ID) }?.toEntry(nowMillis()) ?: return@mapNotNull null
        state.upsert(e)
        n to e.id
    }
    onBody(Blocks.withEncounterCreatures(content, state.campaign ?: return, ready))
}

/** Un decimal como mucho, sin ".0" y hacia abajo, para no prometer de más en los topes. */
private fun short(n: Double): String = (kotlin.math.floor(n * 10 + 1e-9) / 10).let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }

@Composable
private fun RatingLine(r: EncounterRating) {
    val colors = Yg.c
    val d = r.difficulty
    val tone = if (d?.danger == true) colors.danger else colors.text
    val text = when {
        d != null -> "Dificultad: ${d.label} · " + if (r.rules == EncounterRules.CR_2014) "${termShort("cr")} total ${short(r.totalCr)} contra ${r.levels} niveles" else "${r.xp} ${termShort("xp")}"
        r.levels == 0 -> "Pon el nivel de los personajes en su hoja para ver la dificultad."
        r.unrated.isEmpty() -> "Agrega criaturas para ver la dificultad."
        else -> "Las criaturas no tienen ${termShort("cr")}: no se puede medir la dificultad."
    }
    YText(text, style = Yg.type.small, color = if (d == null) colors.muted else tone)
}

/** Elegir criaturas y cantidades viendo la dificultad para el grupo. */
@Composable
private fun EncounterDialog(state: AppState, c: Campaign, title: String, start: List<Pair<Int, String>>, onDismiss: () -> Unit, onSave: (List<Pair<Int, String>>) -> Unit) {
    val colors = Yg.c
    var crew by remember { mutableStateOf(start.groupBy({ it.second }, { it.first }).map { (id, n) -> n.sum() to id }) }
    var query by remember { mutableStateOf("") }
    val pool = remember(c.entries) { fighterOptions(c, "") { it.category != Category.PLAYER }.sortedBy { SrdCreatures.effectiveCr(it).isBlank() } } // con VD primero
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val byId = remember(pool, c.entries) { (pool + c.entries).associateBy { it.id } }
    val gap = Arrangement.spacedBy(8.dp)
    YDialog(title.ifBlank { "Encuentro" }, onDismiss, maxWidth = 640.dp, actions = {
        YButton("Cancelar", onDismiss)
        YButton("Guardar", { onSave(crew) }, kind = YButtonKind.FILLED)
    }) {
        if (Encounters.applies(c)) YPicker("Medir con", Encounters.rulesOf(c).label, EncounterRules.entries.toList(), { it.label }, { r -> state.update { it.copy(encounterRules = r) } })
        if (Encounters.applies(c)) Rating(Encounters.rate(c.copy(entries = c.entries + pool.filter { it.id.startsWith(SRD_ID) }), crew))
        if (Encounters.applies(c)) RandomEncounter(c, pool) { crew = it }
        crew.forEach { (n, id) ->
            Row(Modifier.fillMaxWidth(), gap, Alignment.CenterVertically) {
                val e = byId[id]
                YText(e?.name ?: id, Modifier.weight(1f), maxLines = 1)
                NumberStepper(null, n, 1, 30) { v -> crew = crew.map { if (it.second == id) v to id else it } }
                YButton("Quitar", { crew = crew.filter { it.second != id } })
            }
        }
        YDivider()
        YTextField(query, { query = it }, Modifier.fillMaxWidth().focusRequester(focus), placeholder = "Buscar criatura o NPC para agregar")
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(pool.filter { e -> e.name.contains(query.trim(), ignoreCase = true) && crew.none { it.second == e.id } }, key = { it.id }) { e ->
                Row(
                    Modifier.fillMaxWidth().border(1.dp, colors.line, YShape).clickable(role = Role.Button) { crew = crew + (1 to e.id) }.padding(10.dp),
                    gap, Alignment.CenterVertically,
                ) {
                    YText(e.name, Modifier.weight(1f), maxLines = 1)
                    val cr = SrdCreatures.effectiveCr(e)
                    YText(if (cr.isBlank()) "Sin ${termShort("cr")}" else "${termShort("cr")} $cr · ${xpByCr[cr] ?: 0} ${termShort("xp")}", style = Yg.type.small, color = colors.muted)
                }
            }
        }
        if (Encounters.applies(c)) YText(Encounters.rulesOf(c).credit, style = Yg.type.small, color = colors.muted)
    }
}

/** Llena el encuentro al azar con la dificultad elegida, con las criaturas de la campaña, del SRD o de un solo tipo. */
@Composable
private fun RandomEncounter(c: Campaign, pool: List<Entry>, onCrew: (List<Pair<Int, String>>) -> Unit) {
    val targets = Encounters.targets(c)
    var target by remember(targets) { mutableStateOf(targets[1]) }
    var type by remember { mutableStateOf("") }
    var mine by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val beasts = remember(pool) { pool.filter { it.category == Category.CREATURE } }
    val types = remember(beasts) { beasts.map { SrdCreatures.effectiveType(it) }.filter { it.isNotBlank() }.distinct().sorted() }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.Bottom) {
        YPicker("Al azar", target.label, targets, { it.label }, { target = it })
        YPicker("Criaturas", type.ifBlank { "De todo tipo" }, listOf("") + types, { it.ifBlank { "De todo tipo" } }, { type = it })
        YCheckbox(mine, { mine = it }, label = "Solo las de mi bestiario")
        YButton("Sortear", {
            val from = beasts.filter { (type.isBlank() || SrdCreatures.effectiveType(it) == type) && (!mine || !it.id.startsWith(SRD_ID)) }
            val crew = Encounters.suggest(c.copy(entries = c.entries + pool.filter { it.id.startsWith(SRD_ID) }), target, from.map { it.id })
            failed = crew == null
            crew?.let(onCrew)
        })
    }
    if (failed) YText("No salió ninguno con esas criaturas. Prueba otra dificultad u otro tipo, y revisa que los personajes tengan nivel.", style = Yg.type.small, color = Yg.c.danger)
}

@Composable
private fun Rating(r: EncounterRating) {
    RatingLine(r)
    val muted = Yg.c.muted
    if (r.levels > 0) YText(
        if (r.rules == EncounterRules.CR_2014) "Para su grupo, en ${termShort("cr")} total: fácil hasta ${short(r.levels / 6.0)}, media hasta ${short(r.levels / 3.0)}, difícil hasta ${short(r.levels / 2.0)}, imposible desde ${r.levels}."
        else "Para su grupo: baja hasta ${r.low}, moderada hasta ${r.moderate}, alta hasta ${r.high}.",
        style = Yg.type.small, color = muted,
    )
    if (r.withoutLevel.isNotEmpty() && r.levels > 0) YText("Sin nivel, no cuentan: ${r.withoutLevel.joinToString(", ")}.", style = Yg.type.small, color = muted)
    if (r.unrated.isNotEmpty()) YText("Sin ${termShort("cr")}, no cuentan: ${r.unrated.joinToString(", ")}.", style = Yg.type.small, color = muted)
    r.warnings.forEach { YText(it, style = Yg.type.small, color = Yg.c.danger) }
}
