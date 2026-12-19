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
import app.odin.ui.kit.mentionDisplay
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
    val colors = Yg.c
    Column(
        Modifier.fillMaxSize().clip(YShape).background(colors.surface).border(1.dp, colors.line, YShape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (view) {
            TimeView.CALENDAR -> CalendarView(state, c)
            TimeView.TIMELINE -> TimelineView(state, c)
            TimeView.SESSIONS -> SessionsView(state, c)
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
        YButton("-1 día", { state.update { it.copy(calendar = retreat(it.calendar)) } })
        YButton("+1 día", { state.update { it.copy(calendar = advance(it.calendar)) } }, kind = YButtonKind.FILLED)
        YButton("Ir a hoy", { year = cal.currentYear; month = cal.currentMonth.coerceIn(0, (cal.months.size - 1).coerceAtLeast(0)) }, icon = Icons.Outlined.Today)
        YButton("Configuración", { settings = !settings }, icon = Icons.Outlined.Settings)
    }

    // Estación actual, lunas y filtro de secretos
    val season = currentSeason(cal, month)
    val metaLine = buildList {
        if (season != null) add("Estación: $season")
        if (cal.moons.isNotEmpty()) add("Lunas: ${cal.moons.joinToString(", ")}")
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
    // Primer día del mes contando todos los días desde el año 0, para que las semanas cuadren entre meses.
    val daysPerYear = cal.months.sumOf { it.days }.coerceAtLeast(1)
    val start = ((year.toLong() * daysPerYear + cal.months.take(month).sumOf { it.days }) % wd.size).toInt().let { if (it < 0) it + wd.size else it }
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
                                if (today) YText("HOY", style = Yg.type.small, color = colors.accent)
                            }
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

internal fun advance(cal: CalendarDef): CalendarDef {
    val days = cal.months.getOrNull(cal.currentMonth)?.days ?: 30
    return when {
        cal.currentDay < days -> cal.copy(currentDay = cal.currentDay + 1)
        cal.currentMonth < cal.months.lastIndex -> cal.copy(currentDay = 1, currentMonth = cal.currentMonth + 1)
        else -> cal.copy(currentDay = 1, currentMonth = 0, currentYear = cal.currentYear + 1)
    }
}

internal fun retreat(cal: CalendarDef): CalendarDef {
    if (cal.months.isEmpty()) return cal
    return when {
        cal.currentDay > 1 -> cal.copy(currentDay = cal.currentDay - 1)
        cal.currentMonth > 0 -> {
            val prevMonth = cal.currentMonth - 1
            cal.copy(currentDay = cal.months[prevMonth].days, currentMonth = prevMonth)
        }
        else -> cal.copy(currentDay = cal.months.last().days, currentMonth = cal.months.lastIndex, currentYear = cal.currentYear - 1)
    }
}

internal fun formatWorldDate(cal: CalendarDef): String {
    val monthName = cal.months.getOrNull(cal.currentMonth)?.name ?: "?"
    val suffix = cal.suffix.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
    return "${cal.currentDay} de $monthName, ${cal.currentYear}$suffix"
}

private fun currentSeason(cal: CalendarDef, monthIdx: Int): String? {
    if (cal.seasons.isEmpty() || cal.months.isEmpty()) return null
    val idx = (monthIdx * cal.seasons.size / cal.months.size).coerceIn(0, cal.seasons.lastIndex)
    return cal.seasons[idx]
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            YTextField(moons, { moons = it }, Modifier.weight(1f), label = "Lunas")
            YTextField(seasons, { seasons = it }, Modifier.weight(1f), label = "Estaciones")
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
                        name = name, suffix = suffix, months = parsed, weekdays = wd, moons = list(moons), seasons = list(seasons),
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
private fun ColumnScope.TimelineView(state: AppState, c: Campaign) {
    val colors = Yg.c
    var selectedId by remember { mutableStateOf(c.timelines.firstOrNull()?.id) }
    var confirmDelete by remember(selectedId) { mutableStateOf(false) }
    var deleteEraIndex by remember(selectedId) { mutableStateOf<Int?>(null) }
    var deleteItem by remember(selectedId) { mutableStateOf<Pair<Int, Int>?>(null) }
    val t = c.timelines.firstOrNull { it.id == selectedId } ?: c.timelines.firstOrNull()
    fun save(nt: Timeline) = state.update("timeline:${nt.id}") { CampaignOps.upsertTimeline(it, nt, nowMillis()) }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        c.timelines.forEach { tl -> Seal(tl.name, colors.accent, selected = tl.id == t?.id) { selectedId = tl.id } }
        YButton("Línea de tiempo", {
            val nt = Timeline(newId("t"), "Nueva línea de tiempo", listOf(Era(newId("era"), "Primera era")))
            save(nt)
            selectedId = nt.id
        }, icon = Icons.Outlined.Add)
    }
    if (t == null) {
        YText("Las líneas de tiempo muestran la historia en grande, por eras. El día a día va en el Calendario.", color = colors.muted)
        return
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.Bottom) {
        YTextField(t.name, { save(t.copy(name = it)) }, Modifier.width(320.dp), label = "Nombre")
        YButton("Era", { save(t.copy(eras = t.eras + Era(newId("era"), "Era nueva"))) }, icon = Icons.Outlined.Add)
        YButton("Eliminar línea", { confirmDelete = true }, kind = YButtonKind.DANGER)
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
            selectedId = state.campaign?.timelines?.firstOrNull()?.id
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

@Composable
private fun ColumnScope.SessionsView(state: AppState, c: Campaign) {
    val colors = Yg.c
    var query by remember { mutableStateOf("") }
    var deletingSession by remember { mutableStateOf<SessionLog?>(null) }
    val ordered = remember(c.sessions) { c.sessions.sortedByDescending { it.number } }
    val filtered = ordered.filter { s ->
        query.isBlank() ||
            "sesión ${s.number}".contains(query, true) ||
            s.summary.contains(query, true) ||
            s.openThreads.contains(query, true) ||
            s.closedThreads.contains(query, true) ||
            s.worldDate.contains(query, true)
    }

    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.Bottom,
        ) {
            YTextField(c.nextSession, { v -> state.update("next") { it.copy(nextSession = v) } }, Modifier.width(300.dp), label = "Próxima sesión")
            YTextField(query, { query = it }, Modifier.width(240.dp), label = "Buscar (${filtered.size})", placeholder = "Texto, número o fecha…")
            YButton("Sesión", { openSessionEditor(state) }, kind = YButtonKind.FILLED, icon = Icons.Outlined.Add)
        }
        if (filtered.isEmpty()) {
            YText(
                if (c.sessions.isEmpty()) "Aún no hay sesiones registradas. Pulsa \"Sesión\" para empezar el diario."
                else "Ninguna sesión coincide con \"$query\".",
                color = colors.muted,
            )
        }
        filtered.forEach { s ->
            Column(
                Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    YText("SESIÓN ${s.number}", style = Yg.type.heading)
                    YText(listOf(s.realDate, s.worldDate).filter { it.isNotBlank() }.joinToString(" · "), style = Yg.type.small, color = colors.muted, modifier = Modifier.weight(1f))
                    YButton("Editar", { openSessionEditor(state, s) })
                    YIconButton(Icons.Outlined.Delete, "Eliminar sesión", onClick = { deletingSession = s })
                }
                YText(mentionDisplay(s.summary).ifBlank { "Sin resumen todavía" }, style = Yg.type.body, color = if (s.summary.isBlank()) colors.muted else colors.text)
                val participants = c.entries.filter { it.id in s.entryIds }
                if (participants.isNotEmpty()) FlowRow {
                    YText("Aparecen: ", style = Yg.type.small, color = colors.muted)
                    participants.forEach { entry -> EntryHoverSeal(entry, c, state) { state.openEntryId = entry.id } }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
    deletingSession?.let { session ->
        ConfirmDeleteDialog(
            state,
            title = "Eliminar sesión ${session.number}",
            what = "la sesión ${session.number}",
            onConfirm = {
                state.update { it.copy(sessions = it.sessions.filter { current -> current.id != session.id }) }
                state.notify("Sesión ${session.number} eliminada. ${state.undoKey()} para deshacer.")
                deletingSession = null
            },
            onDismiss = { deletingSession = null },
        )
    }
}

internal fun openSessionEditor(state: AppState, existing: SessionLog? = null) {
    val c = state.campaign ?: return
    val next = (c.sessions.maxOfOrNull { it.number } ?: 0) + 1
    state.sessionDraft = existing ?: SessionLog(newId("s"), next, worldDate = formatWorldDate(c.calendar))
}

private fun saveSession(state: AppState, session: SessionLog) {
    state.update("session:${session.id}") { CampaignOps.upsertSession(it, session, nowMillis()) }
    state.sessionDraft = null
    state.tab = Tab.SESSIONS
    state.navigationSection = NavigationSection.TOOLS
}

@Composable
internal fun SessionEditorDialog(state: AppState, c: Campaign) {
    val original = state.sessionDraft ?: return
    var draft by remember(original.id) { mutableStateOf(original) }
    val participantCategories = setOf(
        app.odin.core.Category.PLACE,
        app.odin.core.Category.PLAYER,
        app.odin.core.Category.CHARACTER,
        app.odin.core.Category.THEME,
    )
    YDialog(
        title = if (c.sessions.any { it.id == original.id }) "Editar sesión ${original.number}" else "Nueva sesión ${original.number}",
        onDismiss = { state.sessionDraft = null },
        actions = {
            YButton("Cancelar", { state.sessionDraft = null })
            YButton("Guardar", { saveSession(state, draft) }, kind = YButtonKind.FILLED)
        },
    ) {
        Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                YTextField(draft.number.toString(), { it.toIntOrNull()?.let { n -> draft = draft.copy(number = n.coerceAtLeast(1)) } }, Modifier.width(100.dp), label = "Número")
                YTextField(draft.realDate, { draft = draft.copy(realDate = it) }, Modifier.width(170.dp), label = "Fecha real", placeholder = "17/12/2026")
                YTextField(draft.worldDate, { draft = draft.copy(worldDate = it) }, Modifier.width(240.dp), label = "Fecha del mundo")
                YButton("Usar fecha del calendario", { draft = draft.copy(worldDate = formatWorldDate(c.calendar)) }, icon = Icons.Outlined.Today)
            }
            YTextField(draft.summary, { draft = draft.copy(summary = it) }, label = "Resumen", placeholder = "Qué pasó en la sesión…", singleLine = false)
            YTextField(draft.openThreads, { draft = draft.copy(openThreads = it) }, label = "Hilos abiertos", singleLine = false)
            YTextField(draft.closedThreads, { draft = draft.copy(closedThreads = it) }, label = "Hilos resueltos", singleLine = false)
            YText("Aparecen", style = Yg.type.heading)
            c.entries.filter { it.category in participantCategories }.sortedBy { it.name.lowercase() }.forEach { entry ->
                val checked = entry.id in draft.entryIds
                YCheckbox(checked, {
                    draft = draft.copy(entryIds = if (checked) draft.entryIds - entry.id else (draft.entryIds + entry.id).distinct())
                }, "${entry.category.displaySingular()} · ${entry.name}")
            }
        }
    }
}
