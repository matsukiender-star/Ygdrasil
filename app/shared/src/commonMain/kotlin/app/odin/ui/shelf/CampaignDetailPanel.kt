package app.odin.ui.shelf

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.odin.core.system.rules
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.TRASH_DAYS
import app.odin.ui.MarkdownText
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YDivider
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

/**
 * Panel derecho de la repisa con el detalle de la campaña elegida:
 * nombre, estado · juego, descripción con formato, datos, notas privadas y acciones.
 */
@Composable
internal fun CampaignDetailPanel(
    campaign: Campaign,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onTrash: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Yg.c
    var confirmingTrash by remember(campaign.id) { mutableStateOf(false) }

    Column(
        modifier
            .width(340.dp)
            .fillMaxHeight()
            .clip(YShape)
            .background(c.surface)
            .border(1.dp, c.line, YShape)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CampaignInfo(campaign, showPrivate = true)
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            YButton(
                "Abrir",
                onClick = onOpen,
                modifier = Modifier.fillMaxWidth(),
                kind = YButtonKind.FILLED,
                icon = Icons.Outlined.FileOpen,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                YButton(
                    "Editar",
                    onClick = onEdit,
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.Edit,
                )
                YButton(
                    "Eliminar",
                    onClick = { confirmingTrash = true },
                    modifier = Modifier.weight(1f),
                    kind = YButtonKind.DANGER,
                    icon = Icons.Outlined.DeleteOutline,
                )
            }
        }
    }

    if (confirmingTrash) {
        YDialog(
            title = "Eliminar campaña",
            onDismiss = { confirmingTrash = false },
            actions = {
                YButton("Cancelar", onClick = { confirmingTrash = false })
                YButton(
                    "Eliminar",
                    onClick = {
                        confirmingTrash = false
                        onTrash()
                    },
                    kind = YButtonKind.DANGER,
                )
            },
        ) {
            YText(
                "¿Eliminar «${campaign.name}»? Va a la papelera y se elimina para siempre en $TRASH_DAYS días. Puedes restaurarla antes.",
            )
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val c = Yg.c
    Column(
        Modifier
            .fillMaxWidth()
            .clip(YShape)
            .background(c.bg)
            .border(1.dp, c.line, YShape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        YText(label, style = Yg.type.small, color = c.muted)
        YText(value, style = Yg.type.body)
    }
}

/** Nombre, estado y juego, descripción con formato, datos y (si [showPrivate]) notas privadas. Lo usan la repisa y la ficha del núcleo. */
@Composable
internal fun CampaignInfo(campaign: Campaign, showPrivate: Boolean) {
    val c = Yg.c
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        YText(campaign.name.uppercase(), style = Yg.type.title)
        YText(
            "${campaign.status.label} · ${campaign.rules.nombre}",
            style = Yg.type.label,
            color = c.muted,
        )
    }

    YDivider()

    when {
        campaign.description.isNotBlank() -> MarkdownText(campaign.description)
        campaign.summary.isNotBlank() -> YText(app.odin.core.Mentions.display(campaign.summary, campaign), color = c.text)
        else -> YText("Sin descripción. Usa Editar para agregarla.", color = c.muted)
    }

    YDivider()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DetailRow("Próxima sesión", listOf(campaign.nextSession, campaign.nextSessionDate).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "Pendiente" })
        DetailRow("Participantes", campaign.entries.count { it.category == Category.PLAYER }.toString())
        DetailRow("NPC", campaign.entries.count { it.category == Category.CHARACTER }.toString())
        DetailRow("Fichas en total", campaign.entries.size.toString())
        val last = campaign.calendarEvents.maxWithOrNull(compareBy({ it.year }, { it.month }, { it.day }))
        DetailRow("Último evento", last?.title ?: "Ninguno")
    }

    if (showPrivate && campaign.privateNotes.isNotBlank()) {
        YDivider()
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            YText("NOTAS PRIVADAS (SOLO TÚ)", style = Yg.type.heading, color = c.muted)
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(YShape)
                    .background(c.bg)
                    .border(1.dp, c.line, YShape)
                    .padding(10.dp),
            ) {
                MarkdownText(campaign.privateNotes)
            }
        }
    }
}
