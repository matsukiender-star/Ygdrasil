package app.odin.ui.session

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.SessionLog
import app.odin.core.notebook.SessionStatus
import app.odin.ui.AppState
import app.odin.ui.kit.LocalWidePanes
import app.odin.ui.kit.ThreePane
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YDivider
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg
import app.odin.ui.kit.mentionDisplay

internal fun SessionStatus.label() = when (this) {
    SessionStatus.PREPARING -> "Preparando"
    SessionStatus.READY -> "Lista"
    SessionStatus.PLAYED -> "Jugada"
}

/** Sesiones en maestro-detalle: la lista a la izquierda (la próxima arriba) y la sesión abierta a la derecha. */
@Composable
fun SessionsScreen(state: AppState, c: Campaign) {
    val ui = state.sessionUi
    var query by remember { mutableStateOf("") }
    var leftOpen by remember { mutableStateOf(true) }
    val upcoming = c.sessions.filter { it.status != SessionStatus.PLAYED }.sortedBy { it.number }
    val ordered = upcoming + c.sessions.filter { it.status == SessionStatus.PLAYED }.sortedByDescending { it.number }
    val shown = ordered.filter { s ->
        query.isBlank() || "sesión ${s.number}".contains(query, true) || s.summary.contains(query, true) ||
            s.openThreads.contains(query, true) || s.closedThreads.contains(query, true) || s.worldDate.contains(query, true)
    }
    val sel = c.sessions.firstOrNull { it.id == ui.selectedId } ?: ordered.firstOrNull()
    LaunchedEffect(sel?.id) { ui.selectedId = sel?.id }

    ThreePane(
        left = {
            Column(Modifier.fillMaxSize().background(Yg.c.surface).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    YIcon(Icons.Outlined.EventNote, null, tint = Yg.c.muted, size = 18.dp)
                    YText("SESIONES", style = Yg.type.label, color = Yg.c.muted, modifier = Modifier.weight(1f))
                    if (LocalWidePanes.current) {
                        YIconButton(Icons.Outlined.ChevronLeft, "Ocultar sesiones", { leftOpen = false })
                    }
                }
                YTextField(query, { query = it }, placeholder = "Buscar sesión…")
                YButton("Nueva sesión", { ui.newSessionOpen = true }, Modifier.fillMaxWidth(), kind = YButtonKind.FILLED, icon = Icons.Outlined.Add)
                if (c.sessions.any { it.summary.isNotBlank() }) YButton("Diario para imprimir", { state.exportDraft = app.odin.ui.tools.ExportWhat.Diary }, Modifier.fillMaxWidth(), icon = Icons.Outlined.Print)
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (shown.isEmpty()) YText(if (c.sessions.isEmpty()) "Aún no hay sesiones. Crea la primera." else "Ninguna coincide.", color = Yg.c.muted)
                    shown.forEach { s -> SessionRow(s, s.id == sel?.id, s.id == upcoming.firstOrNull()?.id) { ui.selectedId = s.id } }
                }
                YDivider()
                YTextField(c.nextSession, { v -> state.update("next") { it.copy(nextSession = v) } }, label = "Próxima sesión")
                app.odin.ui.shelf.SessionDateField(c.nextSessionDate, { v -> state.update("next-date") { it.copy(nextSessionDate = v) } })
            }
        },
        center = {
            if (sel == null) Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                YText("Crea una sesión con el botón de la izquierda.", color = Yg.c.muted)
            } else SessionDetail(
                state,
                c,
                sel,
                showLeftToggle = !leftOpen,
                onOpenLeft = { leftOpen = true },
            )
        },
        right = null,
        leftOpen = leftOpen,
        rightOpen = false,
        onToggleLeft = { leftOpen = !leftOpen },
        onToggleRight = {},
        showBar = false,
    )
    if (ui.newSessionOpen) NewSessionDialog(ui, null) { ui.newSessionOpen = false }
}

@Composable
private fun SessionRow(s: SessionLog, selected: Boolean, next: Boolean, onClick: () -> Unit) {
    val colors = Yg.c
    val bg = if (selected) colors.accent else colors.bg
    val fg = if (selected) colors.onAccent else colors.text
    val sub = if (selected) colors.onAccent else colors.muted
    val mod = if (selected) {
        Modifier.fillMaxWidth().background(bg, YShape)
    } else {
        Modifier.fillMaxWidth().background(bg, YShape).border(1.dp, colors.line, YShape)
    }
    Column(
        mod.clickable(role = Role.Button, onClick = onClick).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            YText("Sesión ${s.number}", style = Yg.type.heading, color = fg, modifier = Modifier.weight(1f), maxLines = 1)
            if (next) YText("PRÓXIMA", style = Yg.type.small, color = if (selected) colors.onAccent else colors.accent)
        }
        YText(listOf(s.status.label(), s.realDate, s.worldDate).filter { it.isNotBlank() }.joinToString(" · "), style = Yg.type.small, color = sub, maxLines = 1)
        if (s.summary.isNotBlank()) YText(mentionDisplay(s.summary), style = Yg.type.small, color = sub, maxLines = 2)
    }
}

/** Elegir la plantilla de la sesión nueva (la siguiente a [fromId], o a la última si es null). */
@Composable
internal fun NewSessionDialog(ui: SessionUi, fromId: String?, onDismiss: () -> Unit) {
    YDialog("Nueva sesión", onDismiss, actions = { YButton("Cancelar", onDismiss) }) {
        YText("Elige con qué empieza. Lo que no se jugó de la sesión anterior pasa como pendiente.", color = Yg.c.muted)
        YButton("Sin plantilla", { ui.createSession(fromId, null); onDismiss() }, Modifier.fillMaxWidth())
        androidx.compose.runtime.remember { ui.sessionTemplates() }.forEach { t ->
            YButton(t.title, { ui.createSession(fromId, t.id); onDismiss() }, Modifier.fillMaxWidth())
        }
    }
}
