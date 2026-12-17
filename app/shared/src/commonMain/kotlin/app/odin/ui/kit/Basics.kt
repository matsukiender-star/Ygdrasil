package app.odin.ui.kit

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Texto con los colores del tema. Nunca usar el `Text` de Material. */
@Composable
fun YText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = Yg.type.body,
    color: Color = Yg.c.text,
    maxLines: Int = Int.MAX_VALUE,
    textAlign: TextAlign = TextAlign.Unspecified,
) {
    BasicText(
        text,
        modifier,
        style = style.merge(TextStyle(color = color, textAlign = textAlign)),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Ícono de línea (usar `Icons.Outlined.*`) pintado con un color del tema. */
@Composable
fun YIcon(icon: ImageVector, description: String?, modifier: Modifier = Modifier, tint: Color = Yg.c.text, size: Dp = 20.dp) {
    Image(rememberVectorPainter(icon), description, modifier.size(size), colorFilter = ColorFilter.tint(tint))
}

@Composable
fun YDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Yg.c.line))
}
