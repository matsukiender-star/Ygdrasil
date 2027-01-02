package app.odin.ui.world

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Entry
import app.odin.core.newId
import app.odin.core.world.Clock
import app.odin.core.world.Clue
import app.odin.core.world.Mystery
import app.odin.ui.AppState
import app.odin.ui.kit.*
import app.odin.ui.tools.ToolButtons
import app.odin.ui.tools.ToolFrame
import app.odin.ui.tools.ToolRow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Relojes de progreso y misterios con sus pistas. En la vista para la mesa solo salen los relojes públicos. */
@Composable
fun ThreatsScreen(state: AppState, c: Campaign) {
    val muted = Yg.c.muted
    if (state.tableView) return PublicClocks(c)
    var chosen by remember { mutableStateOf<String?>(c.clocks.firstOrNull()?.id ?: c.mysteries.firstOrNull()?.id) }
    val clock = c.clocks.firstOrNull { it.id == chosen }
    val mystery = c.mysteries.firstOrNull { it.id == chosen }
    fun save(k: Clock) = state.update("clock:${k.id}") { x -> x.copy(clocks = x.clocks.map { if (it.id == k.id) k else it }) }
    fun save(m: Mystery) = state.update("mystery:${m.id}") { x -> x.copy(mysteries = x.mysteries.map { if (it.id == m.id) m else it }) }
    ToolFrame(chosen, list = {
        YText("RELOJES", style = Yg.type.title)
        c.clocks.forEach { k -> ToolRow(k.name.ifBlank { "Sin nombre" }, if (k.done) "Lleno" else "${k.filled} de ${k.segments}", k.id == chosen) { chosen = k.id } }
        YButton("Reloj", { val k = Clock(newId("rel"), ""); state.update { it.copy(clocks = it.clocks + k) }; chosen = k.id }, icon = Icons.Outlined.Add)
        Spacer(Modifier.height(8.dp))
        YText("MISTERIOS", style = Yg.type.title)
        c.mysteries.forEach { m ->
            val found = m.clues.count { it.found }
            ToolRow(m.truth.ifBlank { "Sin nombre" }, if (m.solved) "Resuelto" else "$found de ${m.clues.size} pistas encontradas" + if (m.missing > 0) " · pocas pistas" else "", m.id == chosen) { chosen = m.id }
        }
        YButton("Misterio", { val m = Mystery(newId("mis"), ""); state.update { it.copy(mysteries = it.mysteries + m) }; chosen = m.id }, icon = Icons.Outlined.Add)
    }) {
        when {
            clock != null -> ClockDetail(state, c, clock, ::save) { state.update { x -> x.copy(clocks = x.clocks.filter { it.id != clock.id }) }; chosen = null }
            mystery != null -> MysteryDetail(state, c, mystery, ::save) { state.update { x -> x.copy(mysteries = x.mysteries.filter { it.id != mystery.id }) }; chosen = null }
            else -> {
                YText("Lo que avanza y lo que se descubre", style = Yg.type.title)
                YText("Un reloj cuenta cuánto falta para que pase algo: el ritual, el ejército que marcha, la paciencia del duque. Llénalo cuando los jugadores fallen o pierdan tiempo.", color = muted)
                YText("Un misterio guarda la verdad y las pistas que llevan a ella. Con tres pistas por verdad, perder una no detiene la historia.", color = muted)
            }
        }
    }
}

@Composable
private fun ClockDetail(state: AppState, c: Campaign, k: Clock, save: (Clock) -> Unit, delete: () -> Unit) {
    YTextField(k.name, { save(k.copy(name = it)) }, Modifier.fillMaxWidth(), label = "Nombre del reloj", placeholder = "El ritual se completa")
    Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
        ClockFace(k, 130.dp) { state.moveClock(k.id, 1) }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            YText(if (k.done) "Lleno" else "${k.filled} de ${k.segments}", style = Yg.type.heading, color = if (k.done) Yg.c.danger else Yg.c.text)
            ToolButtons {
                YButton("Avanzar", { state.moveClock(k.id, 1) }, kind = YButtonKind.FILLED, enabled = !k.done)
                YButton("Regresar", { state.moveClock(k.id, -1) }, enabled = k.filled > 0)
                if (k.filled > 0) YButton("Vaciar", { save(k.copy(filled = 0)) })
            }
        }
    }
    ToolButtons {
        YPicker("Segmentos", "${k.segments}", listOf(3, 4, 6, 8, 10, 12), { "$it" }, { save(k.copy(segments = it, filled = k.filled.coerceAtMost(it))) })
        YPicker("Avanza solo", days(k.everyDays), listOf(0, 1, 2, 3, 5, 7, 10, 14, 30), ::days, { save(k.copy(everyDays = it)) })
        EntryPicker("De quién es", c, k.entryId) { save(k.copy(entryId = it)) }
    }
    YTextField(k.outcome, { save(k.copy(outcome = it)) }, Modifier.fillMaxWidth(), label = "Qué pasa cuando se llena (solo lo ves tú)", singleLine = false)
    YCheckbox(k.public, { save(k.copy(public = it)) }, "Los jugadores lo ven en la vista para la mesa")
    OpenLinked(state, c, k.entryId)
    YButton("Borrar reloj", delete)
}

private fun days(n: Int) = when (n) { 0 -> "No"; 1 -> "Cada día"; 7 -> "Cada 7 días"; else -> "Cada $n días" }

@Composable
private fun MysteryDetail(state: AppState, c: Campaign, m: Mystery, save: (Mystery) -> Unit, delete: () -> Unit) {
    YTextField(m.truth, { save(m.copy(truth = it)) }, Modifier.fillMaxWidth(), label = "Lo que tienen que descubrir", placeholder = "El alcalde le vende gente al culto", singleLine = false)
    YCheckbox(m.solved, { save(m.copy(solved = it)) }, "Ya lo descubrieron")
    if (m.missing > 0) YText(if (m.missing == 1) "Le falta 1 pista para llegar a tres." else "Le faltan ${m.missing} pistas para llegar a tres.", style = Yg.type.small, color = Yg.c.muted)
    m.clues.forEach { clue ->
        fun set(x: Clue) = save(m.copy(clues = m.clues.map { if (it.id == x.id) x else it }))
        Column(Modifier.fillMaxWidth().background(Yg.c.bg, YShape).border(1.dp, Yg.c.line, YShape).padding(10.dp), Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                YTextField(clue.text, { set(clue.copy(text = it)) }, Modifier.weight(1f), label = "Pista", singleLine = false)
                YIconButton(Icons.Outlined.Close, "Borrar pista", { save(m.copy(clues = m.clues - clue)) })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                YCheckbox(clue.found, { set(clue.copy(found = it)) }, "Encontrada")
                EntryPicker(null, c, clue.entryId) { set(clue.copy(entryId = it)) }
                OpenLinked(state, c, clue.entryId)
            }
        }
    }
    ToolButtons {
        YButton("Pista", { save(m.copy(clues = m.clues + Clue(newId("pis"), ""))) }, icon = Icons.Outlined.Add)
        YButton("Borrar misterio", delete)
    }
}

@Composable
private fun EntryPicker(label: String?, c: Campaign, id: String?, pick: (String?) -> Unit) {
    val options = remember(c.entries) { listOf<Entry?>(null) + c.entries.filter { !it.archived }.sortedBy { it.name.lowercase() } }
    YPicker(label, c.entries.firstOrNull { it.id == id }?.name ?: if (label == null) "Dónde o quién la tiene" else "Nadie", options, { it?.name ?: "Ninguna ficha" }, { pick(it?.id) })
}

@Composable
private fun OpenLinked(state: AppState, c: Campaign, id: String?) {
    c.entries.firstOrNull { it.id == id }?.let { e -> YButton("Abrir ${e.name}", { state.openEntryId = e.id }) }
}

@Composable
private fun PublicClocks(c: Campaign) {
    ToolFrame(null, list = { YText("RELOJES", style = Yg.type.title) }) {
        if (c.clocks.isEmpty()) YText("No hay relojes a la vista.", color = Yg.c.muted)
        ToolButtons {
            c.clocks.forEach { k ->
                Column(Modifier.width(180.dp).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ClockFace(k, 130.dp)
                    YText(k.name, style = Yg.type.heading)
                }
            }
        }
    }
}

/** El reloj dibujado: un círculo partido en segmentos. */
@Composable
internal fun ClockFace(k: Clock, size: Dp, onClick: (() -> Unit)? = null) {
    val colors = Yg.c
    val fill = if (k.done) colors.danger else colors.accent
    Canvas(
        Modifier.size(size).then(if (onClick == null || k.done) Modifier else Modifier.clickable(onClickLabel = "Avanzar", role = Role.Button, onClick = onClick))
            .semantics { contentDescription = "${k.name}: ${k.filled} de ${k.segments}" },
    ) {
        val pad = 2.dp.toPx()
        val box = Size(this.size.width - 2 * pad, this.size.height - 2 * pad)
        val step = 360f / k.segments
        drawArc(colors.bg, 0f, 360f, true, Offset(pad, pad), box)
        if (k.filled > 0) drawArc(fill, -90f, step * k.filled, true, Offset(pad, pad), box)
        repeat(k.segments) { i ->
            val a = (i * step - 90f) * PI.toFloat() / 180f
            drawLine(if (i in 1 until k.filled) colors.onAccent else colors.muted, center, Offset(center.x + cos(a) * box.width / 2, center.y + sin(a) * box.height / 2), 1.5.dp.toPx())
        }
        drawArc(colors.muted, 0f, 360f, false, Offset(pad, pad), box, style = Stroke(2.dp.toPx()))
    }
}

/** Mueve un reloj y, si se llena, avisa lo que pasa. */
internal fun AppState.moveClock(id: String, by: Int) {
    val k = campaign?.clocks?.firstOrNull { it.id == id }?.moved(by) ?: return
    update { x -> x.copy(clocks = x.clocks.map { if (it.id == id) it.moved(by) else it }) }
    if (k.done && by > 0) notify("Se llenó: ${k.name}" + if (k.outcome.isBlank()) "" else ". ${k.outcome}")
}
