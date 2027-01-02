package app.odin.ui.agent

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.odin.core.agent.AgentAccess
import app.odin.core.agent.ChangePreview
import app.odin.core.agent.ChatLine
import app.odin.ui.AppState
import app.odin.ui.MarkdownText
import app.odin.ui.kit.*

/** El chat flotante, a la derecha y encima de la pantalla en la que estén. */
@Composable
fun AgentPanel(state: AppState) {
    val ui = state.agent
    EscapeEffect(true) { ui.open = false }
    Box(Modifier.fillMaxSize().padding(top = 60.dp, end = 10.dp, bottom = 10.dp), contentAlignment = Alignment.TopEnd) {
        Column(
            Modifier.widthIn(max = 440.dp).fillMaxWidth().fillMaxHeight().floatsOverEditor().background(Yg.c.surface, YShape).border(1.dp, Yg.c.accent, YShape).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                YText("AGENTE", Modifier.weight(1f), style = Yg.type.heading)
                YIconButton(Icons.Outlined.AddComment, "Conversación nueva", { ui.newChat() })
                YIconButton(Icons.Outlined.Close, "Cerrar el agente", { ui.open = false })
            }
            val missing = ui.missing()
            val provider = ui.settings.provider
            if (provider != null) Pickers(state)
            YDivider()
            Lines(state, Modifier.weight(1f))
            ui.proposal?.let { Proposal(ui, it) }
            if (missing != null) {
                YText(missing, style = Yg.type.body)
                YButton("Abrir Configuración", { state.settingsStart = "AGENT"; state.settingsOpen = true }, kind = YButtonKind.FILLED)
            } else Ask(ui)
        }
    }
}

@Composable
private fun Pickers(state: AppState) {
    val ui = state.agent
    val s = ui.settings
    val p = s.provider ?: return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (s.providers.size > 1) YPicker("Servicio", p.name, s.providers, { it.name }, { pick -> ui.change { it.copy(current = pick.id) } }, Modifier.weight(1f))
        val models = ui.models[p.id].orEmpty()
        LaunchedEffect(p.id) { if (p.id !in ui.models) ui.loadModels(p) }
        YPicker("Modelo", p.model.ifBlank { "Elegir" }, models.ifEmpty { listOfNotNull(p.model.takeIf { it.isNotBlank() }) }, { it }, { ui.saveProvider(p.copy(model = it)) }, Modifier.weight(1f))
    }
    if (state.campaign != null) YPicker("En esta campaña", ui.permission.access.label, AgentAccess.entries, { it.label }, { ui.setPermission(ui.permission.copy(access = it)) }, Modifier.fillMaxWidth())
}

@Composable
private fun Lines(state: AppState, modifier: Modifier) {
    val ui = state.agent
    val list = rememberLazyListState()
    val clip = LocalClipboardManager.current
    LaunchedEffect(ui.lines.size, ui.busy) { if (ui.lines.isNotEmpty()) list.animateScrollToItem(ui.lines.size) }
    LazyColumn(modifier.fillMaxWidth(), list, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (ui.lines.isEmpty()) item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                YText("Pregunten por algo de la campaña o pidan un borrador. Por ejemplo:", color = Yg.c.muted)
                listOf("¿Qué quedó pendiente en las últimas sesiones?", "Escribe un borrador de una posada con su dueño y un rumor.", "¿Qué fichas no tienen relaciones?").forEach { e -> YButton(e, { ui.draft = e }) }
                YText("Lo que lea de la campaña se manda al servicio que eligieron. Con uno local no sale de esta computadora.", style = Yg.type.small, color = Yg.c.muted)
            }
        }
        itemsIndexed(ui.lines) { _, l ->
            when (l.who) {
                ChatLine.Who.USER -> Box(Modifier.fillMaxWidth().background(Yg.c.bg, YShape).border(1.dp, Yg.c.line, YShape).padding(8.dp)) { SelectionContainer { YText(l.text) } }
                ChatLine.Who.AGENT -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SelectionContainer { MarkdownText(l.text) }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        YButton("Copiar", { clip.setText(AnnotatedString(l.text)) })
                        if (state.campaign != null) YButton("Guardar en la Libreta", { ui.keep(l.text) })
                    }
                }
                ChatLine.Who.TOOL -> YText(l.text, style = Yg.type.small, color = Yg.c.muted)
                ChatLine.Who.ERROR -> YText(l.text, color = Yg.c.danger)
            }
        }
        item { if (ui.busy && ui.proposal == null) YText("Pensando…", style = Yg.type.small, color = Yg.c.muted) }
    }
}

@Composable
private fun Proposal(ui: AgentUi, p: AgentProposal) {
    Column(Modifier.fillMaxWidth().border(2.dp, Yg.c.accent, YShape).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        YText(if (p.connector) "QUIERE MANDAR ESTO A UN CONECTOR" else "PROPONE UN CAMBIO", style = Yg.type.label, color = Yg.c.accent)
        Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            p.items.ifEmpty { listOf(ChangePreview.Item(p.summary.replaceFirstChar { it.uppercase() }, emptyList())) }.forEach { item ->
                YText(item.title, style = Yg.type.heading)
                item.fields.forEach { f ->
                    YText(f.name, style = Yg.type.small, color = Yg.c.muted)
                    f.before?.let { YText("Antes: " + it.take(600)) }
                    YText(if (f.before == null) f.after.orEmpty() else if (f.after == null) "Ahora: vacío" else "Ahora: ${f.after}")
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            YButton("Aceptar", { ui.answer(true) }, kind = YButtonKind.FILLED)
            if (!p.connector) YButton("Aceptar todo", { ui.answer(true, all = true) })
            YButton("Rechazar", { ui.answer(false) })
        }
    }
}

@Composable
private fun Ask(ui: AgentUi) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        YTextField(
            ui.draft, { ui.draft = it },
            Modifier.weight(1f).focusRequester(focus).onPreviewKeyEvent { ev ->
                // Enter manda; con Mayús baja de renglón.
                (ev.type == KeyEventType.KeyDown && (ev.key == Key.Enter || ev.key == Key.NumPadEnter) && !ev.isShiftPressed).also { if (it) ui.ask() }
            },
            placeholder = "Escriban aquí. Enter manda.", singleLine = false,
        )
        if (ui.busy) YButton("Detener", { ui.stop() }) else YButton("Mandar", { ui.ask() }, kind = YButtonKind.FILLED, enabled = ui.draft.isNotBlank())
    }
}
