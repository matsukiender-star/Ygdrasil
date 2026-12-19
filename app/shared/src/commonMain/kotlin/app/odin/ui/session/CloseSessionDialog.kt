package app.odin.ui.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.notebook.NoteAction
import app.odin.core.notebook.SessionFlow
import app.odin.ui.AppState
import app.odin.ui.api
import app.odin.ui.displaySingular
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg

/** "Cerrar sesión": pasa las notas rápidas una por una (crear ficha, agregar a una ficha, al diario o descartar) y al final cierra. */
@Composable
fun CloseSessionDialog(state: AppState, c: Campaign) {
    val ui = state.sessionUi
    val s = c.sessions.firstOrNull { it.id == ui.closingId } ?: return
    val note = s.quickNotes.firstOrNull { !it.processed }
    val left = s.quickNotes.count { !it.processed }
    var category by remember(note?.id) { mutableStateOf(Category.NOTE) }
    var name by remember(note?.id) { mutableStateOf(note?.text?.take(40).orEmpty()) }
    fun act(a: NoteAction) { if (note != null) state.api { cc, now -> SessionFlow.processNote(cc, s.id, note.id, a, now) } }
    YDialog(
        "Cerrar sesión ${s.number}",
        onDismiss = { ui.closingId = null },
        actions = {
            YButton("Cancelar", { ui.closingId = null })
            YButton("Cerrar sesión", { ui.close(s.id) }, kind = YButtonKind.FILLED, enabled = note == null)
        },
    ) {
        if (note == null) YText("No quedan notas rápidas por procesar. Al cerrar, la sesión pasa a Jugada y lo que no se jugó queda como pendiente.")
        else {
            YText("Nota ${s.quickNotes.size - left + 1} de ${s.quickNotes.size}", style = Yg.type.small, color = Yg.c.muted)
            YText(note.text, style = Yg.type.heading)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = androidx.compose.ui.Alignment.Bottom) {
                YPicker("Categoría", category.displaySingular(), Category.entries.toList(), { it.displaySingular() }, { category = it })
                YTextField(name, { name = it }, Modifier.weight(1f), label = "Nombre de la ficha")
                YButton("Crear ficha", { act(NoteAction.NewEntry(category, name.ifBlank { note.text.take(40) })) })
            }
            YPicker("Agregar a una ficha", "Elegir ficha…", c.entries.sortedBy { it.name.lowercase() }, { it.name }, { act(NoteAction.AppendTo(it.id)) })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                YButton("Al diario", { act(NoteAction.ToDiary) })
                YButton("Descartar", { act(NoteAction.Discard) }, kind = YButtonKind.DANGER)
            }
        }
    }
}
