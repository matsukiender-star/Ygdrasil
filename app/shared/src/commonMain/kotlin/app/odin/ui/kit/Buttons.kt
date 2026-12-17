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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

val YShape = RoundedCornerShape(4.dp)

enum class YButtonKind { OUTLINE, FILLED, DANGER }

/** Botón plano: de contorno (por defecto), lleno con el acento o de peligro. */
@Composable
fun YButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: YButtonKind = YButtonKind.OUTLINE,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val c = Yg.c
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    // Desactivado: texto gris del tema (4.5:1 sobre fondo y superficie, ver KitTest) en vez de transparencia,
    // que dejaba el texto ilegible para Odin.
    val (fg, bg, border) = if (!enabled) Triple(c.muted, Color.Transparent, c.line) else when (kind) {
        YButtonKind.OUTLINE -> Triple(c.text, if (hovered) c.line else Color.Transparent, c.muted)
        YButtonKind.FILLED -> Triple(c.onAccent, c.accent, c.accent)
        YButtonKind.DANGER -> Triple(c.danger, if (hovered) c.line else Color.Transparent, c.danger)
    }
    Row(
        modifier.heightIn(min = 34.dp).clip(YShape).background(bg).border(1.dp, border, YShape)
            .hoverable(src).clickable(src, null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) YIcon(icon, null, tint = fg, size = 18.dp)
        YText(text, style = Yg.type.label, color = fg, maxLines = 1)
    }
}

/** Botón cuadrado con ícono. [description] la leen los lectores de pantalla y sale como descripción. */
@Composable
fun YIconButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Yg.c
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    YTooltip(description) {
        Box(
            modifier.size(36.dp).clip(YShape).background(if (hovered) c.line else Color.Transparent)
                .border(1.dp, c.line, YShape).hoverable(src)
                .clickable(src, null, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            YIcon(icon, null)
        }
    }
}

/** Pestaña de la barra superior: subrayado de acento cuando está activa. */
@Composable
fun YTab(text: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val c = Yg.c
    val color = if (selected) c.text else c.muted
    Column(
        Modifier.clip(YShape).clickable(role = Role.Tab, onClick = onClick).padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            YIcon(icon, null, tint = color, size = 18.dp)
            YText(text.uppercase(), Modifier.padding(start = 6.dp), style = Yg.type.heading, color = color, maxLines = 1)
        }
        Box(Modifier.padding(top = 4.dp).height(2.dp).width(if (selected) 48.dp else 0.dp).background(c.accent))
    }
}

/** Separador horizontal con aire, para menús. */
@Composable
fun YMenuDivider() = Box(Modifier.fillMaxWidth().padding(vertical = 4.dp)) { YDivider() }
