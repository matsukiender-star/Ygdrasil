package app.odin.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.editor.Segment
import app.odin.core.editor.TableAlign
import app.odin.core.editor.TableOps
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

/**
 * Cuadrícula editable de Compose para tablas GFM.
 * - Con `readOnly = true` usa el mismo diseño de cuadrícula con `ProsePiece(readOnly = true)`
 *   sin barra de acciones ni menú contextual.
 * - Texto multilínea con word-wrap dentro de cada celda.
 * - Clic derecho en cualquier celda abre [TableContextMenu] operando en `(row, col)`.
 * - `Tab`/`Shift+Tab` avanza/retrocede de celda; `↑`/`↓` en los bordes salen de la tabla.
 */
@Composable
internal fun TablePiece(
    segment: Segment.Table,
    readOnly: Boolean = false,
    campaign: Campaign? = null,
    onMention: (String) -> Unit = {},
    selected: Boolean = false,
    onChange: (headers: List<String>, alignments: List<TableAlign>, rows: List<List<String>>) -> Unit = { _, _, _ -> },
    onDelete: () -> Unit = {},
    onFocused: () -> Unit = {},
    onExitUp: () -> Unit = {},
    onExitDown: () -> Unit = {},
    focusTrigger: Int? = null,
    focusFromTop: Boolean = true,
    onFocusTriggerConsumed: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = Yg.c
    if (readOnly) {
        Column(
            modifier
                .fillMaxWidth()
                .border(1.dp, colors.line, YShape),
        ) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).background(colors.surface)) {
                segment.headers.forEachIndexed { col, header ->
                    ProsePiece(
                        text = header,
                        readOnly = true,
                        campaign = campaign,
                        onMention = onMention,
                        bold = true,
                        align = segment.textAlign(col),
                        modifier = Modifier.weight(1f).fillMaxHeight().border(0.5.dp, colors.line).padding(8.dp),
                    )
                }
            }
            segment.rows.forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    segment.headers.indices.forEach { col ->
                        ProsePiece(
                            text = row.getOrElse(col) { "" },
                            readOnly = true,
                            campaign = campaign,
                            onMention = onMention,
                            align = segment.textAlign(col),
                            modifier = Modifier.weight(1f).fillMaxHeight().border(0.5.dp, colors.line).padding(8.dp),
                        )
                    }
                }
            }
        }
        return
    }
    var menuTarget by remember { mutableStateOf<Triple<Int, Int, IntOffset>?>(null) }
    val requesters = remember { mutableMapOf<Pair<Int, Int>, FocusRequester>() }
    val totalRows = segment.rows.size + 1 // fila 0 = encabezado, 1..n = datos
    val totalCols = maxOf(1, segment.headers.size)

    LaunchedEffect(focusTrigger) {
        if (focusTrigger == null) return@LaunchedEffect
        val target = if (focusFromTop) 0 to 0 else (totalRows - 1) to (totalCols - 1)
        requesters[target]?.requestFocus()
        onFocusTriggerConsumed()
    }

    fun moveCell(row: Int, col: Int, forward: Boolean) {
        val flat = row * totalCols + col + if (forward) 1 else -1
        if (flat < 0) {
            onExitUp()
            return
        }
        if (flat >= totalRows * totalCols) {
            onExitDown()
            return
        }
        val nr = flat / totalCols
        val nc = flat % totalCols
        requesters[nr to nc]?.requestFocus()
    }

    fun applyTableOp(row: Int, col: Int, action: TableMenuAction) {
        val dataRow = if (row <= 0) 0 else row - 1
        val updated = when (action) {
            TableMenuAction.ROW_ABOVE -> TableOps.insertRowAbove(segment, dataRow)
            TableMenuAction.ROW_BELOW -> TableOps.insertRowBelow(segment, if (row <= 0) -1 else dataRow)
            TableMenuAction.ROW_DELETE -> if (row > 0) TableOps.deleteRow(segment, dataRow) else segment
            TableMenuAction.COL_LEFT -> TableOps.insertColLeft(segment, col)
            TableMenuAction.COL_RIGHT -> TableOps.insertColRight(segment, col)
            TableMenuAction.COL_DELETE -> TableOps.deleteCol(segment, col)
            TableMenuAction.ALIGN_LEFT -> TableOps.setAlign(segment, col, TableAlign.LEFT)
            TableMenuAction.ALIGN_CENTER -> TableOps.setAlign(segment, col, TableAlign.CENTER)
            TableMenuAction.ALIGN_RIGHT -> TableOps.setAlign(segment, col, TableAlign.RIGHT)
            TableMenuAction.DELETE_TABLE -> {
                onDelete()
                return
            }
        }
        onChange(updated.headers, updated.alignments, updated.rows)
    }

    Box(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .border(if (selected) 2.dp else 1.dp, if (selected) colors.accent else colors.line, YShape),
        ) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).background(colors.surface)) {
                segment.headers.forEachIndexed { col, header ->
                    val req = requesters.getOrPut(0 to col) { FocusRequester() }
                    TableCellField(
                        value = header,
                        bold = true,
                        focusRequester = req,
                        onFocused = onFocused,
                        onTab = { forward -> moveCell(0, col, forward) },
                        onExitUp = onExitUp,
                        onExitDown = {
                            if (segment.rows.isEmpty()) onExitDown()
                            else requesters[1 to col]?.requestFocus()
                        },
                        onRightClick = { pos -> menuTarget = Triple(0, col, pos) },
                        onValueChange = { next ->
                            val nextHeaders = segment.headers.toMutableList().also { it[col] = next }
                            onChange(nextHeaders, segment.alignments, segment.rows)
                        },
                        align = segment.textAlign(col),
                        modifier = Modifier.weight(1f).fillMaxHeight().border(0.5.dp, colors.line).padding(8.dp),
                    )
                }
            }
            segment.rows.forEachIndexed { rIdx, row ->
                val uiRow = rIdx + 1
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    segment.headers.indices.forEach { col ->
                        val cellVal = row.getOrElse(col) { "" }
                        val req = requesters.getOrPut(uiRow to col) { FocusRequester() }
                        TableCellField(
                            value = cellVal,
                            bold = false,
                            focusRequester = req,
                            onFocused = onFocused,
                            onTab = { forward -> moveCell(uiRow, col, forward) },
                            onExitUp = { requesters[(uiRow - 1) to col]?.requestFocus() },
                            onExitDown = {
                                if (rIdx == segment.rows.lastIndex) onExitDown()
                                else requesters[(uiRow + 1) to col]?.requestFocus()
                            },
                            onRightClick = { pos -> menuTarget = Triple(uiRow, col, pos) },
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
                            align = segment.textAlign(col),
                            modifier = Modifier.weight(1f).fillMaxHeight().border(0.5.dp, colors.line).padding(8.dp),
                        )
                    }
                }
            }
            // FlowRow: en un editor angosto (ventana chica con los dos paneles) los botones bajan de renglón
            // en vez de aplastarse; antes «Eliminar» quedaba de ancho cero y no se podía tocar.
            FlowRow(
                Modifier.fillMaxWidth().background(colors.surface).padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                TableAction("+ Fila") {
                    val updated = TableOps.insertRowBelow(segment, segment.rows.lastIndex)
                    onChange(updated.headers, updated.alignments, updated.rows)
                }
                if (segment.rows.isNotEmpty()) {
                    TableAction("− Fila") {
                        val updated = TableOps.deleteRow(segment, segment.rows.lastIndex)
                        onChange(updated.headers, updated.alignments, updated.rows)
                    }
                }
                TableAction("+ Col") {
                    val updated = TableOps.insertColRight(segment, segment.headers.lastIndex)
                    onChange(updated.headers, updated.alignments, updated.rows)
                }
                if (segment.headers.size > 1) {
                    TableAction("− Col") {
                        val updated = TableOps.deleteCol(segment, segment.headers.lastIndex)
                        onChange(updated.headers, updated.alignments, updated.rows)
                    }
                }
                TableAction("Eliminar", danger = true, onClick = onDelete)
            }
        }

        val mt = menuTarget
        if (mt != null) {
            TableContextMenu(
                offsetPx = mt.third,
                canDeleteRow = mt.first > 0 && segment.rows.isNotEmpty(),
                canDeleteCol = segment.headers.size > 1,
                onAction = { action -> applyTableOp(mt.first, mt.second, action) },
                onDismiss = { menuTarget = null },
            )
        }
    }
}

private fun Segment.Table.textAlign(col: Int): TextAlign = when (alignments.getOrNull(col)) {
    TableAlign.CENTER -> TextAlign.Center
    TableAlign.RIGHT -> TextAlign.End
    else -> TextAlign.Start
}

@Composable
private fun TableCellField(
    value: String,
    bold: Boolean,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onTab: (forward: Boolean) -> Unit,
    onExitUp: () -> Unit,
    onExitDown: () -> Unit,
    onRightClick: (IntOffset) -> Unit,
    onValueChange: (String) -> Unit,
    align: TextAlign,
    modifier: Modifier,
) {
    val colors = Yg.c
    val state = remember { TextFieldState(value) }
    var lastEmitted by remember { mutableStateOf(value) }

    LaunchedEffect(value) {
        if (value != lastEmitted && value != state.text.toString()) {
            lastEmitted = value
            state.edit { replace(0, length, value) }
        }
    }
    LaunchedEffect(state.text.toString()) {
        val cur = state.text.toString()
        if (cur != lastEmitted) {
            lastEmitted = cur
            onValueChange(cur)
        }
    }
    val mentions = mentionAssist(state)
    BasicTextField(
        state = state,
        modifier = mentions.modifier.then(modifier)
            .focusRequester(focusRequester)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        if (ev.type == PointerEventType.Press && ev.buttons.isSecondaryPressed) {
                            val p = ev.changes.firstOrNull()?.position
                            if (p != null) {
                                onRightClick(IntOffset(p.x.toInt(), p.y.toInt()))
                                ev.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
            }
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.Tab -> { onTab(!ev.isShiftPressed); true }
                    Key.DirectionUp -> { onExitUp(); true }
                    Key.DirectionDown -> { onExitDown(); true }
                    else -> false
                }
            },
        lineLimits = TextFieldLineLimits.MultiLine(),
        inputTransformation = InputTransformation {
            val s = toString()
            if ('\n' in s) replace(0, length, s.replace('\n', ' '))
        },
        textStyle = Yg.type.body.copy(
            color = colors.text,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            textAlign = align,
        ),
        cursorBrush = SolidColor(colors.accent),
        onTextLayout = mentions.onTextLayout,
        outputTransformation = mentions.output,
        decorator = { inner -> Box { inner(); mentions.Popup() } },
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
        YText(label, style = Yg.type.small, color = textColor, maxLines = 1)
    }
}
