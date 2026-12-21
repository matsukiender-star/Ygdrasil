package app.odin.ui.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.core.editor.Segment
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import app.odin.ui.notebook.LocalImageLoader

/**
 * Imagen local real de la campaña con ajuste de ancho (`![alt|ancho](ruta)`) y botón `Eliminar`.
 * Con `readOnly = true` omite la cabecera de controles y deja solo la imagen centrada.
 */
@Composable
internal fun ImagePiece(
    segment: Segment.Image,
    readOnly: Boolean = false,
    selected: Boolean = false,
    onResize: (Int?) -> Unit = {},
    onDelete: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = Yg.c
    val loader = LocalImageLoader.current
    val bitmap = remember(segment.path) { loader(segment.path) }
    if (readOnly) {
        Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = segment.alt,
                    contentScale = ContentScale.Fit,
                    modifier = if (segment.widthPx != null) Modifier.width(segment.widthPx.dp) else Modifier.fillMaxWidth(),
                )
            } else {
                YText(segment.alt.ifBlank { segment.path }, style = Yg.type.small, color = colors.muted)
            }
        }
        return
    }
    Column(
        modifier
            .fillMaxWidth()
            .background(colors.surface, YShape)
            .border(if (selected) 2.dp else 1.dp, if (selected) colors.accent else colors.line, YShape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            YText(
                segment.alt.ifBlank { segment.path.substringAfterLast('/') },
                style = Yg.type.label,
                color = colors.text,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val cur = segment.widthPx ?: 480
                Box(
                    Modifier.focusProperties { canFocus = false }.border(1.dp, colors.line, YShape)
                        .clickable(role = Role.Button) { onResize((cur - 80).coerceAtLeast(160)) }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) { YText("−", style = Yg.type.small, color = colors.muted) }
                YText(if (segment.widthPx != null) "${cur}px" else "Auto", style = Yg.type.small, color = colors.muted)
                Box(
                    Modifier.focusProperties { canFocus = false }.border(1.dp, colors.line, YShape)
                        .clickable(role = Role.Button) { onResize((cur + 80).coerceAtMost(1200)) }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) { YText("+", style = Yg.type.small, color = colors.muted) }
                if (segment.widthPx != null) {
                    Box(
                        Modifier.focusProperties { canFocus = false }.border(1.dp, colors.line, YShape)
                            .clickable(role = Role.Button) { onResize(null) }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) { YText("Auto", style = Yg.type.small, color = colors.muted) }
                }
                Box(
                    Modifier.focusProperties { canFocus = false }.border(1.dp, colors.line, YShape)
                        .clickable(role = Role.Button, onClick = onDelete)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) { YText("×", style = Yg.type.small, color = colors.danger) }
            }
        }
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = segment.alt,
                contentScale = ContentScale.Fit,
                modifier = (if (segment.widthPx != null) Modifier.width(segment.widthPx.dp) else Modifier.fillMaxWidth())
                    .align(Alignment.CenterHorizontally),
            )
        } else {
            YText("Imagen no encontrada: ${segment.path}", style = Yg.type.small, color = colors.muted)
        }
    }
}
