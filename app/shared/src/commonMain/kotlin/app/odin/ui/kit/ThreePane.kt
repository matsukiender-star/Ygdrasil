package app.odin.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val NARROW = 900.dp

/** true cuando las tres zonas caben lado a lado (y por eso tiene sentido plegar las de los lados). */
val LocalWidePanes = androidx.compose.runtime.compositionLocalOf { false }

/**
 * Tres zonas con bordes de 1 px: [left] (índice), [center] y [right] (inspección). Las de los lados se pliegan con los
 * botones de arriba. En menos de 900 dp de ancho son tres pestañas y solo se ve una.
 */
@Composable
fun ThreePane(
    left: (@Composable () -> Unit)?,
    center: @Composable () -> Unit,
    right: (@Composable () -> Unit)?,
    leftOpen: Boolean,
    rightOpen: Boolean,
    onToggleLeft: () -> Unit,
    onToggleRight: () -> Unit,
    /** false si la pantalla pone ella misma los botones de plegar (p. ej. en su barra de herramientas). */
    showBar: Boolean = true,
) {
    val c = Yg.c
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth < NARROW) {
            var sel by remember { mutableIntStateOf(1) }
            val panes = listOfNotNull(
                left?.let { Triple("Índice", Icons.Outlined.Folder, it) },
                Triple("Página", Icons.Outlined.Description, center),
                right?.let { Triple("Inspección", Icons.Outlined.Info, it) },
            )
            val shown = sel.coerceIn(0, panes.lastIndex)
            Column(Modifier.fillMaxSize().border(1.dp, c.line)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly) {
                    panes.forEachIndexed { i, (name, icon, _) -> YTab(name, icon, i == shown) { sel = i } }
                }
                YDivider()
                Box(Modifier.weight(1f).fillMaxWidth()) { panes[shown].third() }
            }
        } else {
            androidx.compose.runtime.CompositionLocalProvider(LocalWidePanes provides true) {
            Row(Modifier.fillMaxSize().border(1.dp, c.line)) {
                if (left != null && leftOpen) {
                    Box(Modifier.width(240.dp).fillMaxHeight()) { left() }
                    Box(Modifier.width(1.dp).fillMaxHeight().background(c.line))
                }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    if (showBar) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (left != null) YIconButton(Icons.Outlined.Folder, if (leftOpen) "Plegar el índice" else "Mostrar el índice", onToggleLeft)
                            Box(Modifier.weight(1f).height(1.dp))
                            if (right != null) YIconButton(Icons.Outlined.Info, if (rightOpen) "Plegar la inspección" else "Mostrar la inspección", onToggleRight)
                        }
                        YDivider()
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) { center() }
                }
                if (right != null && rightOpen) {
                    Box(Modifier.width(1.dp).fillMaxHeight().background(c.line))
                    Box(Modifier.width(340.dp).fillMaxHeight()) { right() }
                }
            }
            }
        }
    }
}
