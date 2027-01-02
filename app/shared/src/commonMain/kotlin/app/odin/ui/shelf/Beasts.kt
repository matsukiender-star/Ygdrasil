package app.odin.ui.shelf

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.core.ContentPacks
import app.odin.core.Shelf
import app.odin.core.SrdCreatures
import app.odin.core.nowMillis
import app.odin.ui.AppState
import app.odin.ui.MarkdownText
import app.odin.ui.Tab
import app.odin.ui.kit.*
import app.odin.ui.navigateToTab
import app.odin.ui.tools.ToolButtons

/** El candado de la esquina de la repisa. Sin la llave no dice mucho. */
@Composable
internal fun ShelfLock(state: AppState, modifier: Modifier = Modifier) {
    if (state.settings.beastsFree) return
    Box(modifier) {
        YIconButton(Icons.Outlined.Lock, "Un candado", onClick = {
            if (state.settings.oldKey) { state.changeAppSettings(state.settings.copy(beastsFree = true)); state.notify("Has liberado a las bestias") }
            else state.notify("Está cerrado. Algo respira adentro.")
        })
    }
}

/** El Libro de Monstruos: las criaturas de todas las campañas. */
@Composable
internal fun BeastsDialog(state: AppState, onDismiss: () -> Unit) {
    var search by remember { mutableStateOf("") }
    val beasts = remember(state.campaigns, search) { Shelf.beasts(state.campaigns, search) }
    var chosen by remember { mutableStateOf<String?>(null) }
    val one = beasts.firstOrNull { it.entry.id == chosen } ?: beasts.firstOrNull()
    YLargeOverlay(onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            YText("LIBRO DE MONSTRUOS", Modifier.weight(1f), style = Yg.type.title)
            YTextField(search, { search = it }, Modifier.width(280.dp), placeholder = "Buscar por nombre, tipo o campaña")
            YButton("Cerrar", onDismiss)
        }
        if (one == null) return@YLargeOverlay YText(if (search.isBlank()) "Todavía no hay criaturas en ninguna campaña." else "Nada con ese nombre.", color = Yg.c.muted)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LazyColumn(Modifier.width(340.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(beasts, key = { it.campaign.id + it.entry.id }) { b ->
                    Column(Modifier.fillMaxWidth().border(if (b == one) 2.dp else 1.dp, if (b == one) Yg.c.accent else Yg.c.line, YShape).clickable(role = Role.Button) { chosen = b.entry.id }.padding(10.dp)) {
                        YText(b.entry.name, style = Yg.type.label)
                        YText(listOf(SrdCreatures.effectiveCr(b.entry).let { if (it.isBlank()) "" else "VD $it" }, b.campaign.name).filter { it.isNotBlank() }.joinToString(" · "), style = Yg.type.small, color = Yg.c.muted)
                    }
                }
            }
            val e = one.entry
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                YText(e.name.uppercase(), style = Yg.type.title)
                YText(listOf(SrdCreatures.effectiveType(e), SrdCreatures.effectiveSize(e)).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "Criatura" }, color = Yg.c.muted)
                e.stats?.let { s -> YText("CA ${s.armorClass} · ${s.hitPoints} PG" + SrdCreatures.effectiveCr(e).let { if (it.isBlank()) "" else " · VD $it" }) }
                e.stats?.attacks?.forEach { a -> YText("${a.name}: ${a.bonus} · ${a.damage}", style = Yg.type.small) }
                if (e.summary.isNotBlank()) YText(app.odin.core.Mentions.display(e.summary, one.campaign))
                CompositionLocalProvider(LocalMentionCampaign provides one.campaign) { if (e.body.isNotBlank()) MarkdownText(e.body) }
                ToolButtons {
                    YButton("Abrir en «${one.campaign.name}»", { onDismiss(); state.openCampaign(one.campaign); navigateToTab(state, Tab.BESTIARY); state.openEntryId = e.id })
                    val others = state.campaigns.filter { it.id != one.campaign.id }
                    if (others.isNotEmpty()) YPicker(null, "Copiar a otra campaña…", others, { it.name }, { to ->
                        runCatching {
                            val pack = ContentPacks.make(one.campaign, e.name, setOf(e.id), emptySet(), system = false, secrets = true)
                            state.repo.save(ContentPacks.import(state.repo.load(to.id) ?: to, pack, nowMillis()))
                        }.onSuccess { state.refresh(); state.notify("${e.name} ya está en «${to.name}», sin su imagen") }.onFailure { state.notify("No se pudo copiar: ${it.message}") }
                    }, Modifier.widthIn(max = 300.dp))
                }
                if (e.credit.isNotBlank()) YText(e.credit, style = Yg.type.small, color = Yg.c.muted)
            }
        }
    }
}
