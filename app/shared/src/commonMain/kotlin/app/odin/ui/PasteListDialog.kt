package app.odin.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import app.odin.core.InventoryOps
import app.odin.core.ItemListParser
import app.odin.core.nowMillis
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg

/** Ventana para pegar varios objetos separados por comas o saltos de línea y agregarlos en un solo paso. */
@Composable
fun PasteListDialog(state: AppState, entryId: String, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val parsed = remember(text) { ItemListParser.parse(text) }
    val colors = Yg.c

    YDialog(
        title = "Pegar lista de objetos",
        onDismiss = onDismiss,
        actions = {
            YButton("Cancelar", onClick = onDismiss)
            YButton(
                "Agregar",
                onClick = {
                    val before = state.campaign
                    state.update { InventoryOps.addFromText(it, entryId, text, nowMillis()) }
                    if (state.campaign !== before) {
                        val msg = if (parsed.size == 1) "Se agregó 1 objeto" else "Se agregaron ${parsed.size} objetos"
                        state.notify(msg)
                    }
                    onDismiss()
                },
                kind = YButtonKind.FILLED,
                enabled = parsed.isNotEmpty(),
            )
        },
    ) {
        YText(
            "Separa con comas o saltos de línea. Puedes poner cantidades como \"3 pociones\", \"Daga x2\" o \"Flecha (20)\".",
            style = Yg.type.small,
            color = colors.muted,
        )
        YTextField(
            text,
            { text = it },
            Modifier.fillMaxWidth().focusRequester(focus),
            placeholder = "Mochila, cuerda, 3 pociones\n* Daga x2\nFlecha (20)",
            singleLine = false,
        )
        when {
            parsed.isNotEmpty() -> {
                val preview = parsed.joinToString(", ") { (name, qty) -> if (qty > 1) "$name ×$qty" else name }
                val header = if (parsed.size == 1) "Se agrega 1 objeto" else "Se agregan ${parsed.size} objetos"
                YText("$header: $preview", style = Yg.type.small, color = colors.text)
            }
            text.isNotBlank() -> {
                YText("No se reconocieron objetos todavía.", style = Yg.type.small, color = colors.muted)
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}
