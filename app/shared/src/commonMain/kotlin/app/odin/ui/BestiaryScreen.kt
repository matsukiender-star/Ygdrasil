@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.CampaignOps
import app.odin.core.Category
import app.odin.core.CreatureTextParser
import app.odin.core.Entry
import app.odin.core.NpcProfile
import app.odin.core.SrdCreatures
import app.odin.core.newId
import app.odin.core.nowMillis
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg

/** Pestaña Bestiario (6.9): las criaturas de la campaña, más las del SRD y las que se pegan como texto. */
@Composable
fun BestiaryScreen(state: AppState, c: Campaign) {
    var srdOpen by remember { mutableStateOf(false) }
    var pasteOpen by remember { mutableStateOf(false) }
    EntryListScreen(state, c, listOf(Category.CREATURE), extraActions = {
        YButton("Del SRD", { srdOpen = true }, icon = Icons.Outlined.MenuBook)
        YButton("Pegar bloque", { pasteOpen = true }, icon = Icons.Outlined.ContentPaste)
    })
    if (srdOpen) SrdCreatureDialog(state) { srdOpen = false }
    if (pasteOpen) PasteCreatureDialog(state) { pasteOpen = false }
}

private fun addCreature(state: AppState, e: Entry) {
    state.update { CampaignOps.upsertEntry(it, e, nowMillis()) }
    state.openEntryId = e.id
    state.notify("Se agregó ${e.name} al bestiario")
}

@Composable
private fun SrdCreatureDialog(state: AppState, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val colors = Yg.c
    YDialog(title = "Criaturas del SRD", onDismiss = onDismiss, actions = { YButton("Cerrar", onClick = onDismiss) }) {
        YTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = "Buscar: lobo, no muerto, gigante…")
        Column(Modifier.fillMaxWidth().height(380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SrdCreatures.search(query).forEach { cr ->
                Row(
                    Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape).padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        YText(cr.name, style = Yg.type.label, color = colors.text)
                        YText("${cr.type} · ${termShort("cr")} ${cr.cr} · ${termShort("ac")} ${cr.stats.armorClass} · ${termShort("hp")} ${cr.stats.hitPoints}", style = Yg.type.small, color = colors.muted)
                    }
                    YButton("Agregar", { addCreature(state, cr.toEntry(nowMillis())) }, icon = Icons.Outlined.Add)
                }
            }
        }
        YText("Contenido del SRD 5.1 de Wizards of the Coast (CC-BY-4.0).", style = Yg.type.small, color = colors.muted)
    }
}

@Composable
private fun PasteCreatureDialog(state: AppState, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val parsed = remember(text) { if (text.isBlank()) null else runCatching { CreatureTextParser.parse(text) }.getOrNull() }
    val colors = Yg.c
    val abilityNames = listOf(termShort("str"), termShort("dex"), termShort("con"), termShort("int"), termShort("wis"), termShort("cha")).joinToString(" ")
    YDialog(
        title = "Pegar el bloque de una criatura",
        onDismiss = onDismiss,
        actions = {
            YButton("Cancelar", onClick = onDismiss)
            YButton("Crear criatura", {
                val p = parsed ?: return@YButton
                addCreature(state, Entry(newId("e"), Category.CREATURE, p.name, summary = p.type, stats = p.stats, npc = NpcProfile(), updatedAt = nowMillis()))
                onDismiss()
            }, kind = YButtonKind.FILLED, enabled = parsed != null)
        },
    ) {
        YText(
            "Copia todo el bloque de la criatura (desde el nombre hasta las acciones) y pégalo aquí. La app lo separa por sus etiquetas: ${term("ac")}, ${term("hp")}, ${term("speed")}, $abilityNames…",
            style = Yg.type.small,
            color = colors.muted,
        )
        YTextField(text, { text = it }, Modifier.fillMaxWidth().height(220.dp), placeholder = "Goblin\nHumanoide pequeño…\nClase de armadura 15…", singleLine = false)
        parsed?.let { p ->
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                YText(p.name, style = Yg.type.label, color = colors.text)
                YText("${termShort("ac")} ${p.stats.armorClass} · ${termShort("hp")} ${p.stats.hitPoints} · ${p.stats.level.ifBlank { "sin ${termShort("cr")}" }} · ${p.stats.attacks.size} ataque(s)", style = Yg.type.small, color = colors.muted)
            }
            if (p.missing.isNotEmpty()) YText("No encontré: ${p.missing.joinToString(", ")}. Puedes llenarlo a mano después.", style = Yg.type.small, color = colors.danger)
        }
    }
}

/** Tirada libre: dados rápidos o una fórmula escrita. */
@Composable
fun DiceRollerDialog(state: AppState) {
    var formula by remember { mutableStateOf("1d20") }
    val close = { state.diceRollerOpen = false }
    YDialog(
        title = "Tirar dados",
        onDismiss = close,
        actions = {
            YButton("Cerrar", onClick = close)
            YButton("Tirar", { state.roll("Tirada" to formula); close() }, kind = YButtonKind.FILLED)
        },
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(4, 6, 8, 10, 12, 20, 100).forEach { s -> YButton("d$s", { state.roll("d$s" to "1d$s"); close() }) }
        }
        YTextField(formula, { formula = it }, Modifier.fillMaxWidth(), label = "Fórmula", placeholder = "8d6, 1d20+5, 2d8+1d6+3…")
        val last = state.rollLog.take(8)
        if (last.isNotEmpty()) {
            YText("ÚLTIMAS TIRADAS", style = Yg.type.small, color = Yg.c.muted)
            last.forEach { YText(it.describe(), style = Yg.type.small, color = Yg.c.text) }
        }
    }
}
