package app.odin.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import app.odin.ui.kit.EscapeEffect
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import app.odin.ui.kit.matchesQuery

internal data class SlashOption(val label: String, val template: String)

internal data class SlashApplyResult(
    val markdown: String,
    val insertedBlockOffset: Int?,
    val proseCursorOffset: Int?,
)

internal fun isBlockSlashTemplate(template: String): Boolean =
    template.startsWith("> [!") || template.startsWith("| ") || template.startsWith("```")

/**
 * Aplica una plantilla del menú `/` sobre `lineStart..lineEnd` del markdown global.
 * Si es un bloque (`> [!...]`, tabla o código), garantiza `\n\n` antes y después
 * para que no se pegue a los párrafos vecinos, y devuelve el offset del bloque insertado.
 */
internal fun applySlashTemplate(
    markdown: String,
    lineStart: Int,
    lineEnd: Int,
    template: String,
): SlashApplyResult {
    val s = lineStart.coerceIn(0, markdown.length)
    val e = lineEnd.coerceIn(s, markdown.length)
    if (!isBlockSlashTemplate(template)) {
        val next = markdown.replaceRange(s, e, template)
        return SlashApplyResult(next, insertedBlockOffset = null, proseCursorOffset = s + template.length)
    }
    val beforeClean = markdown.substring(0, s).trimEnd('\n')
    val afterClean = markdown.substring(e).trimStart('\n')
    val prefix = if (beforeClean.isEmpty()) "" else "$beforeClean\n\n"
    val suffix = if (afterClean.isEmpty()) "" else "\n\n$afterClean"
    val next = prefix + template + suffix
    return SlashApplyResult(next, insertedBlockOffset = prefix.length, proseCursorOffset = null)
}

internal val editorSlashOptions = listOf(
    SlashOption("Párrafo", ""),
    SlashOption("Título", "## "),
    SlashOption("Lista", "- "),
    SlashOption("Lista numerada", "1. "),
    SlashOption("Tarea", "- [ ] "),
    SlashOption("Cita", "> "),
    SlashOption("Tabla", "| Columna | Columna |\n| --- | --- |\n|  |  |"),
    SlashOption("Leer en voz alta", "> [!leer]\n> "),
    SlashOption("CD (tirada)", "> [!cd] 15 Percepción\n> "),
    SlashOption("Secreto", "> [!secreto]\n> "),
    SlashOption("Encuentro", "> [!encuentro]\n> 2 × "),
    SlashOption("Pregunta", "> [!pregunta]\n> "),
    SlashOption("Bloque de código", "```\n\n```"),
)

internal fun filterSlashOptions(query: String): List<SlashOption> =
    if (query.isBlank()) editorSlashOptions
    else editorSlashOptions.filter { matchesQuery(it.label, query) }

@Composable
internal fun SlashMenuPopup(
    options: List<SlashOption>,
    highlightedIndex: Int,
    onPick: (SlashOption) -> Unit,
    onDismiss: () -> Unit,
) {
    if (options.isEmpty()) return
    val colors = Yg.c
    EscapeEffect(active = true, onDismiss = onDismiss)
    Popup(
        properties = PopupProperties(focusable = false),
        onDismissRequest = onDismiss,
    ) {
        Column(
            Modifier
                .width(260.dp)
                .background(colors.surface, YShape)
                .border(1.dp, colors.line, YShape)
                .focusProperties { canFocus = false }
                .padding(vertical = 4.dp),
        ) {
            options.forEachIndexed { idx, opt ->
                val interaction = remember { MutableInteractionSource() }
                val hovered by interaction.collectIsHoveredAsState()
                val active = idx == highlightedIndex
                Row(
                    Modifier
                        .fillMaxWidth()
                        .focusProperties { canFocus = false }
                        .background(if (active || hovered) colors.line else Color.Transparent)
                        .hoverable(interaction)
                        .clickable(role = Role.Button) { onPick(opt) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    YText(opt.label, color = if (active) colors.accent else colors.text)
                }
            }
        }
    }
}
