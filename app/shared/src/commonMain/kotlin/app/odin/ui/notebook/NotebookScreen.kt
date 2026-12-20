package app.odin.ui.notebook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.ui.AppState
import app.odin.ui.kit.ThreePane
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

/** Pantalla Libreta: índice, página (editor de bloques, libre o libro) y panel de inspección. */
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
        showBar = ns.openPage == null, // con una página abierta, los botones van en su barra de herramientas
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
    // Cada página con su propio estado: sin esto el editor de la anterior escribía su texto en la nueva.
    key(page.id) { PageEditor(state, ns, c, page) }
}
