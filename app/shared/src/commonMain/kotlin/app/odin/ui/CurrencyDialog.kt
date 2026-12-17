package app.odin.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.CurrencyOps
import app.odin.core.nowMillis
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg

/** Ventana para administrar las monedas de la campaña: renombrar, quitar y agregar nuevas. */
@Composable
fun CurrencyDialog(state: AppState, c: Campaign, onDismiss: () -> Unit) {
    var newName by remember { mutableStateOf("") }
    val colors = Yg.c

    fun addCurrency() {
        val before = state.campaign
        state.update { CurrencyOps.add(it, newName, nowMillis()) }
        if (state.campaign !== before) newName = ""
    }

    YDialog(
        title = "Monedas de la campaña",
        onDismiss = onDismiss,
        actions = { YButton("Cerrar", onClick = onDismiss) },
    ) {
        YText(
            "Renombra una moneda y presiona Enter o sal del campo para guardar. Solo se pueden quitar monedas que nadie tenga.",
            style = Yg.type.small,
            color = colors.muted,
        )
        if (c.currencies.isEmpty()) {
            YText("No hay monedas configuradas.", style = Yg.type.small, color = colors.muted)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                c.currencies.forEach { currency ->
                    key(currency) {
                        CurrencyRow(state, currency)
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            YTextField(
                newName,
                { newName = it },
                Modifier.weight(1f).onPreviewKeyEvent { ev ->
                    if (ev.type == KeyEventType.KeyDown && (ev.key == Key.Enter || ev.key == Key.NumPadEnter)) {
                        addCurrency()
                        true
                    } else {
                        false
                    }
                },
                placeholder = "Nueva moneda (ej. Corona)…",
            )
            YButton("Moneda", onClick = ::addCurrency, icon = Icons.Outlined.Add)
        }
    }
}

@Composable
private fun CurrencyRow(state: AppState, currency: String) {
    var draft by remember(currency) { mutableStateOf(currency) }
    var hadFocus by remember(currency) { mutableStateOf(false) }

    fun commitRename() {
        // Si ya se renombró (Enter) y luego llega la pérdida de foco, esta moneda ya no existe: no hay nada que hacer.
        if (currency !in state.campaign?.currencies.orEmpty()) return
        val trimmed = draft.trim()
        if (trimmed == currency) {
            draft = currency
            return
        }
        val before = state.campaign
        state.update { CurrencyOps.rename(it, currency, draft, nowMillis()) }
        if (state.campaign === before) draft = currency
    }

    // Al cerrar la ventana (Cerrar o Esc) con un nombre a medio escribir, se guarda igual que al salir del campo.
    val latestCommit by rememberUpdatedState(::commitRename)
    DisposableEffect(currency) { onDispose { latestCommit() } }

    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        YTextField(
            draft,
            { draft = it },
            Modifier.weight(1f)
                .onFocusChanged { fs ->
                    if (hadFocus && !fs.hasFocus) commitRename()
                    hadFocus = fs.hasFocus
                }
                .onPreviewKeyEvent { ev ->
                    if (ev.type == KeyEventType.KeyDown && (ev.key == Key.Enter || ev.key == Key.NumPadEnter)) {
                        commitRename()
                        true
                    } else {
                        false
                    }
                },
            placeholder = "Nombre de la moneda",
        )
        YIconButton(
            Icons.Outlined.Close,
            "Quitar moneda",
            onClick = { state.update { CurrencyOps.remove(it, currency, nowMillis()) } },
        )
    }
}
