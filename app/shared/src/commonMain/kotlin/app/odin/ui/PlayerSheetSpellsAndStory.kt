@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.ClassCasting
import app.odin.core.Entry
import app.odin.core.Mentions
import app.odin.core.PartyRest
import app.odin.core.PlayerOps
import app.odin.core.PlayerProfile
import app.odin.core.Spell
import app.odin.core.Spellcasting
import app.odin.core.Tags
import app.odin.core.formatModifier
import app.odin.core.nowMillis
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YCheckbox
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YMentionField
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YTagField
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.YTooltip
import app.odin.ui.kit.Yg

private enum class SpellFilter(val label: String) {
    FAVORITES("Favoritos"),
    PREPARED("Preparados"),
    ALL("Todos"),
}

/** Pestaña Conjuros: bloque por clase, tabla de espacios 1–9, Favoritos/Preparados/Todos y detalle completo. */
@Composable
internal fun PlayerSpellsTab(state: AppState, e: Entry, save: (Entry) -> Unit) {
    val colors = Yg.c
    val p = e.player ?: PlayerProfile()
    val sc = p.spellcasting ?: Spellcasting()
    fun setSc(next: Spellcasting) = save(e.copy(player = p.copy(spellcasting = next)))
    var editingSlots by remember(e.id) { mutableStateOf(false) }
    val expanded = remember(e.id) { mutableStateMapOf<Int, Boolean>() }
    val editingSpell = remember(e.id) { mutableStateMapOf<Int, Boolean>() }
    val hasPrepared = sc.spells.any { it.prepared }
    var filter by remember(e.id) { mutableStateOf(if (hasPrepared) SpellFilter.PREPARED else SpellFilter.ALL) }

    if (sc.classes.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            sc.classes.forEach { cc -> ClassCastingCard(cc) }
        }
    } else {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.Bottom,
        ) {
            YTextField(sc.ability, { setSc(sc.copy(ability = it)) }, Modifier.width(130.dp), label = "Aptitud", placeholder = "Sabiduría")
            NumberBox("${termShort("spell_dc")} salvación", sc.saveDc ?: 0, Modifier.width(104.dp), maxDigits = 2) { v ->
                setSc(sc.copy(saveDc = v.takeIf { it > 0 }))
            }
            NumberBox("Ataque conj.", sc.attackBonus ?: 0, Modifier.width(104.dp), maxDigits = 2) { v ->
                setSc(sc.copy(attackBonus = v.takeIf { it > 0 }))
            }
        }
    }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        YButton("Descanso largo", onClick = {
            state.update { PartyRest.rest(it, e.id, "largo", nowMillis()) }
            state.notify("Descanso largo de ${e.name}. Se puede deshacer.")
        }, icon = Icons.Outlined.Bedtime)
        YButton(if (editingSlots) "Listo" else "Editar espacios", onClick = { editingSlots = !editingSlots })
    }

    SectionTitle("Espacios de conjuro (niveles 1 a 9)")
    SpellSlotsTable(state, e.id, sc)

    if (editingSlots) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..9).forEach { lvl ->
                NumberBox("Niv. $lvl", sc.slots[lvl] ?: 0, Modifier.width(70.dp), maxDigits = 2) { v ->
                    val nextSlots = if (v <= 0) sc.slots - lvl else sc.slots + (lvl to v.coerceAtMost(9))
                    setSc(sc.copy(slots = nextSlots))
                }
            }
        }
    }

    SectionTitle(term("spells"))
    if (sc.spells.isEmpty()) {
        YText("Sin conjuros registrados todavía.", style = Yg.type.small, color = colors.muted)
    } else {
        val favCount = sc.spells.count { it.favorite }
        val prepCount = sc.spells.count { it.prepared || it.level <= 0 }
        FlowRow {
            Seal("${SpellFilter.FAVORITES.label} ($favCount)", colors.accent, selected = filter == SpellFilter.FAVORITES) {
                filter = SpellFilter.FAVORITES
            }
            Seal("${SpellFilter.PREPARED.label} ($prepCount)", colors.accent, selected = filter == SpellFilter.PREPARED) {
                filter = SpellFilter.PREPARED
            }
            Seal("${SpellFilter.ALL.label} (${sc.spells.size})", colors.accent, selected = filter == SpellFilter.ALL) {
                filter = SpellFilter.ALL
            }
        }

        val shown = sc.spells.withIndex().filter { (_, sp) ->
            when (filter) {
                SpellFilter.FAVORITES -> sp.favorite
                SpellFilter.PREPARED -> sp.prepared || sp.level <= 0
                SpellFilter.ALL -> true
            }
        }
        if (shown.isEmpty()) {
            YText("Ningún conjuro en esta pestaña.", style = Yg.type.small, color = colors.muted)
        } else {
            val grouped = shown.groupBy { it.value.level }.toList().sortedBy { it.first }
            grouped.forEach { (level, list) ->
                val heading = if (level <= 0) "Trucos (Nivel 0)" else "Nivel $level"
                YText(heading.uppercase(), style = Yg.type.small, color = colors.muted)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    list.forEach { (idx, sp) ->
                        SpellCard(
                            sp = sp,
                            open = expanded[idx] == true,
                            isEdit = editingSpell[idx] == true,
                            onToggleOpen = { expanded[idx] = expanded[idx] != true },
                            onToggleEdit = { editingSpell[idx] = editingSpell[idx] != true },
                            onUpdate = { next -> setSc(sc.copy(spells = sc.spells.replaceAt(idx, next))) },
                            onRemove = { setSc(sc.copy(spells = sc.spells.filterIndexed { j, _ -> j != idx })) },
                        )
                    }
                }
            }
        }
    }

    YButton(
        "Conjuro",
        onClick = {
            val newIdx = sc.spells.size
            expanded[newIdx] = true
            editingSpell[newIdx] = true
            filter = SpellFilter.ALL
            setSc(sc.copy(spells = sc.spells + Spell("", 0)))
        },
        icon = Icons.Outlined.Add,
    )
}

@Composable
private fun ClassCastingCard(cc: ClassCasting) {
    val colors = Yg.c
    Column(
        Modifier.widthIn(min = 240.dp).clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        YText(cc.name.uppercase(), style = Yg.type.heading, color = colors.accent)
        val details = listOfNotNull(
            cc.ability.takeIf { it.isNotBlank() }?.let { "Aptitud: $it" },
            cc.saveDc?.let { "${termShort("spell_dc")} $it" },
            cc.attackBonus?.let { "Ataque ${formatModifier(it)}" },
            cc.known?.let { "Conocidos: $it" },
            cc.prepared?.let { "Preparados: $it" },
        ).joinToString(" · ")
        if (details.isNotBlank()) YText(details, style = Yg.type.small, color = colors.text)
    }
}

@Composable
private fun SpellSlotsTable(state: AppState, entryId: String, sc: Spellcasting) {
    val colors = Yg.c
    val hasAny = (1..9).any { (sc.slots[it] ?: 0) > 0 }
    if (!hasAny) {
        YText("Sin espacios configurados. Usa \"Editar espacios\" o importa desde .json.", style = Yg.type.small, color = colors.muted)
        return
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        (1..9).forEach { level ->
            val max = sc.slots[level] ?: 0
            val used = (sc.used[level] ?: 0).coerceIn(0, max)
            val available = max - used
            Column(
                Modifier.widthIn(min = 96.dp).clip(YShape).background(colors.bg)
                    .border(1.dp, if (max > 0) colors.line else colors.line.copy(alpha = 0.45f), YShape)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                YText(
                    if (max > 0) "NIV. $level ($available/$max)" else "NIV. $level",
                    style = Yg.type.small,
                    color = colors.muted,
                )
                if (max == 0) {
                    YText("—", style = Yg.type.small, color = colors.muted)
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        repeat(max) { i ->
                            val isAvailable = i < available
                            Box(
                                Modifier.size(20.dp).clip(CircleShape)
                                    .background(if (isAvailable) colors.accent else colors.surface)
                                    .border(2.dp, if (isAvailable) colors.accent else colors.muted, CircleShape)
                                    .clickable(role = Role.Button) {
                                        state.update { camp ->
                                            if (isAvailable) PlayerOps.useSlot(camp, entryId, level, nowMillis())
                                            else PlayerOps.restoreSlot(camp, entryId, level, nowMillis())
                                        }
                                    }
                                    .semantics {
                                        contentDescription = if (isAvailable) "Gastar espacio nivel $level" else "Recuperar espacio nivel $level"
                                    },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpellCard(
    sp: Spell,
    open: Boolean,
    isEdit: Boolean,
    onToggleOpen: () -> Unit,
    onToggleEdit: () -> Unit,
    onUpdate: (Spell) -> Unit,
    onRemove: () -> Unit,
) {
    val colors = Yg.c
    Column(
        Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            YTooltip(if (sp.favorite) "Quitar de favoritos" else "Marcar como favorito") {
                Box(
                    Modifier.clip(YShape).clickable(role = Role.Button) { onUpdate(sp.copy(favorite = !sp.favorite)) }.padding(2.dp),
                ) {
                    YIcon(
                        if (sp.favorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                        "Favorito",
                        tint = if (sp.favorite) colors.accent else colors.muted,
                        size = 18.dp,
                    )
                }
            }
            YTooltip(if (sp.prepared) "Preparado (tocar para quitar)" else "Marcar como preparado") {
                YText(
                    if (sp.prepared) "●" else "○",
                    style = Yg.type.label,
                    color = if (sp.prepared) colors.accent else colors.muted,
                    modifier = Modifier.clickable { onUpdate(sp.copy(prepared = !sp.prepared)) }.padding(horizontal = 4.dp),
                )
            }
            Row(
                Modifier.weight(1f).widthIn(min = 160.dp).clickable(onClick = onToggleOpen),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                YIcon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = colors.muted, size = 18.dp)
                Column(Modifier.weight(1f)) {
                    val ritual = if (sp.ritual) " · Ritual" else ""
                    YText("${sp.name.ifBlank { "Conjuro sin nombre" }}$ritual", style = Yg.type.label, color = colors.text)
                    val meta = listOf(
                        if (sp.level <= 0) "Truco" else "Nivel ${sp.level}",
                        sp.school,
                        sp.castingTime,
                        sp.duration,
                        sp.components,
                    ).filter { it.isNotBlank() }.joinToString(" · ")
                    if (meta.isNotBlank()) YText(meta, style = Yg.type.small, color = colors.muted, maxLines = 1)
                }
            }
            if (open) YButton(if (isEdit) "Ver" else "Editar", onClick = onToggleEdit)
            YIconButton(Icons.Outlined.Close, "Quitar conjuro", onClick = onRemove)
        }

        if (open) {
            if (isEdit) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.Bottom) {
                    YTextField(sp.name, { onUpdate(sp.copy(name = it)) }, Modifier.width(200.dp), label = "Nombre")
                    NumberBox("Nivel", sp.level, Modifier.width(70.dp), maxDigits = 1) { onUpdate(sp.copy(level = it.coerceIn(0, 9))) }
                    YTextField(sp.school, { onUpdate(sp.copy(school = it)) }, Modifier.width(140.dp), label = "Escuela", placeholder = "Evocación…")
                    YTextField(sp.castingTime, { onUpdate(sp.copy(castingTime = it)) }, Modifier.width(120.dp), label = "Tiempo")
                    YTextField(sp.range, { onUpdate(sp.copy(range = it)) }, Modifier.width(120.dp), label = "Alcance")
                    YTextField(sp.duration, { onUpdate(sp.copy(duration = it)) }, Modifier.width(120.dp), label = "Duración")
                    YTextField(sp.components, { onUpdate(sp.copy(components = it)) }, Modifier.width(100.dp), label = "Componentes", placeholder = "V, S, M")
                    YCheckbox(sp.ritual, { onUpdate(sp.copy(ritual = it)) }, "Ritual")
                    YCheckbox(sp.prepared, { onUpdate(sp.copy(prepared = it)) }, "Preparado")
                }
                YTextField(sp.text, { onUpdate(sp.copy(text = it)) }, Modifier.fillMaxWidth(), label = "Descripción", singleLine = false)
            } else {
                val info = listOfNotNull(
                    sp.school.takeIf { it.isNotBlank() }?.let { "Escuela: $it" },
                    sp.castingTime.takeIf { it.isNotBlank() }?.let { "Tiempo: $it" },
                    sp.range.takeIf { it.isNotBlank() }?.let { "Alcance: $it" },
                    sp.duration.takeIf { it.isNotBlank() }?.let { "Duración: $it" },
                    sp.components.takeIf { it.isNotBlank() }?.let { "Componentes: $it" },
                ).joinToString(" · ")
                if (info.isNotBlank()) YText(info, style = Yg.type.small, color = colors.muted)
                if (sp.text.isBlank()) {
                    YText("Sin descripción.", style = Yg.type.small, color = colors.muted)
                } else {
                    MarkdownText(sp.text)
                }
            }
        }
    }
}

/** Pestaña Historia de la hoja completa de PJ: modo Ver con MarkdownLite y modo Editar en texto plano. */
@Composable
internal fun PlayerStoryTab(state: AppState, c: Campaign, e: Entry, save: (Entry) -> Unit) {
    val colors = Yg.c
    val p = e.player ?: PlayerProfile()
    fun setP(np: PlayerProfile) = save(e.copy(player = np))
    var editing by remember(e.id) { mutableStateOf(false) }
    val mentionCandidates = remember(c.entries, e.id) { c.entries.filter { it.id != e.id && !it.archived } }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        YText("TRASFONDO E HISTORIA", style = Yg.type.heading, color = colors.muted, modifier = Modifier.weight(1f))
        YButton(if (editing) "Ver" else "Editar", onClick = { editing = !editing })
    }

    if (editing) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            YTextField(p.age, { setP(p.copy(age = it)) }, Modifier.width(120.dp), label = "Edad", placeholder = "24")
            YTextField(p.languages, { setP(p.copy(languages = it)) }, Modifier.width(260.dp), label = "Idiomas", placeholder = "Común, élfico…")
        }
        YTextField(p.backgroundText, { setP(p.copy(backgroundText = it)) }, Modifier.fillMaxWidth(), label = "Trasfondo (${p.background.ifBlank { "detalle" }})", placeholder = "Rasgo de trasfondo, ideales, vínculos…", singleLine = false)
        YTextField(p.appearance, { setP(p.copy(appearance = it)) }, Modifier.fillMaxWidth(), label = "Apariencia", placeholder = "Rasgos físicos, cicatrices, vestimenta…", singleLine = false)
        YTextField(p.story, { setP(p.copy(story = it)) }, Modifier.fillMaxWidth(), label = "Historia", placeholder = "Pasado del personaje… (admite # títulos, **negritas**, * viñetas)", singleLine = false)
    } else {
        val quick = listOfNotNull(
            p.age.takeIf { it.isNotBlank() }?.let { "Edad: $it" },
            p.languages.takeIf { it.isNotBlank() }?.let { "Idiomas: $it" },
        ).joinToString(" · ")
        if (quick.isNotBlank()) YText(quick, style = Yg.type.body, color = colors.text)

        StoryBlock("Trasfondo" + if (p.background.isNotBlank()) " · ${p.background}" else "", p.backgroundText)
        StoryBlock("Apariencia", p.appearance)
        StoryBlock("Historia", p.story)
    }

    YTagField(
        tags = e.tags,
        onAdd = { raws -> save(e.copy(tags = Tags.addAll(e.tags, raws, c))) },
        onRemove = { tag -> save(e.copy(tags = e.tags.filterNot { it == tag })) },
        suggest = { q -> Tags.suggest(c, q, e.tags) },
        label = "Etiquetas",
    )

    SectionTitle("Notas del DM")
    YMentionField(
        value = e.body,
        onChange = { save(e.copy(body = it)) },
        suggest = { text, cursor -> suggestMentions(mentionCandidates, text, cursor) },
        complete = { text, cursor, opt -> Mentions.complete(text, cursor, opt.name, opt.id) },
        placeholder = "Notas del DM… (escribe @ para enlazar otra ficha)",
        singleLine = false,
    )
    MentionsRow(state, c, e)
}

@Composable
private fun StoryBlock(title: String, text: String) {
    val colors = Yg.c
    Column(
        Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        YText(title.uppercase(), style = Yg.type.small, color = colors.muted)
        if (text.isBlank()) {
            YText("Sin texto todavía.", style = Yg.type.small, color = colors.muted)
        } else {
            MarkdownText(text)
        }
    }
}
