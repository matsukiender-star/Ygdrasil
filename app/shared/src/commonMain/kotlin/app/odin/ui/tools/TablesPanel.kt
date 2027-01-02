package app.odin.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.table.RandomTables
import app.odin.core.table.TableResult
import app.odin.ui.AppState
import app.odin.ui.kit.*
import app.odin.ui.rememberNotifyingClipboardManager

/** Tablas al azar del DM: se escriben o se pegan, un renglón por línea, y se tiran. */
@Composable
internal fun TablesPanel(state: AppState, c: Campaign) {
    val tools = state.tools
    val table = c.tables.firstOrNull { it.id == tools.tableId } ?: c.tables.firstOrNull()
    val muted = Yg.c.muted
    ToolFrame(table?.id, list = {
        ToolButtons {
            YButton("Nueva tabla", { tools.newTable() }, icon = Icons.Outlined.Add)
            if (RandomTables.starters.any { s -> c.tables.none { it.name == s.name } }) YButton("Agregar las de ejemplo", { tools.addStarters() })
        }
        c.tables.forEach { t -> ToolRow(t.name.ifBlank { "Sin nombre" }, if (t.rows.isEmpty()) "Vacía" else "d${t.faces} · ${t.rows.size} renglones", t.id == table?.id) { tools.tableId = t.id } }
    }) {
        if (table == null) {
            YText("TUS TABLAS AL AZAR", style = Yg.type.title)
            YText("Escribe o pega una tabla y tírala cuando haga falta: encuentros, nombres, tesoros, lo que quieras.", color = muted)
            return@ToolFrame
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = androidx.compose.ui.Alignment.Bottom) {
            YTextField(table.name, { tools.saveTable(table.copy(name = it)) }, Modifier.weight(1f), label = "Nombre")
            YButton("Tirar d${table.faces}", { tools.rollTable(table) }, kind = YButtonKind.FILLED, icon = Icons.Outlined.Casino, enabled = table.rows.isNotEmpty())
        }
        tools.tableLog.take(5).forEachIndexed { i, r -> ResultCard(state, r, i == 0) }
        // El texto se queda como lo escribe la persona; la tabla sale de él.
        var text by remember(table.id) { mutableStateOf(RandomTables.write(table.rows)) }
        LaunchedEffect(table.rows) { if (RandomTables.parse(text) != table.rows) text = RandomTables.write(table.rows) } // deshacer
        YTextField(text, { text = it; tools.saveTable(table.copy(rows = RandomTables.parse(it))) }, Modifier.fillMaxWidth().heightIn(min = 180.dp), label = "Renglones, uno por línea", singleLine = false)
        val missing = RandomTables.missing(table, c.tables)
        if (missing.isNotEmpty()) YText("No hay ninguna tabla llamada: ${missing.joinToString(", ")}.", style = Yg.type.small, color = Yg.c.danger)
        YText("Con números («1-3 Lobos», «4. Nada») cada renglón dice qué tan seguido sale; sin números, todos salen igual. {2d6} se tira solo y [Otra tabla] tira esa tabla.", style = Yg.type.small, color = muted)
        if (table.fuente.isNotBlank()) YText("Fuente: ${table.fuente} · ${table.licencia} · ${table.autor}", style = Yg.type.small, color = muted)
        ToolButtons {
            YButton("Compartir", { state.packDraft = PackDraft(tableIds = setOf(table.id)) })
            YButton("Borrar tabla", { tools.deleteTable(table.id) })
        }
    }
}

@Composable
private fun ResultCard(state: AppState, r: TableResult, newest: Boolean) {
    val clip = rememberNotifyingClipboardManager(state)
    Column(Modifier.fillMaxWidth().background(Yg.c.bg, YShape).padding(10.dp), Arrangement.spacedBy(6.dp)) {
        YText("${r.table} · ${r.number}", style = Yg.type.small, color = Yg.c.muted)
        YText(r.text, color = if (newest) Yg.c.text else Yg.c.muted)
        if (newest) ToolButtons {
            YButton("Copiar", { clip.setText(AnnotatedString(r.text)) })
            YButton("Anotar", { state.sessionUi.addQuickNote("${r.table}: ${r.text}") })
        }
    }
}
