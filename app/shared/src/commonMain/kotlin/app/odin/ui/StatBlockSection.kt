@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.outlined.Casino
import app.odin.core.PartyRest
import app.odin.core.DiceFormula
import app.odin.ui.kit.YTooltip
import androidx.compose.ui.unit.dp
import app.odin.core.Ability
import app.odin.core.Attack
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.Nivel20Import
import app.odin.core.StatBlock
import app.odin.core.abilityModifier
import app.odin.core.formatModifier
import app.odin.core.nowMillis
import app.odin.core.withNivel20
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg

/** Mini hoja de personaje (5e) y la importación de una ficha de Nivel 20 desde un archivo. */
@Composable
fun StatBlockSection(state: AppState, e: Entry, save: (Entry) -> Unit) {
    val colors = Yg.c
    val creature = e.category == Category.CREATURE
    SectionTitle(if (creature) "Estadísticas" else "Hoja de personaje")
    val s = e.stats
    if (s == null) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            YButton("Agregar mini hoja", { save(e.copy(stats = StatBlock())) }, icon = Icons.Outlined.Add)
            YButton("Importar desde .json", { importNivel20(state, e, save) }, icon = Icons.Outlined.Upload)
        }
        return
    }
    fun set(ns: StatBlock) = save(e.copy(stats = ns))
    var hpOpen by remember(e.id) { mutableStateOf(false) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberBox(termShort("ac"), s.armorClass) { set(s.copy(armorClass = it.coerceIn(0, 40))) }
        HpChipButton(s, onClick = { hpOpen = true })
        YTextField(s.speed, { set(s.copy(speed = it)) }, Modifier.width(120.dp), label = term("speed"))
        val dex = abilityModifier(s.abilities["dex"] ?: 10)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            YText(term("initiative"), style = Yg.type.small, color = colors.muted)
            RollText(formatModifier(dex), Yg.type.title) { state.roll("${e.name}: iniciativa" to formatModifier(dex)) }
        }
        YTextField(s.level, { set(s.copy(level = it)) }, Modifier.width(150.dp), label = "${term("level")} o ${termShort("cr")}")
    }
    if (creature) {
        AttacksEdit(state, s, { importNivel20(state, e, save) }, ::set)
        TraitsEdit(s, ::set)
        AbilitiesEdit(state, e, s, ::set)
    } else {
        AbilitiesEdit(state, e, s, ::set)
        AttacksEdit(state, s, { importNivel20(state, e, save) }, ::set)
    }
    YTextField(s.skills, { set(s.copy(skills = it)) }, label = "${term("skills")} y competencias", placeholder = "Percepción +4, Sigilo +6…", singleLine = false)
    if (!creature) TraitsEdit(s, ::set)
    YTextField(e.externalUrl, { save(e.copy(externalUrl = it)) }, label = "Enlace a la ficha externa", placeholder = "https://…")
    if (e.externalUrl.startsWith("http")) {
        YButton("Abrir ficha en el navegador", { state.platform.open(e.externalUrl) }, icon = Icons.AutoMirrored.Outlined.OpenInNew)
    }
    if (s.source == "nivel20") YText("Importada desde .json", style = Yg.type.small, color = colors.muted)
    val unit = state.settings.distance
    if (unit != app.odin.core.DistanceUnit.FEET && "pie" in s.speed) YText("${term("speed")}: ${unit.convertText(s.speed)}", style = Yg.type.small, color = colors.muted)
    if (hpOpen) HpDialog(e.name, s, e.player, onSave = { hp, saves -> save(PartyRest.withHp(e, hp, saves)) }, onDismiss = { hpOpen = false })
}

@Composable
private fun TraitsEdit(s: StatBlock, set: (StatBlock) -> Unit) {
    YTextField(s.traits, { set(s.copy(traits = it)) }, label = "Rasgos y acciones", placeholder = "Ataque múltiple, resistencias…", singleLine = false)
}

@Composable
private fun AbilitiesEdit(state: AppState, e: Entry, s: StatBlock, set: (StatBlock) -> Unit) {
    val colors = Yg.c
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Ability.entries.forEach { ab ->
            val shortName = termShort(ab.key)
            val abilityName = term(ab.key)
            val score = s.abilities[ab.key] ?: 10
            val isSave = ab.key in s.savingThrows
            Column(
                Modifier.width(72.dp).clip(YShape).background(colors.bg)
                    .border(1.dp, if (isSave) colors.accent else colors.line, YShape)
                    .padding(vertical = 6.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                YText(shortName, style = Yg.type.small, color = colors.muted)
                RollText(formatModifier(abilityModifier(score)), Yg.type.title) {
                    state.roll("${e.name}: prueba de $abilityName" to formatModifier(abilityModifier(score)))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    YText(
                        "−",
                        style = Yg.type.label,
                        color = colors.danger,
                        modifier = Modifier.clickable { set(s.copy(abilities = s.abilities + (ab.key to (score - 1).coerceAtLeast(1)))) }.padding(horizontal = 4.dp),
                    )
                    YText("$score", style = Yg.type.small, color = colors.muted)
                    YText(
                        "+",
                        style = Yg.type.label,
                        color = colors.accent,
                        modifier = Modifier.clickable { set(s.copy(abilities = s.abilities + (ab.key to (score + 1).coerceAtMost(30)))) }.padding(horizontal = 4.dp),
                    )
                }
                YText(
                    if (isSave) "● ${termShort("saves")}" else "○ ${termShort("saves")}",
                    style = Yg.type.small,
                    color = if (isSave) colors.accent else colors.muted,
                    modifier = Modifier.clickable { set(s.copy(savingThrows = if (isSave) s.savingThrows - ab.key else s.savingThrows + ab.key)) },
                )
            }
        }
    }
}

@Composable
private fun AttacksEdit(state: AppState, s: StatBlock, onImport: () -> Unit, set: (StatBlock) -> Unit) {
    val colors = Yg.c
    YText("ATAQUES", style = Yg.type.small, color = colors.muted)
    s.attacks.forEachIndexed { i, a ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            YTextField(a.name, { v -> set(s.copy(attacks = s.attacks.replace(i, a.copy(name = v)))) }, Modifier.weight(1f), placeholder = "Espada larga")
            YTextField(a.bonus, { v -> set(s.copy(attacks = s.attacks.replace(i, a.copy(bonus = v)))) }, Modifier.width(64.dp), placeholder = "+5")
            YTextField(a.damage, { v -> set(s.copy(attacks = s.attacks.replace(i, a.copy(damage = v)))) }, Modifier.width(104.dp), placeholder = "1d8+3")
            YIconButton(Icons.Outlined.Casino, "Tirar ataque y daño de ${a.name.ifBlank { "este ataque" }}", onClick = {
                state.roll(*listOfNotNull(
                    a.bonus.takeIf { DiceFormula.find(it) != null }?.let { "${a.name}: ataque" to it },
                    a.damage.takeIf { DiceFormula.find(it) != null }?.let { "${a.name}: daño" to it },
                ).ifEmpty { listOf(a.name to a.damage) }.toTypedArray())
            })
            YIconButton(Icons.Outlined.Close, "Quitar ataque", onClick = { set(s.copy(attacks = s.attacks.filterIndexed { j, _ -> j != i })) })
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        YButton("Ataque", { set(s.copy(attacks = s.attacks + Attack(""))) }, icon = Icons.Outlined.Add)
        YButton("Importar desde .json", { onImport() }, icon = Icons.Outlined.Upload)
    }
}

/** Texto que tira dados al tocarlo (como en Nivel 20): subrayado punteado del acento y una descripción para el lector. */
@Composable
internal fun RollText(text: String, style: androidx.compose.ui.text.TextStyle, onRoll: () -> Unit) {
    val colors = Yg.c
    YTooltip("Tirar $text") {
        YText(
            text,
            style = style,
            color = colors.accent,
            modifier = Modifier.clip(YShape).clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onRoll)
                .border(1.dp, colors.line, YShape).padding(horizontal = 6.dp),
        )
    }
}

/**
 * Casilla de número. Mientras escribes puede quedar vacía (para cambiar "1" por "5" sin pelear con el campo);
 * el número se guarda en cuanto es válido y, si sales con la casilla vacía, regresa el valor que tenía.
 */
@Composable
internal fun NumberBox(
    label: String?,
    value: Int,
    modifier: Modifier = Modifier.width(74.dp),
    maxDigits: Int = 4,
    placeholder: String? = null,
    range: IntRange? = null,
    onChange: (Int) -> Unit,
) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    YTextField(
        text,
        { t ->
            val digits = t.filter { it.isDigit() }.take(maxDigits)
            val n = digits.toIntOrNull()?.let { if (range != null) it.coerceIn(range) else it }
            text = if (n != null && range != null) n.toString() else digits
            n?.let(onChange)
        },
        modifier.onFocusChanged { if (!it.hasFocus && text.isEmpty()) text = value.toString() },
        label = label,
        placeholder = placeholder,
    )
}

/** Número con botones − y + (y también se puede escribir), limitado a [min]..[max]. */
@Composable
internal fun NumberStepper(label: String?, value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        YButton("−", onClick = { onChange((value - 1).coerceIn(min, max)) }, enabled = value > min)
        NumberBox(label, value, Modifier.width(60.dp), maxDigits = max.toString().length, range = min..max) { onChange(it) }
        YButton("+", onClick = { onChange((value + 1).coerceIn(min, max)) }, enabled = value < max)
    }
}

private fun <T> List<T>.replace(i: Int, v: T): List<T> = mapIndexed { j, x -> if (j == i) v else x }

/**
 * Importa el JSON que el usuario guardó desde Nivel 20 (abriendo la dirección de su personaje con ".json"
 * con su propia sesión). La app no se conecta a Nivel 20: solo lee el archivo.
 */
fun importNivel20(state: AppState, e: Entry, save: (Entry) -> Unit) {
    state.platform.pickOpenFile("Ficha de personaje (.json)", listOf("json")) { path ->
        if (path != null) importNivel20From(state, path, state.entry(e.id) ?: e, save)
    }
}

private fun importNivel20From(state: AppState, path: String, e: Entry, save: (Entry) -> Unit) {
    try {
        val r = Nivel20Import.parse(state.platform.readText(path))
        val after = e.withNivel20(r, "", nowMillis())
        if (e.category == Category.PLAYER && e.stats != null) {
            // Volver a importar un PJ que ya existía: primero se enseña qué cambia (6.10).
            val changes = app.odin.core.PlayerDiff.diff(e, after)
            if (changes.isEmpty()) return state.notify("La ficha importada no trae cambios")
            state.pendingChanges = PendingChanges("Cambios de ${e.name} (.json)", e.id, after, changes)
            return
        }
        save(after)
        val extra = if (r.missing.isEmpty()) "" else " Faltó: ${r.missing.joinToString(", ")}."
        state.notify("Se importó la hoja de ${r.name}.$extra" + if (e.category == Category.PLAYER && e.inventory.items.isNotEmpty()) " El inventario ya tenía cosas y no se cambió." else "")
    } catch (ex: Exception) {
        state.notify(ex.message ?: "No se pudo leer el archivo")
    }
}
