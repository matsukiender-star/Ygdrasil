@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Search
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat

/** Ctrl+K: busca cualquier ficha y la abre a un lado (panel de referencia). */
@Composable
fun SearchDialog(state: AppState, c: Campaign) {
    var q by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val results = Search.run(c, q, 40)
    val colors = Yg.c

    YDialog(
        title = "Buscar en la campaña",
        onDismiss = { state.searchOpen = false },
        actions = { YButton("Cerrar", onClick = { state.searchOpen = false }) },
    ) {
        YTextField(
            q,
            { q = it },
            Modifier.fillMaxWidth().focusRequester(focus),
            placeholder = "Nombre, apodo, etiqueta o texto…",
        )
        Column(
            Modifier.fillMaxWidth().heightIn(max = 360.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            results.forEach { e ->
                Row(
                    Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape)
                        .clickable {
                            state.openEntryId = e.id
                            state.searchOpen = false
                        }.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(Yg.cat(e.category)))
                    YText(e.name, modifier = Modifier.weight(1f), maxLines = 1)
                    YText(e.category.singular, style = Yg.type.small, color = colors.muted, maxLines = 1)
                }
            }
            if (results.isEmpty()) YText("Sin resultados.", color = colors.muted, modifier = Modifier.padding(8.dp))
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}
