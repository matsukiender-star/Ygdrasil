package app.odin.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.ui.graphics.vector.ImageVector
import app.odin.core.Category

enum class NavigationSection(val label: String) {
    CAMPAIGN("Campaña"),
    PEOPLE("Personas"),
    WORLD("Mundo"),
    TOOLS("Herramientas"),
}

data class NavigationItem(
    val label: String,
    val icon: ImageVector,
    val tab: Tab? = null,
    val category: Category? = null,
    val catalogAll: Boolean = false,
    /** Abre una ventana encima en vez de llevar a otra sección. */
    val action: ((AppState) -> Unit)? = null,
) {
    fun isSelected(state: AppState, section: NavigationSection): Boolean = when {
        category != null -> state.tab == Tab.ENTRIES && !state.catalogAll &&
            state.entriesCategory == category && navigationSectionFor(state) == section
        action != null -> false
        catalogAll -> state.tab == Tab.ENTRIES && state.catalogAll && navigationSectionFor(state) == section
        tab == Tab.ENTRIES -> state.tab == Tab.ENTRIES && state.catalogAll && navigationSectionFor(state) == section
        else -> state.tab == tab
    }

    fun open(state: AppState, section: NavigationSection) {
        action?.let { return it(state) }
        state.navigationSection = section
        when {
            category != null -> {
                state.tab = Tab.ENTRIES
                state.entriesCategory = category
                state.catalogAll = false
            }
            catalogAll || tab == Tab.ENTRIES -> {
                state.tab = Tab.ENTRIES
                state.catalogAll = true
            }
            tab != null -> {
                state.tab = tab
                state.catalogAll = false
            }
        }
        state.fullPlayerSheetId = null
        state.openEntryId = null
        state.campaignInfoOpen = false
    }
}

data class NavigationGroup(
    val section: NavigationSection,
    val icon: ImageVector,
    val items: List<NavigationItem>,
) {
    val label: String get() = section.label
}

/** Única fuente para los menús superiores y la navegación lateral de cada sección. */
internal val navigationGroups = listOf(
    NavigationGroup(
        NavigationSection.CAMPAIGN,
        Icons.Outlined.AccountTree,
        listOf(
            NavigationItem("Portada", tabIcons.getValue(Tab.HOME), tab = Tab.HOME),
            NavigationItem("Tablero", tabIcons.getValue(Tab.BOARD), tab = Tab.BOARD),
            NavigationItem("Libreta", tabIcons.getValue(Tab.NOTEBOOK), tab = Tab.NOTEBOOK),
            NavigationItem("Tramas", categoryIcons.getValue(Category.THEME), category = Category.THEME),
            NavigationItem("Misiones", Icons.Outlined.Flag, category = Category.QUEST),
            NavigationItem("Relojes y pistas", tabIcons.getValue(Tab.THREATS), tab = Tab.THREATS),
        ),
    ),
    NavigationGroup(
        NavigationSection.PEOPLE,
        Icons.Outlined.Groups,
        listOf(
            NavigationItem("Personajes", tabIcons.getValue(Tab.PLAYERS), tab = Tab.PLAYERS),
            NavigationItem("NPC", tabIcons.getValue(Tab.NPCS), tab = Tab.NPCS),
            NavigationItem("Facciones", categoryIcons.getValue(Category.FACTION), category = Category.FACTION),
            NavigationItem("Familias", categoryIcons.getValue(Category.FAMILY), category = Category.FAMILY),
            NavigationItem("Bestiario", tabIcons.getValue(Tab.BESTIARY), tab = Tab.BESTIARY),
        ),
    ),
    NavigationGroup(
        NavigationSection.WORLD,
        Icons.Outlined.Place,
        listOf(
            NavigationItem("Lugares", tabIcons.getValue(Tab.PLACES), tab = Tab.PLACES),
            NavigationItem("Mapas", tabIcons.getValue(Tab.MAPS), tab = Tab.MAPS),
            NavigationItem("Tiendas", categoryIcons.getValue(Category.SHOP), category = Category.SHOP),
            NavigationItem("Objetos", Icons.Outlined.Inventory2, category = Category.ITEM),
        ),
    ),
    NavigationGroup(
        NavigationSection.TOOLS,
        Icons.Outlined.AutoAwesome,
        listOf(
            NavigationItem("Calendario", Icons.Outlined.CalendarMonth, tab = Tab.TIME),
            NavigationItem("Línea de tiempo", Icons.Outlined.Timeline, tab = Tab.TIMELINE),
            NavigationItem("Sesiones", Icons.Outlined.EventNote, tab = Tab.SESSIONS),
            NavigationItem("Reglas", Icons.Outlined.Gavel, action = { it.rulesOpen = true }),
            NavigationItem("Glosario", tabIcons.getValue(Tab.GLOSSARY), tab = Tab.GLOSSARY),
            NavigationItem("Notas", categoryIcons.getValue(Category.NOTE), category = Category.NOTE),
            NavigationItem("Biblioteca", Icons.AutoMirrored.Outlined.MenuBook, tab = Tab.LIBRARY),
            NavigationItem("Sonidos", tabIcons.getValue(Tab.SOUNDS), tab = Tab.SOUNDS),
            NavigationItem("Generadores", tabIcons.getValue(Tab.GENERATORS), tab = Tab.GENERATORS),
            NavigationItem("Exportar o imprimir", Icons.Outlined.Print, action = { it.exportDraft = app.odin.ui.tools.ExportWhat.Folder("") }),
            NavigationItem("Sacar fichas de un PDF", Icons.Outlined.Description, action = { it.pdfImport = true }),
            NavigationItem("Traer contenido", Icons.Outlined.Download, action = { it.packImport = true }),
            NavigationItem("Catálogo", tabIcons.getValue(Tab.ENTRIES), tab = Tab.ENTRIES, catalogAll = true),
        ),
    ),
)

internal fun navigationSectionFor(state: AppState): NavigationSection = when (state.tab) {
    Tab.HOME, Tab.BOARD, Tab.NOTEBOOK, Tab.THREATS -> NavigationSection.CAMPAIGN
    Tab.PLAYERS, Tab.NPCS, Tab.BESTIARY -> NavigationSection.PEOPLE
    Tab.PLACES, Tab.MAPS -> NavigationSection.WORLD
    Tab.ENTRIES -> if (state.catalogAll) NavigationSection.TOOLS else when (state.entriesCategory) {
        Category.THEME, Category.QUEST -> NavigationSection.CAMPAIGN
        Category.SHOP, Category.ITEM -> NavigationSection.WORLD
        Category.NOTE -> NavigationSection.TOOLS
        Category.FACTION -> state.navigationSection.takeIf {
            it == NavigationSection.PEOPLE || it == NavigationSection.WORLD
        } ?: NavigationSection.PEOPLE
        else -> NavigationSection.PEOPLE
    }
    Tab.GENERATORS, Tab.TIME, Tab.TIMELINE, Tab.SESSIONS, Tab.LIBRARY, Tab.SOUNDS, Tab.GLOSSARY -> NavigationSection.TOOLS
}

internal fun navigateToTab(state: AppState, tab: Tab) {
    state.combatUi.battleShown = false
    val group = navigationGroups.firstOrNull { section ->
        section.items.any { it.tab == tab && (tab != Tab.ENTRIES || it.catalogAll) }
    }
    val item = group?.items?.firstOrNull { it.tab == tab && (tab != Tab.ENTRIES || it.catalogAll) }
    if (group != null && item != null) item.open(state, group.section) else state.tab = tab
}

/** Abre Herramientas › Notas: la lista de todas las fichas Nota (los blocs cerrados van ahí). */
internal fun openNotesVault(state: AppState) {
    val group = navigationGroups.first { g -> g.items.any { it.category == Category.NOTE } }
    group.items.first { it.category == Category.NOTE }.open(state, group.section)
}
