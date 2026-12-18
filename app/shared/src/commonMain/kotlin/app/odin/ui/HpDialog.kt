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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.odin.core.StatBlock
import app.odin.core.applyDamage
import app.odin.core.applyHeal
import app.odin.core.effectiveHp
import app.odin.core.standardConditions
import app.odin.core.toggleCondition
import app.odin.core.withTempHp
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YDivider
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg

/** Botón compacto de PG (actuales / máximo, temporales y conteo de estados) que abre [HpDialog]. */
@Composable
internal fun HpChipButton(stats: StatBlock, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = Yg.c
    val cur = stats.effectiveHp()
    val max = stats.hitPoints.coerceAtLeast(1)
    val low = cur <= max / 4
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        YText(termShort("hp"), style = Yg.type.small, color = colors.muted)
        Row(
            Modifier.widthIn(min = 104.dp).clip(YShape).background(colors.bg)
                .border(1.dp, if (low) colors.danger else colors.line, YShape)
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            YText("$cur / ${stats.hitPoints}", style = Yg.type.label, color = if (low) colors.danger else colors.text, maxLines = 1)
            if (stats.tempHp > 0) {
                YText("+${stats.tempHp}", style = Yg.type.small, color = colors.accent, maxLines = 1)
            }
            if (stats.conditions.isNotEmpty()) {
                YText("· ${stats.conditions.size} est.", style = Yg.type.small, color = colors.danger, maxLines = 1)
            }
        }
    }
}

/** Ventana de PG al estilo Nivel 20: daño, curación, PG temporales, actuales/máximo, estados y notas. */
@Composable
internal fun HpDialog(
    entryName: String,
    stats: StatBlock,
    onSave: (StatBlock) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = Yg.c
    var draft by remember(stats) { mutableStateOf(stats) }
    var amountText by remember { mutableStateOf("") }
    val cur = draft.effectiveHp()
    val max = draft.hitPoints.coerceAtLeast(1)
    val ratio = (cur.toFloat() / max.toFloat()).coerceIn(0f, 1f)
    val amount = amountText.trim().toIntOrNull() ?: 0

    YDialog(
        title = "${term("hp")} · $entryName",
        onDismiss = onDismiss,
        actions = {
            YButton("Cancelar", onDismiss)
            YButton("Guardar", onClick = { onSave(draft); onDismiss() }, kind = YButtonKind.FILLED)
        },
    ) {
        // Resumen y barra de vida
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            YText(
                "$cur / ${draft.hitPoints} ${termShort("hp")}" + if (draft.tempHp > 0) " (+${draft.tempHp} ${termShort("hp_temp")})" else "",
                style = Yg.type.title,
                color = if (ratio <= 0.25f) colors.danger else colors.text,
            )
            YButton("Curar al máximo", { draft = draft.copy(currentHp = draft.hitPoints) })
        }
        Box(Modifier.fillMaxWidth().height(10.dp).clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape)) {
            if (ratio > 0f) {
                Box(
                    Modifier.fillMaxWidth(ratio).height(10.dp)
                        .background(if (ratio <= 0.25f) colors.danger else colors.accent),
                )
            }
        }

        // Aplicar daño, curación o PG temporales
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.Bottom,
        ) {
            YTextField(
                amountText,
                { v -> amountText = v.filter { it.isDigit() }.take(4) },
                Modifier.width(110.dp),
                label = "Cantidad",
                placeholder = "p. ej. 8",
            )
            YButton("Daño", onClick = {
                if (amount > 0) {
                    draft = draft.applyDamage(amount)
                    amountText = ""
                }
            }, kind = YButtonKind.DANGER, enabled = amount > 0)
            YButton("Curación", onClick = {
                if (amount > 0) {
                    draft = draft.applyHeal(amount)
                    amountText = ""
                }
            }, kind = YButtonKind.FILLED, enabled = amount > 0)
            YButton(termShort("hp_temp"), onClick = {
                if (amount >= 0) {
                    draft = draft.withTempHp(amount)
                    amountText = ""
                }
            }, enabled = amountText.isNotBlank())
        }

        // Edición directa de actuales, máximo y temporales
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberBox("Actuales", cur, Modifier.width(96.dp)) { v ->
                draft = draft.copy(currentHp = v.coerceIn(0, draft.hitPoints.coerceAtLeast(0)))
            }
            NumberBox("Máximo", draft.hitPoints, Modifier.width(96.dp)) { v ->
                val newMax = v.coerceIn(0, 9999)
                val nextCur = draft.currentHp?.coerceIn(0, newMax)
                draft = draft.copy(hitPoints = newMax, currentHp = nextCur)
            }
            NumberBox("Temporales", draft.tempHp, Modifier.width(104.dp)) { v ->
                draft = draft.withTempHp(v.coerceIn(0, 9999))
            }
        }

        YDivider()
        YText("ESTADOS (${draft.conditions.size})", style = Yg.type.small, color = colors.muted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            standardConditions.forEach { cond ->
                val active = cond in draft.conditions
                Seal(cond, if (active) colors.danger else colors.muted, selected = active) {
                    draft = draft.toggleCondition(cond)
                }
            }
        }

        YDivider()
        YTextField(
            draft.hpNotes,
            { draft = draft.copy(hpNotes = it) },
            Modifier.fillMaxWidth(),
            label = "Notas de combate / estados",
            placeholder = "Concentración, resistencias, heridas…",
            singleLine = false,
        )
    }
}
