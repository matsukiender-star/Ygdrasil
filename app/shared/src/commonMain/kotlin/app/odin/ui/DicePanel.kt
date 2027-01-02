package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import app.odin.core.Dice
import app.odin.core.DiceFormula
import app.odin.core.DiceRoll
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YCheckbox
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg

/** [ownWindow]: va en la ventana del DM, que la mesa no ve. Controles rápidos de dados (d4–d100), campo de expresión, bandeja animada e historial de la sesión. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiceQuickPanel(state: AppState, showTray: Boolean = true, modifier: Modifier = Modifier, ownWindow: Boolean = false) {
    val colors = Yg.c
    var formula by remember { mutableStateOf("1d20") }
    var invalid by remember { mutableStateOf<String?>(null) }

    val rollExpr = {
        val raw = formula.trim()
        val dm = state.playerFilePath == null && !state.tableView && state.campaign != null
        if (dm && app.odin.core.table.InfiniteDie.wakes(raw)) { formula = "1d20"; state.closeDice(); state.infiniteOpen = true } else {
        val parsed = DiceFormula.parse(raw) ?: DiceFormula.find(raw)
        if (parsed == null) {
            invalid = "\"$raw\" no es una tirada válida (prueba con 2d6+3 o 1d20+5)."
        } else {
            invalid = null
            state.roll(parsed.toString() to raw)
        }
        }
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Dice.QUICK_SIDES.forEach { s ->
                YButton("d$s", {
                    invalid = null
                    state.roll("d$s" to "1d$s")
                })
            }
            if (state.campaign?.infiniteDie == true && state.playerFilePath == null && !state.tableView) YButton("d∞", { state.closeDice(); state.infiniteOpen = true })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            YTextField(
                formula,
                { formula = it; if (invalid != null) invalid = null },
                Modifier.weight(1f).onPreviewKeyEvent { ev ->
                    val enter = ev.type == KeyEventType.KeyDown &&
                        (ev.key == Key.Enter || ev.key == Key.NumPadEnter) && !ev.isShiftPressed
                    if (enter) rollExpr()
                    enter
                },
                placeholder = "2d6+3, 1d20+5…",
            )
            YButton("Tirar", rollExpr, kind = YButtonKind.FILLED)
        }
        if (state.playerFilePath == null) YCheckbox(state.hiddenRolls, { state.hiddenRolls = it }, "Tirar oculto: la mesa no ve el resultado")
        invalid?.let { msg ->
            YText(msg, style = Yg.type.small, color = colors.danger)
        }
        if (showTray && state.rolls.isNotEmpty()) {
            DiceTray(state, Modifier.fillMaxWidth())
        }
        app.odin.ui.tools.DmBar(state)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            YText("HISTORIAL (${state.rollLog.size})", style = Yg.type.label, color = colors.muted)
            if (state.rollLog.isNotEmpty()) {
                YButton("Limpiar", { state.rollLog.clear() })
            }
        }
        if (state.rollLog.isEmpty()) {
            YText("Todavía no hay tiradas en esta sesión.", style = Yg.type.small, color = colors.muted)
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.rollLog.forEach { r -> RollHistoryRow(r, masked = r.hidden && state.tableView && !ownWindow) }
            }
        }
    }
}

@Composable
private fun RollHistoryRow(roll: DiceRoll, masked: Boolean) {
    val colors = Yg.c
    Row(
        Modifier.fillMaxWidth().background(colors.bg, YShape).border(1.dp, colors.line, YShape).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            YText(if (masked) "Tirada oculta" else roll.displayLabel() + if (roll.hidden) " · oculta" else "", style = Yg.type.label, color = colors.text, maxLines = 1)
            if (!masked) YText(roll.detail(), style = Yg.type.small, color = colors.muted)
        }
        YText(if (masked) "?" else "${roll.total}", style = Yg.type.heading, color = colors.accent)
    }
}

/** Ventana de tirar dados: botones d4–d100, fórmula con Enter, bandeja 3D e historial de la sesión. */
@Composable
fun DiceRollerDialog(state: AppState) {
    val close = { state.closeDice() }
    YDialog(
        title = "Tirar dados",
        onDismiss = close,
        actions = {
            if (state.platform.multiWindow) YButton("Sacar a una ventana", onClick = { close(); state.diceWindow = true })
            YButton("Cerrar", onClick = close)
        },
    ) {
        androidx.compose.foundation.layout.Box {
            Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                DiceQuickPanel(state, showTray = true)
            }
            DiceSurprise(state, Modifier.matchParentSize())
        }
    }
}
