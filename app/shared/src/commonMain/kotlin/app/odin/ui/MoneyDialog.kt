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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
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
import app.odin.core.Entry
import app.odin.core.InventoryOps
import app.odin.core.MoneyEntry
import app.odin.core.history
import app.odin.core.nowMillis
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YDivider
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg

private const val MAX_MONEY_INPUT = 9_999_999
private const val HISTORY_PREVIEW = 20
private val MONTHS = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")

/** Calculadora de dinero de una moneda: gastar, recibir, fijar cantidad exacta e historial de movimientos. */
@Composable
fun MoneyDialog(state: AppState, e: Entry, currency: String, onDismiss: () -> Unit) {
    val colors = Yg.c
    val current = e.inventory.money[currency] ?: 0
    var spend by remember(e.id, currency) { mutableStateOf(0) }
    var receive by remember(e.id, currency) { mutableStateOf(0) }
    var note by remember(e.id, currency) { mutableStateOf("") }
    var showExact by remember(e.id, currency) { mutableStateOf(false) }
    var exactAmount by remember(e.id, currency, current) { mutableStateOf(current) }
    var showAllHistory by remember(e.id, currency) { mutableStateOf(false) }

    val delta = receive - spend
    val preview = current + delta
    val allHistory = e.inventory.history(currency)
    val shownHistory = if (showAllHistory) allHistory else allHistory.take(HISTORY_PREVIEW)

    YDialog(
        title = "$currency de ${e.name}",
        onDismiss = onDismiss,
        actions = {
            YButton("Cerrar", onClick = onDismiss)
            YButton(
                "Guardar",
                onClick = {
                    val before = state.campaign
                    state.update { InventoryOps.moveMoney(it, e.id, currency, delta, note, nowMillis()) }
                    if (state.campaign !== before) onDismiss()
                },
                kind = YButtonKind.FILLED,
                enabled = delta != 0,
            )
        },
    ) {
        Column(
            Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            YText("ACTUAL", style = Yg.type.small, color = colors.muted)
            YText("$current $currency", style = Yg.type.title, color = colors.text)
            if (delta != 0) {
                val sign = if (delta > 0) "+$delta" else "−${-delta}"
                YText(
                    "Quedará en $preview $currency ($sign)",
                    style = Yg.type.small,
                    color = if (preview < 0) colors.danger else colors.muted,
                )
            }
        }

        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AmountBox(
                label = "Gastar",
                value = spend,
                accent = colors.danger,
                onChange = { spend = it.coerceIn(0, MAX_MONEY_INPUT) },
            )
            AmountBox(
                label = "Recibir",
                value = receive,
                accent = colors.accent,
                onChange = { receive = it.coerceIn(0, MAX_MONEY_INPUT) },
            )
        }

        YTextField(
            note,
            { note = it },
            Modifier.fillMaxWidth(),
            label = "Concepto (opcional)",
            placeholder = "Posada, pociones, botín…",
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.clip(YShape).clickable { showExact = !showExact }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                YIcon(
                    if (showExact) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    null,
                    tint = colors.muted,
                    size = 18.dp,
                )
                YText("Fijar cantidad", style = Yg.type.label, color = colors.muted)
            }
            if (showExact) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.Bottom,
                ) {
                    NumberBox(
                        label = "Cantidad exacta",
                        value = exactAmount,
                        modifier = Modifier.width(120.dp),
                        maxDigits = 7,
                    ) { exactAmount = it.coerceIn(0, MAX_MONEY_INPUT) }
                    YButton(
                        "Fijar",
                        onClick = {
                            val before = state.campaign
                            state.update { InventoryOps.setMoneyExact(it, e.id, currency, exactAmount, nowMillis()) }
                            if (state.campaign !== before) onDismiss()
                        },
                        enabled = exactAmount != current,
                    )
                }
            }
        }

        YDivider()
        YText("REGISTRO", style = Yg.type.heading, color = colors.muted)
        if (allHistory.isEmpty()) {
            YText("Sin movimientos todavía.", style = Yg.type.small, color = colors.muted)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                shownHistory.forEach { entry ->
                    HistoryRow(entry)
                }
            }
            if (!showAllHistory && allHistory.size > HISTORY_PREVIEW) {
                YButton("Ver todo (${allHistory.size})", onClick = { showAllHistory = true })
            }
        }
    }
}

@Composable
private fun AmountBox(label: String, value: Int, accent: Color, onChange: (Int) -> Unit) {
    val colors = Yg.c
    Column(
        Modifier.clip(YShape).background(colors.bg).border(1.dp, accent, YShape).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        YText(label.uppercase(), style = Yg.type.heading, color = accent)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            YButton("−", onClick = { onChange((value - 1).coerceAtLeast(0)) }, enabled = value > 0)
            NumberBox(label = null, value = value, modifier = Modifier.width(84.dp), maxDigits = 7, onChange = onChange)
            YButton("+", onClick = { onChange((value + 1).coerceAtMost(MAX_MONEY_INPUT)) })
        }
    }
}

@Composable
private fun HistoryRow(entry: MoneyEntry) {
    val colors = Yg.c
    val positive = entry.delta > 0
    val deltaText = if (positive) "+${entry.delta}" else "−${-entry.delta}"
    val meta = listOfNotNull(
        shortDate(entry.at).takeIf { it.isNotEmpty() },
        entry.session?.let { "Sesión $it" },
    ).joinToString(" · ")

    Column(
        Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            YText(deltaText, style = Yg.type.label, color = if (positive) colors.accent else colors.danger)
            if (entry.note.isNotBlank()) {
                YText(entry.note, style = Yg.type.small, color = colors.text, modifier = Modifier.weight(1f))
            } else {
                YText("Sin concepto", style = Yg.type.small, color = colors.muted, modifier = Modifier.weight(1f))
            }
            if (meta.isNotEmpty()) {
                YText(meta, style = Yg.type.small, color = colors.muted, maxLines = 1)
            }
        }
    }
}

/** Fecha corta (p. ej. "26 nov") desde milisegundos Unix en UTC, sin dependencias de plataforma. */
internal fun shortDate(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    val z = epochMillis.floorDiv(86_400_000L) + 719_468L
    val era = (if (z >= 0) z else z - 146_096L) / 146_097L
    val doe = z - era * 146_097L
    val yoe = (doe - doe / 1460L + doe / 36_524L - doe / 146_096L) / 365L
    val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
    val mp = (5L * doy + 2L) / 153L
    val day = (doy - (153L * mp + 2L) / 5L + 1L).toInt()
    val month = (mp + if (mp < 10L) 3L else -9L).toInt()
    return "$day ${MONTHS[(month - 1).coerceIn(0, 11)]}"
}
