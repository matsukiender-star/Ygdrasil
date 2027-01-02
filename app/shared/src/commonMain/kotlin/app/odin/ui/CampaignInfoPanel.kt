package app.odin.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.Yg
import app.odin.ui.kit.CampaignTheme
import app.odin.ui.kit.look
import app.odin.core.nowMillis
import app.odin.ui.shelf.CampaignFormDialog
import app.odin.ui.shelf.CampaignInfo

/** Ficha de la campaña abierta, al hacer clic en el núcleo del Copo: lo mismo que el panel de la repisa, más la carátula. */
@Composable
fun CampaignInfoPanel(state: AppState, campaign: Campaign, modifier: Modifier = Modifier) {
    val c = Yg.c
    var editing by remember { mutableStateOf(false) }
    var ownTheme by remember { mutableStateOf(false) }
    val cover = remember(campaign.coverPath) { state.coverImage(campaign) }
    Column(
        modifier.clip(YShape).background(c.surface).border(1.dp, c.line, YShape).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            YText("CAMPAÑA", style = Yg.type.heading, color = c.muted, modifier = Modifier.weight(1f))
            YIconButton(Icons.Outlined.Close, "Cerrar (Esc)", onClick = { state.campaignInfoOpen = false })
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (cover != null) {
                Image(
                    cover,
                    contentDescription = "Carátula de ${campaign.name}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.width(180.dp).aspectRatio(2f / 3f).clip(YShape).border(1.dp, c.line, YShape),
                )
            }
            // En la vista para la mesa no salen las notas privadas.
            CampaignInfo(campaign, showPrivate = !state.tableView)
            if (!state.tableView) {
                YPicker(
                    "Tema de la campaña",
                    campaign.look?.label ?: "El de la app",
                    listOf<CampaignTheme?>(null) + CampaignTheme.entries,
                    { it?.label ?: "El de la app" },
                    { selected -> state.update { it.copy(theme = selected, ownTheme = null, updatedAt = nowMillis()) } },
                )
                YButton(if (campaign.ownTheme == null) "Armar un tema propio" else "Cambiar el tema propio", { ownTheme = true })
            }
            if (!state.tableView) CampaignHealthSection(state, campaign)
        }
        if (!state.tableView) {
            YButton("Editar", onClick = { editing = true }, modifier = Modifier.fillMaxWidth(), icon = Icons.Outlined.Edit)
        }
    }
    if (ownTheme) OwnThemeDialog(state, campaign) { ownTheme = false }
    if (editing) {
        CampaignFormDialog(
            state = state,
            editing = campaign,
            onDismiss = { editing = false },
            onSave = { form -> if (state.updateOpenCampaignDetails(form)) editing = false },
        )
    }
}
