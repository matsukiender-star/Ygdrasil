@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Entry
import app.odin.core.PartyRest
import app.odin.core.StatBlock
import app.odin.core.abilityModifier
import app.odin.core.formatModifier
import app.odin.core.system.*
import app.odin.ui.kit.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove

/** Iniciativa que se tira al tocarla, con la fórmula del sistema. */
@Composable
internal fun InitiativeRoll(state: AppState, e: Entry) {
    val rules = LocalSystem.current
    val label = "${e.name}: iniciativa"
    val dex = formatModifier(abilityModifier(e.stats?.abilities?.get("dex") ?: 10))
    val own = if (rules.isGeneric) SystemRegistry.rollable(rules, rules.combate.iniciativa, rules.computeFor(e))?.toString() ?: return else null
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        YText(term("initiative"), style = Yg.type.small, color = Yg.c.muted, maxLines = 1)
        RollText(own ?: dex, Yg.type.title) { state.roll(label to (own ?: dex)) }
    }
}

private fun number(v: Double?): String = (v ?: 0.0).let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }

/** Los atributos de un sistema que no es 5e. Tocar el valor lo tira; con [save], − y + lo cambian. */
@Composable
internal fun SystemAbilities(state: AppState, e: Entry, save: ((Entry) -> Unit)?) {
    val rules = LocalSystem.current
    val values = rules.computeFor(e)
    val colors = Yg.c
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rules.atributos.forEach { a ->
            val score = values[a.id] ?: 0.0
            val mod = values["mod_${a.id}"]
            val rolled = (mod ?: score).toInt()
            fun set(n: Double) = save?.invoke(e.copy(sheet = e.sheet + (a.id to number(n))))
            Column(
                Modifier.widthIn(min = 92.dp).background(colors.bg, YShape).border(1.dp, colors.line, YShape).padding(8.dp),
                Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally,
            ) {
                YText(a.nombre, style = Yg.type.small, color = colors.muted, maxLines = 1)
                RollText(if (mod != null) formatModifier(rolled) else number(score), Yg.type.title) { state.rollCheck("${e.name}: ${a.nombre}" to rolled) }
                if (save != null) Row(verticalAlignment = Alignment.CenterVertically) {
                    YIconButton(Icons.Outlined.Remove, "Bajar ${a.nombre}", { set(score - 1) })
                    if (mod != null) YText(number(score), style = Yg.type.small, color = colors.muted)
                    YIconButton(Icons.Outlined.Add, "Subir ${a.nombre}", { set(score + 1) })
                } else if (mod != null) YText(number(score), style = Yg.type.small, color = colors.muted)
            }
        }
    }
}

/** La hoja de un PJ armada con la plantilla del sistema: sirve para cualquiera que no sea 5e. */
@Composable
internal fun SystemSheet(state: AppState, c: Campaign, e: Entry, save: (Entry) -> Unit) {
    val rules = c.rules
    val s = e.stats ?: StatBlock()
    val values = rules.computeFor(e)
    var hpOpen by remember(e.id) { mutableStateOf(false) }
    fun put(key: String, value: String?) = save(e.copy(sheet = if (value == null) e.sheet - key else e.sheet + (key to value)))

    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.Bottom) {
            NumberBox(term("ac"), s.armorClass, Modifier.width(100.dp)) { save(e.copy(stats = s.copy(armorClass = it))) }
            HpChipButton(s, onClick = { hpOpen = true })
            YTextField(s.speed, { save(e.copy(stats = s.copy(speed = it))) }, Modifier.width(120.dp), label = term("speed"))
            NumberBox(term("level"), values["nivel"]?.toInt() ?: 0, Modifier.width(90.dp), maxDigits = 3) { put("nivel", "$it") }
            InitiativeRoll(state, e)
        }
        SectionTitle(term("abilities"))
        SystemAbilities(state, e, save)
        if (rules.derivados.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rules.derivados.forEach { StatPill(it.nombre, number(values[it.id])) }
        }
        for ((title, list) in listOf(term("skills") to rules.habilidades, term("saves") to rules.salvaciones)) if (list.isNotEmpty()) {
            SectionTitle(title)
            FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(6.dp), maxItemsInEachRow = 3) {
                list.forEach { h -> SkillRow(state, rules, e, h, values[h.id]?.toInt() ?: 0, Modifier.weight(1f).widthIn(min = 300.dp)) { k, v -> put(k, v) } }
            }
        }
        rules.hojaPj.forEach { section ->
            val fields = section.campos.filter { it.tipo == TipoCampo.TEXTO || it.tipo == TipoCampo.TEXTO_LARGO || it.tipo == TipoCampo.NUMERO }
            if (fields.isEmpty()) return@forEach
            SectionTitle(section.titulo)
            fields.forEach { f ->
                YTextField(e.sheet[f.id].orEmpty(), { put(f.id, it) }, Modifier.fillMaxWidth(), label = f.nombre.ifBlank { f.id }, singleLine = f.tipo != TipoCampo.TEXTO_LARGO)
            }
        }
        PlayerAttacks(state, s) { save(e.copy(stats = it)) }
        PlayerResourcesSection(state, c, e, save)
        PlayerActionsSection(state, e, save)
        PlayerCompanionsSection(state, c, e, save)
    }
    if (hpOpen) HpDialog(e.name, s, e.player, onSave = { hp, saves -> save(PartyRest.withHp(e, hp, saves)) }, onDismiss = { hpOpen = false })
}

/** Una habilidad: se tira al tocar su valor. Si se cambia a mano, ese número manda hasta darle «Calcular». */
@Composable
private fun SkillRow(state: AppState, rules: SystemTemplate, e: Entry, h: Habilidad, value: Int, modifier: Modifier, put: (String, String?) -> Unit) {
    val own = h.id in e.sheet
    Row(
        modifier.background(Yg.c.bg, YShape).border(1.dp, if (own) Yg.c.accent else Yg.c.line, YShape).padding(horizontal = 10.dp, vertical = 2.dp),
        Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
    ) {
        YText(h.nombre, Modifier.weight(1f), maxLines = 1)
        if (rules.entrenamiento.isNotEmpty()) {
            val at = rules.entrenamiento.indexOfFirst { it.id == e.sheet[GRADE + h.id] }.coerceAtLeast(0)
            YText(rules.entrenamiento[at].nombre, Modifier.clickable(role = Role.Button) { put(GRADE + h.id, rules.entrenamiento[(at + 1) % rules.entrenamiento.size].id) }.padding(6.dp), style = Yg.type.small, color = Yg.c.accent)
        }
        if (own) YText("Calcular", Modifier.clickable(role = Role.Button) { put(h.id, null) }.padding(6.dp), style = Yg.type.small, color = Yg.c.accent)
        YIconButton(Icons.Outlined.Remove, "Bajar ${h.nombre}", { put(h.id, "${value - 1}") })
        RollText("$value", Yg.type.heading) { state.rollCheck("${e.name}: ${h.nombre}" to value) }
        YIconButton(Icons.Outlined.Add, "Subir ${h.nombre}", { put(h.id, "${value + 1}") })
    }
}
