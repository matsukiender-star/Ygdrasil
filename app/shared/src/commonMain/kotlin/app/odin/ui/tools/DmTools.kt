package app.odin.ui.tools

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.odin.core.newId
import app.odin.core.nowMillis
import app.odin.core.table.RandomTable
import app.odin.core.table.RandomTables
import app.odin.core.table.TableResult
import app.odin.ui.AppState

/** Estado de las herramientas del DM. Dura mientras la campaña esté abierta; lo que se guarda vive en la campaña. */
class DmTools(private val app: AppState) {
    var tableId by mutableStateOf<String?>(null)
    /** Lo que han dado las tablas, lo más nuevo primero. */
    val tableLog = mutableStateListOf<TableResult>()

    fun reset() {
        tableId = null
        tableLog.clear()
    }

    fun rollTable(t: RandomTable): TableResult? {
        val r = RandomTables.roll(t, app.campaign?.tables.orEmpty()) ?: return null.also { app.notify("\"${t.name}\" no tiene renglones") }
        tableLog.add(0, r)
        while (tableLog.size > 50) tableLog.removeAt(tableLog.lastIndex)
        return r
    }

    fun saveTable(t: RandomTable) = app.update("table:${t.id}") { c ->
        val known = c.tables.any { it.id == t.id }
        c.copy(tables = if (known) c.tables.map { if (it.id == t.id) t else it } else c.tables + t, updatedAt = nowMillis())
    }

    fun newTable() = RandomTable(newId("tab"), "Tabla ${(app.campaign?.tables?.size ?: 0) + 1}").also { saveTable(it); tableId = it.id }

    fun deleteTable(id: String) {
        app.update { c -> c.copy(tables = c.tables.filter { it.id != id }, updatedAt = nowMillis()) }
        app.notify("Tabla borrada. Se puede deshacer.")
    }

    /** Agrega las de fábrica que falten, por nombre. */
    fun addStarters() = app.update { c ->
        c.copy(tables = c.tables + RandomTables.starters.filter { s -> c.tables.none { it.name == s.name } }.map { it.copy(id = newId("tab")) }, updatedAt = nowMillis())
    }
}
