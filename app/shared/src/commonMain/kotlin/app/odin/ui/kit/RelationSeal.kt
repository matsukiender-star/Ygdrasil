package app.odin.ui.kit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Paid
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.odin.core.RelationKind

/**
 * Sello de relación: círculo de línea del color del tipo con su símbolo adentro y 1 a 5 rombos abajo
 * según el nivel (si [level] > 0). Si [kind] es null ("Sin definir"), círculo punteado con "?".
 */
@Composable
fun YRelationSeal(
    kind: RelationKind?,
    level: Int,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
) {
    val colors = Yg.c
    val tint = kind?.let { Color(it.color) } ?: colors.muted
    val tip = if (kind == null) "Sin definir" else if (level > 0) "${kind.label} · nivel ${level.coerceIn(1, 5)}" else kind.label

    YTooltip(tip) {
        Column(
            modifier.semantics { contentDescription = tip },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Box(Modifier.size(size), contentAlignment = Alignment.Center) {
                if (kind == null) {
                    Canvas(Modifier.size(size)) {
                        val stroke = Stroke(width = 1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f)))
                        drawCircle(color = tint, radius = this.size.minDimension / 2f - stroke.width, style = stroke)
                    }
                    YText("?", style = Yg.type.label, color = tint)
                } else {
                    Box(
                        Modifier.size(size).clip(CircleShape).border(1.6.dp, tint, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        YIcon(relationKindIcon(kind), null, tint = tint, size = size * 0.56f)
                    }
                }
            }
            if (kind != null && level > 0) {
                YLevelDiamonds(level = level, color = tint, diamondSize = (size * 0.22f).coerceAtLeast(7.dp))
            }
        }
    }
}

/** 5 rombos que muestran (o permiten elegir con [onSelect]) un nivel de 1 a 5. */
@Composable
fun YLevelDiamonds(
    level: Int,
    color: Color,
    modifier: Modifier = Modifier,
    onSelect: ((Int) -> Unit)? = null,
    diamondSize: Dp = 10.dp,
) {
    val emptyColor = Yg.c.line
    val clamped = level.coerceIn(1, 5)
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(if (onSelect != null) 6.dp else 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 1..5) {
            val filled = i <= clamped
            val boxMod = if (onSelect != null) {
                Modifier.clip(YShape)
                    .clickable(role = Role.Button) { onSelect(i) }
                    .semantics { contentDescription = "Nivel $i" }
                    .padding(4.dp)
            } else Modifier
            Box(boxMod, contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(diamondSize)) {
                    val w = size.width
                    val h = size.height
                    val p = Path().apply {
                        moveTo(w / 2f, 0f)
                        lineTo(w, h / 2f)
                        lineTo(w / 2f, h)
                        lineTo(0f, h / 2f)
                        close()
                    }
                    if (filled) {
                        drawPath(p, color = color, style = Fill)
                    } else {
                        drawPath(p, color = emptyColor, style = Stroke(width = 1.4.dp.toPx()))
                    }
                }
            }
        }
    }
}

/** Ícono de línea de cada tipo de relación. */
fun relationKindIcon(kind: RelationKind): ImageVector = when (kind) {
    RelationKind.ACQUAINTANCE -> Icons.Outlined.ThumbUp
    RelationKind.FRIEND -> Icons.Outlined.StarBorder
    RelationKind.ROMANCE -> Icons.Outlined.FavoriteBorder
    RelationKind.DISLIKE -> Icons.Outlined.ThumbDown
    RelationKind.ENEMY -> Icons.Outlined.LocalFireDepartment
    RelationKind.NEMESIS -> SkullLineIcon
    RelationKind.FAMILY -> Icons.Outlined.FamilyRestroom
    RelationKind.ALLY -> Icons.Outlined.Handshake
    RelationKind.DEBT -> Icons.Outlined.Paid
    RelationKind.OTHER -> Icons.Outlined.Link
}

/** Calavera de línea propia (no existe en Material Icons Outlined). */
private val SkullLineIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "SkullLine",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        val stroke = SolidColor(Color.Black)
        // Cráneo y mandíbula
        path(
            stroke = stroke,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(6f, 15.5f)
            curveTo(4.6f, 14.3f, 4f, 12.6f, 4f, 10.5f)
            curveTo(4f, 6.2f, 7.6f, 3f, 12f, 3f)
            curveTo(16.4f, 3f, 20f, 6.2f, 20f, 10.5f)
            curveTo(20f, 12.6f, 19.4f, 14.3f, 18f, 15.5f)
            lineTo(17f, 16.5f)
            lineTo(17f, 20f)
            lineTo(7f, 20f)
            lineTo(7f, 16.5f)
            close()
        }
        // Dientes
        path(stroke = stroke, strokeLineWidth = 1.6f, strokeLineCap = StrokeCap.Round) {
            moveTo(10f, 17.2f); lineTo(10f, 20f)
            moveTo(14f, 17.2f); lineTo(14f, 20f)
        }
        // Ojo izquierdo
        path(stroke = stroke, strokeLineWidth = 1.8f) {
            moveTo(9f, 10.5f)
            arcTo(1.5f, 1.5f, 0f, true, true, 8.99f, 10.5f)
            close()
        }
        // Ojo derecho
        path(stroke = stroke, strokeLineWidth = 1.8f) {
            moveTo(15f, 10.5f)
            arcTo(1.5f, 1.5f, 0f, true, true, 14.99f, 10.5f)
            close()
        }
        // Nariz
        path(stroke = stroke, strokeLineWidth = 1.6f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(12f, 13.2f)
            lineTo(11.1f, 15f)
            lineTo(12.9f, 15f)
            close()
        }
    }.build()
}
