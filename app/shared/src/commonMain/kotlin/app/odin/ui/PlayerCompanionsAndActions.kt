@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.odin.core.PartyRest
import app.odin.core.ActionKind
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.DiceFormula
import app.odin.core.Entry
import app.odin.core.PlayerAction
import app.odin.core.PlayerProfile
import app.odin.core.StatBlock
import app.odin.core.newId
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat

/** Lista de acciones, acciones adicionales y reacciones del PJ en combate. */
@Composable
internal fun PlayerActionsSection(state: AppState, e: Entry, save: (Entry) -> Unit) {
    val colors = Yg.c
    val p = e.player ?: PlayerProfile()
    fun setActions(next: List<PlayerAction>) = save(e.copy(player = p.copy(actions = next)))

    SectionTitle("Acciones, adicionales y reacciones")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ActionKind.entries.forEach { kind ->
            YButton(kind.label, onClick = {
                setActions(p.actions + PlayerAction(id = newId("act"), kind = kind))
            }, icon = Icons.Outlined.Add)
        }
    }
    if (p.actions.isEmpty()) {
        YText("Sin acciones registradas. Agrega acciones, acciones adicionales o reacciones.", style = Yg.type.small, color = colors.muted)
        return
    }
    ActionKind.entries.forEach { kind ->
        val group = p.actions.filter { it.kind == kind }
        if (group.isEmpty()) return@forEach
        YText(kind.label.uppercase(), style = Yg.type.small, color = colors.accent)
        group.forEach { act ->
            fun update(next: PlayerAction) = setActions(p.actions.map { if (it.id == act.id) next else it })
            Column(
                Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    YTextField(act.name, { update(act.copy(name = it)) }, Modifier.weight(1f), placeholder = "Nombre (${kind.label.lowercase()})")
                    YTextField(act.roll, { update(act.copy(roll = it)) }, Modifier.width(108.dp), placeholder = "1d8+3")
                    if (act.roll.isNotBlank() && DiceFormula.find(act.roll) != null) {
                        YIconButton(Icons.Outlined.Casino, "Tirar ${act.name.ifBlank { kind.label }}", onClick = {
                            state.roll("${act.name.ifBlank { kind.label }}" to act.roll)
                        })
                    }
                    YIconButton(Icons.Outlined.Close, "Quitar acción", onClick = {
                        setActions(p.actions.filterNot { it.id == act.id })
                    })
                }
                YTextField(act.detail, { update(act.copy(detail = it)) }, Modifier.fillMaxWidth(), placeholder = "Efecto, coste o condición…", singleLine = false)
            }
        }
    }
}

/** Compañeros del PJ (criaturas o NPC ligados) con su CA y PG a la vista. */
@Composable
internal fun PlayerCompanionsSection(state: AppState, c: Campaign, e: Entry, save: (Entry) -> Unit) {
    val colors = Yg.c
    val p = e.player ?: PlayerProfile()
    val companions = p.companionIds.mapNotNull { id -> c.entries.firstOrNull { it.id == id && !it.archived } }
    val candidates = remember(c.entries, p.companionIds) {
        c.entries.filter {
            !it.archived && it.id != e.id && it.id !in p.companionIds &&
                (it.category == Category.CREATURE || it.category == Category.CHARACTER)
        }.sortedBy { it.name.lowercase() }
    }
    var hpCompanionId by remember(e.id) { mutableStateOf<String?>(null) }

    SectionTitle("Compañeros")
    if (candidates.isNotEmpty()) {
        YPicker(
            label = "Añadir compañero",
            current = "Elegir criatura o NPC…",
            options = candidates,
            optionLabel = { "${it.name} (${it.category.displaySingular()})" },
            onPick = { picked -> save(e.copy(player = p.copy(companionIds = (p.companionIds + picked.id).distinct()))) },
        )
    } else if (companions.isEmpty()) {
        YText("Crea una Criatura o NPC en la campaña para ligarlo como compañero.", style = Yg.type.small, color = colors.muted)
    }

    if (companions.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            companions.forEach { comp ->
                val stats = comp.stats ?: StatBlock()
                Column(
                    Modifier.widthIn(min = 240.dp, max = 320.dp).clip(YShape).background(colors.bg)
                        .border(1.dp, Yg.cat(comp.category), YShape).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Column(Modifier.weight(1f)) {
                            YText(comp.name, style = Yg.type.label, maxLines = 1)
                            YText(comp.category.displaySingular(), style = Yg.type.small, color = colors.muted)
                        }
                        YText(
                            "Abrir",
                            style = Yg.type.small,
                            color = colors.accent,
                            modifier = Modifier.clickable { state.openEntryId = comp.id }.padding(horizontal = 4.dp),
                        )
                        YIconButton(Icons.Outlined.Close, "Quitar compañero", onClick = {
                            save(e.copy(player = p.copy(companionIds = p.companionIds - comp.id)))
                        })
                    }
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatPill(termShort("ac"), "${stats.armorClass}")
                        HpChipButton(stats, onClick = { hpCompanionId = comp.id })
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }

    hpCompanionId?.let { id ->
        val target = c.entries.firstOrNull { it.id == id }
        if (target != null) {
            HpDialog(
                entryName = target.name,
                stats = target.stats ?: StatBlock(),
                player = target.player,
                onSave = { hp, saves -> state.saveEntry(PartyRest.withHp(target, hp, saves)) },
                onDismiss = { hpCompanionId = null },
            )
        }
    }
}
