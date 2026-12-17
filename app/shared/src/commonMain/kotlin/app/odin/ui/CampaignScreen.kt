package app.odin.ui

import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.ui.graphics.Color
import app.odin.ui.kit.FanItem
import app.odin.ui.kit.YFab
import app.odin.ui.kit.YFanMenu
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import app.odin.core.TableView
import app.odin.ui.kit.ygBackground
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.CampaignOps
import app.odin.core.Category
import app.odin.core.SessionLog
import app.odin.core.UiScale
import app.odin.core.newId
import app.odin.core.nowMillis
import app.odin.ui.kit.BaseTheme
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDivider
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YMenu
import app.odin.ui.kit.YMenuDivider
import app.odin.ui.kit.YMenuItem
import app.odin.ui.kit.YOnBar
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YToast
import app.odin.ui.kit.YTopBar
import app.odin.ui.kit.YTopBarIconButton
import app.odin.ui.kit.YTopBarButton
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat

/** Ícono de cada categoría en el abanico de crear. */
internal val categoryIcons = mapOf(
    Category.PLAYER to Icons.Outlined.Face,
    Category.CHARACTER to Icons.Outlined.PersonAdd,
    Category.FACTION to Icons.Outlined.Shield,
    Category.PLACE to Icons.Outlined.Place,
    Category.THEME to Icons.Outlined.Layers,
    Category.FAMILY to Icons.Outlined.FamilyRestroom,
    Category.CREATURE to Icons.Outlined.Pets,
    Category.ITEM to Icons.Outlined.Inventory2,
    Category.QUEST to Icons.Outlined.Flag,
    Category.SHOP to Icons.Outlined.Storefront,
    Category.NOTE to Icons.Outlined.Description,
)

private val tabIcons = mapOf(
    Tab.BOARD to Icons.Outlined.AccountTree,
    Tab.PLAYERS to Icons.Outlined.Groups,
    Tab.NPCS to Icons.Outlined.People,
    Tab.PLACES to Icons.Outlined.Place,
    Tab.BESTIARY to Icons.Outlined.Pets,
    Tab.ENTRIES to Icons.Outlined.Folder,
    Tab.GENERATORS to Icons.Outlined.AutoAwesome,
    Tab.TIME to Icons.Outlined.CalendarMonth,
    Tab.LIBRARY to Icons.AutoMirrored.Outlined.MenuBook,
)

private enum class QuickAction { NPC, RANDOM_NPC, STORY, RELATION, SESSION, NOTE, PLAYER, PLACE, CREATURE, CATALOG_ENTRY }
private data class QuickActionSpec(val label: String, val icon: ImageVector, val action: QuickAction)
private val actionsByTab = mapOf(
    Tab.BOARD to listOf(
        QuickActionSpec("Nuevo NPC", Icons.Outlined.PersonAdd, QuickAction.NPC),
        QuickActionSpec("Trama", Icons.Outlined.Layers, QuickAction.STORY),
        QuickActionSpec("Relación", Icons.Outlined.Link, QuickAction.RELATION),
        QuickActionSpec("Sesión", Icons.Outlined.Event, QuickAction.SESSION),
        QuickActionSpec("Nota", Icons.Outlined.Description, QuickAction.NOTE),
    ),
    Tab.NPCS to listOf(
        QuickActionSpec("Nuevo NPC", Icons.Outlined.PersonAdd, QuickAction.NPC),
        QuickActionSpec("NPC al azar", Icons.Outlined.Casino, QuickAction.RANDOM_NPC),
    ),
    Tab.PLAYERS to listOf(QuickActionSpec("Nuevo PJ", Icons.Outlined.Face, QuickAction.PLAYER)),
    Tab.PLACES to listOf(QuickActionSpec("Nuevo lugar", Icons.Outlined.Place, QuickAction.PLACE)),
    Tab.BESTIARY to listOf(QuickActionSpec("Nueva criatura", Icons.Outlined.Pets, QuickAction.CREATURE)),
    Tab.TIME to listOf(QuickActionSpec("Sesión", Icons.Outlined.Event, QuickAction.SESSION)),
    Tab.ENTRIES to listOf(QuickActionSpec("Nueva ficha", Icons.Outlined.Add, QuickAction.CATALOG_ENTRY)),
    Tab.GENERATORS to emptyList(),
    Tab.LIBRARY to emptyList(),
)

@Composable
fun CampaignScreen(state: AppState, campaign: Campaign) {
    // En la vista para la mesa todo se dibuja con la campaña enmascarada (lo secreto como "???") y no se edita.
    val c = if (state.tableView) remember(campaign) { TableView.mask(campaign) } else campaign
    Column(Modifier.fillMaxSize().ygBackground(Yg.c.bg)) {
        TopBar(state, c)
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxSize()) {
                val fullSheet = if (state.tab == Tab.PLAYERS && !state.tableView) {
                    state.entry(state.fullPlayerSheetId)?.takeIf { it.category == Category.PLAYER }
                } else null
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    when (state.tab) {
                        Tab.BOARD -> BoardScreen(state, c)
                        Tab.PLAYERS -> if (fullSheet != null) {
                            PlayerSheetScreen(state, c, fullSheet)
                        } else {
                            EntryListScreen(
                                state, c, listOf(Category.PLAYER),
                                onOpen = { state.openPlayerSheet(it.id) },
                                onNew = { state.openPlayerSheet(state.newEntry(Category.PLAYER).id) },
                            )
                        }
                        Tab.NPCS -> EntryListScreen(state, c, listOf(Category.CHARACTER))
                        Tab.PLACES -> EntryListScreen(state, c, listOf(Category.PLACE))
                        Tab.BESTIARY -> BestiaryScreen(state, c)
                        Tab.ENTRIES -> EntryListScreen(state, c, Category.entries.toList(), chooser = true)
                        Tab.GENERATORS -> GeneratorsScreen(state)
                        Tab.TIME -> TimeScreen(state, c)
                        Tab.LIBRARY -> LibraryScreen(state, c)
                    }
                }
                // Con la hoja completa abierta, el panel lateral sigue sirviendo para abrir otras fichas (menciones, objetos, búsqueda).
                val open = state.entry(state.openEntryId)?.takeIf { it.id != fullSheet?.id && !state.tableView }
                AnimatedVisibility(open != null) {
                    if (open != null) {
                        Row {
                            Spacer(Modifier.width(10.dp))
                            EntryPanel(state, c, open, Modifier.width(520.dp).fillMaxHeight())
                        }
                    }
                }
                AnimatedVisibility(open == null && state.campaignInfoOpen) {
                    Row {
                        Spacer(Modifier.width(10.dp))
                        CampaignInfoPanel(state, c, Modifier.width(420.dp).fillMaxHeight())
                    }
                }
            }
        }
        if (!state.tableView && state.playerFilePath == null) {
            YDivider()
            BottomBar(state)
        }
    }
    if (state.searchOpen) SearchDialog(state, c)
    if (state.shortcutsOpen) ShortcutsDialog(state)
    state.relationDraft?.let { RelationDialog(state, c, it) }
    state.giveDraft?.let { GiveDialog(state, c, it) }
    state.portraitCropDraft?.let { PortraitCropDialog(state, it) }
    ItemDragGhost(state)
    Box(Modifier.fillMaxSize().padding(bottom = 72.dp), contentAlignment = Alignment.BottomCenter) { DiceTray(state) }
    if (state.diceRollerOpen) DiceRollerDialog(state)
    if (state.settingsOpen) SettingsDialog(state, campaign)
    state.pendingChanges?.let { ChangesDialog(state, it) }
    YToast(state.toast)
}

@Composable
private fun TopBar(state: AppState, c: Campaign) {
    var menu by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    val screenWidth = maxWidth
    val compact = screenWidth < 1350.dp
    YTopBar {
        Box {
            YTopBarIconButton(Icons.Outlined.Menu, "Menú") { menu = true }
            YMenu(menu, { menu = false }) {
                YMenuItem("Volver a la repisa", { menu = false; state.closeCampaign() }, Icons.Outlined.Home)
                YMenuItem("Exportar campaña (.ygd)", { menu = false; state.exportCampaign() }, Icons.Outlined.Download)
                YMenuItem("Configuración", { menu = false; state.settingsOpen = true }, Icons.Outlined.Settings)
                YMenuItem("Atajos de teclado (F1)", { menu = false; state.shortcutsOpen = true }, Icons.Outlined.Keyboard)
                if (compact) {
                    YMenuItem(if (state.tableView) "Salir de vista para la mesa" else "Vista para la mesa", { menu = false; state.toggleTableView() }, Icons.Outlined.Visibility)
                    YMenuItem("Tirar dados", { menu = false; state.diceRollerOpen = true }, Icons.Outlined.Casino)
                    YMenuItem("Buscar", { menu = false; state.searchOpen = true }, Icons.Outlined.Search)
                }
                YMenuDivider()
                YMenuItem("Deshacer (Ctrl+Z)", { menu = false; state.undoLast() }, Icons.AutoMirrored.Outlined.Undo)
                YMenuItem("Rehacer (Ctrl+Shift+Z)", { menu = false; state.redoLast() }, Icons.AutoMirrored.Outlined.Redo)
                YMenuDivider()
                MenuSectionLabel("Apariencia")
                BaseTheme.entries.forEach { base ->
                    val active = state.settings.base == base
                    YMenuItem(
                        base.label,
                        { menu = false; state.setBase(base) },
                        icon = if (active) Icons.Outlined.Check else null,
                        selected = active,
                    )
                }
                YMenuDivider()
                MenuSectionLabel("Tamaño")
                UiScale.entries.forEach { scale ->
                    val active = state.settings.scale == scale
                    YMenuItem(
                        scale.label,
                        { menu = false; state.setScale(scale) },
                        icon = if (active) Icons.Outlined.Check else null,
                        selected = active,
                    )
                }
            }
        }
        if (!compact) YText(
            c.name.uppercase(), style = Yg.type.title, color = YOnBar, maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        if (state.playerFilePath == null) NavigationTabs(state, Modifier.weight(1f))
        if (!compact) {
            YTopBarIconButton(if (state.tableView) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (state.tableView) "Salir de la vista para la mesa" else "Vista para la mesa (esconde lo secreto)") { state.toggleTableView() }
            YTopBarIconButton(Icons.Outlined.Casino, "Tirar dados") { state.diceRollerOpen = true }
        }
        if (state.saving && !compact) YText("Guardando…", style = Yg.type.small, color = YOnBar.copy(alpha = 0.85f), maxLines = 1)
        state.lastError?.let { if (!compact) YText(it, style = Yg.type.small, color = YOnBar, maxLines = 1) }
        if (!compact) YTopBarIconButton(Icons.Outlined.Search, "Buscar (Ctrl+K)") { state.searchOpen = true }
    }
    }
}

@Composable
private fun NavigationTabs(state: AppState, modifier: Modifier = Modifier) {
    val groups = listOf(
        NavigationGroup(
            "Campaña", Icons.Outlined.AccountTree,
            listOf(
                NavigationOption("Tablero", tabIcons.getValue(Tab.BOARD), tab = Tab.BOARD),
                NavigationOption("Calendario", tabIcons.getValue(Tab.TIME), tab = Tab.TIME),
                NavigationOption("Biblioteca", tabIcons.getValue(Tab.LIBRARY), tab = Tab.LIBRARY),
            ),
        ),
        NavigationGroup(
            "Personas", Icons.Outlined.Groups,
            listOf(
                NavigationOption("Personajes", tabIcons.getValue(Tab.PLAYERS), tab = Tab.PLAYERS),
                NavigationOption("NPC", tabIcons.getValue(Tab.NPCS), tab = Tab.NPCS),
                NavigationOption("Facciones", categoryIcons.getValue(Category.FACTION), category = Category.FACTION),
            ),
        ),
        NavigationGroup(
            "Mundo", Icons.Outlined.Place,
            listOf(
                NavigationOption("Lugares", tabIcons.getValue(Tab.PLACES), tab = Tab.PLACES),
                NavigationOption("Bestiario", tabIcons.getValue(Tab.BESTIARY), tab = Tab.BESTIARY),
            ),
        ),
        NavigationGroup(
            "Herramientas", Icons.Outlined.AutoAwesome,
            listOf(
                NavigationOption("Catálogo", tabIcons.getValue(Tab.ENTRIES), tab = Tab.ENTRIES),
                NavigationOption("Generadores", tabIcons.getValue(Tab.GENERATORS), tab = Tab.GENERATORS),
            ),
        ),
    )
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        groups.forEach { group -> NavigationGroupMenu(group, state) }
    }
}

private data class NavigationGroup(
    val label: String,
    val icon: ImageVector,
    val options: List<NavigationOption>,
)

private data class NavigationOption(
    val label: String,
    val icon: ImageVector,
    val tab: Tab? = null,
    val category: Category? = null,
) {
    fun isSelected(state: AppState): Boolean = when {
        category != null -> state.tab == Tab.ENTRIES && state.entriesCategory == category
        tab == Tab.ENTRIES -> state.tab == Tab.ENTRIES && state.entriesCategory != Category.FACTION
        else -> state.tab == tab
    }

    fun open(state: AppState) {
        if (category != null) {
            state.tab = Tab.ENTRIES
            state.entriesCategory = category
        } else if (tab != null) {
            state.tab = tab
        }
    }
}

@Composable
private fun NavigationGroupMenu(group: NavigationGroup, state: AppState, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val activeOption = group.options.firstOrNull { it.isSelected(state) }
    Box(modifier) {
        YTopBarButton(
            text = if (activeOption != null) "${group.label} · ${activeOption.label} ▾" else "${group.label} ▾",
            onClick = { open = true },
            icon = group.icon,
            selected = activeOption != null,
        )
        YMenu(open, { open = false }) {
            group.options.forEach { option ->
                YMenuItem(option.label, { open = false; option.open(state) }, option.icon, option.isSelected(state))
            }
        }
    }
}

@Composable
private fun MenuSectionLabel(text: String) {
    YText(
        text.uppercase(),
        style = Yg.type.small,
        color = Yg.c.muted,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
    )
}

/** Barra de abajo plana: acciones rápidas a los lados y menú central para crear cualquier categoría. */
@Composable
private fun BottomBar(state: AppState) {
    var more by remember { mutableStateOf(false) }
    val c = Yg.c
    Box(
        Modifier.fillMaxWidth().background(c.surface).padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        // El d20 (+) siempre al centro: la mitad de las acciones a cada lado, como estaba antes de la C3.
        val actions = actionsByTab[state.tab].orEmpty()
        val left = actions.take((actions.size + 1) / 2)
        val right = actions.drop(left.size)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                left.forEach { spec -> BottomAction(spec.icon, spec.label) { runQuickAction(state, spec.action) } }
            }
            Box(Modifier.padding(horizontal = 8.dp)) {
                YFab(more, "Crear: NPC, facción, lugar…") { more = !more }
                YFanMenu(
                    open = more,
                    onDismiss = { more = false },
                    items = Category.entries.map { cat ->
                        FanItem(cat.singular, categoryIcons.getValue(cat), Yg.cat(cat)) { state.newEntry(cat) }
                    },
                    horizontal = !state.platform.isMobile,
                )
            }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.Start)) {
                right.forEach { spec -> BottomAction(spec.icon, spec.label) { runQuickAction(state, spec.action) } }
            }
        }
    }
}

@Composable
private fun BottomAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    val c = Yg.c
    Row(
        Modifier.clip(YShape).border(1.dp, c.line, YShape).clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        YIcon(icon, null, tint = c.text, size = 18.dp)
        YText(label, style = Yg.type.label, maxLines = 1)
    }
}

private fun runQuickAction(state: AppState, action: QuickAction) {
    when (action) {
        QuickAction.NPC -> state.newEntry(Category.CHARACTER)
        QuickAction.RANDOM_NPC -> state.newEntry(Category.CHARACTER, random = true)
        QuickAction.STORY -> state.newEntry(Category.THEME)
        QuickAction.RELATION -> state.relationDraft = RelationDraft(state.openEntryId, null)
        QuickAction.SESSION -> newSession(state)
        QuickAction.NOTE -> state.newEntry(Category.NOTE)
        QuickAction.PLAYER -> state.openPlayerSheet(state.newEntry(Category.PLAYER).id)
        QuickAction.PLACE -> state.newEntry(Category.PLACE)
        QuickAction.CREATURE -> state.newEntry(Category.CREATURE)
        QuickAction.CATALOG_ENTRY -> state.newEntry(state.entriesCategory)
    }
}

internal fun newSession(state: AppState) {
    val c = state.campaign ?: return
    val number = (c.sessions.maxOfOrNull { it.number } ?: 0) + 1
    state.update { CampaignOps.upsertSession(it, SessionLog(newId("s"), number), nowMillis()) }
    state.tab = Tab.TIME
    state.notify("Sesión $number creada en Calendario > Sesiones")
}
