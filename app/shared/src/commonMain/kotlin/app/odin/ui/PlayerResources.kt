@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Entry
import app.odin.core.PartyRest
import app.odin.core.newId
import app.odin.core.nowMillis
import app.odin.core.system.Descanso
import app.odin.core.system.Recurso
import app.odin.core.system.rules
import app.odin.ui.kit.*

/** Inspiración y recursos con sus usos a la mano (Furia 2 de 3). No dibuja nada si el PJ no tiene. */
@Composable
internal fun ResourceCounters(state: AppState, c: Campaign, e: Entry) {
    val p = e.player ?: return
    val inspiration = c.rules.recursos.firstOrNull { it.id == PartyRest.INSPIRATION }
    val counters = PartyRest.counters(c.rules, e)
    if (inspiration == null && counters.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        if (inspiration != null) YCheckbox(p.inspired, { on ->
            state.update { camp -> camp.copy(entries = camp.entries.map { if (it.id == e.id) it.copy(player = it.player?.copy(inspired = on)) else it }) }
        }, inspiration.nombre)
        counters.forEach { r ->
            val max = PartyRest.resourceMax(c.rules, e, r.id) ?: 0
            val left = PartyRest.resourceRemaining(c.rules, e, r.id) ?: 0
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                YText("${r.nombre} $left de $max", style = Yg.type.label, color = if (left == 0) Yg.c.muted else Yg.c.text)
                YIconButton(Icons.Outlined.Remove, "Gastar ${r.nombre}", { if (left > 0) state.update { PartyRest.spendResource(it, e.id, r.id, now = nowMillis()) } })
                YIconButton(Icons.Outlined.Add, "Recuperar ${r.nombre}", { if (left < max) state.update { PartyRest.restoreResource(it, e.id, r.id, now = nowMillis()) } })
            }
        }
    }
}

/** En la hoja: los contadores y, abajo, los recursos propios para nombrarlos y decir cuándo se recargan. */
@Composable
internal fun PlayerResourcesSection(state: AppState, c: Campaign, e: Entry, save: (Entry) -> Unit) {
    val p = e.player ?: return
    val rests = c.rules.descansos
    fun set(next: List<Recurso>) = save(e.copy(player = p.copy(resources = next, resourcesUsed = p.resourcesUsed.filterKeys { k -> p.resources.none { it.id == k } || next.any { it.id == k } })))
    SectionTitle("Recursos")
    ResourceCounters(state, c, e)
    p.resources.forEachIndexed { i, r ->
        fun change(next: Recurso) = set(p.resources.replaceAt(i, next))
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.Bottom) {
            YTextField(r.nombre, { change(r.copy(nombre = it)) }, Modifier.width(180.dp), label = "Nombre", placeholder = "Furia, Ki…")
            NumberBox("Usos", r.maximo.toIntOrNull() ?: 0, maxDigits = 3) { change(r.copy(maximo = it.toString())) }
            YPicker("Se recarga con", rechargeLabel(r, rests), listOf<Descanso?>(null) + rests, { it?.nombre ?: NO_RECHARGE }, { rest ->
                // Los descansos van de menor a mayor: lo que vuelve con el corto también vuelve con el largo.
                change(r.copy(recarga = if (rest == null) emptyList() else rests.dropWhile { it.id != rest.id }.map { it.id }))
            })
            YIconButton(Icons.Outlined.Close, "Quitar recurso", { set(p.resources.filterIndexed { j, _ -> j != i }) })
        }
    }
    YButton("Recurso", { set(p.resources + Recurso(newId("rec"), "", "1", rests.map { it.id }.takeLast(1))) }, icon = Icons.Outlined.Add)
}

private const val NO_RECHARGE = "Nada, a mano"

private fun rechargeLabel(r: Recurso, rests: List<Descanso>): String = rests.firstOrNull { it.id in r.recarga }?.nombre ?: NO_RECHARGE
