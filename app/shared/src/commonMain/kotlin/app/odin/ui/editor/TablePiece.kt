package app.odin.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.odin.core.editor.Segment
import app.odin.core.editor.TableAlign
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

/**
 * Cuadrícula editable de Compose para tablas GFM.
 * - Texto multilínea con word-wrap dentro de cada celda (reemplaza `\n` por espacio para no romper GFM).
 * - Controles de fila/columna y botón `Eliminar` para borrar la tabla en un clic.
 */
@Composable
internal fun TablePiece(
    segment: Segment.Table,
    selected: Boolean,
    onChange: (headers: List<String>, alignments: List<TableAlign>, rows: List<List<String>>) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Yg.c
    Column(
        modifier
            .fillMaxWidth()
            .border(if (selected) 2.dp else 1.dp, if (selected) colors.accent else colors.line, YShape),
    ) {
        Row(Modifier.fillMaxWidth().background(colors.surface)) {
            segment.headers.forEachIndexed { col, header ->
                TableCellField(
                    value = header,
                    bold = true,
                    onValueChange = { next ->
                        val nextHeaders = segment.headers.toMutableList().also { it[col] = next }
                        onChange(nextHeaders, segment.alignments, segment.rows)
                    },
                    modifier = Modifier.weight(1f).border(0.5.dp, colors.line).padding(8.dp),
                )
            }
        }
        segment.rows.forEachIndexed { rIdx, row ->
            Row(Modifier.fillMaxWidth()) {
                segment.headers.indices.forEach { col ->
                    val cellVal = row.getOrElse(col) { "" }
                    TableCellField(
                        value = cellVal,
                        bold = false,
                        onValueChange = { next ->
                            val nextRows = segment.rows.mapIndexed { ri, r ->
                                if (ri != rIdx) r
                                else r.toMutableList().also { list ->
                                    while (list.size <= col) list.add("")
                                    list[col] = next
                                }
                            }
                            onChange(segment.headers, segment.alignments, nextRows)
                        },
                        modifier = Modifier.weight(1f).border(0.5.dp, colors.line).padding(8.dp),
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().background(colors.surface).padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TableAction("+ Fila") {
                val emptyRow = List(segment.headers.size) { "" }
                onChange(segment.headers, segment.alignments, segment.rows + listOf(emptyRow))
            }
            if (segment.rows.isNotEmpty()) {
                TableAction("− Fila") {
                    onChange(segment.headers, segment.alignments, segment.rows.dropLast(1))
                }
            }
            TableAction("+ Col") {
                onChange(
                    segment.headers + "Columna",
                    segment.alignments + TableAlign.NONE,
                    segment.rows.map { it + "" },
                )
            }
            if (segment.headers.size > 1) {
                TableAction("− Col") {
                    val nextHeaders = segment.headers.dropLast(1)
                    val nextCols = nextHeaders.size
                    val nextAligns = List(nextCols) { segment.alignments.getOrElse(it) { TableAlign.NONE } }
                    onChange(nextHeaders, nextAligns, segment.rows.map { it.take(nextCols) })
                }
            }
            Spacer(Modifier.weight(1f))
            TableAction("Eliminar", danger = true, onClick = onDelete)
        }
    }
}

@Composable
private fun TableCellField(
    value: String,
    bold: Boolean,
    onValueChange: (String) -> Unit,
    modifier: Modifier,
) {
    val colors = Yg.c
    val state = remember { TextFieldState(value) }
    LaunchedEffect(value) {
        if (state.text.toString() != value) state.edit { replace(0, length, value) }
    }
    LaunchedEffect(state.text.toString()) {
        val cur = state.text.toString()
        if (cur != value) onValueChange(cur)
    }
    BasicTextField(
        state = state,
        modifier = modifier,
        lineLimits = TextFieldLineLimits.MultiLine(),
        inputTransformation = InputTransformation {
            val s = toString()
            if ('\n' in s) replace(0, length, s.replace('\n', ' '))
        },
        textStyle = Yg.type.body.copy(
            color = colors.text,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        ),
        cursorBrush = SolidColor(colors.accent),
    )
}

@Composable
private fun TableAction(label: String, danger: Boolean = false, onClick: () -> Unit) {
    val colors = Yg.c
    val borderColor = if (danger) colors.danger else colors.line
    val textColor = if (danger) colors.danger else colors.muted
    Box(
        Modifier
            .focusProperties { canFocus = false }
            .border(1.dp, borderColor, YShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        YText(label, style = Yg.type.small, color = textColor)
    }
}
