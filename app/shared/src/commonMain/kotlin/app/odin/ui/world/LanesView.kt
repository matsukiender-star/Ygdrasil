package app.odin.ui.world

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.world.Moon
import app.odin.core.world.MoonPhase
import app.odin.core.world.TimelineLanes
import app.odin.ui.AppState
import app.odin.ui.kit.*

/** Todas las líneas de tiempo, una debajo de otra y con los mismos años alineados. [edit] abre una para cambiarla. */
@Composable
internal fun ColumnScope.LanesView(state: AppState, c: Campaign, edit: (String?) -> Unit) {
    val colors = Yg.c
    val lanes = remember(c.timelines, c.calendarEvents, c.calendar) { TimelineLanes.of(c) }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        YText("LÍNEA DE TIEMPO", style = Yg.type.title)
        if (!state.tableView) YButton("Ver por eras", { edit(null) })
    }
    if (lanes.isEmpty()) return YText("Todavía no hay hechos que mostrar.", color = colors.muted)
    val scale = Yg.type.body.fontSize.value / 14f
    val cell = 190.dp * scale
    val row = 132.dp * scale
    val card = 104.dp * scale
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
        Box(Modifier.horizontalScroll(rememberScrollState())) {
            val columns = (lanes.flatMap { it.items }.maxOfOrNull { it.column } ?: 0) + 1
            Canvas(Modifier.size(cell * columns, row * lanes.size)) {
                lanes.forEachIndexed { i, lane ->
                    val y = (row * i + 24.dp * scale + card / 2).toPx()
                    val first = lane.items.firstOrNull() ?: return@forEachIndexed
                    val x0 = (cell * first.column).toPx() + 20.dp.toPx()
                    val color = if (lane.parent == null) colors.accent else colors.muted
                    drawLine(color, Offset(x0, y), Offset((cell * lane.items.last().column).toPx() + 20.dp.toPx(), y), 2.dp.toPx())
                    if (lane.parent != null) {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
                        val x = (cell * lane.fork).toPx() + 20.dp.toPx()
                        drawLine(color, Offset(x, (row * lane.parent + 24.dp * scale + card / 2).toPx()), Offset(x, y), 2.dp.toPx(), pathEffect = dash)
                        drawLine(color, Offset(x, y), Offset(x0, y), 2.dp.toPx(), pathEffect = dash)
                    }
                }
            }
            lanes.forEachIndexed { i, lane ->
                val calendar = lane.timeline.id == TimelineLanes.CALENDAR
                YText(
                    lane.timeline.name + if (lane.items.isEmpty()) " (sin hechos)" else "", style = Yg.type.label, color = if (lane.parent == null) colors.accent else colors.text, maxLines = 1,
                    modifier = Modifier.offset(cell * (lane.items.firstOrNull()?.column ?: lane.fork), row * i).background(colors.surface)
                        .then(if (calendar || state.tableView) Modifier else Modifier.clickable(onClickLabel = "Editar", role = Role.Button) { edit(lane.timeline.id) }),
                )
                lane.items.forEachIndexed { n, it ->
                    Column(
                        Modifier.offset(cell * it.column, row * i + 24.dp * scale).size(cell - 14.dp, card).background(colors.bg, YShape).border(1.dp, colors.line, YShape)
                            .clickable(enabled = it.item.entryId != null, role = Role.Button) { state.openEntryId = it.item.entryId }.padding(8.dp),
                        Arrangement.spacedBy(3.dp),
                    ) {
                        val era = it.era.takeIf { e -> e.isNotBlank() && e != lane.items.getOrNull(n - 1)?.era }
                        YText(listOfNotNull(era, it.item.date.ifBlank { null }).joinToString(" · "), style = Yg.type.small, color = colors.muted, maxLines = 1)
                        YText(it.item.title.ifBlank { "Sin título" }, maxLines = 2)
                        if (it.item.detail.isNotBlank()) YText(it.item.detail, style = Yg.type.small, color = colors.muted, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** Círculo lleno para la luna llena, hueco para la nueva. */
@Composable
internal fun MoonMark(moon: Moon, phase: MoonPhase) {
    val color = Yg.c.text
    YTooltip("${moon.name}: ${phase.label.lowercase()}") {
        Canvas(Modifier.size(11.dp).semantics { contentDescription = "${moon.name}: ${phase.label.lowercase()}" }) {
            val r = size.minDimension / 2 - 1.dp.toPx()
            if (phase == MoonPhase.FULL) drawCircle(color, r) else drawCircle(color, r, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
        }
    }
}
