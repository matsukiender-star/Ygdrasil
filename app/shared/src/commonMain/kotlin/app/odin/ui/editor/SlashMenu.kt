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
