@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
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
import app.odin.core.InventoryItem
import app.odin.core.InventoryOps
import app.odin.core.Rarity
import app.odin.core.criticalOf
import app.odin.core.label
import app.odin.core.moneyRows
import app.odin.core.nowMillis
import app.odin.core.profile
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YCheckbox
import app.odin.ui.kit.YDivider
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YMenu
import app.odin.ui.kit.YMenuItem
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.YTooltip
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat

/** Sección de Equipo completo dentro de la hoja del PJ: Equipado/Otros, filtro por etiquetas, detalle y Otras posesiones. */
@Composable
internal fun PlayerEquipmentTab(state: AppState, c: Campaign, e: Entry, save: (Entry) -> Unit) {
    val colors = Yg.c
    val inv = e.inventory
    var moneyDialogCurrency by remember(e.id) { mutableStateOf<String?>(null) }
    var editingCurrencies by remember(e.id) { mutableStateOf(false) }
    var pastingList by remember(e.id) { mutableStateOf(false) }
    var showHelp by remember(e.id) { mutableStateOf(false) }
    var dialogOpen by remember(e.id) { mutableStateOf(false) }
    var editingItem by remember(e.id) { mutableStateOf<InventoryItem?>(null) }
    var selectedTag by remember(e.id) { mutableStateOf<String?>(null) }
    val expanded = remember(e.id) { mutableStateMapOf<String, Boolean>() }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        YText("INVENTARIO Y EQUIPO", style = Yg.type.heading, color = colors.text, modifier = Modifier.weight(1f))
        YIconButton(Icons.AutoMirrored.Outlined.HelpOutline, "Ayuda del inventario", onClick = { showHelp = true })
    }

    MoneyRow(
        rows = inv.moneyRows(c),
        onOpenCurrency = { moneyDialogCurrency = it },
        onEditCurrencies = { editingCurrencies = true },
    )
    moneyDialogCurrency?.let { currency -> MoneyDialog(state, e, currency, onDismiss = { moneyDialogCurrency = null }) }
    if (editingCurrencies) CurrencyDialog(state, c, onDismiss = { editingCurrencies = false })
    if (showHelp) InventoryHelpDialog(onDismiss = { showHelp = false })
    var trading by remember(e.id) { mutableStateOf(false) }
    if (trading) TradeDialog(state, c, initialLeftId = e.id, onDismiss = { trading = false })
    if (pastingList) PasteListDialog(state, e.id, onDismiss = { pastingList = false })
    if (dialogOpen) {
        EquipmentDialog(state, c, e.id, editingItem, onDismiss = { dialogOpen = false; editingItem = null })
    }

    // Conteo de etiquetas en el equipo del personaje
    val tagCounts = remember(inv.items, c.entries) {
        inv.items.flatMap { it.profile(c)?.tags.orEmpty() }
            .groupingBy { it }
            .eachCount()
            .toList()
            .sortedByDescending { it.second }
    }
    if (selectedTag != null && tagCounts.none { it.first.equals(selectedTag, ignoreCase = true) }) selectedTag = null
    if (tagCounts.isNotEmpty()) {
        FlowRow {
            Seal("Todos (${inv.items.size})", colors.accent, selected = selectedTag == null) { selectedTag = null }
            tagCounts.forEach { (tag, count) ->
                Seal("$tag ($count)", colors.accent, selected = selectedTag == tag) {
                    selectedTag = if (selectedTag == tag) null else tag
                }
            }
        }
    }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        YButton("Añadir objeto", onClick = { editingItem = null; dialogOpen = true }, kind = YButtonKind.FILLED, icon = Icons.Outlined.Add)
        YButton("Pegar lista", onClick = { pastingList = true }, icon = Icons.Outlined.ContentPaste)
        YButton("Intercambiar", onClick = { trading = true }, icon = Icons.Outlined.SwapHoriz)
    }

    val filtered = if (selectedTag == null) inv.items else inv.items.filter { item ->
        item.profile(c)?.tags?.any { it.equals(selectedTag, ignoreCase = true) } == true
    }
    val equippedItems = filtered.filter { it.equipped }
    val otherItems = filtered.filter { !it.equipped }

    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(2f).widthIn(min = 320.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (filtered.isEmpty()) {
                YText("Sin objetos en esta vista.", style = Yg.type.small, color = colors.muted)
            } else {
                EquipmentGroup("Equipado (${equippedItems.size})", equippedItems, state, c, e, expanded) {
                    editingItem = it; dialogOpen = true
                }
                EquipmentGroup("Otros (${otherItems.size})", otherItems, state, c, e, expanded) {
                    editingItem = it; dialogOpen = true
                }
            }
        }
        // Del mismo alto que la lista, para que el recuadro no quede flotando a media columna.
        OtherPossessionsBox(e, save, Modifier.weight(1f).widthIn(min = 240.dp).fillMaxRowHeight())
    }
}

@Composable
private fun EquipmentGroup(
    title: String,
    items: List<InventoryItem>,
    state: AppState,
    c: Campaign,
    owner: Entry,
    expanded: MutableMap<String, Boolean>,
    onEdit: (InventoryItem) -> Unit,
) {
    val colors = Yg.c
    if (items.isEmpty()) return
    YText(title.uppercase(), style = Yg.type.small, color = colors.muted)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { item ->
            key(item.id) {
                EquipmentRow(
                    state = state,
                    c = c,
                    owner = owner,
                    item = item,
                    open = expanded[item.id] == true,
                    onToggleOpen = { expanded[item.id] = expanded[item.id] != true },
                    onEdit = { onEdit(item) },
                )
            }
        }
    }
}

@Composable
private fun EquipmentRow(
    state: AppState,
    c: Campaign,
    owner: Entry,
    item: InventoryItem,
    open: Boolean,
    onToggleOpen: () -> Unit,
    onEdit: () -> Unit,
) {
    val colors = Yg.c
    val prof = item.profile(c)
    val linkedId = item.itemEntryId
    var linkMenu by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxWidth().clip(YShape).background(colors.bg)
            .border(1.dp, if (item.equipped) colors.accent else colors.line, YShape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            YCheckbox(item.equipped, { eq ->
                state.update { InventoryOps.updateItem(it, owner.id, item.copy(equipped = eq), nowMillis()) }
            }, "")
            Row(
                Modifier.weight(1f).widthIn(min = 160.dp).clickable(onClick = onToggleOpen),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                YIcon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = colors.muted, size = 18.dp)
                Column(Modifier.weight(1f)) {
                    val rarity = prof?.rarity?.takeIf { it != Rarity.COMMON }
                    val displayName = item.label(c).ifBlank { "Objeto sin nombre" }
                    YText(
                        if (rarity != null) "$displayName · ${rarity.label}" else displayName,
                        style = Yg.type.label,
                        color = colors.text,
                    )
                    val quick = listOfNotNull(
                        item.baseName.takeIf { it.isNotBlank() && !it.equals(displayName, true) }?.let { "Basado en $it" },
                        prof?.category?.takeIf { it.isNotBlank() },
                        prof?.damage?.takeIf { it.isNotBlank() }?.let { "$it ${prof.damageType}".trim() },
                        prof?.armorClass?.takeIf { it.isNotBlank() }?.let { "${termShort("ac")} $it" },
                        item.note.takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                    if (quick.isNotBlank()) YText(quick, style = Yg.type.small, color = colors.muted, maxLines = 1)
                }
            }
            YText("×${item.quantity}", style = Yg.type.label, color = colors.text)
            YTooltip("Editar detalles del objeto") {
                YIconButton(Icons.Outlined.Edit, "Editar objeto", onClick = onEdit)
            }
            YTooltip("Pasar este objeto a otra ficha") {
                YButton("Dar a…", onClick = { state.giveDraft = GiveDraft(owner.id, item.id, null) })
            }
            Box {
                YIconButton(
                    Icons.Outlined.Link,
                    if (linkedId != null) "Ver ficha o quitar enlace" else "Enlazar a una ficha de Objeto",
                    onClick = { linkMenu = true },
                )
                YMenu(linkMenu, { linkMenu = false }) {
                    if (linkedId != null) {
                        YMenuItem("Ver ficha de objeto", { linkMenu = false; state.openEntryId = linkedId }, Icons.Outlined.Link)
                        YMenuItem("Quitar enlace", {
                            linkMenu = false
                            state.update { camp ->
                                InventoryOps.updateItem(camp, owner.id, item.copy(name = item.label(camp), itemEntryId = null), nowMillis())
                            }
                        }, Icons.Outlined.LinkOff)
                    } else {
                        YMenuItem("Crear ficha de objeto", {
                            linkMenu = false
                            var createdId: String? = null
                            state.update { camp ->
                                val (next, id) = InventoryOps.createItemEntry(camp, owner.id, item.id, nowMillis())
                                createdId = id
                                next
                            }
                            createdId?.let { state.openEntryId = it }
                        }, Icons.AutoMirrored.Outlined.NoteAdd)
                    }
                }
            }
            YIconButton(Icons.Outlined.Close, "Eliminar objeto", onClick = { confirmRemove = true })
            if (confirmRemove) ConfirmDeleteDialog(state, "Eliminar objeto", "\"${item.name}\"", {
                state.update { InventoryOps.removeItem(it, owner.id, item.id, nowMillis()) }
            }, { confirmRemove = false })
        }

        if (open) {
            YDivider()
            if (prof == null) {
                YText("Sin detalles adicionales. Usa el botón de editar para elegir un objeto base o agregar datos.", style = Yg.type.small, color = colors.muted)
            } else {
                EquipmentDetails(prof)
            }
        }
    }
}

@Composable
private fun EquipmentDetails(p: app.odin.core.ItemProfile) {
    val colors = Yg.c
    val specs = listOfNotNull(
        "Tipo" to p.type.label,
        p.category.takeIf { it.isNotBlank() }?.let { "Categoría" to it },
        p.slot.takeIf { it.isNotBlank() }?.let { "Ranura" to it },
        p.range.takeIf { it.isNotBlank() }?.let { "Alcance" to it },
        p.attackBonus.takeIf { it.isNotBlank() }?.let { "Para golpear" to it },
        p.armorClass.takeIf { it.isNotBlank() }?.let { termShort("ac") to it },
        p.price.takeIf { it.isNotBlank() }?.let { "Precio" to it },
        p.weight.takeIf { it.isNotBlank() }?.let { "Peso" to it },
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        specs.forEach { (k, v) ->
            Column {
                YText(k, style = Yg.type.small, color = colors.muted)
                YText(v, style = Yg.type.label, color = colors.text)
            }
        }
    }
    if (p.damage.isNotBlank()) {
        val crit = criticalOf(p.damage)
        Row(
            Modifier.fillMaxWidth().clip(YShape).background(colors.surface).border(1.dp, colors.line, YShape).padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(Modifier.weight(1f)) {
                YText("DAÑO", style = Yg.type.small, color = colors.muted)
                YText("${p.damage} ${p.damageType}".trim(), style = Yg.type.label, color = colors.text)
            }
            Column(Modifier.weight(1f)) {
                YText("CRÍTICO", style = Yg.type.small, color = colors.muted)
                YText("$crit ${p.damageType}".trim(), style = Yg.type.label, color = colors.accent)
            }
            if (p.versatile.isNotBlank()) {
                Column(Modifier.weight(1f)) {
                    YText("VERSÁTIL", style = Yg.type.small, color = colors.muted)
                    YText(p.versatile, style = Yg.type.label, color = colors.text)
                }
            }
        }
    }
    if (p.properties.isNotBlank()) {
        YText("Propiedades: ${p.properties}", style = Yg.type.small, color = colors.text)
    }
    if (p.tags.isNotEmpty()) {
        FlowRow { p.tags.forEach { Seal(it, Yg.cat(Category.ITEM)) } }
    }
    if (p.description.isNotBlank()) {
        MarkdownText(p.description)
    }
}

@Composable
private fun OtherPossessionsBox(e: Entry, save: (Entry) -> Unit, modifier: Modifier) {
    val colors = Yg.c
    var editing by remember(e.id) { mutableStateOf(false) }
    val text = e.inventory.otherPossessions
    Column(
        modifier.clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            YText("OTRAS POSESIONES", style = Yg.type.heading, color = colors.muted, modifier = Modifier.weight(1f))
            YButton(if (editing) "Ver" else "Editar", onClick = { editing = !editing })
        }
        if (editing) {
            YTextField(
                text,
                { v -> save(e.copy(inventory = e.inventory.copy(otherPossessions = v))) },
                Modifier.fillMaxWidth(),
                placeholder = "Mochila, antorchas, notas de equipo…\nAdmite **negritas** y viñetas con *.",
                singleLine = false,
            )
        } else if (text.isBlank()) {
            YText("Sin notas de otras posesiones.", style = Yg.type.small, color = colors.muted)
        } else {
            MarkdownText(text)
        }
    }
}
