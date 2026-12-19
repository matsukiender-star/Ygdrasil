@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui.notebook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Mentions
import app.odin.core.api.ApiResult
import app.odin.core.api.CampaignApi
import app.odin.core.notebook.Page
import app.odin.ui.AppState
import app.odin.ui.api
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.LocalWidePanes
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg

/** Cuántas menciones nuevas saldrían de "Enlazar nombres" en [page] (0 si no hay nombres sueltos). */
internal fun unlinkedNames(c: Campaign, page: Page): Int {
    val r = CampaignApi.linkNames(c, page.id, null, 0L) as? ApiResult.Ok ?: return 0
    val after = r.campaign.pages.firstOrNull { it.id == page.id } ?: return 0
    return Mentions.resolve(after.body, c).size - Mentions.resolve(page.body, c).size
}

/** Barra de herramientas de la página: enlazar nombres, cortar a ficha y versiones anteriores. [flush] guarda lo escrito antes de actuar. */
@Composable
internal fun PageTools(state: AppState, ns: NotebookState, c: Campaign, page: Page, book: Boolean, flush: () -> Unit) {
    var cutting by remember(page.id) { mutableStateOf<TextSel?>(null) }
    val pending = remember(page.body, c.entries) { unlinkedNames(c, page) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (LocalWidePanes.current) {
            YButton(if (ns.leftOpen) "Ocultar índice" else "Índice", { ns.leftOpen = !ns.leftOpen })
            YButton(if (ns.rightOpen) "Ocultar panel" else "Panel", { ns.rightOpen = !ns.rightOpen })
        }
        if (book) return@FlowRow
        YButton(if (pending > 0) "Enlazar nombres ($pending)" else "Enlazar nombres", {
            flush()
            state.api { cc, now -> CampaignApi.linkNames(cc, page.id, null, now) }
            state.notify(if (pending > 0) "$pending nombres enlazados" else "No hay nombres sueltos")
        }, enabled = pending > 0)
        YButton("Cortar a ficha nueva", { cutting = ns.selection }, enabled = ns.selection != null)
        YButton("Versiones anteriores", { flush(); ns.historyOpen = true })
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
