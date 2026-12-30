package app.odin.ui.shelf

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.core.AgendaItem
import app.odin.core.agenda
import app.odin.core.daysAway
import app.odin.core.parseDay
import app.odin.core.today
import app.odin.ui.AppState
import app.odin.ui.Tab
import app.odin.ui.kit.*

/** Lo que falta preparar y lo que ya está listo, de todas las campañas activas. Un clic lleva a esa sesión. */
@Composable
internal fun AgendaDialog(state: AppState, onDismiss: () -> Unit) {
    val (ready, pending) = agenda(state.campaigns).partition { it.ready }
    fun open(item: AgendaItem) {
        onDismiss()
        state.openCampaign(item.campaign)
        state.tab = Tab.SESSIONS
        state.sessionUi.selectedId = item.session?.id
    }
    YDialog("Agenda", onDismiss, actions = { YButton("Cerrar", onDismiss) }) {
        Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (ready.isEmpty() && pending.isEmpty()) YText("No hay campañas activas.", color = Yg.c.muted)
            if (pending.isNotEmpty()) YText("POR PREPARAR", style = Yg.type.label, color = Yg.c.muted)
            pending.forEach { AgendaRow(it) { open(it) } }
            if (ready.isNotEmpty()) YText("LISTAS PARA JUGAR", style = Yg.type.label, color = Yg.c.muted)
            ready.forEach { AgendaRow(it) { open(it) } }
        }
    }
}

@Composable
private fun AgendaRow(item: AgendaItem, onClick: () -> Unit) {
    val colors = Yg.c
    Row(
        Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape)
            .clickable(role = Role.Button, onClick = onClick).padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            YText(item.campaign.name, style = Yg.type.heading, maxLines = 1)
            YText(item.session?.let { "Sesión ${it.number}" } ?: "Sin sesión creada", style = Yg.type.small, color = colors.muted)
        }
        val whenText = item.campaign.nextSession
        Column(horizontalAlignment = Alignment.End) {
            item.day?.let { YText(daysAway(it, today()), style = Yg.type.label, color = colors.accent) }
            val detail = listOf(whenText, item.campaign.nextSessionDate.takeIf { item.day != null }.orEmpty()).filter { it.isNotBlank() }.joinToString(" · ")
            YText(detail.ifBlank { "Sin fecha" }, style = Yg.type.small, color = colors.muted)
        }
    }
}

/** Fecha opcional de la próxima sesión. Lo que no sea una fecha se deja escribir, pero avisa y la agenda no lo toma en cuenta. */
@Composable
internal fun SessionDateField(value: String, onChange: (String) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    YTextField(value, onChange, label = "Fecha (para la agenda)", placeholder = "dd/mm/aaaa")
    if (value.isNotBlank() && parseDay(value) == null) YText("Escríbela como 15/01/2027.", style = Yg.type.small, color = Yg.c.danger)
}
