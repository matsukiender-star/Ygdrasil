package app.odin.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Entry
import app.odin.core.abilityModifier
import app.odin.core.formatModifier
import app.odin.core.playerLevel
import app.odin.core.system.Clase
import app.odin.core.system.LevelChoice
import app.odin.core.system.Progression
import app.odin.core.system.SystemTemplate
import app.odin.core.system.rules
import app.odin.core.totalLevel
import app.odin.ui.kit.*
import app.odin.ui.tools.ToolButtons
import kotlin.random.Random

/** «Subir de nivel», o «Crear paso a paso» si el personaje todavía no tiene clase. Solo si el sistema trae clases. */
@Composable
internal fun LevelButtons(state: AppState, c: Campaign, e: Entry) {
    val rules = c.rules
    val p = e.player ?: return
    if (rules.clases.isEmpty()) return
    var open by remember(e.id) { mutableStateOf(false) }
    val fresh = p.classes.none { it.name.isNotBlank() }
    if (fresh && e.playerLevel() > 0) return // su nivel está escrito a mano: primero se pone su clase
    if (!fresh && p.totalLevel() >= Progression.MAX_LEVEL) return
    YButton(if (fresh) "Crear paso a paso" else "Subir de nivel", { open = true }, kind = if (fresh) YButtonKind.FILLED else YButtonKind.OUTLINE)
    if (open) if (fresh) NewPlayerDialog(state, rules, e) { open = false } else LevelUpDialog(state, rules, e) { open = false }
}

@Composable
private fun LevelUpDialog(state: AppState, rules: SystemTemplate, e: Entry, onDismiss: () -> Unit) {
    val p = e.player ?: return
    val mine = p.classes.mapNotNull { Progression.classOf(rules, it.name) }
    var clase by remember { mutableStateOf<Clase?>(mine.firstOrNull() ?: rules.clases.first()) }
    val next = clase?.let { Progression.next(rules, e, it) } ?: return
    var hp by remember(clase) { mutableStateOf(next.averageHp) }
    var subclass by remember(clase) { mutableStateOf("") }
    var boosts by remember(clase) { mutableStateOf(emptyMap<String, Int>()) }
    var feat by remember(clase) { mutableStateOf("") }
    val muted = Yg.c.muted
    YDialog("Subir a nivel ${next.total}", onDismiss, maxWidth = 620.dp, actions = {
        YButton("Cancelar", onDismiss)
        YButton("Subir de nivel", {
            onDismiss()
            state.saveEntry(Progression.levelUp(rules, e, next.clase, LevelChoice(hp, subclass.trim(), boosts.filterValues { it > 0 }, feat)))
            state.notify("${e.name} ya es nivel ${next.total}. Revisa sus conjuros y ataques.")
        }, kind = YButtonKind.FILLED)
    }) {
        YPicker("Clase", "${next.clase.nombre} ${next.level}", (mine + rules.clases).distinct(), { k -> if (k in mine) k.nombre else "${k.nombre} (multiclase)" }, { clase = it })
        if (next.clase !in mine) YText("Lo que da empezar una segunda clase (competencias, requisitos) se revisa y se escribe a mano.", style = Yg.type.small, color = muted)
        if (next.features.isNotEmpty()) Gains("Rasgos nuevos", next.features)
        if (next.pickSubclass) {
            YTextField(subclass, { subclass = it }, Modifier.fillMaxWidth(), label = "Subclase", placeholder = "Escríbela o elige la del SRD")
            ToolButtons { next.clase.subclases.forEach { s -> YButton(s.nombre, { subclass = s.nombre }) } }
        }
        YText("PUNTOS DE GOLPE", style = Yg.type.label, color = muted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            NumberStepper(null, hp, 1, 99) { hp = it }
            YButton("Promedio (${next.averageHp})", { hp = next.averageHp })
            // El promedio ya trae Constitución y raza: la tirada suma lo mismo.
            YButton("Tirar d${next.clase.dado}", { hp = (next.averageHp - next.clase.dado / 2 - 1 + Random.nextInt(1, next.clase.dado + 1)).coerceAtLeast(1) })
        }
        if (next.improves) {
            YText("MEJORA DE CARACTERÍSTICA O DOTE", style = Yg.type.label, color = muted)
            YText("Reparte 2 puntos, o escribe una dote.", style = Yg.type.small, color = muted)
            ScoreSteppers(rules, e, boosts, left = if (feat.isBlank()) 2 - boosts.values.sum() else 0) { boosts = it }
            YTextField(feat, { feat = it; if (it.isNotBlank()) boosts = emptyMap() }, Modifier.fillMaxWidth(), label = "Dote", placeholder = "Nombre de la dote")
        }
        val before = p.spellcasting?.slots.orEmpty()
        if (next.slots.isNotEmpty() && next.slots != before) Gains("Espacios de conjuro", listOf(next.slots.entries.joinToString(" · ") { (l, n) -> "nivel $l: $n" }))
        if (next.spells.isNotEmpty()) Gains("Conjuros", next.spells)
        if (next.resources.isNotEmpty()) Gains("Usos", next.resources)
        if (rules.fuente.isNotBlank()) YText("Números del ${rules.fuente} (${rules.licencia}). El texto de cada rasgo va en la pestaña Rasgos.", style = Yg.type.small, color = muted)
    }
}

@Composable
private fun ScoreSteppers(rules: SystemTemplate, e: Entry, boosts: Map<String, Int>, left: Int, onChange: (Map<String, Int>) -> Unit) = ToolButtons {
    rules.atributos.forEach { a ->
        val base = e.stats?.abilities?.get(a.id) ?: 10
        val up = boosts[a.id] ?: 0
        Column {
            YText("${a.corto} ${base + up} (${formatModifier(abilityModifier(base + up))})", style = Yg.type.small, color = if (up > 0) Yg.c.accent else Yg.c.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                YButton("−", { onChange(boosts + (a.id to up - 1)) }, enabled = up > 0)
                YButton("+", { onChange(boosts + (a.id to up + 1)) }, enabled = left > 0 && base + up < 20)
            }
        }
    }
}

@Composable
private fun Gains(title: String, lines: List<String>) = Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    YText(title.uppercase(), style = Yg.type.label, color = Yg.c.muted)
    lines.forEach { YText(it) }
}
