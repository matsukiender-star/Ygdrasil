package app.odin.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.Entry
import app.odin.core.abilityModifier
import app.odin.core.formatModifier
import app.odin.core.nowMillis
import app.odin.core.system.NewPlayer
import app.odin.core.system.Progression
import app.odin.core.system.Raza
import app.odin.core.system.SystemTemplate
import app.odin.ui.kit.*
import app.odin.ui.tools.ToolButtons

private enum class ScoreWay(val label: String) { ARRAY("15, 14, 13, 12, 10 y 8"), POINTS("Por puntos"), ROLL("Tirar 4d6") }

/** Crear un personaje de nivel 1: clase, raza, características y habilidades. Llena la ficha [e], que sigue siendo la misma. */
@Composable
internal fun NewPlayerDialog(state: AppState, rules: SystemTemplate, e: Entry, onDismiss: () -> Unit) {
    val muted = Yg.c.muted
    val keys = rules.atributos.map { it.id }
    var name by remember { mutableStateOf(e.name.takeUnless { it.endsWith(" sin nombre") }.orEmpty()) }
    var player by remember { mutableStateOf(e.player?.playerName.orEmpty()) }
    var background by remember { mutableStateOf(e.player?.background.orEmpty()) }
    var clase by remember { mutableStateOf(rules.clases.first()) }
    var raza by remember { mutableStateOf<Raza?>(rules.razas.firstOrNull()) }
    var way by remember { mutableStateOf(ScoreWay.ARRAY) }
    var scores by remember { mutableStateOf(keys.zip(Progression.standardArray).toMap()) }
    var extra by remember { mutableStateOf(emptyMap<String, Int>()) }
    var skills by remember { mutableStateOf(emptySet<String>()) }
    val options = rules.habilidades.filter { clase.habilidades.isEmpty() || it.id in clase.habilidades }.filter { it.id !in raza?.habilidades.orEmpty() }
    val final = keys.associateWith { (scores[it] ?: 10) + (raza?.sumas?.get(it) ?: 0) + (extra[it] ?: 0) }
    val spent = if (way == ScoreWay.POINTS) Progression.pointCost(scores.values) else null
    val tooMany = spent != null && spent > Progression.POINTS

    YDialog("Crear personaje", onDismiss, maxWidth = 680.dp, actions = {
        YButton("Cancelar", onDismiss)
        YButton("Crear", {
            onDismiss()
            val made = Progression.create(rules, e.id, NewPlayer(name, clase, raza, final, skills, player.trim(), background.trim()), nowMillis())
            // Lo que ya tenía la ficha (retrato, notas, inventario) se queda.
            state.saveEntry(e.copy(name = made.name, stats = made.stats, player = made.player))
            state.notify("Listo. Faltan su equipo" + if (clase.magia.isNotBlank()) " y sus conjuros." else ".")
        }, kind = YButtonKind.FILLED, enabled = name.isNotBlank() && !tooMany)
    }) {
        Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                YTextField(name, { name = it }, Modifier.weight(1f), label = "Nombre")
                YTextField(player, { player = it }, Modifier.weight(1f), label = "Lo juega")
            }
            ToolButtons {
                YPicker("Clase", clase.nombre, rules.clases, { it.nombre }, { clase = it; skills = emptySet() })
                if (rules.razas.isNotEmpty()) YPicker("Raza", raza?.nombre ?: "Otra", rules.razas + null, { it?.nombre ?: "Otra" }, { raza = it; extra = emptyMap() })
                YTextField(background, { background = it }, Modifier.width(200.dp), label = "Trasfondo", placeholder = "Acólito, soldado…")
            }
            YText("CARACTERÍSTICAS", style = Yg.type.label, color = muted)
            ToolButtons {
                ScoreWay.entries.forEach { w ->
                    YButton(w.label, {
                        way = w
                        scores = when (w) {
                            ScoreWay.ARRAY -> keys.zip(Progression.standardArray).toMap()
                            ScoreWay.POINTS -> keys.associateWith { 8 }
                            ScoreWay.ROLL -> keys.zip(Progression.rollScores()).toMap()
                        }
                    }, kind = if (way == w) YButtonKind.FILLED else YButtonKind.OUTLINE)
                }
            }
            if (spent != null) YText("Puntos: $spent de ${Progression.POINTS}", color = if (tooMany) Yg.c.danger else Yg.c.text)
            else YText("Elige qué valor va en cada una; el que tenía pasa a la otra.", style = Yg.type.small, color = muted)
            raza?.nota?.takeIf { it.isNotBlank() }?.let { YText(it, style = Yg.type.small, color = muted) }
            ToolButtons {
                rules.atributos.forEach { a ->
                    val v = scores[a.id] ?: 10
                    Column(Modifier.width(150.dp), Arrangement.spacedBy(4.dp)) {
                        YText("${a.nombre}: ${final[a.id]} (${formatModifier(abilityModifier(final[a.id] ?: 10))})", style = Yg.type.label)
                        if (way == ScoreWay.POINTS) NumberStepper(null, v, 8, 15) { scores = scores + (a.id to it) }
                        else YPicker(null, "$v", scores.values.distinct().sortedDescending(), { "$it" }, { pick ->
                            val from = scores.entries.first { it.value == pick }.key
                            scores = scores + (a.id to pick) + (from to v)
                        })
                        if (!raza?.nota.isNullOrBlank()) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            val up = extra[a.id] ?: 0
                            YButton("−", { extra = extra + (a.id to up - 1) }, enabled = up > 0)
                            YText("+$up")
                            YButton("+", { extra = extra + (a.id to up + 1) }, enabled = up < 2 && extra.values.sum() < 3)
                        }
                    }
                }
            }
            YText("HABILIDADES: ELIGE ${clase.elegir} (LLEVAS ${skills.size})", style = Yg.type.label, color = if (skills.size > clase.elegir) Yg.c.danger else muted)
            ToolButtons {
                options.forEach { h -> YButton(h.nombre, { skills = if (h.id in skills) skills - h.id else skills + h.id }, kind = if (h.id in skills) YButtonKind.FILLED else YButtonKind.OUTLINE) }
            }
            YText("Empieza con ${clase.dado + abilityModifier(final["con"] ?: 10) + (raza?.pg ?: 0)} ${termShort("hp")}. Competencias: ${clase.competencias.joinToString(", ").lowercase()}.", style = Yg.type.small, color = muted)
        }
    }
}
