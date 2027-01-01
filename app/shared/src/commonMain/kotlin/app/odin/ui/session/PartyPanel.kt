@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui.session

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.PartyRest
import app.odin.core.effectiveHp
import app.odin.core.nowMillis
import app.odin.core.system.computeFor
import app.odin.core.system.rules
import app.odin.ui.AppState
import app.odin.ui.PlayerHp
import app.odin.ui.NumberBox
import app.odin.ui.ResourceCounters
import app.odin.ui.kit.*
import app.odin.ui.termShort

/** El grupo a la mano en Mesa: defensas, PG, dados de golpe y descansos para todos. */
@Composable
internal fun PartyPanel(state: AppState, c: Campaign) {
    val party = c.entries.filter { it.category == Category.PLAYER && !it.archived && it.player != null }
    if (party.isEmpty()) return
    YText("GRUPO", style = Yg.type.label, color = Yg.c.muted)
    party.forEach { e -> key(e.id) { Member(state, c, e) } }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        c.rules.descansos.forEach { d ->
            YButton(d.nombre, {
                state.update { PartyRest.restParty(it, d.id, nowMillis()) }
                state.notify("${d.nombre} para todo el grupo. Se puede deshacer.")
            })
        }
    }
    YDivider()
}

@Composable
private fun Member(state: AppState, c: Campaign, e: Entry) {
    val colors = Yg.c
    val stats = e.stats ?: return
    var spending by remember { mutableStateOf(false) }
    val values = c.rules.computeFor(e)
    val passives = c.rules.derivados.filter { it.id.endsWith("_pasiva") }.mapNotNull { d -> values[d.id]?.toInt()?.let { "${d.nombre.substringBefore(' ')} $it" } }
    val spellDc = e.player?.spellcasting?.let { s -> s.saveDc ?: s.classes.firstNotNullOfOrNull { it.saveDc } }?.let { "CD de conjuros $it" }
    val dice = PartyRest.resourceMax(c.rules, e, PartyRest.HIT_DICE)?.takeIf { it > 0 }
    val left = PartyRest.resourceRemaining(c.rules, e, PartyRest.HIT_DICE) ?: 0
    Column(Modifier.fillMaxWidth().background(colors.bg, YShape).padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { state.openEntryId = e.id }, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            YText(e.name, Modifier.weight(1f), style = Yg.type.heading, maxLines = 1)
        }
        PlayerHp(state, e)
        YText(listOfNotNull("${termShort("ac")} ${stats.armorClass}", spellDc).joinToString(" · "), style = Yg.type.small, color = colors.muted)
        if (passives.isNotEmpty()) YText("Pasivas: ${passives.joinToString(" · ")}", style = Yg.type.small, color = colors.muted)
        if (stats.conditions.isNotEmpty()) YText(stats.conditions.joinToString(" · "), style = Yg.type.small, color = colors.danger)
        DeathSavesRow(state, e)
        ResourceCounters(state, c, e)
        if (dice != null && stats.effectiveHp() in 1 until stats.hitPoints) YButton("Dado de golpe ($left de $dice)", { spending = true }, enabled = left > 0)
    }
    if (spending) HitDieDialog(e.name, { spending = false }) { hp ->
        spending = false
        state.update { PartyRest.spendHitDie(it, e.id, hp, nowMillis()) }
    }
}

@Composable
private fun HitDieDialog(name: String, onDismiss: () -> Unit, onSpend: (Int) -> Unit) {
    var hp by remember { mutableStateOf(0) }
    YDialog("Dado de golpe de $name", onDismiss, actions = {
        YButton("Cancelar", onDismiss)
        YButton("Gastar", { onSpend(hp) }, kind = YButtonKind.FILLED, enabled = hp > 0)
    }) {
        YText("Tiren el dado de su clase y sumen Constitución.")
        NumberBox("${termShort("hp")} que recupera", hp) { hp = it }
    }
}

/** Salvaciones de muerte de un PJ a 0 PG; no dibuja nada si está en pie. */
@Composable
internal fun DeathSavesRow(state: AppState, e: Entry) {
    val saves = e.player?.deathSaves ?: return
    if ((e.stats ?: return).effectiveHp() > 0) return
    fun apply(d20: Int) = state.update { PartyRest.deathSave(it, e.id, d20, nowMillis()) }
    val done = when { saves.isDead -> "Muerto"; saves.isStable -> "Estable"; else -> null }
    YText("Salvaciones de muerte: " + (done ?: "${saves.successes} de 3 éxitos · ${saves.failures} de 3 fallos"), style = Yg.type.small, color = if (saves.isStable) Yg.c.text else Yg.c.danger)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (done == null) {
            YButton("Tirar salvación", {
                state.roll("Salvación de muerte de ${e.name}" to "1d20")
                state.rolls.firstOrNull()?.total?.let { apply(it) }
            })
            // Si el jugador tiró su propio dado, solo se anota.
            YButton("Éxito", { apply(10) })
            YButton("Fallo", { apply(2) })
        } else YButton("Borrar salvaciones", { state.update { PartyRest.resetDeathSaves(it, e.id, nowMillis()) } })
    }
}
