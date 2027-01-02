package app.odin.ui.world

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.world.Glossary
import app.odin.ui.AppState
import app.odin.ui.kit.*
import app.odin.ui.tools.ToolButtons

/** Los términos de la campaña de la A a la Z. */
@Composable
fun GlossaryScreen(state: AppState, c: Campaign) {
    val colors = Yg.c
    var query by remember { mutableStateOf("") }
    var all by remember { mutableStateOf(true) }
    val groups = remember(c.entries, query, all) { Glossary.of(c, query, all) }
    Column(Modifier.fillMaxSize().background(colors.surface, YShape).border(1.dp, colors.line, YShape).padding(16.dp), Arrangement.spacedBy(10.dp)) {
        ToolButtons {
            YText("GLOSARIO", style = Yg.type.title)
            YTextField(query, { query = it }, Modifier.width(240.dp), placeholder = "Buscar…")
            if (!state.tableView) YButton("Término", {
                val e = state.newEntry(Category.NOTE, name = query.trim().ifBlank { "Término nuevo" })
                state.saveEntry(e.copy(tags = e.tags + Glossary.TAG))
            }, icon = Icons.Outlined.Add)
            YCheckbox(all, { all = it }, "Incluir las fichas con resumen")
        }
        if (groups.isEmpty()) YText("Aquí salen los términos de tu mundo. Un término es una nota con la etiqueta «${Glossary.TAG}»; su resumen es el significado.", color = colors.muted)
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            groups.forEach { (letter, entries) ->
                item(key = letter.toString()) { YText("$letter", style = Yg.type.title, color = colors.accent) }
                items(entries, key = { it.id }) { e ->
                    Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { state.openEntryId = e.id }.padding(horizontal = 8.dp, vertical = 4.dp)) {
                        YText(e.name + if (Glossary.isTerm(e)) "" else "  (${e.category.singular.lowercase()})", style = Yg.type.label)
                        YText(if (e.summary.isBlank()) "Sin significado todavía." else mentionDisplay(e.summary), color = colors.muted)
                    }
                }
            }
        }
    }
}
