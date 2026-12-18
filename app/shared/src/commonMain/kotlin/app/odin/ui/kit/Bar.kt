package app.odin.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Color de texto e íconos sobre la barra superior roja (contraste > 5.3:1 en ambos temas). */
val YOnBar: Color = Color.White

/** Barra superior con el degradado rojo de Nivel 20 (`barStart` → `barEnd`). */
@Composable
fun YTopBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val c = Yg.c
    Row(
        modifier.fillMaxWidth()
            .background(Brush.horizontalGradient(listOf(c.barStart, c.barEnd)))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** Pestaña pensada para vivir sobre [YTopBar] (texto blanco legible en tema negro y blanco). */
@Composable
fun YTopBarTab(text: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val fg = if (selected) YOnBar else YOnBar.copy(alpha = 0.86f)
    Column(
        Modifier.clip(YShape).clickable(role = Role.Tab, onClick = onClick).padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            YIcon(icon, null, tint = fg, size = 18.dp)
            YText(text.uppercase(), Modifier.padding(start = 6.dp), style = Yg.type.heading, color = fg, maxLines = 1)
        }
        Box(Modifier.padding(top = 4.dp).height(2.dp).width(if (selected) 48.dp else 0.dp).background(YOnBar))
    }
}

/** Botón de ícono para [YTopBar] con borde suave y tooltip. */
@Composable
fun YTopBarIconButton(
    icon: ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    YTooltip(description) {
        Box(
            modifier.size(36.dp).clip(YShape)
                .background(if (selected) YOnBar.copy(alpha = 0.16f) else if (hovered) YOnBar.copy(alpha = 0.18f) else Color.Transparent)
                .border(1.dp, YOnBar.copy(alpha = if (selected) 1f else 0.35f), YShape)
                .hoverable(src)
                .clickable(src, null, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            YIcon(icon, null, tint = YOnBar)
        }
    }
}

/** Botón de contorno blanco para acciones sobre [YTopBar] (por ejemplo "Importar"). */
@Composable
fun YTopBarButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, selected: Boolean = false) {
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    Column(
        // IntrinsicSize.Max: el botón mide lo que su texto; sin esto la rayita (fillMaxWidth) lo estira a todo el ancho.
        modifier.width(IntrinsicSize.Max).heightIn(min = 34.dp).clip(YShape)
            .background(if (selected) YOnBar.copy(alpha = 0.12f) else if (hovered) YOnBar.copy(alpha = 0.18f) else Color.Transparent)
            .border(1.dp, YOnBar.copy(alpha = if (selected) 1f else 0.6f), YShape)
            .hoverable(src)
            .clickable(src, null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (icon != null) YIcon(icon, null, tint = YOnBar, size = 18.dp)
            YText(text, style = Yg.type.label, color = YOnBar, maxLines = 1)
        }
        Box(Modifier.padding(top = 3.dp).height(2.dp).fillMaxWidth().background(if (selected) YOnBar else Color.Transparent))
    }
}
