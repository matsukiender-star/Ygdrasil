package app.odin.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.campaignHealth
import app.odin.core.repairBrokenMentions
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YDivider
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

/** Cuántos renglones se enseñan por grupo antes de "y N más". */
private const val HEALTH_ROWS = 6

/** Salud de la campaña en su ficha: fichas sueltas, `@` rotos y referencias a fichas borradas, cada una con "Abrir". */
@Composable
fun CampaignHealthSection(state: AppState, campaign: Campaign) {
    val report = remember(campaign.entries, campaign.relations, campaign.board, campaign.manualBoard) { campaignHealth(campaign) }
    val colors = Yg.c
    YDivider()
    YText("SALUD DE LA CAMPAÑA", style = Yg.type.small, color = colors.muted)
    if (report.isHealthy) {
        YText("Todo en orden: ninguna ficha suelta ni menciones rotas.", style = Yg.type.small, color = colors.muted)
        return
    }
    fun open(id: String) {
        state.campaignInfoOpen = false
        state.openEntryId = id
    }
    HealthGroup("Fichas sueltas (sin lugar, facción ni relaciones)", report.orphans.map { it.id to it.name }, ::open)
    HealthGroup("Menciones a fichas que no existen", report.brokenMentions.map { it.entryId to "${it.entryName}: @${it.missingName}" }, ::open)
    val repairable = remember(campaign.entries) { repairBrokenMentions(campaign).second }
    if (repairable > 0) {
        YButton("Reparar enlaces ($repairable)", { state.update { repairBrokenMentions(it).first }; state.notify("$repairable enlaces reparados") })
        YText("Cambia el id roto por el de la única ficha que tiene ese nombre.", style = Yg.type.small, color = colors.muted)
    }
    HealthGroup("Apuntan a una ficha borrada", report.brokenRefs.map { it.entryId to "${it.entryName} (${it.field.label})" }, ::open)
}

@Composable
private fun HealthGroup(title: String, rows: List<Pair<String, String>>, onOpen: (String) -> Unit) {
    if (rows.isEmpty()) return
    val colors = Yg.c
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        YText("$title · ${rows.size}", style = Yg.type.small, color = colors.text)
        rows.take(HEALTH_ROWS).forEach { (id, text) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                YText(text, style = Yg.type.small, color = colors.muted, maxLines = 1, modifier = Modifier.weight(1f))
                YButton("Abrir", onClick = { onOpen(id) })
            }
        }
        if (rows.size > HEALTH_ROWS) YText("y ${rows.size - HEALTH_ROWS} más", style = Yg.type.small, color = colors.muted)
    }
}
