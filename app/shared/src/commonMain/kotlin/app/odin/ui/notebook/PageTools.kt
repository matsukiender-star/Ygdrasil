@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui.notebook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Print
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Mentions
import app.odin.core.api.ApiResult
import app.odin.core.api.CampaignApi
import app.odin.core.notebook.Page
import app.odin.ui.AppState
import app.odin.ui.api
import app.odin.ui.linkTo
import app.odin.ui.kit.LocalWidePanes
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YMenu
import app.odin.ui.kit.YMenuItem
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg

/** Cuántas menciones nuevas saldrían de "Enlazar nombres" en [page] (0 si no hay nombres sueltos). */
internal fun unlinkedNames(c: Campaign, page: Page): Int {
    val r = CampaignApi.linkNames(c, page.id, null, 0L) as? ApiResult.Ok ?: return 0
    val after = r.campaign.pages.firstOrNull { it.id == page.id } ?: return 0
    return Mentions.resolve(after.body, c).size - Mentions.resolve(page.body, c).size
}

/** Barra de herramientas de la página: toggles de paneles y menú "Más ▾" con acciones secundarias. [flush] guarda lo escrito antes de actuar. */
@Composable
internal fun PageTools(state: AppState, ns: NotebookState, c: Campaign, page: Page, book: Boolean, flush: () -> Unit) {
    val clip = app.odin.ui.rememberNotifyingClipboardManager(state)
    var cutting by remember(page.id) { mutableStateOf<TextSel?>(null) }
    var menuOpen by remember(page.id) { mutableStateOf(false) }
    val pending = remember(page.body, c.entries) { unlinkedNames(c, page) }
    androidx.compose.runtime.LaunchedEffect(ns.cutRequested) { if (ns.cutRequested) { ns.cutRequested = false; cutting = ns.selection } }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (LocalWidePanes.current) {
            YIconButton(Icons.Outlined.Folder, if (ns.leftOpen) "Ocultar índice" else "Mostrar índice", { ns.leftOpen = !ns.leftOpen })
            YIconButton(Icons.Outlined.Info, if (ns.rightOpen) "Ocultar panel" else "Mostrar panel", { ns.rightOpen = !ns.rightOpen })
        }
        if (book) return@FlowRow
        Box {
            YButton("Más ▾", { menuOpen = true })
            YMenu(menuOpen, { menuOpen = false }) {
                YMenuItem(
                    text = if (pending > 0) "Enlazar nombres ($pending)" else "Enlazar nombres",
                    onClick = {
                        menuOpen = false
                        flush()
                        state.api { cc, now -> CampaignApi.linkNames(cc, page.id, null, now) }
                        state.notify(if (pending > 0) "$pending nombres enlazados" else "No hay nombres sueltos")
                    },
                    icon = Icons.Outlined.Link,
                    enabled = pending > 0,
                )
                YMenuItem(
                    text = "Cortar a ficha nueva",
                    onClick = { menuOpen = false; cutting = ns.selection },
                    icon = Icons.Outlined.ContentCut,
                    enabled = ns.selection != null,
                )
                YMenuItem(
                    text = "Exportar o imprimir",
                    onClick = { menuOpen = false; flush(); state.exportDraft = app.odin.ui.tools.ExportWhat.OnePage(page.id) },
                    icon = Icons.Outlined.Print,
                )
                YMenuItem(
                    text = "Copiar enlace",
                    onClick = { menuOpen = false; clip.setText(androidx.compose.ui.text.AnnotatedString(state.linkTo(app.odin.core.AppLink.Kind.PAGE, page.id))) },
                    icon = Icons.Outlined.Link,
                )
                YMenuItem(
                    text = "Versiones anteriores",
                    onClick = { menuOpen = false; flush(); ns.historyOpen = true },
                    icon = Icons.Outlined.History,
                )
            }
        }
    }
    cutting?.let { sel -> CutDialog(state, ns, page, sel, flush) { cutting = null } }
    if (ns.historyOpen) PageHistoryDialog(state, c, page) { ns.historyOpen = false }
}

@Composable
private fun CutDialog(state: AppState, ns: NotebookState, page: Page, sel: TextSel, flush: () -> Unit, onDismiss: () -> Unit) {
    var category by remember { mutableStateOf(Category.NOTE) }
    var name by remember { mutableStateOf(sel.text.trim().lineSequence().first().take(40)) }
    YDialog("Cortar a ficha nueva", onDismiss, actions = {
        YButton("Cancelar", onDismiss)
        YButton("Cortar", {
            flush()
            val cur = state.campaign?.pages?.firstOrNull { it.id == page.id }
            if (cur == null || sel.end > cur.body.length || cur.body.substring(sel.start, sel.end) != sel.text) {
                state.notify("La selección cambió; vuelve a elegir el texto.")
            } else {
                state.api { cc, now -> CampaignApi.cutToEntry(cc, page.id, sel.start until sel.end, category, name, now) }
                ns.selection = null
            }
            onDismiss()
        }, enabled = name.isNotBlank(), kind = YButtonKind.FILLED)
    }) {
        YText("El texto elegido pasa a una ficha y en la página queda su mención.", color = Yg.c.muted)
        YTextField(name, { name = it }, label = "Nombre de la ficha")
        YPicker("Categoría", category.singular, Category.entries, { it.singular }, { category = it })
    }
}
