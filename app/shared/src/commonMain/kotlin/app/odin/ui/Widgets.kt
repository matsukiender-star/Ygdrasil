package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTooltip
import app.odin.ui.kit.Yg

/** Etiqueta plana de contorno con marca de color; el texto siempre usa `Yg.c.text` para asegurar contraste. */
@Composable
fun Seal(text: String, color: Color, selected: Boolean = false, onClick: (() -> Unit)? = null) {
    val c = Yg.c
    val bg = if (selected) color.copy(alpha = 0.16f) else c.bg
    val border = if (selected) color else c.line
    Row(
        Modifier.padding(end = 6.dp, bottom = 6.dp).clip(YShape).background(bg).border(1.dp, border, YShape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        YText(text, style = Yg.type.small, color = c.text, maxLines = 1)
    }
}

/** Botón de ícono compacto para acciones de campo (candado, chincheta, dado), con tooltip. */
@Composable
fun SmallIcon(
    icon: ImageVector,
    description: String,
    active: Boolean,
    activeColor: Color = Yg.c.accent,
    onClick: () -> Unit,
) {
    val c = Yg.c
    YTooltip(description) {
        Box(
            Modifier.size(28.dp).clip(YShape).clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            YIcon(icon, null, tint = if (active) activeColor else c.muted, size = 17.dp)
        }
    }
}

/** Título de sección en mayúsculas con el estilo del kit. */
@Composable
fun SectionTitle(text: String) {
    YText(
        text.uppercase(),
        style = Yg.type.heading,
        color = Yg.c.text,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
}
