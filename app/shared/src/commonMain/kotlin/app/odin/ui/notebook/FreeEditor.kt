package app.odin.ui.notebook

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.ui.kit.MentionFieldHandle
import app.odin.ui.kit.YMentionField
import app.odin.ui.kit.Yg
import app.odin.ui.suggestMentions
import app.odin.core.Mentions

/** Editor Libre: un solo campo; los símbolos de Markdown se esconden menos en el renglón del cursor. Pegar es texto plano. */
@Composable
fun FreeEditor(body: String, onBody: (String) -> Unit, c: Campaign, ns: NotebookState, modifier: Modifier = Modifier) {
    val colors = Yg.c
    val style = LiveStyle(colors.accent, colors.muted, colors.surface, Yg.type.title.fontFamily)
    val candidates = remember(c.entries) { c.entries.filter { !it.archived } }
    val handle = remember { MentionFieldHandle() }
    val current by rememberUpdatedState(body)
    LaunchedEffect(handle) {
        snapshotFlow { handle.selStart to handle.selEnd }.collect { (s, e) ->
            ns.selection = if (e > s && e <= current.length) TextSel(s, e, current.substring(s, e)) else null
        }
    }
    YMentionField(
        handle = handle,
        value = body,
        onChange = onBody,
        suggest = { text, cursor -> suggestMentions(candidates, text, cursor) },
        complete = { text, cursor, opt -> Mentions.complete(text, cursor, opt.name, opt.id) },
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        placeholder = "Escribe aquí. # para títulos, > [!leer] para cajas, @ para mencionar fichas.",
        bare = true,
        minLines = 24,
        initialCursor = ns.freeCursor,
        guardMentions = false,
        transformation = { v ->
            val line = LivePreview.lineOf(v.text, v.selection.end)
            remember(line, style) { LiveTransformation(line, style) }
        },
    )
}
