@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.StoryRole
import app.odin.core.classText
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YCheckbox
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat

/** Lista plana de fichas con filtro de texto, categoría y papel en la historia. */
@Composable
fun EntryListScreen(
    state: AppState,
    c: Campaign,
    categories: List<Category>,
    chooser: Boolean = false,
    onOpen: (Entry) -> Unit = { state.openEntryId = it.id },
    onNew: ((Category) -> Unit)? = null,
    extraActions: @Composable () -> Unit = {},
) {
    var query by remember { mutableStateOf("") }
    var role by remember { mutableStateOf<StoryRole?>(null) }
    var showArchived by remember { mutableStateOf(false) }
    val active = if (chooser) listOf(state.entriesCategory) else categories
    val list = c.entries
        .filter { it.category in active && (showArchived || !it.archived) }
        .filter { role == null || it.npc?.role == role }
        .filter { q -> query.isBlank() || q.name.contains(query, true) || q.nicknames.contains(query, true) || q.tags.any { it.contains(query, true) } }
        .sortedBy { it.name.lowercase() }
    val colors = Yg.c

    Column(
        Modifier.fillMaxSize().clip(YShape).background(colors.surface).border(1.dp, colors.line, YShape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            YText(
                (if (chooser) state.entriesCategory.plural else categories.first().plural).uppercase(),
                style = Yg.type.title,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
            YTextField(query, { query = it }, Modifier.width(260.dp), placeholder = "Filtrar por nombre o etiqueta…")
            YButton(active.first().singular, onClick = { onNew?.invoke(active.first()) ?: state.newEntry(active.first()) }, kind = YButtonKind.FILLED, icon = Icons.Outlined.Add)
            extraActions()
            Box(Modifier.align(Alignment.CenterVertically)) {
                YCheckbox(showArchived, { showArchived = it }, "Ver archivadas")
            }
        }
        if (chooser) {
            FlowRow {
                Category.entries.filter { it !in setOf(Category.PLAYER, Category.CHARACTER, Category.PLACE) }.forEach { cat ->
                    val on = cat == state.entriesCategory
                    Seal("${cat.plural} (${c.entries.count { it.category == cat }})", Yg.cat(cat), selected = on) {
                        state.entriesCategory = cat
                    }
                }
            }
        }
        if (Category.CHARACTER in active) {
            FlowRow {
                Seal("Todos", colors.accent, selected = role == null) { role = null }
                StoryRole.entries.filter { r -> c.entries.any { it.npc?.role == r } }.forEach { r ->
                    Seal(r.label, colors.accent, selected = role == r) { role = r }
                }
            }
        }
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                YText("No hay fichas aquí todavía.", color = colors.muted)
            }
        } else {
            LazyVerticalGrid(
                GridCells.Adaptive(230.dp),
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(list, key = { it.id }) { e ->
                    EntryCard(e, c, e.id == state.openEntryId, Modifier.itemDropTarget(state, e.id)) {
                        onOpen(e)
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryCard(e: Entry, c: Campaign, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = Yg.c
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = 98.dp).clip(YShape).background(colors.bg)
            .border(if (selected) 2.dp else 1.dp, if (selected) colors.accent else colors.line, YShape)
            .clickable(onClick = onClick),
    ) {
        Box(Modifier.width(5.dp).fillMaxHeight().background(Yg.cat(e.category)))
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            YText(e.name.uppercase(), style = Yg.type.heading, maxLines = 1)
            val sub = if (e.category == Category.PLAYER) {
                listOfNotNull(
                    e.player?.playerName?.takeIf { it.isNotBlank() }?.let { "Jugador: $it" },
                    e.player?.race?.takeIf { it.isNotBlank() },
                    e.player?.classText()?.takeIf { it.isNotBlank() } ?: e.stats?.level?.takeIf { it.isNotBlank() },
                ).joinToString(" · ").ifBlank { e.category.singular }
            } else {
                listOfNotNull(
                    e.npc?.role?.takeIf { it != StoryRole.NONE }?.label,
                    c.entries.firstOrNull { it.id == e.factionId }?.name,
                    c.entries.firstOrNull { it.id == e.placeId }?.name,
                ).joinToString(" · ").ifBlank { e.category.singular }
            }
            YText(sub, style = Yg.type.small, color = colors.muted, maxLines = 1)
            if (e.category == Category.PLAYER) {
                e.stats?.let { s ->
                    YText("PG ${s.hitPoints} · CA ${s.armorClass}", style = Yg.type.small, color = colors.text, maxLines = 1)
                }
            }
            val desc = e.summary.ifBlank { e.npc?.fields?.get("occupation").orEmpty() }
            if (desc.isNotBlank()) YText(desc, style = Yg.type.small, maxLines = 2)
            if (e.isPrivate) YText("SECRETO", style = Yg.type.small, color = colors.danger, maxLines = 1)
        }
    }
}
