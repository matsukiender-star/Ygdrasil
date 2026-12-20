@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

/** Acciones de la barra y menú de formato/inserción del editor nativo. */
internal enum class EditorMenuAction(val label: String, val group: String) {
    BOLD("Negrita (Ctrl+B)", "Formato"),
    ITALIC("Cursiva (Ctrl+I)", "Formato"),
    STRIKE("Tachado", "Formato"),
    H1("Título 1", "Párrafo"),
    H2("Título 2", "Párrafo"),
    H3("Título 3", "Párrafo"),
    BULLET("Lista con viñetas", "Párrafo"),
    NUMBERED("Lista numerada", "Párrafo"),
    TASK("Lista de tareas", "Párrafo"),
    QUOTE("Cita", "Párrafo"),
    INSERT_TABLE("Insertar tabla", "Insertar"),
    INSERT_IMAGE("Insertar imagen", "Insertar"),
    INSERT_READ("Caja: Leer en voz alta", "Insertar"),
    INSERT_CHECK("Caja: Prueba (CD)", "Insertar"),
    INSERT_SECRET("Caja: Secreto", "Insertar"),
    INSERT_CODE("Bloque de código", "Insertar"),
}

/** Barra adaptable en `FlowRow` (nunca se corta a la derecha), sin Material 3 ni emojis de sistema. */
@Composable
internal fun EditorToolbar(
    onAction: (EditorMenuAction) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    canUndo: Boolean,
    canRedo: Boolean,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier
            .fillMaxWidth()
            .focusProperties { canFocus = false },
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        ToolbarBtn("B") { onAction(EditorMenuAction.BOLD) }
        ToolbarBtn("I") { onAction(EditorMenuAction.ITALIC) }
        ToolbarBtn("S") { onAction(EditorMenuAction.STRIKE) }
        ToolbarBtn("H1") { onAction(EditorMenuAction.H1) }
        ToolbarBtn("H2") { onAction(EditorMenuAction.H2) }
        ToolbarBtn("• Lista") { onAction(EditorMenuAction.BULLET) }
        ToolbarBtn("☐ Tarea") { onAction(EditorMenuAction.TASK) }
        ToolbarBtn("Cita") { onAction(EditorMenuAction.QUOTE) }
        ToolbarBtn("Tabla") { onAction(EditorMenuAction.INSERT_TABLE) }
        ToolbarBtn("Imagen") { onAction(EditorMenuAction.INSERT_IMAGE) }
        ToolbarBtn("Leer") { onAction(EditorMenuAction.INSERT_READ) }
        ToolbarBtn("CD") { onAction(EditorMenuAction.INSERT_CHECK) }
        ToolbarBtn("Secreto") { onAction(EditorMenuAction.INSERT_SECRET) }
        ToolbarBtn("Código") { onAction(EditorMenuAction.INSERT_CODE) }
        if (canUndo) ToolbarBtn("↶", onUndo)
        if (canRedo) ToolbarBtn("↷", onRedo)
    }
}

@Composable
private fun ToolbarBtn(label: String, onClick: () -> Unit) {
    val colors = Yg.c
    Box(
        Modifier
            .focusProperties { canFocus = false }
            .background(colors.surface, YShape)
            .border(1.dp, colors.line, YShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        YText(label, style = Yg.type.small, color = colors.text, maxLines = 1)
    }
}
