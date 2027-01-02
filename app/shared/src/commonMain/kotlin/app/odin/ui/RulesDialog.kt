package app.odin.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.system.RenglonReferencia
import app.odin.core.system.SystemTemplate
import app.odin.core.system.TablaReferencia
import app.odin.core.system.isGeneric
import app.odin.core.system.rules
import app.odin.ui.kit.*

/** Los estados y las tablas de consulta del sistema que contienen [query], en el nombre, el texto o el título de la tabla. */
internal fun rulesFor(t: SystemTemplate, query: String): List<TablaReferencia> {
    val states = TablaReferencia("Estados", t.combate.estados.filter { it.texto.isNotBlank() }.map { RenglonReferencia(it.nombre, it.texto) })
    val q = plain(query)
    return (listOf(states) + t.referencia)
        .map { table -> if (q in plain(table.titulo)) table else table.copy(renglones = table.renglones.filter { q in plain(it.nombre) || q in plain(it.texto) }) }
        .filter { it.renglones.isNotEmpty() }
}

private const val ACCENTS = "áéíóúü"

/** Minúsculas y sin acentos, para que «critico» encuentre «crítico». */
private fun plain(s: String) = s.trim().lowercase().map { ch -> ACCENTS.indexOf(ch).let { if (it < 0) ch else "aeiouu"[it] } }.joinToString("")

/** Pantalla del DM: consulta rápida de reglas del sistema de la campaña, con buscador. */
@Composable
fun RulesDialog(state: AppState, c: Campaign) {
    val close = { state.rulesOpen = false }
    var query by remember { mutableStateOf("") }
    val tables = remember(c.rules, query) { rulesFor(c.rules, query) }
    var editing by remember { mutableStateOf(false) }
    if (editing) return SystemEditorDialog(state, c) { editing = false }
    YDialog("Reglas a la mano", close, actions = {
        // El de D&D trae clases y hoja propias: lo que se edita es una plantilla de las genéricas.
        if (!state.tableView && state.playerFilePath == null && c.rules.isGeneric) YButton("Editar el sistema", { editing = true })
        YButton("Cerrar", close)
    }) {
        YTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = "Buscar: cobertura, caída, asustado…")
        if (tables.isEmpty()) YText(if (query.isBlank()) "Este sistema no trae reglas de consulta." else "Nada coincide con \"${query.trim()}\".", color = Yg.c.muted)
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            tables.forEach { table ->
                item { YText(table.titulo.uppercase(), Modifier.padding(top = 8.dp), style = Yg.type.label, color = Yg.c.accent) }
                items(table.renglones) { r ->
                    // Un dato corto (una CD, una CA) va en el mismo renglón; una regla, abajo de su nombre.
                    if (r.texto.length <= 6) Row(Modifier.fillMaxWidth()) {
                        YText(r.nombre, Modifier.weight(1f))
                        YText(r.texto, style = Yg.type.label)
                    } else Column(Modifier.fillMaxWidth()) {
                        YText(r.nombre, style = Yg.type.label)
                        YText(r.texto, color = Yg.c.muted)
                    }
                }
            }
            if (tables.isNotEmpty() && c.rules.fuente.isNotBlank()) item {
                YText("Fuente: " + listOf(c.rules.fuente, c.rules.licencia, c.rules.autor).distinct().joinToString(" · "), style = Yg.type.small, color = Yg.c.muted)
            }
        }
    }
}
