@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui.combat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.combat.Health
import app.odin.core.combat.PublicFight
import app.odin.core.combat.publicFight
import app.odin.ui.AppState
import app.odin.ui.kit.*

/** La ventana de los jugadores: nombre de la campaña y la pelea. Nada de aquí se puede tocar. */
@Composable
fun PlayersWindow(state: AppState) {
    val c = state.campaign ?: return
    YgTheme(state.settings, c.theme) {
        Column(Modifier.fillMaxSize().background(Yg.c.bg).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            YText(c.name, style = Yg.type.label, color = Yg.c.muted, maxLines = 1)
            val image = state.combatUi.shownImage?.let(state::pageImage)
            val fight = c.publicFight()
            if (image != null) androidx.compose.foundation.Image(image, "Imagen para los jugadores", Modifier.fillMaxSize())
            else if (fight != null) PlayersFight(fight) else YText("No hay combate en curso.", style = Yg.type.title)
        }
    }
}

/** Orden de turnos y cómo se ve cada quien. Los PG no salen. */
@Composable
fun PlayersFight(fight: PublicFight) {
    val colors = Yg.c
    val list = rememberLazyListState()
    val now = fight.turns.indexOfFirst { it.active }
    LaunchedEffect(now) { if (now >= 0) list.animateScrollToItem((now - 1).coerceAtLeast(0)) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        YText("RONDA ${fight.round}" + if (fight.paused) " · EN PAUSA" else "", style = Yg.type.title, color = colors.accent)
        LazyColumn(Modifier.fillMaxWidth(), list, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(fight.turns, key = { it.key }) { turn ->
                Column(
                    Modifier.fillMaxWidth().background(if (turn.active) colors.accent.copy(alpha = 0.12f) else colors.surface, YShape)
                        .border(if (turn.active) 2.dp else 1.dp, if (turn.active) colors.accent else colors.line, YShape).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (turn.active) YText("EN TURNO", style = Yg.type.small, color = colors.accent)
                    turn.fighters.forEach { who ->
                        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                            YText(who.name, style = Yg.type.title, color = if (who.health == Health.DOWN) colors.muted else colors.text)
                            who.health?.let { YText(it.label, style = Yg.type.heading, color = if (it == Health.HEALTHY) colors.muted else colors.danger) }
                            if (who.conditions.isNotEmpty()) YText(who.conditions.joinToString(" · "), style = Yg.type.body)
                        }
                    }
                }
            }
        }
    }
}
