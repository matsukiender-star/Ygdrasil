package app.odin.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.odin.ui.kit.*

/** Lista a la izquierda y lo elegido a la derecha; en angosto, una arriba de la otra. Lo usan las herramientas del DM. [selected] reinicia el desplazamiento. */
@Composable
internal fun ToolFrame(selected: Any?, list: @Composable ColumnScope.() -> Unit, detail: @Composable ColumnScope.() -> Unit) {
    val colors = Yg.c
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val panel = Modifier.background(colors.surface, YShape).border(1.dp, colors.line, YShape)
        val gap = Arrangement.spacedBy(10.dp)
        if (maxWidth < 720.dp) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), gap) {
            Column(panel.fillMaxWidth().padding(12.dp), Arrangement.spacedBy(6.dp), content = list)
            Column(panel.fillMaxWidth().padding(14.dp), gap, content = detail)
        } else Row(Modifier.fillMaxSize(), gap) {
            Column(panel.width(260.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(12.dp), Arrangement.spacedBy(6.dp), content = list)
            key(selected) { Column(panel.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(14.dp), gap, content = detail) }
        }
    }
}

/** Un renglón de la lista de [ToolFrame]. */
@Composable
internal fun ToolRow(text: String, sub: String, chosen: Boolean, onClick: () -> Unit) {
    val colors = Yg.c
    Column(
        Modifier.fillMaxWidth().background(if (chosen) colors.accent else colors.bg, YShape).border(1.dp, if (chosen) colors.accent else colors.line, YShape)
            .clickable(role = Role.Button, onClick = onClick).semantics { selected = chosen }.padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        YText(text, color = if (chosen) colors.onAccent else colors.text, maxLines = 2)
        if (sub.isNotBlank()) YText(sub, style = Yg.type.small, color = if (chosen) colors.onAccent else colors.muted, maxLines = 2)
    }
}

/** Botones en renglones que se acomodan solos. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ToolButtons(content: @Composable FlowRowScope.() -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
