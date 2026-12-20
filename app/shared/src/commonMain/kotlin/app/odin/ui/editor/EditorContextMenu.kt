package app.odin.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

/** Acciones del menú contextual estilo Obsidian (Formato, Párrafo, Insertar). */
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
    INSERT_READ("Caja: Leer en voz alta", "Insertar"),
    INSERT_CHECK("Caja: Prueba (CD)", "Insertar"),
    INSERT_SECRET("Caja: Secreto", "Insertar"),
    INSERT_CODE("Bloque de código", "Insertar"),
}

/** Barra/menú compacto sin componentes Material 3 que no roba el foco del editor. */
@Composable
internal fun EditorToolbar(
    onAction: (EditorMenuAction) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    canUndo: Boolean,
    canRedo: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = Yg.c
    Row(
        modifier
            .fillMaxWidth()
            .focusProperties { canFocus = false },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ToolbarBtn("B") { onAction(EditorMenuAction.BOLD) }
        ToolbarBtn("I") { onAction(EditorMenuAction.ITALIC) }
        ToolbarBtn("S") { onAction(EditorMenuAction.STRIKE) }
        ToolbarBtn("H2") { onAction(EditorMenuAction.H2) }
        ToolbarBtn("•") { onAction(EditorMenuAction.BULLET) }
        ToolbarBtn("☑") { onAction(EditorMenuAction.TASK) }
        ToolbarBtn("Tabla") { onAction(EditorMenuAction.INSERT_TABLE) }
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
