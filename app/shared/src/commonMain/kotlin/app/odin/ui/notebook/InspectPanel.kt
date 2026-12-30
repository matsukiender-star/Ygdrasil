package app.odin.ui.notebook

import androidx.compose.material.icons.outlined.Description
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.ui.AppState
import app.odin.ui.DiceTray
import app.odin.ui.EntryReadView
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

/** Panel derecho: pestañas Ficha, PDF, Nota y Dados. Mismo componente que usarán Sesiones y el combate. */
@Composable
fun InspectPanel(state: AppState, ns: NotebookState, c: Campaign) {
    val colors = Yg.c
    Column(Modifier.fillMaxSize().background(colors.surface)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            InspectTab.entries.forEach { t ->
                val on = ns.inspect == t
                Column(
                    Modifier.weight(1f).clickable(role = Role.Tab) { ns.inspect = t }.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    YText(t.label, style = Yg.type.label, color = if (on) colors.text else colors.muted, maxLines = 1)
                    Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(2.dp).background(if (on) colors.accent else colors.surface))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (ns.inspect) {
                InspectTab.ENTRY -> {
                    val e = state.entry(ns.inspectEntryId)
                    if (e == null) YText("Haz clic en un @ de la página para ver su ficha aquí.", color = colors.muted)
                    else {
                        YButton("Abrir ficha completa", { state.openEntryId = e.id })
                        EntryReadView(state, c, e)
                    }
                }
                InspectTab.PDF -> PdfPanel(state, ns, c)
                InspectTab.NOTE -> QuickNotes(state, c)
                InspectTab.DICE -> {
                    app.odin.ui.DiceQuickPanel(state, showTray = true)
                }
            }
        }
    }
}

/**
 * Notas rápidas: las de la sesión en juego (o la abierta sin jugar); sin sesión, las del bloc de la campaña.
 * «Cerrar bloque de notas» las guarda como ficha Nota (ligada a la sesión si hay); terminar la Mesa o cerrar la
 * campaña hace lo mismo.
 */
@Composable
internal fun QuickNotes(state: AppState, c: Campaign) {
    val colors = Yg.c
    val ui = state.sessionUi
    val session = ui.activeSessionId()?.let { id -> c.sessions.firstOrNull { it.id == id } }
    var text by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    val save = { ui.addQuickNote(text); text = "" }
    val notes = session?.quickNotes ?: c.notePad
    val focus = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(ui.quickNoteOpen) {
        if (ui.mesaShown && ui.quickNoteOpen) { runCatching { focus.requestFocus() }; ui.quickNoteOpen = false }
    }
    YText(
        if (session != null) "Se guardan en la sesión ${session.number}. Al cerrar el bloque o terminar la Mesa quedan como su ficha Nota."
        else "Se guardan aquí. Al cerrar el bloque (o la campaña) se vuelven una ficha Nota.",
        style = Yg.type.small, color = colors.muted,
    )
    app.odin.ui.kit.YTextField(
        text, { text = it },
        Modifier.fillMaxWidth().focusRequester(focus).onPreviewKeyEvent { ev ->
            (ev.type == KeyEventType.KeyDown && ev.key == Key.Enter && !ev.isShiftPressed).also { if (it) save() }
        },
        placeholder = "Escribe una nota y pulsa Enter",
    )
    androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
        YButton("Añadir nota", { save() })
        if (notes.isNotEmpty()) YButton("Cerrar bloque de notas", { ui.closeNotePad() })
    }
    // Las Notas cerradas son fichas; este botón lleva a Herramientas › Notas para encontrarlas.
    YButton("Bóveda de notas", { app.odin.ui.openNotesVault(state) }, icon = androidx.compose.material.icons.Icons.Outlined.Description)
    if (notes.isEmpty()) YText("Todavía no hay notas.", color = colors.muted)
    notes.asReversed().forEach { n ->
        Column(Modifier.fillMaxWidth().background(colors.bg, app.odin.ui.kit.YShape).padding(10.dp)) {
            YText(n.text, color = if (n.processed) colors.muted else colors.text)
            if (n.processed) YText("Ya pasada al resumen", style = Yg.type.small, color = colors.muted)
        }
    }
}
