package app.odin.ui.world

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.odin.core.*
import app.odin.core.world.Cover
import app.odin.core.world.CoverBlock
import app.odin.core.world.CoverKind
import app.odin.ui.*
import app.odin.ui.kit.*
import app.odin.ui.tools.ToolButtons

/** La portada: lo primero que conviene ver de la campaña, en bloques que el DM elige y acomoda. */
@Composable
fun CoverScreen(state: AppState, campaign: Campaign) {
    // En la vista para la mesa ni siquiera cuentan las fichas secretas.
    val c = if (state.tableView) remember(campaign) { campaign.copy(entries = campaign.entries.filter { !it.isPrivate }) } else campaign
    var editing by remember(c.id) { mutableStateOf(false) }
    val blocks = Cover.of(c)
    fun save(key: String? = null, op: (List<CoverBlock>) -> List<CoverBlock>) = state.update(key) { it.copy(cover = op(Cover.of(it))) }
    val image = remember(c.id, c.coverPath) { state.coverImage(c) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val narrow = maxWidth < 760.dp
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 12.dp, end = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (image != null) Image(image, "Carátula de ${c.name}", Modifier.width(120.dp).aspectRatio(2f / 3f).clip(YShape).border(1.dp, Yg.c.line, YShape), contentScale = ContentScale.Crop)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    YText(c.name.uppercase(), style = Yg.type.title)
                    if (c.summary.isNotBlank()) YText(Mentions.display(c.summary, c), color = Yg.c.muted)
                }
                if (!state.tableView) YButton(if (editing) "Listo" else "Acomodar", { editing = !editing }, icon = if (editing) null else Icons.Outlined.Edit)
            }
            if (editing) ToolButtons {
                YPicker(null, "Agregar un bloque…", CoverKind.entries, { it.label }, { k -> save { it + CoverBlock(newId("cov"), k, wide = k == CoverKind.NOTE) } }, Modifier.widthIn(max = 260.dp))
                YButton("Volver a los de fábrica", { state.update { it.copy(cover = null) } }, enabled = c.cover != null)
                YCheckbox(c.openOnCover, { v -> state.update { it.copy(openOnCover = v) } }, "Abrir la campaña aquí")
            }
            if (blocks.isEmpty()) YText("La portada está vacía. Con «Acomodar» se agregan bloques.", color = Yg.c.muted)
            (if (narrow) blocks.map { listOf(it) } else Cover.rows(blocks)).forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    row.forEach { b ->
                        key(b.id) {
                            Column(Modifier.weight(1f).fillMaxHeight().background(Yg.c.surface, YShape).border(1.dp, Yg.c.line, YShape).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    YText(b.title.ifBlank { b.kind.label }.uppercase(), Modifier.weight(1f), style = Yg.type.heading, color = Yg.c.muted)
                                    if (editing) {
                                        YIconButton(Icons.Outlined.ArrowUpward, "Subir", onClick = { save { Cover.move(it, b.id, -1) } })
                                        YIconButton(Icons.Outlined.ArrowDownward, "Bajar", onClick = { save { Cover.move(it, b.id, 1) } })
                                        YIconButton(Icons.Outlined.Close, "Quitar el bloque", onClick = { save { l -> l.filter { it.id != b.id } } })
                                    }
                                }
                                if (editing) BlockSettings(c, b) { n -> save("cover:${b.id}") { l -> l.map { if (it.id == b.id) n else it } } }
                                else BlockBody(state, c, b)
                            }
                        }
                    }
                    if (row.size == 1 && !row[0].wide && !narrow) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun BlockSettings(c: Campaign, b: CoverBlock, onChange: (CoverBlock) -> Unit) {
    YTextField(b.title, { onChange(b.copy(title = it)) }, Modifier.fillMaxWidth(), label = "Título", placeholder = b.kind.label)
    YCheckbox(b.wide, { onChange(b.copy(wide = it)) }, "De lado a lado")
    if (b.kind == CoverKind.NOTE) {
        YMentionField(
            b.text, { onChange(b.copy(text = it)) }, { text, cursor -> suggestMentions(c.entries, text, cursor) },
            { text, cursor, o -> Mentions.complete(text, cursor, o.name, o.id) }, Modifier.fillMaxWidth(), label = "Texto", placeholder = "Escriban @ para enlazar una ficha",
        )
        YCheckbox(b.dmOnly, { onChange(b.copy(dmOnly = it)) }, "Solo para el DM")
    }
    if (b.kind == CoverKind.PINNED) {
        Cover.pinned(c, b).forEach { e ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                YText(e.name, Modifier.weight(1f))
                YIconButton(Icons.Outlined.Close, "Quitar ${e.name}", onClick = { onChange(b.copy(entryIds = b.entryIds - e.id)) })
            }
        }
        val free = c.entries.filter { !it.archived && it.id !in b.entryIds }.sortedBy { it.name.lowercase() }
        if (free.isNotEmpty()) YPicker(null, "Fijar una ficha…", free, { "${it.name} · ${it.category.singular}" }, { onChange(b.copy(entryIds = b.entryIds + it.id)) }, Modifier.widthIn(max = 320.dp))
    }
}

@Composable
private fun BlockBody(state: AppState, c: Campaign, b: CoverBlock) {
    @Composable fun nothing(text: String) = YText(text, color = Yg.c.muted)
    when (b.kind) {
        CoverKind.ABOUT -> if (c.description.isNotBlank()) MarkdownText(c.description) else nothing(c.summary.ifBlank { "Sin descripción. Se escribe al editar la campaña." })
        CoverKind.NEXT -> {
            val text = listOf(c.nextSession, c.nextSessionDate).filter { it.isNotBlank() }.joinToString(" · ")
            if (text.isBlank()) nothing("Sin fecha.") else YText(text, style = Yg.type.heading)
            if (!state.tableView) YButton("Ver sesiones", { navigateToTab(state, Tab.SESSIONS) })
        }
        CoverKind.LAST -> Cover.lastSession(c).let { s ->
            if (s == null) nothing("Todavía no han jugado.")
            else { YText("Sesión ${s.number}" + if (s.realDate.isBlank()) "" else " · ${s.realDate}", style = Yg.type.label); if (s.summary.isBlank()) nothing("Sin resumen.") else MarkdownText(s.summary) }
        }
        CoverKind.THREADS -> Cover.lastSession(c)?.openThreads.orEmpty().let { if (it.isBlank()) nothing("No hay hilos abiertos de la última sesión.") else MarkdownText(it) }
        CoverKind.PLAYERS -> People(state, c.entries.filter { it.category == Category.PLAYER && !it.archived }, "Todavía no hay personajes.", 72.dp)
        CoverKind.QUESTS -> Names(state, Cover.quests(c), "No hay misiones abiertas.")
        CoverKind.CLOCKS -> if (c.clocks.isEmpty()) nothing("No hay relojes.") else FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            c.clocks.forEach { k ->
                Column(Modifier.width(96.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    ClockFace(k, 64.dp, if (state.tableView) null else ({ state.moveClock(k.id, 1) })); YText(k.name, style = Yg.type.small, maxLines = 2)
                }
            }
        }
        CoverKind.PINNED -> People(state, Cover.pinned(c, b), "Con «Acomodar» se eligen las fichas.", 56.dp)
        CoverKind.RECENT -> Names(state, Cover.recent(c), "Todavía no hay fichas.")
        CoverKind.NOTE -> if (b.text.isBlank()) nothing("Con «Acomodar» se escribe el texto.") else MarkdownText(b.text)
    }
}

/** Un clic abre la ficha; la hoja completa si es un PJ. En la vista para la mesa solo se miran. */
private fun openFrom(state: AppState, e: Entry): (() -> Unit)? = if (state.tableView) null else {
    { if (e.category == Category.PLAYER) { navigateToTab(state, Tab.PLAYERS); state.openPlayerSheet(e.id) } else state.openEntryId = e.id }
}

@Composable
private fun Names(state: AppState, entries: List<Entry>, empty: String) {
    if (entries.isEmpty()) YText(empty, color = Yg.c.muted)
    entries.take(12).forEach { e ->
        val open = openFrom(state, e)
        Row(Modifier.fillMaxWidth().then(if (open == null) Modifier else Modifier.clickable(role = Role.Button, onClick = open)).padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(Yg.cat(e.category), YShape))
            YText(e.name, Modifier.weight(1f), maxLines = 1)
            YText(e.category.singular, style = Yg.type.small, color = Yg.c.muted)
        }
    }
    if (entries.size > 12) YText("y ${entries.size - 12} más", style = Yg.type.small, color = Yg.c.muted)
}

@Composable
private fun People(state: AppState, entries: List<Entry>, empty: String, side: Dp) {
    if (entries.isEmpty()) return YText(empty, color = Yg.c.muted)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        entries.forEach { e ->
            val open = openFrom(state, e)
            val color = Yg.cat(e.category)
            val image = remember(e.portraitPath) { e.portraitPath?.let(state::filePath)?.let { p -> runCatching { state.platform.loadImage(p) }.getOrNull() } }
            Column(Modifier.width(side + 24.dp).then(if (open == null) Modifier else Modifier.clickable(role = Role.Button, onClick = open)), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(side).clip(YShape).background(color), contentAlignment = Alignment.Center) {
                    if (image != null) Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else YText(e.name.take(1).uppercase(), style = Yg.type.title, color = Yg.inkOn(color))
                }
                YText(e.name, style = Yg.type.label, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}
