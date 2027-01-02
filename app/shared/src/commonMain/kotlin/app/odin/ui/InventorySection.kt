@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.InventoryItem
import app.odin.core.InventoryOps
import app.odin.core.Rarity
import app.odin.core.label
import app.odin.core.moneyRows
import app.odin.core.newId
import app.odin.core.nowMillis
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YMenu
import app.odin.ui.kit.YMenuItem
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.YTooltip
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat

/** Inventario de PJ, NPC o criatura: monedas de la campaña y renglones de objetos (enlazables a fichas de Objeto). */
@Composable
fun InventorySection(
    state: AppState,
    c: Campaign,
    e: Entry,
    rowActions: @Composable (InventoryItem) -> Unit = { item ->
        ItemDragHandle(state, e.id, item.id, item.label(c))
        YTooltip("Pasar este objeto a otra ficha") {
            YButton("Dar a…", onClick = { state.giveDraft = GiveDraft(e.id, item.id, null) })
        }
    },
) {
    val colors = Yg.c
    var focusItemId by remember(e.id) { mutableStateOf<String?>(null) }
    var editingCurrencies by remember(e.id) { mutableStateOf(false) }
    var moneyDialogCurrency by remember(e.id) { mutableStateOf<String?>(null) }
    var pastingList by remember(e.id) { mutableStateOf(false) }
    var shopping by remember(e.id) { mutableStateOf(false) }
    var trading by remember(e.id) { mutableStateOf(false) }
    var showHelp by remember(e.id) { mutableStateOf(false) }
    val inv = e.inventory

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.weight(1f)) { SectionTitle("Inventario") }
        if (e.category == Category.SHOP) YButton("Comprar o vender", { shopping = true }, icon = Icons.Outlined.Storefront)
        YButton("Intercambiar", onClick = { trading = true }, icon = Icons.Outlined.SwapHoriz)
        YIconButton(Icons.AutoMirrored.Outlined.HelpOutline, "Ayuda del inventario", onClick = { showHelp = true })
    }
    if (showHelp) InventoryHelpDialog(onDismiss = { showHelp = false })
    if (shopping) ShopDialog(state, c, e) { shopping = false }
    if (trading) TradeDialog(state, c, initialLeftId = e.id, onDismiss = { trading = false })
    MoneyRow(
        rows = inv.moneyRows(c),
        onOpenCurrency = { moneyDialogCurrency = it },
        onEditCurrencies = { editingCurrencies = true },
    )
    moneyDialogCurrency?.let { currency ->
        MoneyDialog(state, e, currency, onDismiss = { moneyDialogCurrency = null })
    }
    if (editingCurrencies) {
        CurrencyDialog(state, c, onDismiss = { editingCurrencies = false })
    }

    if (inv.items.isEmpty()) {
        YText("Sin objetos todavía.", style = Yg.type.small, color = colors.muted)
    } else {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            YText("OBJETO", style = Yg.type.small, color = colors.muted, modifier = Modifier.weight(1f))
            YText("CANT.", style = Yg.type.small, color = colors.muted)
            YText("· NOTA ABAJO", style = Yg.type.small, color = colors.muted)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            inv.items.forEach { item ->
                key(item.id) {
                    InventoryItemRow(
                        state = state,
                        c = c,
                        owner = e,
                        item = item,
                        requestFocus = focusItemId == item.id,
                        onFocused = { if (focusItemId == item.id) focusItemId = null },
                        rowActions = rowActions,
                    )
                }
            }
        }
    }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        YButton(
            "Objeto",
            onClick = {
                val id = newId("inv")
                focusItemId = id
                state.update { InventoryOps.addItem(it, e.id, InventoryItem(id, "", 1), nowMillis()) }
            },
            icon = Icons.Outlined.Add,
        )
        YButton(
            "Pegar lista",
            onClick = { pastingList = true },
            icon = Icons.Outlined.ContentPaste,
        )
    }
    if (pastingList) {
        PasteListDialog(state, e.id, onDismiss = { pastingList = false })
    }
}

@Composable
internal fun MoneyRow(
    rows: List<Pair<String, Int>>,
    onOpenCurrency: (String) -> Unit,
    onEditCurrencies: () -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.Bottom,
    ) {
        rows.forEach { (currency, amount) ->
            MoneyTile(currency, amount) { onOpenCurrency(currency) }
        }
        YButton("Monedas…", onClick = onEditCurrencies)
    }
}

@Composable
private fun MoneyTile(currency: String, amount: Int, onClick: () -> Unit) {
    val colors = Yg.c
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    YTooltip("Abrir calculadora de $currency") {
        Column(
            Modifier.widthIn(min = 82.dp).clip(YShape)
                .background(if (hovered) colors.line else colors.bg)
                .border(1.dp, if (hovered) colors.accent else colors.line, YShape)
                .hoverable(src)
                .clickable(src, null, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = "$currency: $amount" }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            YText(currency, style = Yg.type.small, color = colors.muted, maxLines = 1)
            YText(amount.toString(), style = Yg.type.heading, color = colors.text, maxLines = 1)
        }
    }
}

@Composable
private fun InventoryItemRow(
    state: AppState,
    c: Campaign,
    owner: Entry,
    item: InventoryItem,
    requestFocus: Boolean,
    onFocused: () -> Unit,
    rowActions: @Composable (InventoryItem) -> Unit,
) {
    val colors = Yg.c
    var linkMenu by remember { mutableStateOf(false) }
    var pickingLink by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    val nameFocus = remember { FocusRequester() }
    val linked = item.itemEntryId != null
    val objectEntries = remember(c.entries) {
        c.entries.filter { it.category == Category.ITEM }.sortedBy { it.name.lowercase() }
    }

    LaunchedEffect(requestFocus) {
        if (requestFocus && !linked) {
            runCatching { nameFocus.requestFocus() }
            onFocused()
        }
    }

    Column(
        Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            rowActions(item)
            val linkedId = item.itemEntryId
            if (linkedId != null) {
                val rarity = c.entries.firstOrNull { it.id == linkedId }?.item?.rarity?.takeIf { it != Rarity.COMMON }
                val sealLabel = if (rarity != null) "${item.label(c)} · ${rarity.label}" else item.label(c)
                Box(Modifier.weight(1f).widthIn(min = 140.dp)) {
                    Seal(sealLabel, Yg.cat(Category.ITEM)) {
                        state.openEntryId = linkedId
                    }
                }
            } else {
                YTextField(
                    item.name,
                    { v ->
                        state.update("inv:${owner.id}:${item.id}") {
                            InventoryOps.updateItem(it, owner.id, item.copy(name = v), nowMillis())
                        }
                    },
                    Modifier.weight(1f).widthIn(min = 140.dp).focusRequester(nameFocus),
                    placeholder = "Nombre del objeto",
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                YText("×", style = Yg.type.label, color = colors.muted)
                NumberBox(
                    label = null,
                    value = item.quantity,
                    modifier = Modifier.width(58.dp),
                    maxDigits = 4,
                    placeholder = "1",
                ) { q ->
                    state.update("inv:${owner.id}:${item.id}") {
                        InventoryOps.updateItem(it, owner.id, item.copy(quantity = q), nowMillis())
                    }
                }
            }
            Box {
                YIconButton(
                    Icons.Outlined.Link,
                    if (linked) "Ver ficha o quitar enlace" else "Enlazar a una ficha de Objeto",
                    onClick = { linkMenu = true },
                )
                YMenu(linkMenu, { linkMenu = false }) {
                    if (!linked) {
                        YMenuItem(
                            "Crear ficha de objeto",
                            onClick = {
                                linkMenu = false
                                var createdId: String? = null
                                state.update { camp ->
                                    val (next, id) = InventoryOps.createItemEntry(camp, owner.id, item.id, nowMillis())
                                    createdId = id
                                    next
                                }
                                createdId?.let { state.openEntryId = it }
                            },
                            icon = Icons.AutoMirrored.Outlined.NoteAdd,
                        )
                    }
                    YMenuItem(
                        "Enlazar a…",
                        onClick = {
                            linkMenu = false
                            if (objectEntries.isEmpty()) {
                                state.notify("No hay fichas de Objeto todavía")
                            } else {
                                pickingLink = true
                            }
                        },
                        icon = Icons.Outlined.Link,
                    )
                    if (linked) {
                        YMenuItem(
                            "Quitar enlace",
                            onClick = {
                                linkMenu = false
                                state.update { camp ->
                                    InventoryOps.updateItem(
                                        camp,
                                        owner.id,
                                        item.copy(name = item.label(camp), itemEntryId = null),
                                        nowMillis(),
                                    )
                                }
                            },
                            icon = Icons.Outlined.LinkOff,
                        )
                    }
                }
            }
            YIconButton(Icons.Outlined.Close, "Eliminar objeto", onClick = { confirmRemove = true })
            if (confirmRemove) ConfirmDeleteDialog(state, "Eliminar objeto", "\"${item.name}\"", {
                state.update { InventoryOps.removeItem(it, owner.id, item.id, nowMillis()) }
            }, { confirmRemove = false })
        }
        if (pickingLink) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                YPicker(
                    label = "Enlazar a ficha de Objeto",
                    current = c.entries.firstOrNull { it.id == item.itemEntryId }?.name ?: "Elegir objeto…",
                    options = objectEntries,
                    optionLabel = { it.name },
                    onPick = { picked ->
                        pickingLink = false
                        state.update { camp ->
                            InventoryOps.updateItem(
                                camp,
                                owner.id,
                                item.copy(name = picked.name, itemEntryId = picked.id),
                                nowMillis(),
                            )
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                YIconButton(Icons.Outlined.Close, "Cancelar enlace", onClick = { pickingLink = false })
            }
        }
        YTextField(
            item.note,
            { v ->
                state.update("inv:${owner.id}:${item.id}") {
                    InventoryOps.updateItem(it, owner.id, item.copy(note = v), nowMillis())
                }
            },
            Modifier.fillMaxWidth(),
            placeholder = "Nota (opcional)…",
        )
    }
}

/** En fichas de Objeto: muestra qué PJ, NPC o criaturas llevan este objeto en su inventario. */
@Composable
fun HoldersSection(state: AppState, c: Campaign, item: Entry) {
    SectionTitle("Lo tienen")
    val holders = InventoryOps.holdersOf(c, item.id).filter { it.second.quantity > 0 }
    if (holders.isEmpty()) {
        YText("Nadie lo tiene.", style = Yg.type.small, color = Yg.c.muted)
    } else {
        FlowRow {
            holders.forEach { (owner, row) ->
                Seal("${owner.name} ×${row.quantity}", Yg.cat(owner.category)) {
                    state.openEntryId = owner.id
                }
            }
        }
    }
}

/** Explicación corta de cada control del inventario, abierta desde el botón ?. */
@Composable
internal fun InventoryHelpDialog(onDismiss: () -> Unit) {
    val colors = Yg.c
    val items = listOf(
        "Asa (⋮⋮)" to "Arrastra un objeto y suéltalo sobre otra tarjeta de la lista para pasarlo.",
        "Dar a…" to "Elige a qué ficha y cuántas unidades pasar sin arrastrar.",
        "Cantidad (×N)" to "Cuántas unidades lleva. Al pasar más de 1 la app pregunta cuántas.",
        "Enlazar" to "Conecta el renglón a una ficha de Objeto para ver su detalle y quién lo tiene.",
        "Nota" to "Apunte rápido del renglón (estado, cargas, dónde está guardado).",
        "Pegar lista" to "Pega varios objetos separados por comas o saltos de línea de una sola vez.",
        "Monedas" to "Toca una moneda para gastar, recibir o ver el registro; \"Monedas…\" cambia las de la campaña.",
    )
    YDialog(
        title = "Ayuda del inventario",
        onDismiss = onDismiss,
        actions = { YButton("Entendido", onClick = onDismiss) },
    ) {
        items.forEach { (title, desc) ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                YText(title, style = Yg.type.label, color = colors.text)
                YText(desc, style = Yg.type.small, color = colors.muted)
            }
        }
    }
}
