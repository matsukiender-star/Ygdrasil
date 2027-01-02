@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.odin.core.system.isGeneric
import app.odin.core.PartyRest
import app.odin.core.Ability
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.DiceFormula
import app.odin.core.Entry
import app.odin.core.LifeState
import app.odin.core.NpcField
import app.odin.core.StatBlock
import app.odin.core.StoryRole
import app.odin.core.abilityModifier
import app.odin.core.formatModifier
import app.odin.core.api.CampaignApi
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTooltip
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat

/** Ficha en modo lectura: texto, sin campos. El botón Editar del panel pasa a los campos. */
@Composable
fun EntryReadView(state: AppState, c: Campaign, e: Entry) {
    val colors = Yg.c
    ReadHeader(state, c, e)
    if (e.category == Category.PLAYER) PlayerSummaryCard(state, e)
    if (e.category == Category.CREATURE) StatBlockRead(state, e)
    val npc = e.npc
    if (e.category != Category.PLAYER && npc != null) {
        val filled = NpcField.entries.filter { npc.get(it).isNotBlank() }
        if (filled.isNotEmpty()) {
            SectionTitle(if (e.category == Category.CREATURE) "Notas de la criatura" else "Quién es")
            filled.forEach { f ->
                val secret = f.key in npc.privateFields
                ReadField(f.label + if (secret && f != NpcField.SECRET) " (secreto)" else "", npc.get(f), if (secret) colors.danger else colors.muted)
            }
        }
    }
    if (e.category != Category.PLAYER && e.category != Category.CREATURE && e.category != Category.SHOP && e.category.hasInventory && e.stats != null) {
        StatBlockRead(state, e)
    }
    if (e.category != Category.PLAYER && e.category.hasInventory) InventorySection(state, c, e)
    else if (e.category == Category.PLACE && (e.inventory.items.isNotEmpty() || e.inventory.money.values.any { it > 0 })) InventorySection(state, c, e)
    if (e.category == Category.ITEM) {
        ItemRead(e)
        HoldersSection(state, c, e)
    }
    if (e.body.isNotBlank()) {
        SectionTitle("Notas")
        MarkdownText(e.body)
    }
    if (e.category == Category.NOTE && !e.body.trimStart().startsWith("@[")) {
        YButton("Pasar a la Libreta", {
            state.api { cc, now -> CampaignApi.noteToPage(cc, e.id, now) }
            state.campaign?.pages?.lastOrNull()?.let { state.openEntryId = null; state.tab = Tab.NOTEBOOK; state.notebook.open(it.id) }
        })
    }
    c.maps.firstOrNull { m -> m.pins.any { it.entryId == e.id } }?.let { m ->
        YButton("Ver en el mapa ${m.name}", { state.mapId = m.id; state.fullPlayerSheetId = null; state.tab = Tab.MAPS })
    }
    if (e.category == Category.FAMILY) app.odin.ui.world.FamilyTreeSection(state, c, e)
    if (e.credit.isNotBlank()) YText("Crédito: ${e.credit}", style = Yg.type.small, color = Yg.c.muted)
    MentionsRow(state, c, e)
    RelationsSection(state, c, e)
}

@Composable
private fun ReadHeader(state: AppState, c: Campaign, e: Entry) {
    val colors = Yg.c
    val path = e.portraitPath?.let { state.filePath(it) }
    val image: ImageBitmap? = remember(path) { path?.let { runCatching { state.platform.loadImage(it) }.getOrNull() } }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (image != null) {
            Box(Modifier.size(width = 104.dp, height = 132.dp).clip(YShape).border(1.dp, Yg.cat(e.category), YShape)) {
                Image(image, e.name, contentScale = ContentScale.Crop, modifier = Modifier.size(width = 104.dp, height = 132.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            YText(e.name, style = Yg.type.title, color = colors.text)
            if (e.nicknames.isNotBlank()) YText(e.nicknames, style = Yg.type.small, color = colors.muted)
            FlowRow {
                e.npc?.let { p ->
                    if (p.role != StoryRole.NONE) Seal(p.role.label, if (p.role == StoryRole.ANTAGONIST || p.role == StoryRole.RIVAL) colors.danger else colors.accent)
                    if (p.life != LifeState.UNKNOWN) Seal(p.life.label, if (p.life == LifeState.ALIVE) colors.accent else colors.muted)
                    if (p.importance != app.odin.core.Importance.NONE) Seal(p.importance.label, colors.muted)
                }
                c.entries.firstOrNull { it.id == e.factionId }?.let { f -> Seal(f.name, Yg.cat(f.category)) { state.openEntryId = f.id } }
                c.entries.firstOrNull { it.id == e.placeId }?.let { f -> Seal(f.name, Yg.cat(f.category)) { state.openEntryId = f.id } }
                c.entries.firstOrNull { it.id == e.familyId }?.let { f -> Seal(f.name, Yg.cat(f.category)) { state.openEntryId = f.id } }
                if (e.isPrivate) Seal("Secreto", colors.danger)
                e.tags.forEach { Seal("#$it", colors.muted) }
            }
            if (e.summary.isNotBlank()) MarkdownText(e.summary)
            if (image != null) app.odin.ui.combat.ShowToPlayers(state, e.portraitPath, "Enseñar retrato")
        }
    }
}

@Composable
private fun ReadField(label: String, value: String, labelColor: androidx.compose.ui.graphics.Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        YText(label, style = Yg.type.small, color = labelColor)
        MarkdownText(value)
    }
}

@Composable
private fun ItemRead(e: Entry) {
    val p = e.item ?: return
    SectionTitle("Objeto")
    YText(listOf(p.type.label, p.rarity.label).joinToString(" · ") + if (p.attunement) " · requiere sintonización" else "", style = Yg.type.body)
    val combat = listOf(p.attackBonus.takeIf { it.isNotBlank() }?.let { "Ataque $it" }, p.damage.takeIf { it.isNotBlank() }?.let { "Daño $it" })
        .filterNotNull().joinToString(" · ")
    if (combat.isNotBlank()) YText(combat, style = Yg.type.body)
    if (p.properties.isNotBlank()) ReadField("Propiedades y efectos", p.properties, Yg.c.muted)
}

/** Bloque de estadísticas en texto. En una criatura, ataques y acciones van primero; las tiradas se hacen al tocar. */
@Composable
internal fun StatBlockRead(state: AppState, e: Entry) {
    val s = e.stats ?: return
    val colors = Yg.c
    val creature = e.category == Category.CREATURE
    var hpOpen by remember(e.id) { mutableStateOf(false) }
    SectionTitle(if (creature) "Estadísticas" else "Hoja de personaje")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Stat(termShort("ac"), s.armorClass.toString())
        HpChipButton(s, onClick = { hpOpen = true })
        Stat(term("speed"), s.speed)
        InitiativeRoll(state, e)
        if (s.level.isNotBlank()) Stat(if (creature) termShort("cr") else term("level"), s.level)
    }
    if (creature) { AttacksRead(state, e, s); TraitsRead(s); AbilitiesRead(state, e, s) }
    else { AbilitiesRead(state, e, s); AttacksRead(state, e, s) }
    if (s.skills.isNotBlank()) ReadField("${term("skills")} y competencias", s.skills, colors.muted)
    if (!creature) TraitsRead(s)
    if (hpOpen) HpDialog(e.name, s, e.player, onSave = { hp, saves -> state.saveEntry(PartyRest.withHp(e, hp, saves)) }, onDismiss = { hpOpen = false })
}

@Composable
private fun Stat(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        YText(label, style = Yg.type.small, color = Yg.c.muted)
        YText(value, style = Yg.type.title)
    }
}

@Composable
internal fun AbilitiesRead(state: AppState, e: Entry, s: StatBlock) {
    if (LocalSystem.current.isGeneric) return SystemAbilities(state, e, save = null)
    val colors = Yg.c
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Ability.entries.forEach { ab ->
            val score = s.abilities[ab.key] ?: 10
            val isSave = ab.key in s.savingThrows
            val mod = formatModifier(abilityModifier(score))
            val abName = term(ab.key)
            Column(
                Modifier.widthIn(min = 72.dp).clip(YShape).background(colors.bg).border(1.dp, if (isSave) colors.accent else colors.line, YShape).padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                YText(termShort(ab.key), style = Yg.type.small, color = colors.muted)
                RollText(mod, Yg.type.title) { state.roll("${e.name}: prueba de $abName" to mod) }
                YText("$score", style = Yg.type.small, color = if (isSave) colors.accent else colors.muted)
                if (isSave) YText(termShort("saves"), style = Yg.type.small, color = colors.accent)
            }
        }
    }
}

/** Cómo acaba la etiqueta de una tirada de daño: con eso la pelea sabe que se le puede pasar a alguien. */
internal const val DAMAGE_LABEL = ": daño"

@Composable
internal fun AttacksRead(state: AppState, e: Entry, s: StatBlock) {
    if (s.attacks.isEmpty()) return
    YText("ATAQUES", style = Yg.type.small, color = Yg.c.muted)
    s.attacks.filter { it.name.isNotBlank() || it.damage.isNotBlank() }.forEach { a ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            YText(a.name.ifBlank { "Ataque" }, style = Yg.type.body)
            val hits = DiceFormula.find(a.bonus) != null
            val hurts = DiceFormula.find(a.damage) != null
            if (hits && hurts) YTooltip("Tira ataque y daño juntos") {
                YButton("Atacar", { state.roll("${a.name}: ataque" to a.bonus, "${a.name}$DAMAGE_LABEL" to a.damage) }, Modifier.semantics { contentDescription = "Atacar con ${a.name}" })
            }
            if (hits) RollText(a.bonus, Yg.type.body) { state.roll("${a.name}: ataque" to a.bonus) }
            if (hurts) RollText(a.damage, Yg.type.body) { state.roll("${a.name}$DAMAGE_LABEL" to a.damage) }
        }
    }
}

@Composable
internal fun TraitsRead(s: StatBlock) {
    if (s.traits.isNotBlank()) ReadField("Rasgos y acciones", s.traits, Yg.c.muted)
}
