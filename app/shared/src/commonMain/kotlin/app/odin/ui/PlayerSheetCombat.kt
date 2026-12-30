@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.core.PartyRest
import app.odin.core.Ability
import app.odin.core.Attack
import app.odin.core.Entry
import app.odin.core.Feature
import app.odin.core.PlayerProfile
import app.odin.core.Proficiency
import app.odin.core.Skill
import app.odin.core.StatBlock
import app.odin.core.abilityModifier
import app.odin.core.formatModifier
import androidx.compose.material.icons.outlined.Casino
import app.odin.core.withoutOverridesFor
import app.odin.core.proficiency
import app.odin.core.saveTotal
import app.odin.core.skillTotal
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg

/** Columnas de la pestaña Combate según el ancho; con 3 los rasgos van en la tercera y la pestaña Rasgos sobra. */
internal fun sheetColumns(width: androidx.compose.ui.unit.Dp): Int = when {
    width >= 1280.dp -> 3
    width >= 860.dp -> 2
    else -> 1
}

/**
 * Pestaña Combate de la hoja completa de PJ. Según el ancho disponible (ya en dp de la interfaz, así que Muy grande
 * cuenta menos): una columna, dos (combate | salvaciones y habilidades) o tres (con los rasgos a la derecha).
 */
@Composable
internal fun PlayerCombatTab(state: AppState, c: app.odin.core.Campaign, e: Entry, save: (Entry) -> Unit, cols: Int) {
    Box(Modifier.fillMaxWidth()) {
        val gap = Arrangement.spacedBy(12.dp)
        when (cols) {
            1 -> Column(Modifier.fillMaxWidth(), verticalArrangement = gap) {
                PlayerCombatMain(state, c, e, save)
                PlayerSkillsColumn(state, e, save)
            }
            else -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = gap) { PlayerCombatMain(state, c, e, save) }
                Column(Modifier.weight(1f), verticalArrangement = gap) { PlayerSkillsColumn(state, e, save) }
                if (cols == 3) Column(Modifier.weight(1f), verticalArrangement = gap) {
                    SectionTitle("Rasgos")
                    PlayerFeaturesTab(e, save)
                }
            }
        }
    }
}

/** Columna de combate: CA, PG, velocidad, características, ataques, acciones y compañeros. */
@Composable
private fun PlayerCombatMain(state: AppState, c: app.odin.core.Campaign, e: Entry, save: (Entry) -> Unit) {
    val colors = Yg.c
    val s = e.stats ?: StatBlock()
    val p = e.player ?: PlayerProfile()
    fun setS(ns: StatBlock) = save(e.copy(stats = ns))
    fun setP(np: PlayerProfile) = save(e.copy(player = np))
    val dexMod = abilityModifier(s.abilities[Ability.DEX.key] ?: 10)
    var hpOpen by remember(e.id) { mutableStateOf(false) }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.Bottom,
    ) {
        NumberBox(termShort("ac"), s.armorClass, Modifier.width(80.dp)) { setS(s.copy(armorClass = it.coerceIn(0, 40))) }
        HpChipButton(s, onClick = { hpOpen = true })
        YTextField(s.speed, { setS(s.copy(speed = it)) }, Modifier.width(120.dp), label = term("speed"))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            YText(term("initiative"), style = Yg.type.small, color = colors.muted, maxLines = 1)
            RollText(formatModifier(dexMod), Yg.type.heading) { state.roll("${e.name}: iniciativa" to formatModifier(dexMod)) }
        }
        NumberBox(termShort("prof"), p.proficiency(), Modifier.width(104.dp), maxDigits = 2) { v ->
            setP(p.copy(proficiencyBonus = v.coerceIn(0, 20)).withoutOverridesFor(null))
        }
    }

    SectionTitle(term("abilities"))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Ability.entries.forEach { ab ->
            val shortName = termShort(ab.key)
            val abilityName = term(ab.key)
            val score = s.abilities[ab.key] ?: 10
            Column(
                Modifier.width(86.dp).clip(YShape).background(colors.bg)
                    .border(1.dp, colors.line, YShape)
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                YText(shortName, style = Yg.type.small, color = colors.muted)
                RollText(formatModifier(abilityModifier(score)), Yg.type.title) { state.roll("${e.name}: prueba de $abilityName" to formatModifier(abilityModifier(score))) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    YText(
                        "−",
                        style = Yg.type.label,
                        color = colors.danger,
                        modifier = Modifier.clickable {
                            save(e.copy(stats = s.copy(abilities = s.abilities + (ab.key to (score - 1).coerceAtLeast(1))), player = p.withoutOverridesFor(ab)))
                        }.padding(horizontal = 4.dp),
                    )
                    YText("$score", style = Yg.type.small, color = colors.muted)
                    YText(
                        "+",
                        style = Yg.type.label,
                        color = colors.accent,
                        modifier = Modifier.clickable {
                            save(e.copy(stats = s.copy(abilities = s.abilities + (ab.key to (score + 1).coerceAtMost(30))), player = p.withoutOverridesFor(ab)))
                        }.padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }

    SectionTitle("Ataques")
    s.attacks.forEachIndexed { idx, atk ->
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            YTextField(atk.name, { v -> setS(s.copy(attacks = s.attacks.replaceAt(idx, atk.copy(name = v)))) }, Modifier.weight(1f).widthIn(min = 140.dp), placeholder = "Espada larga")
            YTextField(atk.bonus, { v -> setS(s.copy(attacks = s.attacks.replaceAt(idx, atk.copy(bonus = v)))) }, Modifier.width(74.dp), placeholder = "+5")
            YTextField(atk.damage, { v -> setS(s.copy(attacks = s.attacks.replaceAt(idx, atk.copy(damage = v)))) }, Modifier.width(140.dp), placeholder = "1d8+3 cortante")
            YIconButton(Icons.Outlined.Casino, "Tirar ataque y daño", onClick = {
                state.roll(*listOfNotNull(
                    atk.bonus.takeIf { it.isNotBlank() }?.let { "${atk.name}: ataque" to it },
                    atk.damage.takeIf { it.isNotBlank() }?.let { "${atk.name}: daño" to it },
                ).toTypedArray())
            })
            YIconButton(Icons.Outlined.Close, "Quitar ataque", onClick = {
                setS(s.copy(attacks = s.attacks.filterIndexed { j, _ -> j != idx }))
            })
        }
    }
    YButton("Ataque", onClick = { setS(s.copy(attacks = s.attacks + Attack(""))) }, icon = Icons.Outlined.Add)
    PlayerResourcesSection(state, c, e, save)
    PlayerActionsSection(state, e, save)
    PlayerCompanionsSection(state, c, e, save)
    if (hpOpen) HpDialog(e.name, s, p, onSave = { hp, saves -> save(PartyRest.withHp(e, hp, saves)) }, onDismiss = { hpOpen = false })
}

/** Columna de salvaciones, habilidades y otras competencias. */
@Composable
private fun PlayerSkillsColumn(state: AppState, e: Entry, save: (Entry) -> Unit) {
    val colors = Yg.c
    val s = e.stats ?: StatBlock()
    val p = e.player ?: PlayerProfile()
    fun setP(np: PlayerProfile) = save(e.copy(player = np))

    SectionTitle(term("saves"))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Ability.entries.forEach { ab ->
            val abilityName = term(ab.key)
            val isSave = ab.key in s.savingThrows
            Row(
                Modifier.widthIn(min = 172.dp).clip(YShape).background(colors.bg)
                    .border(1.dp, if (isSave) colors.accent else colors.line, YShape)
                    .clickable {
                        val nextSaves = if (isSave) s.savingThrows - ab.key else s.savingThrows + ab.key
                        save(e.copy(stats = s.copy(savingThrows = nextSaves), player = p.copy(saveOverrides = p.saveOverrides - ab.key)))
                    }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                YText(if (isSave) "●" else "○", style = Yg.type.label, color = if (isSave) colors.accent else colors.muted)
                YText(abilityName, style = Yg.type.small, color = colors.text, modifier = Modifier.weight(1f))
                RollText(formatModifier(e.saveTotal(ab)), Yg.type.label) { state.roll("${e.name}: salvación de $abilityName" to formatModifier(e.saveTotal(ab))) }
            }
        }
    }

    SectionTitle(term("skills"))
    YText("Toca una habilidad para alternar: ○ sin competencia · ● competente · ◆ pericia", style = Yg.type.small, color = colors.muted)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Skill.entries.forEach { sk ->
            val skillName = term(sk.key)
            val abilityShort = termShort(sk.ability.key)
            val prof = p.skills[sk.key] ?: Proficiency.NONE
            val mark = when (prof) {
                Proficiency.NONE -> "○"
                Proficiency.PROFICIENT -> "●"
                Proficiency.EXPERTISE -> "◆"
            }
            val nextProf = when (prof) {
                Proficiency.NONE -> Proficiency.PROFICIENT
                Proficiency.PROFICIENT -> Proficiency.EXPERTISE
                Proficiency.EXPERTISE -> Proficiency.NONE
            }
            Row(
                Modifier.widthIn(min = 224.dp).clip(YShape).background(colors.bg)
                    .border(1.dp, if (prof != Proficiency.NONE) colors.accent else colors.line, YShape)
                    .clickable {
                        val nextSkills = if (nextProf == Proficiency.NONE) p.skills - sk.key else p.skills + (sk.key to nextProf)
                        setP(p.copy(skills = nextSkills, skillOverrides = p.skillOverrides - sk.key))
                    }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                YText(mark, style = Yg.type.label, color = if (prof != Proficiency.NONE) colors.accent else colors.muted)
                YText("$skillName ($abilityShort)", style = Yg.type.small, color = colors.text, modifier = Modifier.weight(1f))
                RollText(formatModifier(e.skillTotal(sk)), Yg.type.label) { state.roll("${e.name}: $skillName" to formatModifier(e.skillTotal(sk))) }
            }
        }
    }

    OtherProficienciesSection(p, ::setP)
}

@Composable
private fun OtherProficienciesSection(p: PlayerProfile, setP: (PlayerProfile) -> Unit) {
    val colors = Yg.c
    var draft by remember { mutableStateOf("") }
    fun addProf() {
        val t = draft.trim()
        if (t.isNotEmpty() && p.otherProficiencies.none { it.equals(t, ignoreCase = true) }) {
            setP(p.copy(otherProficiencies = p.otherProficiencies + t))
        }
        draft = ""
    }

    SectionTitle("Otras competencias")
    if (p.otherProficiencies.isEmpty()) {
        YText("Sin otras competencias registradas.", style = Yg.type.small, color = colors.muted)
    } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            p.otherProficiencies.forEach { prof ->
                Row(
                    Modifier.clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape)
                        .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    YText(prof, style = Yg.type.small, color = colors.text, maxLines = 1)
                    Box(
                        Modifier.clip(YShape).clickable(role = Role.Button) {
                            setP(p.copy(otherProficiencies = p.otherProficiencies.filterNot { it == prof }))
                        }.padding(2.dp),
                    ) {
                        YIcon(Icons.Outlined.Close, "Quitar $prof", tint = colors.muted, size = 14.dp)
                    }
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        YTextField(
            draft,
            { draft = it },
            Modifier.weight(1f).onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && (ev.key == Key.Enter || ev.key == Key.NumPadEnter)) {
                    addProf(); true
                } else false
            },
            placeholder = "Armas marciales, Armadura ligera, Herramientas de ladrón…",
        )
        YButton("Agregar", onClick = ::addProf, icon = Icons.Outlined.Add, enabled = draft.isNotBlank())
    }
}

@Composable
internal fun StatPill(label: String, value: String) {
    val colors = Yg.c
    Column(
        Modifier.widthIn(min = 84.dp).clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        YText(label, style = Yg.type.small, color = colors.muted, maxLines = 1)
        YText(value, style = Yg.type.heading, color = colors.text, maxLines = 1)
    }
}

/** Pestaña Rasgos de la hoja completa de PJ: agrupados por origen (con nivel de clase), con formato y edición. */
@Composable
internal fun PlayerFeaturesTab(e: Entry, save: (Entry) -> Unit) {
    val colors = Yg.c
    val p = e.player ?: PlayerProfile()
    fun setP(np: PlayerProfile) = save(e.copy(player = np))
    val expanded = remember(e.id) { mutableStateMapOf<Int, Boolean>() }
    val editing = remember(e.id) { mutableStateMapOf<Int, Boolean>() }
    val classLevels = remember(p.classes) { p.classes.associate { it.name.lowercase() to it.level } }

    if (p.features.isEmpty()) {
        YText("Sin rasgos registrados todavía.", style = Yg.type.small, color = colors.muted)
    } else {
        val grouped = p.features.withIndex().groupBy { it.value.source.ifBlank { "Otros" } }
        grouped.forEach { (source, items) ->
            val lvl = classLevels[source.lowercase()]
            val header = if (lvl != null) "$source (nivel $lvl)" else source
            SectionTitle(header)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items.forEach { (idx, feat) ->
                    val open = expanded[idx] == true
                    val isEdit = editing[idx] == true
                    Column(
                        Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().clickable { expanded[idx] = !open },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            YIcon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = colors.muted, size = 18.dp)
                            YText(feat.name.ifBlank { "Rasgo sin nombre" }, style = Yg.type.label, modifier = Modifier.weight(1f))
                            if (open) {
                                YButton(if (isEdit) "Ver" else "Editar", onClick = { editing[idx] = !isEdit })
                            }
                            YIconButton(Icons.Outlined.Close, "Quitar rasgo", onClick = {
                                setP(p.copy(features = p.features.filterIndexed { j, _ -> j != idx }))
                            })
                        }
                        if (open) {
                            if (isEdit) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    YTextField(feat.name, { v -> setP(p.copy(features = p.features.replaceAt(idx, feat.copy(name = v)))) }, Modifier.width(220.dp), label = "Nombre")
                                    YTextField(feat.source, { v -> setP(p.copy(features = p.features.replaceAt(idx, feat.copy(source = v)))) }, Modifier.width(180.dp), label = "Origen", placeholder = "Raza, clase o Dote")
                                }
                                YTextField(feat.text, { v -> setP(p.copy(features = p.features.replaceAt(idx, feat.copy(text = v)))) }, Modifier.fillMaxWidth(), label = "Descripción", singleLine = false)
                            } else if (feat.text.isBlank()) {
                                YText("Sin descripción.", style = Yg.type.small, color = colors.muted)
                            } else {
                                MarkdownText(feat.text)
                            }
                        }
                    }
                }
            }
        }
    }

    YButton(
        "Rasgo",
        onClick = {
            val newIdx = p.features.size
            expanded[newIdx] = true
            editing[newIdx] = true
            setP(p.copy(features = p.features + Feature("", "Otros", "")))
        },
        icon = Icons.Outlined.Add,
    )
}
