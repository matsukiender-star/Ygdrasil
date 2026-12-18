package app.odin.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import app.odin.board.BoardEdge
import app.odin.board.shownLabel
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.LifeState
import app.odin.ui.kit.YgColors
import kotlin.math.max

enum class Skin(val label: String) {
    SNOW("Copo"),
    CORK("Cartas"),
    MANUAL("Libre"),
}

/** Lo que el dibujo necesita de cada nodo en este fotograma. */
class DrawNode(
    val entry: Entry,
    val pos: Offset,
    val radius: Float,
    val color: Color,
    val pinned: Boolean,
    val image: ImageBitmap?,
)

/** Tamaño de la tarjeta en el corcho, en unidades del mundo. */
fun cardSize(n: DrawNode): Size = if (n.entry.category.isHub) Size(170f, 64f) else Size(140f, 92f)

/** Tarjetas a partir de este zoom; por debajo, puntos (zoom semántico). */
const val CARD_ZOOM = 0.7f

fun DrawScope.drawEdges(
    edges: List<BoardEdge>,
    nodes: Map<String, DrawNode>,
    skin: Skin,
    colors: YgColors,
    focus: Set<String>?,
    toScreen: (Offset) -> Offset,
    scale: Float,
    ui: Float,
): List<EdgeLabelItem> {
    val membershipDash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
    val relationDash = PathEffect.dashPathEffect(floatArrayOf(10f, 7f))
    val labels = ArrayList<EdgeLabelItem>()
    val pad = 140f
    val labelZoom = if (skin == Skin.MANUAL) 0.75f else 0.95f
    for (e in edges) {
        val membership = e.type == null
        if (skin == Skin.MANUAL && membership) continue
        val a = nodes[e.sourceId] ?: continue
        val b = nodes[e.targetId] ?: continue
        val p1 = toScreen(a.pos)
        val p2 = toScreen(b.pos)
        if ((p1.x < -pad && p2.x < -pad) || (p1.x > size.width + pad && p2.x > size.width + pad) ||
            (p1.y < -pad && p2.y < -pad) || (p1.y > size.height + pad && p2.y > size.height + pad)
        ) continue
        val lit = focus == null || (e.sourceId in focus && e.targetId in focus)
        val base = if (membership) colors.muted else Color(e.type.color)
        val alpha = when {
            !lit -> 0.12f
            membership -> 0.45f
            focus != null -> 1f
            else -> 0.85f
        }
        if (membership) {
            val width = 1.2f * (if (focus != null && lit) 1.4f else 1f) * max(0.6f, scale.coerceAtMost(1.4f))
            drawLine(base.copy(alpha = alpha), p1, p2, strokeWidth = width, pathEffect = membershipDash)
            continue
        }
        val width = relationStrokeWidth(e.level, scale, ui, focused = focus != null && lit)
        val curve = relationCurve(p1, p2, e.directed, scale)
        val strokeColor = base.copy(alpha = alpha)
        val effect = if (e.directed) relationDash else null
        if (curve.ctrl != null) {
            val path = Path().apply {
                moveTo(curve.p1.x, curve.p1.y)
                quadraticTo(curve.ctrl.x, curve.ctrl.y, curve.p2.x, curve.p2.y)
            }
            drawPath(path, strokeColor, style = Stroke(width = width, pathEffect = effect))
        } else {
            drawLine(strokeColor, curve.p1, curve.p2, strokeWidth = width, pathEffect = effect)
        }
        if (e.directed) {
            drawArrowHead(curve, b, skin, scale, ui, width, strokeColor)
        }
        if (lit && e.label.isNotBlank() && (focus != null || scale >= labelZoom)) {
            labels += EdgeLabelItem(e, curve.midpoint(), e.shownLabel(), base, alpha)
        }
    }
    return labels
}

fun DrawScope.drawNodes(
    nodes: Collection<DrawNode>,
    skin: Skin,
    colors: YgColors,
    focus: Set<String>?,
    selectedId: String?,
    toScreen: (Offset) -> Offset,
    scale: Float,
    text: TextMeasurer,
    icons: Map<Category, Painter>,
    titleFont: FontFamily?,
    ui: Float,
    dimIds: Set<String> = emptySet(),
) {
    val cards = skin == Skin.CORK
    // Primero los que están apagados, luego los iluminados, para que queden encima.
    val ordered = nodes.sortedBy { if (focus == null || it.entry.id in focus) 1 else 0 }
    val pad = 140f * ui
    for (n in ordered) {
        val p = toScreen(n.pos)
        if (p.x < -pad || p.x > size.width + pad || p.y < -pad || p.y > size.height + pad) continue
        val dim = (focus != null && n.entry.id !in focus) || n.entry.id in dimIds
        val selected = n.entry.id == selectedId
        if (cards) {
            drawCard(n, p, scale, dim, selected, colors, text)
        } else {
            val showLabel = !dim && (skin == Skin.MANUAL || n.entry.category.isHub || scale >= 0.72f || selected)
            drawSnowToken(
                n = n,
                p = p,
                scale = if (skin == Skin.MANUAL) scale else scale.coerceIn(0.45f, 2.2f),
                selected = selected,
                dim = dim,
                icon = icons.getValue(n.entry.category),
                colors = colors,
                text = text,
                font = titleFont,
                ui = ui,
                showLabel = showLabel,
            )
        }
    }
}

private fun DrawScope.drawCard(
    n: DrawNode,
    p: Offset,
    scale: Float,
    dim: Boolean,
    selected: Boolean,
    colors: YgColors,
    text: TextMeasurer,
) {
    val s = cardSize(n)
    val w = s.width * scale
    val h = s.height * scale
    val tl = Offset(p.x - w / 2, p.y - h / 2)
    val a = if (dim) 0.35f else 1f
    val corner = CornerRadius(4f)
    drawRoundRect(colors.bg.copy(alpha = a), tl, Size(w, h), corner)
    drawRoundRect(
        (if (selected) colors.accent else n.color).copy(alpha = a),
        tl,
        Size(w, h),
        corner,
        style = Stroke(if (selected) 2.5f else 1.5f),
    )
    // Franja izquierda del color de su categoría o facción.
    drawRect(n.color.copy(alpha = a), tl, Size(5f * scale, h))
    var textLeft = tl.x + 11f * scale
    val hidden = n.entry.isPrivate
    val img = if (hidden) null else n.image
    if (hidden && !n.entry.category.isHub) {
        val side = (h - 16f * scale).coerceAtLeast(12f)
        val boxW = side * 0.8f
        val boxTl = Offset(tl.x + 11f * scale, tl.y + 8f * scale)
        drawRoundRect(colors.surface.copy(alpha = a), boxTl, Size(boxW, side), CornerRadius(3f))
        val q = text.measure(
            "???",
            TextStyle(color = colors.text.copy(alpha = a), fontSize = (11f * scale).toSp(), fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
        drawText(q, topLeft = Offset(boxTl.x + (boxW - q.size.width) / 2f, boxTl.y + (side - q.size.height) / 2f))
        textLeft += boxW + 6f * scale
    } else if (img != null && !n.entry.category.isHub) {
        val side = (h - 16f * scale).toInt().coerceAtLeast(8)
        drawImage(
            img,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(img.width, img.height),
            dstOffset = IntOffset((tl.x + 11f * scale).toInt(), (tl.y + 8f * scale).toInt()),
            dstSize = IntSize((side * 0.8f).toInt(), side),
            alpha = a,
        )
        textLeft += side * 0.8f + 6f * scale
    }
    val maxW = (tl.x + w - textLeft - 6f * scale).toInt().coerceAtLeast(10)
    val dead = n.entry.npc?.life == LifeState.DEAD
    val title = text.measure(
        n.entry.name.uppercase(),
        TextStyle(
            color = (if (dead) colors.danger else colors.text).copy(alpha = a),
            // En px proporcionales a la carta (no en sp): si no, en Muy grande la letra crece y la carta no, y se enciman.
            fontSize = (12.5f * scale).toSp(),
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            textDecoration = if (dead) TextDecoration.LineThrough else null,
        ),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        constraints = Constraints(maxWidth = maxW),
    )
    drawText(title, topLeft = Offset(textLeft, tl.y + 8f * scale))
    val sub = n.entry.npc?.role?.takeIf { it.name != "NONE" }?.label ?: n.entry.category.displaySingular()
    val subLayout = text.measure(
        sub,
        TextStyle(color = colors.muted.copy(alpha = a), fontSize = (11f * scale).toSp(), fontFamily = FontFamily.SansSerif),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        constraints = Constraints(maxWidth = maxW),
    )
    drawText(subLayout, topLeft = Offset(textLeft, tl.y + h - subLayout.size.height - 6f * scale))
    if (n.pinned) {
        val pin = Offset(p.x, tl.y + 2f)
        drawCircle(colors.accent.copy(alpha = a), 5.5f * scale, pin)
    }
}

/** Prueba de clic en coordenadas del mundo. Devuelve la ficha más cercana dentro de su figura. */
fun hitTest(nodes: Collection<DrawNode>, world: Offset, skin: Skin, scale: Float): DrawNode? {
    val cards = skin == Skin.CORK
    return nodes.lastOrNull { n ->
        if (skin == Skin.SNOW || skin == Skin.MANUAL) {
            (n.pos - world).getDistance() <= n.radius
        } else if (cards) {
            val s = cardSize(n)
            world.x in (n.pos.x - s.width / 2)..(n.pos.x + s.width / 2) && world.y in (n.pos.y - s.height / 2)..(n.pos.y + s.height / 2)
        } else {
            val r = (n.radius * scale.coerceIn(0.35f, 2.5f) + 6f) / scale
            (n.pos - world).getDistance() <= r
        }
    }
}
