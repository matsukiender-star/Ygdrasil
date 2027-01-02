package app.odin.ui.notebook

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.api.ApiResult
import app.odin.core.notebook.Stories
import app.odin.core.notebook.StoryShape
import app.odin.ui.AppState
import app.odin.ui.api
import app.odin.ui.kit.*

/** Empezar una novela, un cuento o la historia de la campaña, con o sin guía. */
@Composable
internal fun NewStoryDialog(state: AppState, ns: NotebookState, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var shape by remember { mutableStateOf<StoryShape?>(Stories.shapes.first()) }
    var guides by remember { mutableStateOf(true) }
    YDialog("Historia larga", onDismiss, maxWidth = 560.dp, actions = {
        YButton("Cancelar", onDismiss)
        YButton("Crear", {
            var first: String? = null
            state.api { c, now -> Stories.create(c, name, shape, guides, now).also { r -> if (r is ApiResult.Ok) first = r.changes.first().id } }
            first?.let(ns::open)
            onDismiss()
        }, kind = YButtonKind.FILLED)
    }) {
        YTextField(name, { name = it }, Modifier.fillMaxWidth(), label = "Título", placeholder = "Historia")
        YPicker("Estructura", shape?.title ?: "Ninguna, empezar en blanco", listOf<StoryShape?>(null) + Stories.shapes, { it?.title ?: "Ninguna, empezar en blanco" }, { shape = it }, Modifier.fillMaxWidth())
        shape?.let { s ->
            YText(s.hint, color = Yg.c.muted)
            s.steps.groupBy { it.part }.forEach { (part, steps) ->
                YText((if (part.isEmpty()) "" else "$part: ") + steps.joinToString(", ") { it.title }, style = Yg.type.small)
            }
            YCheckbox(guides, { guides = it }, "Poner una guía en cada capítulo")
            if (guides) YText("Las guías no salen al exportar «Sin secretos» ni cuentan como palabras.", style = Yg.type.small, color = Yg.c.muted)
        }
        YText("Queda como una carpeta de la Libreta: puedes agregar, quitar y reordenar capítulos cuando quieras.", style = Yg.type.small, color = Yg.c.muted)
    }
}
