@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import app.odin.core.InventoryOps
import app.odin.core.TradeOffer
import app.odin.core.label
import app.odin.core.moneyRows
import app.odin.core.nowMillis
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YDivider
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg

/** Ventana de intercambio estilo Pokémon: dos fichas lado a lado ponen objetos y dinero y se cambian en un solo paso. */
@Composable
internal fun TradeDialog(
    state: AppState,
    c: Campaign,
    initialLeftId: String,
    onDismiss: () -> Unit,
) {
    val colors = Yg.c
    val candidates = remember(c.entries) {
        c.entries.filter { !it.archived && (it.category.hasInventory || (it.category == Category.PLACE && it.inventory.items.isNotEmpty())) }
            .sortedBy { it.name.lowercase() }
    }
    var leftId by remember(initialLeftId) { mutableStateOf(initialLeftId) }
    var rightId by remember(initialLeftId, candidates) {
        mutableStateOf(candidates.firstOrNull { it.id != initialLeftId }?.id)
    }
    val leftItems = remember(leftId) { mutableStateMapOf<String, Int>() }
    val leftMoney = remember(leftId) { mutableStateMapOf<String, Int>() }
    val rightItems = remember(rightId) { mutableStateMapOf<String, Int>() }
    val rightMoney = remember(rightId) { mutableStateMapOf<String, Int>() }

    val left = c.entries.firstOrNull { it.id == leftId }
    val right = c.entries.firstOrNull { it.id == rightId }
    val offerLeft = TradeOffer(leftItems.toMap(), leftMoney.toMap())
    val offerRight = TradeOffer(rightItems.toMap(), rightMoney.toMap())
    val canConfirm = left != null && right != null && left.id != right.id && (!offerLeft.isEmpty() || !offerRight.isEmpty())

    YDialog(
        title = "Intercambio",
        onDismiss = onDismiss,
        actions = {
            YButton("Cancelar", onDismiss)
            YButton(
                "Confirmar intercambio",
                onClick = {
                    val a = left ?: return@YButton
                    val b = right ?: return@YButton
                    val before = state.campaign
                    state.update { InventoryOps.trade(it, a.id, b.id, offerLeft, offerRight, nowMillis()) }
                    // Si el cambio falló, update ya avisó el motivo.
                    if (state.campaign !== before) state.notify("Intercambio realizado entre ${a.name} y ${b.name}")
                    onDismiss()
                },
                kind = YButtonKind.FILLED,
                enabled = canConfirm,
            )
        },
    ) {
        if (candidates.size < 2) {
            YText("Necesitas al menos dos fichas con inventario para intercambiar.", color = colors.muted)
            return@YDialog
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TradeSideColumn(
                title = "Lado A",
                c = c,
                selected = left,
                options = candidates.filter { it.id != rightId },
                onPick = { leftId = it.id; leftItems.clear(); leftMoney.clear() },
                itemOffer = leftItems,
                moneyOffer = leftMoney,
                modifier = Modifier.weight(1f),
            )
            TradeSideColumn(
                title = "Lado B",
                c = c,
                selected = right,
                options = candidates.filter { it.id != leftId },
                onPick = { rightId = it.id; rightItems.clear(); rightMoney.clear() },
                itemOffer = rightItems,
                moneyOffer = rightMoney,
                modifier = Modifier.weight(1f),
            )
        }
        YDivider()
        val summaryA = formatOfferSummary(c, left, offerLeft)
        val summaryB = formatOfferSummary(c, right, offerRight)
        YText(
            "${left?.name ?: "A"} entrega: $summaryA\n${right?.name ?: "B"} entrega: $summaryB",
            style = Yg.type.small,
            color = colors.muted,
        )
    }
}

@Composable
private fun TradeSideColumn(
    title: String,
    c: Campaign,
    selected: Entry?,
    options: List<Entry>,
    onPick: (Entry) -> Unit,
    itemOffer: MutableMap<String, Int>,
    moneyOffer: MutableMap<String, Int>,
    modifier: Modifier,
) {
    val colors = Yg.c
    Column(
        modifier.clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        YPicker(title, selected?.name ?: "Elegir…", options, { it.name }, onPick = onPick)
        if (selected == null) return@Column
        YText("DINERO", style = Yg.type.small, color = colors.muted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            selected.inventory.moneyRows(c).forEach { (cur, have) ->
                val offered = moneyOffer[cur] ?: 0
                YTextField(
                    value = if (offered == 0) "" else "$offered",
                    onChange = { raw ->
                        val v = raw.filter { it.isDigit() }.toIntOrNull()?.coerceIn(0, have) ?: 0
                        if (v == 0) moneyOffer.remove(cur) else moneyOffer[cur] = v
                    },
                    modifier = Modifier.width(104.dp),
                    label = "$cur ($have)",
                    placeholder = "0",
                )
            }
        }
        YText("OBJETOS", style = Yg.type.small, color = colors.muted)
        if (selected.inventory.items.isEmpty()) {
            YText("Sin objetos.", style = Yg.type.small, color = colors.muted)
        } else {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                selected.inventory.items.forEach { row ->
                    val qty = itemOffer[row.id] ?: 0
                    Row(
                        Modifier.fillMaxWidth().clip(YShape)
                            .background(if (qty > 0) colors.accent.copy(alpha = 0.14f) else colors.surface)
                            .border(1.dp, if (qty > 0) colors.accent else colors.line, YShape)
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        YText("${row.label(c)} (${row.quantity})", style = Yg.type.small, maxLines = 1, modifier = Modifier.weight(1f))
                        YText(
                            "−",
                            style = Yg.type.label,
                            color = colors.danger,
                            modifier = Modifier.clickable {
                                val next = (qty - 1).coerceAtLeast(0)
                                if (next == 0) itemOffer.remove(row.id) else itemOffer[row.id] = next
                            }.padding(horizontal = 4.dp),
                        )
                        YText("$qty", style = Yg.type.small, color = if (qty > 0) colors.accent else colors.muted)
                        YText(
                            "+",
                            style = Yg.type.label,
                            color = colors.accent,
                            modifier = Modifier.clickable {
                                itemOffer[row.id] = (qty + 1).coerceAtMost(row.quantity)
                            }.padding(horizontal = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun formatOfferSummary(c: Campaign, owner: Entry?, offer: TradeOffer): String {
    if (owner == null || offer.isEmpty()) return "nada"
    val parts = buildList {
        offer.money.forEach { (cur, amt) -> if (amt > 0) add("$amt $cur") }
        offer.items.forEach { (id, qty) ->
            if (qty > 0) {
                val label = owner.inventory.items.firstOrNull { it.id == id }?.label(c) ?: "Objeto"
                add(if (qty > 1) "$label ×$qty" else label)
            }
        }
    }
    return parts.joinToString(", ").ifBlank { "nada" }
}
