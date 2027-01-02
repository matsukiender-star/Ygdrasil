package app.odin.ui.tools

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.odin.core.DmButton
import app.odin.core.DmButtonKind
import app.odin.core.DmButtons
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

    fun press(b: DmButton) {
        val c = app.campaign ?: return
        DmButtons.problem(c, b)?.let { return app.notify(it) }
        when (b.kind) {
            DmButtonKind.ROLL -> app.rollAll(DmButtons.rolls(b.name, b.value), b.hidden)
            DmButtonKind.TABLE -> rollTable(c.tables.first { it.id == b.value })
            DmButtonKind.ENTRY -> app.openEntryId = b.value
            DmButtonKind.SOUND -> app.sounds.toggle(c.sounds.first { it.id == b.value })
        }
    }

    fun saveButton(b: DmButton) = app.update { c -> c.copy(buttons = if (c.buttons.any { it.id == b.id }) c.buttons.map { if (it.id == b.id) b else it } else c.buttons + b, updatedAt = nowMillis()) }
    fun deleteButton(id: String) = app.update { c -> c.copy(buttons = c.buttons.filter { it.id != id }, updatedAt = nowMillis()) }
    fun moveButton(id: String, to: Int) = app.update { c ->
        val b = c.buttons.firstOrNull { it.id == id }
        if (b == null || to !in c.buttons.indices) c else c.copy(buttons = (c.buttons - b).toMutableList().apply { add(to, b) }, updatedAt = nowMillis())
    }

    /** Agrega las de fábrica que falten, por nombre. */
    fun addStarters() = app.update { c ->
        c.copy(tables = c.tables + RandomTables.starters.filter { s -> c.tables.none { it.name == s.name } }.map { it.copy(id = newId("tab")) }, updatedAt = nowMillis())
    }
}
