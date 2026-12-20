package app.odin.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.core.editor.Segment
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

/** Tarjeta de imagen local con control para ajustar su ancho en Markdown (`![alt|ancho](ruta)`). */
@Composable
internal fun ImagePiece(
    segment: Segment.Image,
    selected: Boolean,
    onResize: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Yg.c
    Column(
        modifier
            .fillMaxWidth()
            .background(colors.surface, YShape)
            .border(if (selected) 2.dp else 1.dp, if (selected) colors.accent else colors.line, YShape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            YText(
                segment.alt.ifBlank { segment.path.substringAfterLast('/') },
                style = Yg.type.label,
                color = colors.text,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val cur = segment.widthPx ?: 480
                Box(
                    Modifier.focusProperties { canFocus = false }.border(1.dp, colors.line, YShape)
                        .clickable(role = Role.Button) { onResize((cur - 80).coerceAtLeast(160)) }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) { YText("−", style = Yg.type.small, color = colors.muted) }
                YText("${cur}px", style = Yg.type.small, color = colors.muted)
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
            }
        }
        YText(segment.path, style = Yg.type.small, color = colors.muted)
    }
}
