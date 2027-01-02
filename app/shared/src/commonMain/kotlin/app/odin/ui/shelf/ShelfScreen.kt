package app.odin.ui.shelf

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.Settings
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
import app.odin.resources.Res
import app.odin.resources.ygdrasil
import androidx.compose.ui.graphics.ColorFilter
import app.odin.ui.AppState
import app.odin.ui.DiceRollerDialog
import app.odin.ui.importCampaign
import app.odin.ui.createCampaign
import app.odin.ui.kit.YOnBar
import app.odin.ui.kit.YText
import app.odin.ui.kit.YToast
import app.odin.ui.kit.YTopBar
import app.odin.ui.kit.YTopBarButton
import app.odin.ui.kit.YTopBarIconButton
import app.odin.ui.kit.Yg
import app.odin.ui.openPlayerFile
import app.odin.ui.trashCampaign
import app.odin.ui.updateCampaignDetails
import org.jetbrains.compose.resources.painterResource

/** Pantalla de entrada: mueble con repisas de libros a la izquierda y panel de detalle a la derecha. */
@Composable
fun ShelfScreen(state: AppState) {
    LaunchedEffect(Unit) { state.refresh() }
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Campaign?>(null) }
    var agendaOpen by remember { mutableStateOf(false) }
    var trashOpen by remember { mutableStateOf(false) }
    var beastsOpen by remember { mutableStateOf(false) }
    val selected = state.campaigns.firstOrNull { it.id == state.shelfSelectedId } ?: state.campaigns.firstOrNull()
    val c = Yg.c

    Column(Modifier.fillMaxSize().background(c.bg)) {
        YTopBar {
            Row(
                Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Image(
                    painter = painterResource(Res.drawable.ygdrasil),
                    contentDescription = "Ygdrasil",
                    modifier = Modifier.size(28.dp),
                    colorFilter = ColorFilter.tint(YOnBar),
                )
                YText(
                    "YGDRASIL",
                    style = Yg.type.title,
                    color = YOnBar,
                    maxLines = 1,
                )
            }
            YTopBarButton("Agenda", onClick = { agendaOpen = true }, icon = Icons.Outlined.EventNote)
            YTopBarIconButton(Icons.Outlined.Casino, "Tirar dados") { state.diceRollerOpen = true }
            if (state.platform.secrets() != null) YTopBarIconButton(Icons.Outlined.AutoAwesome, "Agente de IA") { state.agent.open = !state.agent.open }
            YTopBarIconButton(Icons.Outlined.Settings, "Configuración") { state.settingsOpen = true }
            YTopBarButton("Mi personaje", onClick = { openPlayerFile(state) }, icon = Icons.Outlined.Person)
            YTopBarButton("Importar", onClick = { state.importCampaign() }, icon = Icons.Outlined.Upload)
        }

        Row(
            Modifier.weight(1f).fillMaxWidth().padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            ShelfBooks(
                state = state,
                selectedId = selected?.id,
                onSelect = { state.shelfSelectedId = it.id },
                onOpen = { state.openCampaign(it) },
                onCreate = { creating = true },
                onOpenTrash = { trashOpen = true },
                onOpenBeasts = { beastsOpen = true },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            if (selected != null) {
                CampaignDetailPanel(
                    campaign = selected,
                    onOpen = { state.openCampaign(selected) },
                    onEdit = { editing = selected },
                    onTrash = { state.trashCampaign(selected.id) },
                )
            }
        }
    }

    if (creating) {
        CampaignFormDialog(
            state = state,
            editing = null,
            onDismiss = { creating = false },
            onSave = { form ->
                // Si falla, la ventana se queda abierta con lo escrito.
                if (state.createCampaign(form)) creating = false
            },
        )
    }
    editing?.let { camp ->
        CampaignFormDialog(
            state = state,
            editing = camp,
            onDismiss = { editing = null },
            onSave = { form ->
                if (state.updateCampaignDetails(camp.id, form)) editing = null
            },
        )
    }
    if (trashOpen) {
        TrashDialog(state = state, onDismiss = { trashOpen = false })
    }
    if (beastsOpen) BeastsDialog(state) { beastsOpen = false }
    if (agendaOpen) AgendaDialog(state) { agendaOpen = false }
    if (state.diceRollerOpen) DiceRollerDialog(state)
    YToast(state.toast)
}
