package app.odin.ui.notebook

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.notebook.Block
import app.odin.core.notebook.Blocks
import app.odin.core.notebook.CalloutKind
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

/** Vista de libro: solo lectura, una columna o dos si el ancho pasa de ~760 dp. Es la vista del DM: los secretos se ven, las preguntas no. */
@Composable
fun BookView(title: String, body: String, c: Campaign, ns: NotebookState, onRoll: () -> Unit, modifier: Modifier = Modifier, calloutFooter: @Composable (app.odin.core.editor.Segment.Callout) -> Unit = {}) {
    val colors = Yg.c
    val items = remember(body) {
        Blocks.parse(body).filter { b -> !(b is Block.Callout && b.kind == CalloutKind.QUESTION) && body.substring(b.start, b.end).isNotBlank() }
            .map { it to body.substring(it.start, it.end) }
    }
    // si el cuerpo ya abre con "# Título" igual al de la página, no se repite
    val showTitle = remember(title, body) {
        val first = body.lineSequence().firstOrNull { it.startsWith("# ") }?.removePrefix("# ")?.trim()
        first == null || !first.equals(title.trim(), ignoreCase = true)
    }
    BoxWithConstraints(modifier.fillMaxWidth().background(colors.bg)) {
        val two = maxWidth > 760.dp
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (showTitle) Column {
                YText(title, style = Yg.type.title.copy(fontSize = Yg.type.title.fontSize * 1.6f))
                Box(Modifier.padding(top = 6.dp).fillMaxWidth(0.4f).height(1.dp).background(colors.accent))
            }
            fun one(list: List<Pair<Block, String>>): @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    list.forEach { (_, raw) ->
                        app.odin.ui.editor.ReadOnlyDocumentView(raw, c, ns::openMention, onRoll, book = true, calloutFooter = calloutFooter)
                    }
                }
            }
            if (!two) one(items)()
            else {
                // Reparte por cantidad de texto, no por número de bloques.
                val half = items.sumOf { it.second.length } / 2
                var acc = 0
                val split = items.indexOfFirst { acc += it.second.length; acc > half }.coerceAtLeast(0).let { if (it == 0 && items.size > 1) 1 else it }
                Row(horizontalArrangement = Arrangement.spacedBy(40.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.weight(1f)) { one(items.take(split))() }
                    Box(Modifier.weight(1f)) { one(items.drop(split))() }
                }
            }
        }
    }
}
