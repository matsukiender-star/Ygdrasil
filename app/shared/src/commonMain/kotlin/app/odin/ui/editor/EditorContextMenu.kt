@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import app.odin.ui.kit.EscapeEffect
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

/** Acciones de la barra y menú contextual estilo Obsidian (sin Material 3 ni robo de foco). */
internal enum class EditorMenuAction(val label: String, val shortcut: String = "") {
    BOLD("Negrita", "Ctrl+B"),
    ITALIC("Cursiva", "Ctrl+I"),
    STRIKE("Tachado", "Ctrl+Shift+X"),
    CODE_INLINE("Código en línea"),
    H1("Título 1"),
    H2("Título 2"),
    H3("Título 3"),
    H4("Título 4"),
    H5("Título 5"),
    H6("Título 6"),
    PARAGRAPH("Cuerpo"),
    BULLET("Lista con viñetas"),
    NUMBERED("Lista numerada"),
    TASK("Lista de tareas"),
    QUOTE("Cita"),
    INSERT_TABLE("Tabla"),
    INSERT_IMAGE("Imagen…"),
    INSERT_MENTION("Mención a una ficha"),
    INSERT_READ("Leer en voz alta"),
    INSERT_CHECK("Prueba (CD)"),
    INSERT_SECRET("Secreto"),
    INSERT_ENCOUNTER("Encuentro"),
    INSERT_QUESTION("Pregunta"),
    INSERT_HR("Regla horizontal"),
    INSERT_CODE("Bloque de código"),
    CUT("Cortar", "Ctrl+X"),
    COPY("Copiar", "Ctrl+C"),
    COPY_PLAIN("Copiar como texto plano"),
    PASTE("Pegar", "Ctrl+V"),
    SELECT_ALL("Seleccionar todo", "Ctrl+A"),
    CUT_TO_ENTRY("Pasar a ficha nueva…"),
}

internal enum class TableMenuAction(val label: String) {
    ROW_ABOVE("Insertar fila arriba"),
    ROW_BELOW("Insertar fila abajo"),
    ROW_DELETE("Borrar fila"),
    COL_LEFT("Insertar columna a la izquierda"),
    COL_RIGHT("Insertar columna a la derecha"),
    COL_DELETE("Borrar columna"),
    ALIGN_LEFT("Alinear a la izquierda"),
    ALIGN_CENTER("Centrar"),
    ALIGN_RIGHT("Alinear a la derecha"),
    DELETE_TABLE("Borrar tabla"),
}

private class AtOffsetProvider(private val offset: IntOffset) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = (anchorBounds.left + offset.x).coerceIn(4, (windowSize.width - popupContentSize.width - 4).coerceAtLeast(4))
        val y = (anchorBounds.top + offset.y).coerceIn(4, (windowSize.height - popupContentSize.height - 4).coerceAtLeast(4))
        return IntOffset(x, y)
    }
}

/** Menú de clic derecho estilo Obsidian con submenús Formato, Párrafo e Insertar. Sin Material 3 y sin robar foco. */
@Composable
internal fun ObsidianContextMenu(
    offsetPx: IntOffset,
    onAction: (EditorMenuAction) -> Unit,
    onDismiss: () -> Unit,
) {
    EscapeEffect(active = true, onDismiss = onDismiss)
    var openGroup by remember { mutableStateOf<String?>(null) }
    val colors = Yg.c

    Popup(
        popupPositionProvider = AtOffsetProvider(offsetPx),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Column(
                Modifier
                    .width(210.dp)
                    .background(colors.surface, YShape)
                    .border(1.dp, colors.line, YShape)
                    .focusProperties { canFocus = false }
                    .padding(vertical = 4.dp),
            ) {
                MenuGroupRow("Formato", openGroup == "formato") { openGroup = "formato" }
                MenuGroupRow("Párrafo", openGroup == "parrafo") { openGroup = "parrafo" }
                MenuGroupRow("Insertar", openGroup == "insertar") { openGroup = "insertar" }
                MenuSeparator()
                MenuActionRow(EditorMenuAction.CUT) { onAction(EditorMenuAction.CUT); onDismiss() }
                MenuActionRow(EditorMenuAction.COPY) { onAction(EditorMenuAction.COPY); onDismiss() }
                MenuActionRow(EditorMenuAction.COPY_PLAIN) { onAction(EditorMenuAction.COPY_PLAIN); onDismiss() }
                MenuActionRow(EditorMenuAction.PASTE) { onAction(EditorMenuAction.PASTE); onDismiss() }
                MenuActionRow(EditorMenuAction.SELECT_ALL) { onAction(EditorMenuAction.SELECT_ALL); onDismiss() }
                MenuSeparator()
                MenuActionRow(EditorMenuAction.CUT_TO_ENTRY) { onAction(EditorMenuAction.CUT_TO_ENTRY); onDismiss() }
            }
            if (openGroup != null) {
                Column(
                    Modifier
                        .width(210.dp)
                        .background(colors.surface, YShape)
                        .border(1.dp, colors.line, YShape)
                        .focusProperties { canFocus = false }
                        .padding(vertical = 4.dp),
                ) {
                    val items = when (openGroup) {
                        "formato" -> listOf(
                            EditorMenuAction.BOLD,
                            EditorMenuAction.ITALIC,
                            EditorMenuAction.STRIKE,
                            EditorMenuAction.CODE_INLINE,
                        )
                        "parrafo" -> listOf(
                            EditorMenuAction.BULLET,
                            EditorMenuAction.NUMBERED,
                            EditorMenuAction.TASK,
                            EditorMenuAction.H1,
                            EditorMenuAction.H2,
                            EditorMenuAction.H3,
                            EditorMenuAction.H4,
                            EditorMenuAction.H5,
                            EditorMenuAction.H6,
                            EditorMenuAction.PARAGRAPH,
                            EditorMenuAction.QUOTE,
                        )
                        else -> listOf(
                            EditorMenuAction.INSERT_TABLE,
                            EditorMenuAction.INSERT_IMAGE,
                            EditorMenuAction.INSERT_MENTION,
                            EditorMenuAction.INSERT_READ,
                            EditorMenuAction.INSERT_CHECK,
                            EditorMenuAction.INSERT_SECRET,
                            EditorMenuAction.INSERT_ENCOUNTER,
                            EditorMenuAction.INSERT_QUESTION,
                            EditorMenuAction.INSERT_HR,
                            EditorMenuAction.INSERT_CODE,
                        )
                    }
                    items.forEach { action ->
                        MenuActionRow(action) { onAction(action); onDismiss() }
                    }
                }
            }
        }
    }
}

/** Menú de clic derecho dentro de una tabla para operar sobre la fila y columna del cursor. */
@Composable
internal fun TableContextMenu(
    offsetPx: IntOffset,
    canDeleteRow: Boolean,
    canDeleteCol: Boolean,
    onAction: (TableMenuAction) -> Unit,
    onDismiss: () -> Unit,
) {
    EscapeEffect(active = true, onDismiss = onDismiss)
    val colors = Yg.c
    Popup(
        popupPositionProvider = AtOffsetProvider(offsetPx),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false),
    ) {
        Column(
            Modifier
                .width(235.dp)
                .background(colors.surface, YShape)
                .border(1.dp, colors.line, YShape)
                .focusProperties { canFocus = false }
                .padding(vertical = 4.dp),
        ) {
            PlainMenuRow(TableMenuAction.ROW_ABOVE.label) { onAction(TableMenuAction.ROW_ABOVE); onDismiss() }
            PlainMenuRow(TableMenuAction.ROW_BELOW.label) { onAction(TableMenuAction.ROW_BELOW); onDismiss() }
            if (canDeleteRow) {
                PlainMenuRow(TableMenuAction.ROW_DELETE.label, danger = true) { onAction(TableMenuAction.ROW_DELETE); onDismiss() }
            }
            MenuSeparator()
            PlainMenuRow(TableMenuAction.COL_LEFT.label) { onAction(TableMenuAction.COL_LEFT); onDismiss() }
            PlainMenuRow(TableMenuAction.COL_RIGHT.label) { onAction(TableMenuAction.COL_RIGHT); onDismiss() }
            if (canDeleteCol) {
                PlainMenuRow(TableMenuAction.COL_DELETE.label, danger = true) { onAction(TableMenuAction.COL_DELETE); onDismiss() }
            }
            MenuSeparator()
            PlainMenuRow(TableMenuAction.ALIGN_LEFT.label) { onAction(TableMenuAction.ALIGN_LEFT); onDismiss() }
            PlainMenuRow(TableMenuAction.ALIGN_CENTER.label) { onAction(TableMenuAction.ALIGN_CENTER); onDismiss() }
            PlainMenuRow(TableMenuAction.ALIGN_RIGHT.label) { onAction(TableMenuAction.ALIGN_RIGHT); onDismiss() }
            MenuSeparator()
            PlainMenuRow(TableMenuAction.DELETE_TABLE.label, danger = true) { onAction(TableMenuAction.DELETE_TABLE); onDismiss() }
        }
    }
}

@Composable
private fun MenuGroupRow(label: String, active: Boolean, onHover: () -> Unit) {
    val colors = Yg.c
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    if (hovered) onHover()
    Row(
        Modifier
            .fillMaxWidth()
            .focusProperties { canFocus = false }
            .hoverable(interaction)
            .background(if (active || hovered) colors.accent.copy(alpha = 0.14f) else colors.surface)
            .clickable(role = Role.Button, onClick = onHover)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        YText(label, style = Yg.type.small, color = colors.text, modifier = Modifier.weight(1f))
        YText("›", style = Yg.type.small, color = colors.muted)
    }
}

@Composable
private fun MenuActionRow(action: EditorMenuAction, onClick: () -> Unit) {
    val colors = Yg.c
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .focusProperties { canFocus = false }
            .hoverable(interaction)
            .background(if (hovered) colors.accent.copy(alpha = 0.14f) else colors.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        YText(action.label, style = Yg.type.small, color = colors.text, modifier = Modifier.weight(1f))
        if (action.shortcut.isNotEmpty()) {
            YText(action.shortcut, style = Yg.type.small, color = colors.muted)
        }
    }
}

@Composable
private fun PlainMenuRow(label: String, danger: Boolean = false, onClick: () -> Unit) {
    val colors = Yg.c
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .focusProperties { canFocus = false }
            .hoverable(interaction)
            .background(if (hovered) colors.accent.copy(alpha = 0.14f) else colors.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        YText(label, style = Yg.type.small, color = if (danger) colors.danger else colors.text, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun MenuSeparator() {
    Spacer(Modifier.fillMaxWidth().padding(vertical = 3.dp).height(1.dp).background(Yg.c.line))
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
