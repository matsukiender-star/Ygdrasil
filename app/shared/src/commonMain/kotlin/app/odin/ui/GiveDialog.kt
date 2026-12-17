package app.odin.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.label
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

/** Ventana para elegir a quién y cuántos objetos pasar de una ficha a otra. */
@Composable
fun GiveDialog(state: AppState, c: Campaign, draft: GiveDraft) {
    val from = c.entries.firstOrNull { it.id == draft.fromId }
    val row = from?.inventory?.items?.firstOrNull { it.id == draft.itemId }
    if (from == null || row == null) {
        LaunchedEffect(draft) { state.giveDraft = null }
        return
    }
    val max = row.quantity.coerceAtLeast(1)
    val itemLabel = row.label(c).ifBlank { "objeto" }
    val recipients = remember(c.entries, draft.fromId) {
        c.entries
            .filter { it.category.hasInventory && it.id != draft.fromId && !it.archived }
            .sortedBy { it.name.lowercase() }
    }
    var targetId by remember(draft) { mutableStateOf(draft.toId) }
    var quantity by remember(draft) { mutableStateOf(max) }
    val colors = Yg.c
    val selectedTarget = recipients.firstOrNull { it.id == targetId }
        ?: c.entries.firstOrNull { it.id == targetId }

    YDialog(
        title = "Dar $itemLabel",
        onDismiss = { state.giveDraft = null },
        actions = {
            YButton("Cancelar", onClick = { state.giveDraft = null })
            YButton(
                "Dar",
                onClick = {
                    val dest = targetId ?: return@YButton
                    state.giveItem(draft.fromId, draft.itemId, dest, quantity.coerceIn(1, max))
                    state.giveDraft = null
                },
                kind = YButtonKind.FILLED,
                enabled = targetId != null,
            )
        },
    ) {
        if (draft.toId == null) {
            if (recipients.isEmpty()) {
                YText("No hay otra ficha con inventario en la campaña.", color = colors.muted)
            } else {
                YPicker(
                    label = "Para",
                    current = selectedTarget?.name ?: "Elegir ficha…",
                    options = recipients,
                    optionLabel = { "${it.name} (${it.category.singular})" },
                    onPick = { targetId = it.id },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            YText("Para: ${selectedTarget?.name ?: ""}", style = Yg.type.label)
        }

        YText("Cantidad", style = Yg.type.small, color = colors.muted)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            YButton("−", onClick = { quantity = (quantity - 1).coerceAtLeast(1) }, enabled = quantity > 1)
            NumberBox(
                label = null,
                value = quantity,
                modifier = Modifier.width(74.dp),
                maxDigits = 4,
            ) { v ->
                quantity = v.coerceIn(1, max)
            }
            YButton("+", onClick = { quantity = (quantity + 1).coerceAtMost(max) }, enabled = quantity < max)
            YText("de $max", style = Yg.type.small, color = colors.muted)
        }
    }
}
