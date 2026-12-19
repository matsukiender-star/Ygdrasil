package app.odin.ui.notebook

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.notebook.Page
import app.odin.ui.AppState
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

private val conflictTitle = Regex("^(.*) \\(conflicto \\d{4}-\\d{2}-\\d{2} \\d{4}\\)$")

/** El otro lado del conflicto de [page]: la copia si [page] es el original, o el original si [page] es la copia. */
internal fun conflictPartner(c: Campaign, page: Page): Page? {
    val base = conflictTitle.matchEntire(page.title)?.groupValues?.get(1)
    if (base != null) return c.pages.firstOrNull { it.title == base && it.id != page.id }
    return c.pages.firstOrNull { conflictTitle.matchEntire(it.title)?.groupValues?.get(1) == page.title }
}

/**
 * Franja de aviso cuando el `.md` cambió fuera de la app y se guardó una copia "(conflicto …)".
 * Antes de recargar, ofrece leer las dos versiones; después, abrir la otra.
 */
@Composable
internal fun ConflictNotice(state: AppState, ns: NotebookState, c: Campaign, page: Page) {
    val partner = conflictPartner(c, page)
    val fresh = state.conflicts.any { "\"${page.title}\"" in it }
    if (partner == null && !fresh) return
    val colors = Yg.c
    Row(
        Modifier.fillMaxWidth().background(colors.surface, YShape).border(1.dp, colors.danger, YShape).padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (partner != null) {
            YText("Esta página tiene dos versiones: la tuya y la que cambió fuera de la app.", Modifier.weight(1f))
            YButton("Abrir \"${partner.title.take(30)}\"", { ns.open(partner.id) })
        } else {
            YText("Esta página cambió fuera de la app. Tu versión se guardó como copia y la otra quedó intacta.", Modifier.weight(1f))
            YButton("Ver las dos versiones", { state.reloadFromDisk() })
        }
    }
}
