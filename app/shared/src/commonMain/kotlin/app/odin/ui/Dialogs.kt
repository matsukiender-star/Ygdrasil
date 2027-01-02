@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.DiceFormula
import app.odin.core.FoundElsewhere
import app.odin.core.FoundKind
import app.odin.core.Search
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat

/** Lleva a la página, la sesión o el recurso encontrado. */
internal fun openFound(state: AppState, f: FoundElsewhere) = when (f.kind) {
    FoundKind.PAGE -> { navigateToTab(state, Tab.NOTEBOOK); state.notebook.open(f.id) }
    FoundKind.SESSION -> { navigateToTab(state, Tab.SESSIONS); state.sessionUi.selectedId = f.id }
    FoundKind.LIBRARY -> { state.libraryQuery = f.title; navigateToTab(state, Tab.LIBRARY) }
}

/** Ctrl+K: busca fichas (se abren a un lado), páginas de la Libreta, sesiones y la Biblioteca. */
@Composable
fun SearchDialog(state: AppState, c: Campaign) {
    var q by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val results = Search.run(c, q, 40)
    val elsewhere = remember(c, q) { Search.elsewhere(c, q) }
    val colors = Yg.c
    val query = q.trim()
    val quickActions = buildList {
        if (app.odin.core.AppLink.parse(query) != null) add("Ir al enlace" to { state.searchOpen = false; state.openLink(query); Unit })
        if (query.isNotEmpty()) {
            Category.entries.forEach { category ->
                val label = if (category == Category.PLAYER) "Nuevo personaje" else "Nueva ${category.singular}"
                if (label.contains(query, ignoreCase = true) || category.plural.contains(query, ignoreCase = true)) {
                    add(label to { if (category == Category.PLAYER) state.openPlayerSheet(state.newEntry(category).id) else state.newEntry(category); state.searchOpen = false })
                }
            }
            Tab.entries.forEach { tab ->
                val label = "Ir a ${tab.label}"
                if (label.contains(query, ignoreCase = true) || tab.label.contains(query, ignoreCase = true)) {
                    add(label to { navigateToTab(state, tab); state.searchOpen = false })
                }
            }
            DiceFormula.find(query)?.let { formula ->
                add("Tirar $formula" to { state.roll(formula.toString() to formula.toString()); state.searchOpen = false })
            }
            if ("Nueva sesión".contains(query, ignoreCase = true) || "sesion".contains(query, ignoreCase = true)) {
                add("Nueva sesión" to { newSession(state); state.searchOpen = false })
            }
        }
    }

    YDialog(
        title = "Buscar en la campaña",
        onDismiss = { state.searchOpen = false },
        actions = { YButton("Cerrar", onClick = { state.searchOpen = false }) },
    ) {
        quickActions.forEach { (label, action) ->
            Row(
                Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.accent, YShape)
                    .clickable(onClick = action).padding(horizontal = 10.dp, vertical = 8.dp),
            ) { YText(label, color = colors.accent, style = Yg.type.label) }
        }
        YTextField(
            q,
            { q = it },
            Modifier.fillMaxWidth().focusRequester(focus),
            placeholder = "Fichas, Libreta, sesiones y Biblioteca…",
        )
        Column(
            Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            results.forEach { e ->
                Row(
                    Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape)
                        .clickable {
                            state.openEntryId = e.id
                            state.searchOpen = false
                        }.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(Yg.cat(e.category)))
                    YText(e.name, modifier = Modifier.weight(1f), maxLines = 1)
                    YText(e.category.displaySingular(), style = Yg.type.small, color = colors.muted, maxLines = 1)
                }
            }
            elsewhere.forEach { f ->
                Column(
                    Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape)
                        .clickable { openFound(state, f); state.searchOpen = false }.padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        YText(f.title, modifier = Modifier.weight(1f), maxLines = 1)
                        YText(f.kind.label, style = Yg.type.small, color = colors.muted, maxLines = 1)
                    }
                    if (f.snippet.isNotEmpty()) YText(f.snippet, style = Yg.type.small, color = colors.muted, maxLines = 2)
                }
            }
            if (results.isEmpty() && elsewhere.isEmpty()) YText("Sin resultados.", color = colors.muted, modifier = Modifier.padding(8.dp))
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

@Composable
fun ShortcutsDialog(state: AppState) {
    val bindings = Shortcuts.bindings(state.settings.shortcuts)
    YDialog(
        title = "Atajos de teclado",
        onDismiss = { state.shortcutsOpen = false },
        actions = { YButton("Cerrar", onClick = { state.shortcutsOpen = false }) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ShortcutAction.entries.forEach { action ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    YText(action.label)
                    YText(Shortcuts.describe(bindings.getValue(action)), color = Yg.c.muted)
                }
            }
        }
    }
}
