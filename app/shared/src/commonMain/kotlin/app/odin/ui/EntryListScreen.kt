@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.EntryListSort
import app.odin.core.filterAndSortEntries
import app.odin.core.LifeState
import app.odin.core.StoryRole
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YCheckbox
import app.odin.ui.kit.YPicker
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
    var faction by remember { mutableStateOf<String?>(null) }
    var place by remember { mutableStateOf<String?>(null) }
    var life by remember { mutableStateOf<LifeState?>(null) }
    var sort by remember { mutableStateOf(EntryListSort.NAME) }
    var table by remember { mutableStateOf(false) }
    var showArchived by remember { mutableStateOf(false) }
    val active = if (chooser) listOf(state.entriesCategory) else categories
    val filtered = c.entries.filter { it.category in active && (showArchived || !it.archived) }
    val npcFilters = active.any { it == Category.CHARACTER || it == Category.CREATURE }
    val list = filterAndSortEntries(
        filtered, query, role.takeIf { npcFilters }, faction, place, life.takeIf { npcFilters }, sort,
    )
    val colors = Yg.c

    Column(
        Modifier.fillMaxSize().clip(YShape).background(colors.surface)
            .border(1.dp, colors.line, YShape).padding(16.dp),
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
            YTextField(query, { query = it }, Modifier.width(240.dp), placeholder = "Filtrar por nombre o etiqueta…")
            YButton(
                active.first().singular,
                onClick = { onNew?.invoke(active.first()) ?: state.newEntry(active.first()) },
                kind = YButtonKind.FILLED,
                icon = Icons.Outlined.Add,
            )
            extraActions()
            YPicker("Ordenar", sort.label(), EntryListSort.entries, { it.label() }, { sort = it })
            YButton(if (table) "Tarjetas" else "Tabla", { table = !table })
            YCheckbox(showArchived, { showArchived = it }, "Ver archivadas")
        }
        if (chooser) {
            FlowRow {
                Category.entries.filter {
                    it !in setOf(Category.PLAYER, Category.CHARACTER, Category.PLACE)
                }.forEach { category ->
                    Seal(
                        "${category.plural} (${c.entries.count { it.category == category }})",
                        Yg.cat(category),
                        selected = category == state.entriesCategory,
                    ) { state.entriesCategory = category }
                }
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (npcFilters) {
                YPicker(
                    "Papel", role?.label ?: "Todos",
                    listOf(null) + StoryRole.entries.filter { it != StoryRole.NONE },
                    { it?.label ?: "Todos" }, { role = it },
                )
                YPicker(
                    "Estado", life?.label ?: "Todos",
                    listOf(null) + LifeState.entries.filter { it != LifeState.UNKNOWN },
                    { it?.label ?: "Todos" }, { life = it },
                )
            }
            YPicker(
                "Facción", faction?.let { id -> c.entries.firstOrNull { it.id == id }?.name } ?: "Todas",
                listOf(null) + c.entries.filter { it.category == Category.FACTION },
                { it?.name ?: "Todas" }, { faction = it?.id },
            )
            YPicker(
                "Lugar", place?.let { id -> c.entries.firstOrNull { it.id == id }?.name } ?: "Todos",
                listOf(null) + c.entries.filter { it.category == Category.PLACE },
                { it?.name ?: "Todos" }, { place = it?.id },
            )
        }
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                YText("No hay fichas aquí todavía.", color = colors.muted)
            }
        } else if (table) {
            EntryTable(list, c, Modifier.weight(1f), onOpen)
        } else {
            LazyVerticalGrid(
                GridCells.Adaptive(280.dp),
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(list, key = { it.id }) { entry ->
                    EntryCard(
                        entry, c, state, entry.id == state.openEntryId,
                        Modifier.itemDropTarget(state, entry.id),
                    ) { onOpen(entry) }
                }
            }
        }
    }
}

private fun EntryListSort.label(): String = when (this) {
    EntryListSort.NAME -> "Nombre"
    EntryListSort.UPDATED -> "Modificación"
    EntryListSort.ROLE -> "Papel"
}
