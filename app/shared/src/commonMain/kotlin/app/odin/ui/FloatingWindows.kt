@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.combat.CombatStatus
import app.odin.core.combat.statsOf
import app.odin.core.effectiveHp
import app.odin.ui.kit.*

/** Marco de las ventanas sueltas del DM: el tema de la campaña y la casilla para dejarlas encima de lo demás. */
@Composable
private fun FloatingFrame(state: AppState, content: @Composable ColumnScope.() -> Unit) = YgTheme(state.settings, state.campaign?.theme) {
    Column(
        Modifier.fillMaxSize().background(Yg.c.bg).verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        YCheckbox(checked = state.floatOnTop, onChange = { state.floatOnTop = it }, label = "Siempre encima")
        content()
    }
}

/** Los dados en su propia ventana. */
@Composable
fun DiceWindow(state: AppState) = FloatingFrame(state) { DiceQuickPanel(state, ownWindow = true) }

/** Turnos y PG del combate abierto, para tenerlos a la vista en otra app. Solo para el DM: enseña los PG. */
@Composable
fun TurnsWindow(state: AppState) = FloatingFrame(state) {
    val c = state.campaign ?: return@FloatingFrame
    val ui = state.combatUi
    val cb = ui.current(c)?.takeIf { it.status != CombatStatus.FINISHED }
        ?: return@FloatingFrame YText("No hay combate en curso.", style = Yg.type.heading)
    YText(if (cb.round > 0) "RONDA ${cb.round}" + (if (cb.status == CombatStatus.PAUSED) " · EN PAUSA" else "") else cb.status.label.uppercase(), style = Yg.type.heading, color = Yg.c.accent)
    if (cb.status == CombatStatus.ACTIVE) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        YButton("Siguiente turno", { ui.turn(1) }, kind = YButtonKind.FILLED)
        YButton("Turno anterior", { ui.turn(-1) })
    }
    cb.turns().forEach { turn ->
        val active = turn.first().turnKey == cb.turn
        Column(
            Modifier.fillMaxWidth().background(if (active) Yg.c.accent.copy(alpha = 0.12f) else Yg.c.surface, YShape)
                .border(if (active) 2.dp else 1.dp, if (active) Yg.c.accent else Yg.c.line, YShape).padding(8.dp),
        ) {
            turn.forEach { who ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    YText(who.name, Modifier.weight(1f), style = Yg.type.label, maxLines = 1)
                    if (!who.lair) c.statsOf(who)?.let { YText("${it.effectiveHp()} PG", style = Yg.type.label, color = Yg.c.muted) }
                }
            }
        }
    }
}
