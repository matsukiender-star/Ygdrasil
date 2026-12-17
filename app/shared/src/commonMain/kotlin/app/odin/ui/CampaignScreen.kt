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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import app.odin.ui.kit.YTopBarTab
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopBar(state: AppState, c: Campaign) {
    var menu by remember { mutableStateOf(false) }
    YTopBar {
        Box {
            YTopBarIconButton(Icons.Outlined.Menu, "Menú") { menu = true }
            YMenu(menu, { menu = false }) {
                YMenuItem("Volver a la repisa", { menu = false; state.closeCampaign() }, Icons.Outlined.Home)
                YMenuItem("Exportar campaña (.ygd)", { menu = false; state.exportCampaign() }, Icons.Outlined.Download)
                YMenuItem("Configuración", { menu = false; state.settingsOpen = true }, Icons.Outlined.Settings)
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
        YText(
            c.name.uppercase(),
            style = Yg.type.title,
            color = YOnBar,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        // Si no caben (por ejemplo en Muy grande), las pestañas bajan a otra línea en vez de esconderse.
        FlowRow(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            if (state.playerFilePath == null) Tab.entries.forEach { t ->
                YTopBarTab(t.label, tabIcons.getValue(t), state.tab == t) { state.tab = t }
            }
        }
        YTopBarIconButton(if (state.tableView) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (state.tableView) "Salir de la vista para la mesa" else "Vista para la mesa (esconde lo secreto)") { state.toggleTableView() }
        YTopBarIconButton(Icons.Outlined.Casino, "Tirar dados") { state.diceRollerOpen = true }
        if (state.saving) YText("Guardando…", style = Yg.type.small, color = YOnBar.copy(alpha = 0.85f), maxLines = 1)
        state.lastError?.let { YText(it, style = Yg.type.small, color = YOnBar, maxLines = 1) }
        YTopBarIconButton(Icons.Outlined.Search, "Buscar (Ctrl+K)") { state.searchOpen = true }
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
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BottomAction(Icons.Outlined.PersonAdd, "Nuevo NPC") { state.newEntry(Category.CHARACTER) }
            BottomAction(Icons.Outlined.Casino, "NPC al azar") { state.newEntry(Category.CHARACTER, random = true) }
            BottomAction(Icons.Outlined.Layers, "Trama") { state.newEntry(Category.THEME) }
            Box {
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
            BottomAction(Icons.Outlined.Link, "Relación") { state.relationDraft = RelationDraft(state.openEntryId, null) }
            BottomAction(Icons.Outlined.Event, "Sesión") { newSession(state) }
            BottomAction(Icons.Outlined.Description, "Nota") { state.newEntry(Category.NOTE) }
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

private fun newSession(state: AppState) {
    val c = state.campaign ?: return
    val number = (c.sessions.maxOfOrNull { it.number } ?: 0) + 1
    state.update { CampaignOps.upsertSession(it, SessionLog(newId("s"), number), nowMillis()) }
    state.tab = Tab.TIME
    state.notify("Sesión $number creada en Calendario > Sesiones")
}
