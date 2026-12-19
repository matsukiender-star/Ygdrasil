package app.odin.ui.notebook

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.api.CampaignApi
import app.odin.core.notebook.Page
import app.odin.core.notebook.PageFile
import app.odin.ui.AppState
import app.odin.ui.api
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

/** "aaaa-mm-dd hh:mm" (UTC) desde milisegundos de época. */
internal fun stamp(ms: Long): String {
    val days = ms.floorDiv(86_400_000L)
    val z = days + 719_468
    val era = z.floorDiv(146_097L)
    val doe = z - era * 146_097
    val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val d = doy - (153 * mp + 2) / 5 + 1
    val m = if (mp < 10) mp + 3 else mp - 9
    val y = yoe + era * 400 + if (m <= 2) 1 else 0
    val min = ms.floorMod(86_400_000L) / 60_000
    fun two(n: Long) = n.toString().padStart(2, '0')
    return "$y-${two(m)}-${two(d)} ${two(min / 60)}:${two(min % 60)} UTC"
}

private fun Long.floorMod(o: Long) = ((this % o) + o) % o

/** Versiones anteriores de la página (`libreta/.historial/`): fecha, vista del texto y "Restaurar". Restaurar es un paso que se puede deshacer. */
@Composable
internal fun PageHistoryDialog(state: AppState, c: Campaign, page: Page, onDismiss: () -> Unit) {
    val dates = remember(page.id) { state.repo.pageHistory(c.id, page.id) }
    var picked by remember { mutableStateOf(dates.firstOrNull()) }
    val body = remember(picked) { picked?.let { at -> state.repo.pageVersion(c.id, page.id, at)?.let { PageFile.parse(page.path, it) { page.id }.body } } }
    YDialog("Versiones anteriores", onDismiss, actions = {
        YButton("Cerrar", onDismiss)
        YButton("Restaurar", {
            body?.let { b ->
                state.api { cc, now -> CampaignApi.updatePage(cc, cc.pages.first { it.id == page.id }.copy(body = b), now) }
                state.notify("Versión restaurada. Ctrl+Z la deshace.")
            }
            onDismiss()
        }, enabled = body != null, kind = YButtonKind.FILLED)
    }, maxWidth = 760.dp) {
        if (dates.isEmpty()) {
            YText("Esta página todavía no tiene versiones anteriores. Se guarda una cada vez que cambia (como máximo cada 10 minutos).", color = Yg.c.muted)
            return@YDialog
        }
        YText("Elige una fecha para ver cómo estaba la página. Las últimas 30 se conservan.", style = Yg.type.small, color = Yg.c.muted)
        Column(Modifier.fillMaxWidth().heightIn(max = 120.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            dates.forEach { at ->
                YText(
                    stamp(at), Modifier.fillMaxWidth().clickable(role = Role.Button) { picked = at }.padding(vertical = 4.dp),
                    color = if (at == picked) Yg.c.accent else Yg.c.text,
                )
            }
        }
        Column(Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
            YText(body?.ifBlank { "(página vacía)" } ?: "No se pudo leer esa versión.", style = Yg.type.small)
        }
    }
}
