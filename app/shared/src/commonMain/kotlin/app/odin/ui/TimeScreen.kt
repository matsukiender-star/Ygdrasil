@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallSplit
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.odin.core.CalendarDef
import app.odin.core.CalendarEvent
import app.odin.core.Campaign
import app.odin.core.CampaignOps
import app.odin.core.Era
import app.odin.core.Mentions
import app.odin.core.Month
import app.odin.core.SessionLog
import app.odin.core.Timeline
import app.odin.core.TimelineItem
import app.odin.core.newId
import app.odin.core.nowMillis
import app.odin.core.world.Climate
import app.odin.core.world.Sky
import app.odin.ui.kit.mentionDisplay
import app.odin.ui.world.LanesView
import app.odin.ui.world.MoonMark
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YCheckbox
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YMentionField
import app.odin.ui.kit.YMentionOption
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat

enum class TimeView {
    CALENDAR,
    TIMELINE,
    SESSIONS,
}

@Composable
fun TimeScreen(state: AppState, c: Campaign, view: TimeView) {
    if (view == TimeView.SESSIONS) return app.odin.ui.session.SessionsScreen(state, c)
    val colors = Yg.c
    var lanes by remember { mutableStateOf(state.tableView) }
    var lineId by remember { mutableStateOf(c.timelines.firstOrNull()?.id) }
    Column(
        Modifier.fillMaxSize().clip(YShape).background(colors.surface).border(1.dp, colors.line, YShape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (view) {
            TimeView.CALENDAR -> CalendarView(state, c)
            TimeView.TIMELINE -> if (lanes) LanesView(state, c) { lanes = false; lineId = it ?: lineId } else TimelineView(state, c, lineId, { lineId = it }) { lanes = true }
            TimeView.SESSIONS -> Unit
        }
    }
}

@Composable
private fun ColumnScope.CalendarView(state: AppState, c: Campaign) {
    val cal = c.calendar
    val colors = Yg.c
    var year by remember { mutableStateOf(cal.currentYear) }
    var month by remember { mutableStateOf(cal.currentMonth.coerceIn(0, (cal.months.size - 1).coerceAtLeast(0))) }
    var editingEvent by remember { mutableStateOf<CalendarEvent?>(null) }
    var settings by remember { mutableStateOf(false) }
    var showSecrets by remember { mutableStateOf(true) }

    if (cal.months.isEmpty()) {
        YText("El calendario no tiene meses. Ábrelo en Configuración del calendario.", color = colors.muted)
    }
    val m = cal.months.getOrNull(month) ?: Month("—", 30)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        YIconButton(Icons.Outlined.ChevronLeft, "Mes anterior", onClick = {
            if (month == 0) {
                month = cal.months.lastIndex.coerceAtLeast(0)
                year--
            } else {
                month--
            }
        })
        YText("${m.name.uppercase()}, AÑO $year ${cal.suffix}", style = Yg.type.title)
        YIconButton(Icons.Outlined.ChevronRight, "Mes siguiente", onClick = {
            if (month >= cal.months.lastIndex) {
                month = 0
                year++
            } else {
                month++
            }
        })
        YText("Hoy: ${formatWorldDate(cal)}", style = Yg.type.small, color = colors.muted, modifier = Modifier.padding(horizontal = 6.dp))
        YButton("-1 día", { state.passDays(-1) })
        YButton("+1 día", { state.passDays(1) }, kind = YButtonKind.FILLED)
        YButton("Ir a hoy", { year = cal.currentYear; month = cal.currentMonth.coerceIn(0, (cal.months.size - 1).coerceAtLeast(0)) }, icon = Icons.Outlined.Today)
        YButton("Configuración", { settings = !settings }, icon = Icons.Outlined.Settings)
    }

    // Estación actual, lunas y filtro de secretos
    val season = Sky.season(cal, month)
    val moons = Sky.moons(cal)
    val now = Sky.today(cal)
    val metaLine = buildList {
        if (season != null) add("Estación: $season")
        Sky.weather(cal, c.id, cal.currentMonth, now)?.let { add("Hoy: $it") }
        moons.forEach { add("${it.name}: ${Sky.phase(it, now).label.lowercase()}") }
    }.joinToString(" · ")
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (metaLine.isNotBlank()) YText(metaLine, style = Yg.type.small, color = colors.muted)
        YCheckbox(showSecrets, { showSecrets = it }, "Mostrar eventos secretos")
    }
    if (settings) CalendarSettings(state, c)

    val wd = cal.weekdays.ifEmpty { listOf("Día") }
    // Contando todos los días desde el año 0, para que las semanas cuadren entre meses.
    val first = Sky.dayNumber(cal, year, month, 1)
    val start = (first % wd.size).toInt().let { if (it < 0) it + wd.size else it }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row {
            wd.forEach { YText(it.uppercase(), Modifier.weight(1f).padding(4.dp), style = Yg.type.small, color = colors.muted, maxLines = 1) }
        }
        val cells = List(start) { 0 } + (1..m.days).toList()
        cells.chunked(wd.size).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { day ->
                    val events = c.calendarEvents.filter { it.year == year && it.month == month && it.day == day && (showSecrets || !it.secret) }
                    val today = day == cal.currentDay && month == cal.currentMonth && year == cal.currentYear
                    Column(
                        Modifier.weight(1f).heightIn(min = 92.dp).clip(YShape)
                            .background(if (day == 0) Color.Transparent else colors.bg)
                            .border(
                                if (today) 2.dp else if (day > 0) 1.dp else 0.dp,
                                if (today) colors.accent else if (day > 0) colors.line else Color.Transparent,
                                YShape,
                            )
                            .clickable(enabled = day > 0) { editingEvent = CalendarEvent(newId("ev"), "", year, month, day) }
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        if (day > 0) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                YText("$day", style = Yg.type.small, color = if (today) colors.accent else colors.text)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    moons.forEach { mo -> Sky.turn(mo, first + day - 1)?.let { MoonMark(mo, it) } }
                                    if (today) YText("HOY", style = Yg.type.small, color = colors.accent)
                                }
                            }
                            Sky.weather(cal, c.id, month, first + day - 1)?.let { YText(it, style = Yg.type.small, color = colors.muted, maxLines = 2) }
                            events.take(3).forEach { ev ->
                                Row(
                                    Modifier.fillMaxWidth().clip(YShape).background(colors.accent)
                                        .clickable { editingEvent = ev }.padding(horizontal = 5.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    if (ev.secret) YIcon(Icons.Outlined.Lock, null, tint = colors.onAccent, size = 11.dp)
                                    YText(ev.title, style = Yg.type.small, color = colors.onAccent, maxLines = 1)
                                }
                            }
                            if (events.size > 3) YText("+${events.size - 3} más", style = Yg.type.small, color = colors.muted)
                        }
                    }
                }
                repeat(wd.size - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    editingEvent?.let { ev -> EventDialog(state, c, ev, onClose = { editingEvent = null }) }
}

internal fun formatWorldDate(cal: CalendarDef): String {
    val monthName = cal.months.getOrNull(cal.currentMonth)?.name ?: "?"
    val suffix = cal.suffix.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
    return "${cal.currentDay} de $monthName, ${cal.currentYear}$suffix"
}

@Composable
private fun EventDialog(state: AppState, c: Campaign, ev: CalendarEvent, onClose: () -> Unit) {
    val exists = c.calendarEvents.any { it.id == ev.id }
    var confirmDelete by remember(ev.id) { mutableStateOf(false) }
    var title by remember(ev.id) { mutableStateOf(ev.title) }
    var detail by remember(ev.id) { mutableStateOf(ev.detail) }
    var secret by remember(ev.id) { mutableStateOf(ev.secret) }
    var links by remember(ev.id) { mutableStateOf(ev.entryIds) }
    val monthName = c.calendar.months.getOrNull(ev.month)?.name ?: ""

    YDialog(
        title = "Evento · ${ev.day} de $monthName, ${ev.year}",
        onDismiss = onClose,
        actions = {
            YButton("Fijar como hoy", onClick = {
                state.update { it.copy(calendar = it.calendar.copy(currentYear = ev.year, currentMonth = ev.month, currentDay = ev.day)) }
                state.notify("Fecha actual movida al ${ev.day} de $monthName, ${ev.year}")
            })
            if (exists) {
                YButton(
                    "Eliminar evento",
                    onClick = { confirmDelete = true },
                    kind = YButtonKind.DANGER,
                )
            }
            YButton("Cancelar", onClose)
            YButton(
                "Guardar",
                onClick = {
                    if (title.isBlank()) {
                        state.notify("Ponle un título al evento")
                        return@YButton
                    }
                    state.update { CampaignOps.upsertEvent(it, ev.copy(title = title.trim(), detail = detail, secret = secret, entryIds = links), nowMillis()) }
                    onClose()
                },
                kind = YButtonKind.FILLED,
            )
        },
    ) {
        YTextField(title, { title = it }, label = "Qué pasa", placeholder = "Título del evento")
        YTextField(detail, { detail = it }, label = "Detalles", placeholder = "Qué ocurrió o qué se espera…", singleLine = false)
        YPicker("Enlazar ficha", "Elegir…", c.entries.sortedBy { it.name }, { it.name }, onPick = { links = (links + it.id).distinct() })
        if (links.isNotEmpty()) {
            FlowRow {
                links.forEach { id ->
                    c.entries.firstOrNull { it.id == id }?.let { e ->
                        Seal("${e.name} ×", Yg.cat(e.category), selected = true) { links = links - id }
                    }
                }
            }
        }
        YCheckbox(secret, { secret = it }, "Secreto: los jugadores aún no lo saben")
    }
    if (confirmDelete) ConfirmDeleteDialog(
        state,
        title = "Eliminar evento",
        what = "el evento",
        onConfirm = {
            state.update { it.copy(calendarEvents = it.calendarEvents.filter { x -> x.id != ev.id }) }
            state.notify("Evento eliminado. ${state.undoKey()} para deshacer.")
            onClose()
        },
        onDismiss = { confirmDelete = false },
    )
}

@Composable
private fun CalendarSettings(state: AppState, c: Campaign) {
    val cal = c.calendar
    val colors = Yg.c
    var months by remember { mutableStateOf(cal.months.joinToString("\n") { "${it.name}: ${it.days}" }) }
    var weekdays by remember { mutableStateOf(cal.weekdays.joinToString(", ")) }
    var name by remember { mutableStateOf(cal.name) }
    var suffix by remember { mutableStateOf(cal.suffix) }
    var moons by remember { mutableStateOf(cal.moons.joinToString(", ")) }
    var seasons by remember { mutableStateOf(cal.seasons.joinToString(", ")) }
    var climate by remember { mutableStateOf(cal.climate) }
    Column(
        Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            YTextField(name, { name = it }, Modifier.weight(1f), label = "Nombre del calendario")
            YTextField(suffix, { suffix = it }, Modifier.width(120.dp), label = "Sufijo del año")
        }
        YTextField(months, { months = it }, label = "Meses: uno por línea, \"Nombre: días\"", singleLine = false)
        YTextField(weekdays, { weekdays = it }, label = "Días de la semana, separados por comas")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            YTextField(moons, { moons = it }, Modifier.weight(1f), label = "Lunas y días de su ciclo (Selûn: 30)")
            YTextField(seasons, { seasons = it }, Modifier.weight(1f), label = "Estaciones")
            YPicker("Clima", climate.label, Climate.entries, { it.label }, { climate = it })
        }
        YButton("Guardar calendario", {
            val parsed = months.lines().mapNotNull { line ->
                val parts = line.split(':')
                val n = parts[0].trim()
                if (n.isEmpty()) null else Month(n, parts.getOrNull(1)?.trim()?.toIntOrNull()?.coerceIn(1, 400) ?: 30)
            }
            if (parsed.isEmpty()) {
                state.notify("El calendario necesita al menos un mes")
                return@YButton
            }
            fun list(s: String) = s.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            val wd = list(weekdays).ifEmpty { listOf("Día") }
            state.update {
                it.copy(
                    calendar = cal.copy(
                        name = name, suffix = suffix, months = parsed, weekdays = wd, moons = list(moons), seasons = list(seasons), climate = climate,
                        currentMonth = cal.currentMonth.coerceIn(0, parsed.lastIndex),
                        currentDay = cal.currentDay.coerceIn(1, parsed[cal.currentMonth.coerceIn(0, parsed.lastIndex)].days),
                    ),
                )
            }
            state.notify("Calendario guardado")
        }, kind = YButtonKind.FILLED)
    }
}

@Composable
private fun ColumnScope.TimelineView(state: AppState, c: Campaign, selectedId: String?, select: (String?) -> Unit, showLanes: () -> Unit) {
    val colors = Yg.c
    var confirmDelete by remember(selectedId) { mutableStateOf(false) }
    var deleteEraIndex by remember(selectedId) { mutableStateOf<Int?>(null) }
    var deleteItem by remember(selectedId) { mutableStateOf<Pair<Int, Int>?>(null) }
    val t = c.timelines.firstOrNull { it.id == selectedId } ?: c.timelines.firstOrNull()
    fun save(nt: Timeline) = state.update("timeline:${nt.id}") { CampaignOps.upsertTimeline(it, nt, nowMillis()) }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        c.timelines.forEach { tl -> Seal(tl.name, colors.accent, selected = tl.id == t?.id) { select(tl.id) } }
        YButton("Línea de tiempo", {
            val nt = Timeline(newId("t"), "Nueva línea de tiempo", listOf(Era(newId("era"), "Primera era")))
            save(nt)
            select(nt.id)
        }, icon = Icons.Outlined.Add)
        if (c.timelines.isNotEmpty()) YButton("Ver en carriles", showLanes)
    }
    if (t == null) {
        YText("Las líneas de tiempo muestran la historia en grande, por eras. El día a día va en el Calendario.", color = colors.muted)
        return
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.Bottom) {
        YTextField(t.name, { save(t.copy(name = it)) }, Modifier.width(320.dp), label = "Nombre")
        YButton("Era", { save(t.copy(eras = t.eras + Era(newId("era"), "Era nueva"))) }, icon = Icons.Outlined.Add)
        YButton("Eliminar línea", { confirmDelete = true }, kind = YButtonKind.DANGER)
        YCheckbox(t.secret, { save(t.copy(secret = it)) }, "Secreta")
        c.timelines.firstOrNull { it.id == t.branchOf }?.let { from ->
            val at = from.eras.flatMap { it.items }.firstOrNull { it.id == t.branchAt }
            YText("Rama de «${from.name}»" + at?.let { ", desde «${it.title}»" }.orEmpty(), style = Yg.type.small, color = colors.muted)
            YButton("Separar", { save(t.copy(branchOf = null, branchAt = null)) })
        }
    }
    Row(Modifier.weight(1f).fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        t.eras.forEachIndexed { i, era ->
            fun setEra(ne: Era) = save(t.copy(eras = t.eras.mapIndexed { j, x -> if (j == i) ne else x }))
            Column(
                Modifier.width(300.dp).clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape).padding(12.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    YTextField(era.name, { setEra(era.copy(name = it)) }, Modifier.weight(1f), label = "Era (${era.items.size})")
                }
                era.items.forEachIndexed { k, item ->
                    fun setItem(ni: TimelineItem) = setEra(era.copy(items = era.items.mapIndexed { j, x -> if (j == k) ni else x }))
                    fun moveItem(delta: Int) {
                        val dest = (k + delta).coerceIn(0, era.items.lastIndex)
                        if (dest == k) return
                        val next = era.items.toMutableList()
                        val moved = next.removeAt(k)
                        next.add(dest, moved)
                        setEra(era.copy(items = next))
                    }
                    Column(
                        Modifier.fillMaxWidth().clip(YShape).background(colors.surface).border(1.dp, colors.line, YShape).padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            YTextField(item.title, { setItem(item.copy(title = it)) }, Modifier.weight(1f), placeholder = "Qué pasó")
                            if (k > 0) YIconButton(Icons.Outlined.KeyboardArrowUp, "Subir hecho", onClick = { moveItem(-1) })
                            if (k < era.items.lastIndex) YIconButton(Icons.Outlined.KeyboardArrowDown, "Bajar hecho", onClick = { moveItem(1) })
                            YIconButton(Icons.AutoMirrored.Outlined.CallSplit, "Abrir una rama desde aquí", onClick = {
                                val branch = Timeline(newId("t"), "Y si… ${item.title}".trim(), listOf(Era(newId("era"), "Rama")), branchOf = t.id, branchAt = item.id, secret = t.secret)
                                save(branch)
                                select(branch.id)
                            })
                            YIconButton(Icons.Outlined.Close, "Eliminar hecho", onClick = { deleteItem = i to k })
                        }
                        YTextField(item.date, { setItem(item.copy(date = it)) }, placeholder = "Cuándo (año, época…)")
                        YTextField(item.detail, { setItem(item.copy(detail = it)) }, placeholder = "Detalle opcional…", singleLine = false)
                        val linked = c.entries.firstOrNull { it.id == item.entryId }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            YPicker("Ficha", linked?.name ?: "Ninguna", listOf(null) + c.entries.sortedBy { it.name }, { it?.name ?: "Ninguna" }, onPick = { setItem(item.copy(entryId = it?.id)) })
                            Spacer(Modifier.weight(1f))
                            if (linked != null) {
                                YText("Abrir", style = Yg.type.small, color = colors.accent, modifier = Modifier.clickable { state.openEntryId = linked.id })
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    YButton("Hecho", { setEra(era.copy(items = era.items + TimelineItem(newId("ti"), ""))) }, icon = Icons.Outlined.Add)
                    YButton("Eliminar era", { deleteEraIndex = i }, kind = YButtonKind.DANGER)
                }
            }
        }
    }
    if (confirmDelete) ConfirmDeleteDialog(
        state,
        title = "Eliminar línea de tiempo",
        what = "la línea de tiempo «${t.name}»",
        onConfirm = {
            state.update { it.copy(timelines = it.timelines.filter { x -> x.id != t.id }) }
            state.notify("Línea de tiempo eliminada. ${state.undoKey()} para deshacer.")
            confirmDelete = false
            select(state.campaign?.timelines?.firstOrNull()?.id)
        },
        onDismiss = { confirmDelete = false },
    )
    deleteEraIndex?.let { eraIndex ->
        val era = t.eras.getOrNull(eraIndex)
        if (era != null) ConfirmDeleteDialog(
            state,
            title = "Eliminar era",
            what = "la era «${era.name}» y sus hechos",
            onConfirm = {
                state.update { current ->
                    current.copy(timelines = current.timelines.map { line ->
                        if (line.id == t.id) line.copy(eras = line.eras.filterIndexed { idx, _ -> idx != eraIndex }) else line
                    })
                }
                state.notify("Era eliminada. ${state.undoKey()} para deshacer.")
                deleteEraIndex = null
            },
            onDismiss = { deleteEraIndex = null },
        )
    }
    deleteItem?.let { (eraIndex, itemIndex) ->
        val era = t.eras.getOrNull(eraIndex)
        val item = era?.items?.getOrNull(itemIndex)
        if (item != null) ConfirmDeleteDialog(
            state,
            title = "Eliminar hecho",
            what = "el hecho «${item.title.ifBlank { "sin título" }}»",
            onConfirm = {
                state.update { current ->
                    current.copy(timelines = current.timelines.map { line ->
                        if (line.id != t.id) line else line.copy(eras = line.eras.mapIndexed { idx, currentEra ->
                            if (idx == eraIndex) currentEra.copy(items = currentEra.items.filterIndexed { itemIdx, _ -> itemIdx != itemIndex }) else currentEra
                        })
                    })
                }
                state.notify("Hecho eliminado. ${state.undoKey()} para deshacer.")
                deleteItem = null
            },
            onDismiss = { deleteItem = null },
        )
    }
}
