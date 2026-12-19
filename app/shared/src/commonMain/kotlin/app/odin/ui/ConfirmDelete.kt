package app.odin.ui

import androidx.compose.runtime.Composable
import app.odin.core.api.ApiResult
import app.odin.core.api.CampaignApi
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YText

/** El atajo de deshacer como lo tiene configurado el DM ("Ctrl+Z" de fábrica). */
fun AppState.undoKey(): String = Shortcuts.describe(Shortcuts.bindings(settings.shortcuts).getValue(ShortcutAction.UNDO))

/** Confirmación única para eliminar: "Eliminar" / "Cancelar". Quien la usa debe dejar el cambio dentro de `state.update` para poder deshacerlo. */
@Composable
fun ConfirmDeleteDialog(state: AppState, title: String, what: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    YDialog(title, onDismiss, actions = {
        YButton("Eliminar", onClick = { onDismiss(); onConfirm() }, kind = YButtonKind.DANGER)
        YButton("Cancelar", onClick = onDismiss)
    }) { YText("Se eliminará $what. Puedes deshacerlo con ${state.undoKey()}.") }
}

/** Duplica una ficha (se puede deshacer) y abre la copia. */
fun duplicateEntry(state: AppState, id: String) {
    var copyId: String? = null
    state.api { c, now ->
        CampaignApi.duplicateEntry(c, id, now).also { r -> if (r is ApiResult.Ok) copyId = r.changes.firstOrNull()?.id }
    }
    copyId?.let { state.openEntryId = it; state.notify("Se duplicó la ficha; la copia ya está abierta") }
}

/** Archiva o desarchiva una ficha (se puede deshacer). */
fun toggleArchive(state: AppState, id: String) = state.update { camp ->
    camp.copy(entries = camp.entries.map { if (it.id == id) it.copy(archived = !it.archived) else it })
}
