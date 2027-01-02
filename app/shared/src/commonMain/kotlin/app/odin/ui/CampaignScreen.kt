package app.odin.ui

import androidx.compose.material.icons.automirrored.outlined.VolumeUp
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.EventNote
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
import androidx.compose.material.icons.outlined.Timeline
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
import app.odin.core.combat.publicFight
import app.odin.core.SessionLog
import app.odin.core.GeneratorKind
import app.odin.core.QuickButtonAction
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
import app.odin.ui.notebook.InspectTab
import app.odin.ui.notebook.NotebookScreen
import androidx.compose.material.icons.outlined.EditNote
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

internal val tabIcons = mapOf(
    Tab.HOME to Icons.Outlined.Home,
    Tab.BOARD to Icons.Outlined.AccountTree,
    Tab.PLAYERS to Icons.Outlined.Groups,
    Tab.NPCS to Icons.Outlined.People,
    Tab.PLACES to Icons.Outlined.Place,
    Tab.BESTIARY to Icons.Outlined.Pets,
    Tab.ENTRIES to Icons.Outlined.Folder,
    Tab.GENERATORS to Icons.Outlined.AutoAwesome,
    Tab.TIME to Icons.Outlined.CalendarMonth,
    Tab.TIMELINE to Icons.Outlined.Timeline,
    Tab.SESSIONS to Icons.Outlined.EventNote,
    Tab.SOUNDS to Icons.AutoMirrored.Outlined.VolumeUp,
    Tab.THREATS to Icons.Outlined.DataUsage,
    Tab.GLOSSARY to Icons.Outlined.SortByAlpha,
    Tab.MAPS to Icons.Outlined.Map,
    Tab.LIBRARY to Icons.AutoMirrored.Outlined.MenuBook,
    Tab.NOTEBOOK to Icons.Outlined.EditNote,
)

@Composable
fun CampaignScreen(state: AppState, campaign: Campaign) {
    // En la vista para la mesa todo se dibuja con la campaña enmascarada (lo secreto como "???") y no se edita.
    val c = if (state.tableView) remember(campaign) { TableView.mask(campaign) } else campaign
    BoxWithConstraints(Modifier.fillMaxSize().ygBackground(Yg.c.bg)) {
        val narrow = maxWidth < 1100.dp
        Column(Modifier.fillMaxSize()) {
            TopBar(state, c)
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(Modifier.fillMaxSize()) {
                    if (state.playerFilePath == null && !state.combatUi.battleShown && (state.sessionUi.mesaShown || (state.tab != Tab.BOARD && state.tab != Tab.NOTEBOOK))) {
                        SideNav(
                            state = state,
                            section = navigationSectionFor(state),
                            // Sesiones y Mesa ya traen sus propios paneles: ahí la navegación empieza plegada.
                            collapsedByDefault = narrow || state.sessionUi.mesaShown || state.tab == Tab.SESSIONS,
                            onSelect = { section, item -> item.open(state, section) },
                        )
                    }
                    val still = app.odin.ui.kit.LocalReduceMotion.current
                    val panelIn = if (still) androidx.compose.animation.EnterTransition.None else androidx.compose.animation.fadeIn() + androidx.compose.animation.expandHorizontally()
                    val panelOut = if (still) androidx.compose.animation.ExitTransition.None else androidx.compose.animation.fadeOut() + androidx.compose.animation.shrinkHorizontally()
                    val fullSheet = if (state.tab == Tab.PLAYERS && !state.tableView) {
                        state.entry(state.fullPlayerSheetId)?.takeIf { it.category == Category.PLAYER }
                    } else null
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        val shown = if (state.tableView && state.sessionUi.mesaShown) campaign.publicFight() else null
                        if (shown != null) app.odin.ui.combat.PlayersFight(shown)
                        else if (state.combatUi.battleShown && !state.tableView) app.odin.ui.combat.BattleScreen(state, c)
                        else if (state.sessionUi.mesaShown) app.odin.ui.session.MesaView(state, c) else when (state.tab) {
                            Tab.HOME -> app.odin.ui.world.CoverScreen(state, c)
                            Tab.BOARD -> BoardScreen(state, c)
                            Tab.PLAYERS -> if (fullSheet != null) {
                                PlayerSheetScreen(state, c, fullSheet)
                            } else {
                                EntryListScreen(
                                    state, c, listOf(Category.PLAYER),
                                    onOpen = { state.openPlayerSheet(it.id) },
                                    showNew = false,
                                )
                            }
                            Tab.NPCS -> EntryListScreen(state, c, listOf(Category.CHARACTER))
                            Tab.PLACES -> EntryListScreen(state, c, listOf(Category.PLACE), showNew = false)
                            Tab.BESTIARY -> BestiaryScreen(state, c)
                            Tab.ENTRIES -> EntryListScreen(state, c, Category.entries.toList(), chooser = !state.catalogAll)
                            Tab.GENERATORS -> GeneratorsScreen(state, c)
                            Tab.TIME -> TimeScreen(state, c, TimeView.CALENDAR)
                            Tab.TIMELINE -> TimeScreen(state, c, TimeView.TIMELINE)
                            Tab.SESSIONS -> TimeScreen(state, c, TimeView.SESSIONS)
                            Tab.SOUNDS -> app.odin.ui.tools.SoundsScreen(state, c)
                            Tab.THREATS -> app.odin.ui.world.ThreatsScreen(state, c)
                            Tab.GLOSSARY -> app.odin.ui.world.GlossaryScreen(state, c)
                            Tab.MAPS -> app.odin.ui.world.MapsScreen(state, c)
                            Tab.LIBRARY -> LibraryScreen(state, c)
                            Tab.NOTEBOOK -> NotebookScreen(state, c)
                        }
                    }
                    // Con la hoja completa abierta, el panel lateral sigue sirviendo para abrir otras fichas (menciones, objetos, búsqueda).
                    val open = state.entry(state.openEntryId)?.takeIf { it.id != fullSheet?.id && !state.tableView }
                    AnimatedVisibility(open != null, enter = panelIn, exit = panelOut) {
                        if (open != null) {
                            Row {
                                Spacer(Modifier.width(10.dp))
                                EntryPanel(state, c, open, Modifier.width(520.dp).fillMaxHeight())
                            }
                        }
                    }
                    AnimatedVisibility(open == null && state.campaignInfoOpen, enter = panelIn, exit = panelOut) {
                        Row {
                            Spacer(Modifier.width(10.dp))
                            CampaignInfoPanel(state, c, Modifier.width(420.dp).fillMaxHeight())
                        }
                    }
                }
            }
            if (!state.tableView && state.playerFilePath == null && state.tab != Tab.NOTEBOOK && !state.sessionUi.mesaShown && !state.combatUi.battleShown) {
                YDivider()
                BottomBar(state)
            }
        }
    }
    if (state.searchOpen) SearchDialog(state, c)
    if (state.shortcutsOpen) ShortcutsDialog(state)
    state.relationDraft?.let { RelationDialog(state, c, it) }
    state.giveDraft?.let { GiveDialog(state, c, it) }
    state.portraitCropDraft?.let { PortraitCropDialog(state, it) }
    ItemDragGhost(state)
    Box(Modifier.fillMaxSize().padding(bottom = 72.dp), contentAlignment = Alignment.BottomCenter) { if (!state.sessionUi.mesaShown && !state.diceRollerOpen && !state.diceWindow && !(state.tab == Tab.NOTEBOOK && state.notebook.rightOpen && state.notebook.inspect == InspectTab.DICE)) DiceTray(state) }
    if (state.diceRollerOpen) DiceRollerDialog(state)
    if (state.rulesOpen) RulesDialog(state, campaign)
    if (!state.tableView) {
        state.packDraft?.let { app.odin.ui.tools.SharePackDialog(state, campaign, it) }
        if (state.infiniteOpen) app.odin.ui.tools.InfiniteDieDialog(state, campaign)
        state.exportDraft?.let { androidx.compose.runtime.key(it) { app.odin.ui.tools.ExportDialog(state, campaign, it) } }
        if (state.pdfImport) app.odin.ui.tools.PdfImportDialog(state, campaign)
        if (state.packImport) app.odin.ui.tools.ImportPackDialog(state, campaign)
    }
    state.combatUi.share?.takeIf { state.combatUi.shareOpen }?.let { app.odin.ui.combat.ShareDialog(state, it) { state.combatUi.shareOpen = false } }
    app.odin.ui.session.CloseSessionDialog(state, campaign)
    app.odin.ui.session.QuickNoteOverlay(state)
    state.pendingChanges?.let { ChangesDialog(state, it) }
    YToast(state.toast)
}

@Composable
private fun TopBar(state: AppState, c: Campaign) {
    var menu by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val titleMax = if (maxWidth < 960.dp) 160.dp else 260.dp
        YTopBar {
            TopBarMenu(state, menu) { menu = it }
            CampaignName(
                c.name,
                Modifier.widthIn(max = titleMax).padding(horizontal = 6.dp),
            )
            Box(Modifier.width(1.dp).height(28.dp).background(YOnBar.copy(alpha = 0.55f)))
            if (state.playerFilePath == null) NavigationMenus(state, Modifier.weight(1f))
            else Spacer(Modifier.weight(1f))
            if (state.sessionUi.mesaActive && !state.sessionUi.mesaShown) MesaBadge("VOLVER A MESA") { state.sessionUi.showMesa() }
            else if (state.sessionUi.mesaActive || state.tableView) MesaBadge("MODO MESA") { if (!state.sessionUi.exitMesa()) state.toggleTableView() }
            if (state.playerFilePath == null && state.platform.multiWindow && !state.tableView && !state.combatUi.battleShown) MesaBadge("BATALLA") { state.combatUi.openBattle() }
            TopBarActions(state)
        }
    }
}

@Composable
private fun CampaignName(name: String, modifier: Modifier = Modifier) {
    YText(name, modifier, style = Yg.type.title, color = YOnBar, maxLines = 1)
}

@Composable
private fun TopBarMenu(state: AppState, open: Boolean, setOpen: (Boolean) -> Unit) {
    val helpShortcut = Shortcuts.describe(Shortcuts.bindings(state.settings.shortcuts).getValue(ShortcutAction.HELP))
    val undoShortcut = state.undoKey()
    val redoShortcut = Shortcuts.describe(Shortcuts.bindings(state.settings.shortcuts).getValue(ShortcutAction.REDO))
    Box {
        YTopBarIconButton(Icons.Outlined.Menu, "Menú") { setOpen(true) }
        YMenu(open, { setOpen(false) }) {
            YMenuItem("Volver a la repisa", { setOpen(false); state.closeCampaign() }, Icons.Outlined.Home)
            YMenuItem("Exportar campaña (.ygd)", { setOpen(false); state.exportCampaign() }, Icons.Outlined.Download)
            YMenuItem("Configuración", { setOpen(false); state.settingsOpen = true }, Icons.Outlined.Settings)
            YMenuItem("Atajos de teclado ($helpShortcut)", { setOpen(false); state.shortcutsOpen = true }, Icons.Outlined.Keyboard)
            YMenuDivider()
            YMenuItem("Deshacer ($undoShortcut)", { setOpen(false); state.undoLast() }, Icons.AutoMirrored.Outlined.Undo)
            YMenuItem("Rehacer ($redoShortcut)", { setOpen(false); state.redoLast() }, Icons.AutoMirrored.Outlined.Redo)
            YMenuDivider()
            MenuSectionLabel("Apariencia")
            BaseTheme.entries.forEach { base ->
                val active = state.settings.base == base
                YMenuItem(base.label, { setOpen(false); state.setBase(base) }, if (active) Icons.Outlined.Check else null, active)
            }
            YMenuDivider()
            MenuSectionLabel("Tamaño")
            UiScale.entries.forEach { scale ->
                val active = state.settings.scale == scale
                YMenuItem(scale.label, { setOpen(false); state.setScale(scale) }, if (active) Icons.Outlined.Check else null, active)
            }
        }
    }
}

@Composable
private fun TopBarActions(state: AppState) {
    YTopBarIconButton(
        if (state.tableView) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
        if (state.tableView) "Salir de la vista para la mesa" else "Vista para la mesa (esconde lo secreto)",
    ) { state.toggleTableView() }
    YTopBarIconButton(Icons.Outlined.Casino, "Tirar dados") { state.diceRollerOpen = true }
    if (!state.tableView && state.platform.secrets() != null) YTopBarIconButton(Icons.Outlined.AutoAwesome, "Agente de IA") { state.agent.open = !state.agent.open }
    val searchShortcut = Shortcuts.describe(Shortcuts.bindings(state.settings.shortcuts).getValue(ShortcutAction.SEARCH))
    YTopBarIconButton(Icons.Outlined.Search, "Buscar ($searchShortcut)") { state.searchOpen = true }
    YTopBarIconButton(Icons.Outlined.Settings, "Configuración") { state.settingsOpen = true }
}

@Composable
private fun NavigationMenus(state: AppState, modifier: Modifier = Modifier) {
    Row(
        modifier.horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        navigationGroups.forEach { group -> NavigationGroupMenu(group, state) }
    }
}

@Composable
private fun NavigationGroupMenu(group: NavigationGroup, state: AppState) {
    var open by remember { mutableStateOf(false) }
    val selected = navigationSectionFor(state) == group.section
    Box {
        YTopBarButton(
            text = "${group.label} ▾",
            onClick = { open = true },
            icon = group.icon,
            selected = selected,
        )
        YMenu(open, { open = false }) {
            group.items.forEach { item ->
                YMenuItem(item.label, { open = false; item.open(state, group.section) }, item.icon, !state.sessionUi.mesaShown && item.isSelected(state, group.section))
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

/** Barra de abajo plana: cuatro espacios personalizables y el d20 fijo al centro. */
@Composable
private fun BottomBar(state: AppState) {
    var more by remember { mutableStateOf(false) }
    val c = Yg.c
    Box(
        Modifier.fillMaxWidth().background(c.surface).padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        val configured = state.settings.quickButtons.take(4).let { it + List(4 - it.size) { QuickButtonAction.EMPTY } }
        val left = configured.take(2)
        val right = configured.drop(2)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                left.forEach { action -> QuickActionSlot(action) { runQuickAction(state, action) } }
            }
            Box(Modifier.padding(horizontal = 8.dp)) {
                YFab(more, "Crear en ${navigationSectionFor(state).label}") { more = !more }
                YFanMenu(
                    open = more,
                    onDismiss = { more = false },
                    items = fanItems(state),
                    horizontal = !state.platform.isMobile,
                )
            }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.Start)) {
                right.forEach { action -> QuickActionSlot(action) { runQuickAction(state, action) } }
            }
        }
    }
}

@Composable
private fun QuickActionSlot(action: QuickButtonAction, onClick: () -> Unit) {
    // Un espacio vacío no ocupa lugar: así los botones siempre quedan pegados al d20.
    if (action == QuickButtonAction.EMPTY) return
    val (label, icon) = quickActionPresentation(action)
    BottomAction(icon, label, onClick)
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

private fun runQuickAction(state: AppState, action: QuickButtonAction) {
    when (action) {
        QuickButtonAction.EMPTY -> Unit
        QuickButtonAction.RELATION -> state.relationDraft = RelationDraft(state.openEntryId, null)
        QuickButtonAction.SESSION -> newSession(state)
        QuickButtonAction.ROLL -> state.diceRollerOpen = true
        QuickButtonAction.CALENDAR -> { state.tab = Tab.TIME; state.navigationSection = NavigationSection.TOOLS }
        QuickButtonAction.TIMELINE -> { state.tab = Tab.TIMELINE; state.navigationSection = NavigationSection.TOOLS }
        QuickButtonAction.GENERATORS -> { state.tab = Tab.GENERATORS; state.navigationSection = NavigationSection.TOOLS }
        QuickButtonAction.SEARCH -> state.searchOpen = true
        QuickButtonAction.NOTES -> {
            state.tab = Tab.ENTRIES
            state.navigationSection = NavigationSection.TOOLS
            state.entriesCategory = Category.NOTE
            state.catalogAll = false
        }
    }
}

private fun quickActionPresentation(action: QuickButtonAction): Pair<String, ImageVector> = when (action) {
    QuickButtonAction.EMPTY -> "" to Icons.Outlined.Add
    QuickButtonAction.RELATION -> "Relación" to Icons.Outlined.Link
    QuickButtonAction.SESSION -> "Sesión" to Icons.Outlined.EventNote
    QuickButtonAction.ROLL -> "Tirar dados" to Icons.Outlined.Casino
    QuickButtonAction.CALENDAR -> "Calendario" to Icons.Outlined.CalendarMonth
    QuickButtonAction.TIMELINE -> "Línea de tiempo" to Icons.Outlined.Timeline
    QuickButtonAction.GENERATORS -> "Generadores" to Icons.Outlined.AutoAwesome
    QuickButtonAction.SEARCH -> "Buscar" to Icons.Outlined.Search
    QuickButtonAction.NOTES -> "Notas" to Icons.Outlined.Description
}

@Composable
private fun fanItems(state: AppState): List<FanItem> {
    val categories = when (navigationSectionFor(state)) {
        // En el Tablero, todos los puntos; en Tramas/Misiones, solo esos dos.
        NavigationSection.CAMPAIGN -> if (state.tab == Tab.BOARD) Category.entries else listOf(Category.THEME, Category.QUEST)
        NavigationSection.PEOPLE -> listOf(Category.PLAYER, Category.CHARACTER, Category.FACTION, Category.FAMILY, Category.CREATURE)
        NavigationSection.WORLD -> listOf(Category.PLACE, Category.SHOP, Category.ITEM, Category.FACTION)
        NavigationSection.TOOLS -> listOf(Category.NOTE)
    }
    val items = categories.map { category ->
        FanItem(category.singular, categoryIcons.getValue(category), Yg.cat(category)) {
            createEntry(state, category)
        }
    }.toMutableList()
    when (navigationSectionFor(state)) {
        NavigationSection.CAMPAIGN -> Unit
        NavigationSection.PEOPLE -> items += FanItem("Generar NPC", Icons.Outlined.AutoAwesome, Yg.c.accent) {
            state.requestedGeneratorKind = GeneratorKind.NPC
            state.tab = Tab.GENERATORS
            state.navigationSection = NavigationSection.TOOLS
        }
        NavigationSection.WORLD -> items += FanItem("Generar tienda", Icons.Outlined.AutoAwesome, Yg.c.accent) {
            state.requestedGeneratorKind = GeneratorKind.TAVERN_SHOP
            state.tab = Tab.GENERATORS
            state.navigationSection = NavigationSection.TOOLS
        }
        NavigationSection.TOOLS -> {
            items.add(0, FanItem("Sesión", Icons.Outlined.EventNote, Yg.c.accent) { newSession(state) })
            items += FanItem("Tirar dados", Icons.Outlined.Casino, Yg.c.accent) { state.diceRollerOpen = true }
            items += FanItem("Reglas", Icons.AutoMirrored.Outlined.MenuBook, Yg.c.accent) { state.rulesOpen = true }
        }
    }
    return items
}

private fun createEntry(state: AppState, category: Category) {
    val entry = state.newEntry(category)
    if (category == Category.PLAYER) state.openPlayerSheet(entry.id)
}

internal fun newSession(state: AppState) {
    state.tab = Tab.SESSIONS
    state.navigationSection = NavigationSection.TOOLS
    state.sessionUi.newSessionOpen = true
}

/** Insignia "MODO MESA" de la barra roja (en lugar del aviso flotante). Un clic sale del modo. */
@Composable
private fun MesaBadge(label: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(YShape).background(YOnBar.copy(alpha = 0.22f)).border(1.dp, YOnBar, YShape)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp),
    ) { YText(label, style = Yg.type.label, color = YOnBar, maxLines = 1) }
}
