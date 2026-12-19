package app.odin.ui.notebook

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.notebook.Page
import app.odin.ui.AppState
import app.odin.ui.kit.ThreePane
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat
import kotlinx.coroutines.delay

/** Pantalla Libreta: índice, página y panel de inspección. El editor de bloques llega en la Tarea 10; por ahora es texto simple. */
@Composable
fun NotebookScreen(state: AppState, c: Campaign) {
    val ns = state.notebook
    ThreePane(
        left = { PageTree(state, ns, c) },
        center = { PageCenter(state, ns, c) },
        right = { InspectPanel(state, ns, c) },
        leftOpen = ns.leftOpen,
        rightOpen = ns.rightOpen,
        onToggleLeft = { ns.leftOpen = !ns.leftOpen },
        onToggleRight = { ns.rightOpen = !ns.rightOpen },
    )
}

@Composable
private fun PageCenter(state: AppState, ns: NotebookState, c: Campaign) {
    val page = ns.openPage
    if (page == null) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                YText("Libreta", style = Yg.type.title)
                YText("Elige una página del índice o crea una con el botón Página.", color = Yg.c.muted)
            }
        }
        return
    }
    PageEditor(state, ns, c, page)
}

/** Título y texto de la página; se guardan tras 1 s sin teclear, al salir del campo y al cambiar de página. */
@Composable
private fun PageEditor(state: AppState, ns: NotebookState, c: Campaign, page: Page) {
    val colors = Yg.c
    var title by remember(page.id) { mutableStateOf(page.title) }
    var body by remember(page.id) { mutableStateOf(page.body) }
    fun flush() = ns.save(page.id, title, body)
    LaunchedEffect(page.id, title, body) { delay(1000); flush() }
    DisposableEffect(page.id) { onDispose { flush() } }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        YTextField(title, { title = it }, Modifier.onFocusChanged { if (!it.isFocused) flush() }, label = "Título")
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            BasicTextField(
                body, { body = it },
                Modifier.fillMaxWidth().heightIn(min = 280.dp).background(colors.bg, YShape).border(1.dp, colors.line, YShape)
                    .padding(12.dp).onFocusChanged { if (!it.isFocused) flush() },
                textStyle = Yg.type.body.copy(color = colors.text),
                cursorBrush = SolidColor(colors.accent),
                decorationBox = { inner ->
                    Box { if (body.isEmpty()) YText("Escribe aquí. Con @ mencionas fichas.", color = colors.muted); inner() }
                },
            )
        }
        val mentions = ns.mentioned(c, body)
        if (mentions.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                YText("Menciones:", style = Yg.type.small, color = colors.muted)
                mentions.forEach { e ->
                    Box(
                        Modifier.border(1.dp, Yg.cat(e.category), YShape).clickable(role = Role.Button) { ns.openEntry(e.id) }.padding(horizontal = 8.dp, vertical = 4.dp),
                    ) { YText("@${e.name}", style = Yg.type.small, maxLines = 1) }
                }
            }
        }
    }
}
