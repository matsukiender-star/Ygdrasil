@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui.notebook

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.notebook.Page
import app.odin.core.notebook.PageMode
import app.odin.ui.AppState
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat
import kotlinx.coroutines.delay

/** Título y texto de la página; se guardan tras 1 s sin teclear, al salir del campo y al cambiar de página. */
@Composable
internal fun PageEditor(state: AppState, ns: NotebookState, c: Campaign, page: Page) {
    val colors = Yg.c
    var title by remember(page.id) { mutableStateOf(page.title) }
    var body by remember(page.id) { mutableStateOf(page.body) }
    // Último cuerpo que coincide con la campaña: si la página cambia desde afuera (enlazar, cortar, restaurar, insertar un recorte)
    // y no hay nada sin guardar, el editor adopta el texto nuevo.
    var synced by remember(page.id) { mutableStateOf(page.body) }
    var rev by remember(page.id) { mutableIntStateOf(0) }
    fun flush() { ns.save(page.id, title, body); synced = body }
    LaunchedEffect(page.id, page.body) {
        if (page.body != synced) { if (body == synced) { body = page.body; rev++ }; synced = page.body }
    }
    LaunchedEffect(page.id) { ns.selection = null }
    LaunchedEffect(page.id, title, body) { delay(1000); flush() }
    DisposableEffect(page.id) { onDispose { flush() } }
    val book = ns.view[page.id] == PageView.BOOK
    val roll = { ns.inspect = InspectTab.DICE; ns.rightOpen = true }

    // La caja Encuentro se arma y se pelea desde aquí; en el libro no se edita.
    val encounter: @Composable (app.odin.core.editor.Segment.Callout, ((String) -> Unit)?) -> Unit = { seg, onBody ->
        if (seg.kind == app.odin.core.notebook.CalloutKind.ENCOUNTER) app.odin.ui.combat.EncounterFooter(state, c, page, app.odin.ui.editor.calloutToBlock(seg), ::flush, onBody)
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // el título en su fila, a todo lo ancho; en el libro lo muestra la propia vista
        if (!book) YTextField(title, { title = it }, Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) flush() }, label = "Título")
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            ModeSwitch(
                listOf("Bloques", "Libre", "Libro"),
                if (book) 2 else if (page.mode == PageMode.BLOCKS) 0 else 1,
            ) { i ->
                if (i == 2) ns.setView(page.id, PageView.BOOK)
                else {
                    ns.setView(page.id, PageView.EDIT)
                    flush()
                    ns.setMode(page.id, if (i == 0) PageMode.BLOCKS else PageMode.FREE)
                }
            }
            ModeSwitch(listOf("Preparar", "Mesa"), 0) { if (it == 1) { flush(); state.sessionUi.startPage(page) } }
            PageTools(state, ns, c, page, book, ::flush)
        }
        ConflictNotice(state, ns, c, page)
        if (book) BookView(title, body, c, ns, roll, Modifier.weight(1f)) { encounter(it, null) }
        else {
            val useNative = state.settings.useNativeEditor
            val web = if (page.mode == PageMode.FREE && !useNative) state.platform.webEditor() else null
            if (page.mode == PageMode.BLOCKS) {
                app.odin.ui.editor.NativeFreeEditor(state, c, ns, page, body, rev, { body = it }, roll, Modifier.weight(1f).fillMaxWidth(), showBlockHandles = true, calloutFooter = encounter)
            } else if (page.mode == PageMode.FREE && useNative) {
                app.odin.ui.editor.NativeFreeEditor(state, c, ns, page, body, rev, { body = it }, roll, Modifier.weight(1f).fillMaxWidth(), calloutFooter = encounter)
            } else if (web != null) WebFreeEditor(web, state, ns, c, page, body, rev, { body = it }, Modifier.weight(1f).fillMaxWidth())
            else Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                FreeEditor(body, { body = it }, c, ns)
            }
            if (page.mode == PageMode.FREE && !useNative) Mentions(ns, c, body)
        }
    }
}

@Composable
private fun ModeSwitch(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val colors = Yg.c
    Row(Modifier.border(1.dp, colors.line, YShape)) {
        labels.forEachIndexed { i, l ->
            val on = i == selected
            Box(
                Modifier.border(if (on) 2.dp else 0.dp, if (on) colors.accent else colors.line, YShape)
                    .clickable(role = Role.Tab) { onSelect(i) }.padding(horizontal = 12.dp, vertical = 8.dp),
            ) { YText(l, style = Yg.type.label, color = if (on) colors.text else colors.muted, maxLines = 1) }
        }
    }
}

@Composable
private fun Mentions(ns: NotebookState, c: Campaign, body: String) {
    val colors = Yg.c
    val mentions = ns.mentioned(c, body)
    if (mentions.isEmpty()) return
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        YText("Menciones:", style = Yg.type.small, color = colors.muted)
        mentions.forEach { e ->
            Box(Modifier.border(1.dp, Yg.cat(e.category), YShape).clickable(role = Role.Button) { ns.openEntry(e.id) }.padding(horizontal = 8.dp, vertical = 4.dp)) {
                YText("@${e.name}", style = Yg.type.small, maxLines = 1)
            }
        }
    }
}
