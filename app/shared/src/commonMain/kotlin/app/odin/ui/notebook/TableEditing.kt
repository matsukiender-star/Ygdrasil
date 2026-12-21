package app.odin.ui.notebook

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YShape
import app.odin.ui.kit.Yg

private val tableSep = Regex("""^\|?\s*:?-{3,}:?\s*(\|\s*:?-{3,}:?\s*)*\|?$""")

/** Un bloque es tabla si todos sus renglones empiezan con `|`. */
internal fun isTableDraft(text: String) = text.isNotBlank() && text.trim().lines().all { it.trimStart().startsWith("|") }

// Solo se quita el espacio de relleno de cada lado: los espacios que escribe la persona se quedan.
private fun tableCells(line: String) =
    line.trim().removePrefix("|").removeSuffix("|").split('|').map { it.removePrefix(" ").removeSuffix(" ") }

internal fun parseTableAlignments(text: String): List<String> {
    val sep = text.trim().lines().firstOrNull { tableSep.matches(it.trim()) } ?: return emptyList()
    return tableCells(sep).map { cell ->
        val t = cell.trim()
        when {
            t.startsWith(":") && t.endsWith(":") -> ":---:"
            t.startsWith(":") -> ":---"
            t.endsWith(":") -> "---:"
            else -> "---"
        }
    }
}

internal fun parseTable(text: String): MutableList<MutableList<String>> {
    val rows = text.trim().lines()
        .filterNot { it.isBlank() || tableSep.matches(it.trim()) }
        .map { tableCells(it).toMutableList() }
        .toMutableList()
    if (rows.isEmpty()) return mutableListOf(mutableListOf(""))
    val cols = maxOf(1, rows.maxOf { it.size })
    rows.forEach { r -> while (r.size < cols) r += "" }
    return rows
}

/** La primera fila es el encabezado. Preserva alineaciones `:---`, `:---:`, `---:`. */
internal fun writeTable(rows: List<List<String>>, alignments: List<String> = emptyList()): String {
    if (rows.isEmpty()) return "|  |\n| --- |"
    val cols = maxOf(1, rows.first().size)
    val sep = List(cols) { alignments.getOrElse(it) { "---" } }
    fun line(r: List<String>) = r.joinToString(" | ", "| ", " |") { it.replace('|', '/').replace('\n', ' ') }
    return (listOf(line(rows.first()), line(sep)) + rows.drop(1).map(::line)).joinToString("\n")
}

/** Edición de un bloque de tabla como cuadrícula, igual que en Libre; se guarda como tabla Markdown. */
@Composable
internal fun TableEditing(draft: String, onDraft: (String) -> Unit, modifier: Modifier, onDone: () -> Unit) {
    val colors = Yg.c
    val rows = parseTable(draft)
    val aligns = remember(draft) { parseTableAlignments(draft) }
    var had by remember { mutableStateOf(false) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    fun edit(f: (MutableList<MutableList<String>>) -> Unit) {
        val nextRows = parseTable(draft).also(f)
        val nextAligns = List(nextRows.first().size) { aligns.getOrElse(it) { "---" } }
        onDraft(writeTable(nextRows, nextAligns))
    }
    Column(
        modifier.border(1.dp, colors.accent, YShape).background(colors.bg, YShape)
            .onFocusChanged { if (it.hasFocus) had = true else if (had) onDone() }.padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.fillMaxWidth().border(1.dp, colors.line, YShape)) {
            rows.forEachIndexed { r, row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).background(if (r == 0) colors.surface else Color.Transparent)) {
                    row.forEachIndexed { i, cell ->
                        if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(colors.line))
                        BasicTextField(
                            cell, { v -> edit { it[r][i] = v } },
                            Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 5.dp)
                                .let { m -> if (r == rows.lastIndex.coerceAtMost(1) && i == 0) m.focusRequester(first) else m },
                            textStyle = Yg.type.body.copy(color = colors.text, fontWeight = if (r == 0) FontWeight.Bold else null),
                            cursorBrush = SolidColor(colors.accent),
                        )
                    }
                }
                if (r < rows.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
            }
        }
        Row(Modifier.focusProperties { canFocus = false }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            YButton("Fila", { edit { it += MutableList(it.first().size) { "" } } }, Modifier.focusProperties { canFocus = false }, icon = Icons.Outlined.Add)
            YButton("Columna", { edit { r -> r.forEach { it += "" } } }, Modifier.focusProperties { canFocus = false }, icon = Icons.Outlined.Add)
            if (rows.size > 2) YButton("Quitar fila", { edit { it.removeAt(it.lastIndex) } }, Modifier.focusProperties { canFocus = false })
            if (rows.first().size > 1) YButton("Quitar columna", { edit { r -> r.forEach { it.removeAt(it.lastIndex) } } }, Modifier.focusProperties { canFocus = false })
        }
    }
}
