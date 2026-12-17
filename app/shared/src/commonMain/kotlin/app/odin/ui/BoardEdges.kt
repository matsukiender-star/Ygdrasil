package app.odin.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import app.odin.board.BoardEdge
import app.odin.ui.kit.YgColors
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/** Geometría de una relación en pantalla: recta (mutua) o curva cuadrática (de una dirección). */
data class EdgeCurve(val p1: Offset, val ctrl: Offset?, val p2: Offset) {
    fun pointAt(t: Float): Offset {
        val c = ctrl ?: return Offset(p1.x + (p2.x - p1.x) * t, p1.y + (p2.y - p1.y) * t)
        val u = 1f - t
        return Offset(
            u * u * p1.x + 2f * u * t * c.x + t * t * p2.x,
            u * u * p1.y + 2f * u * t * c.y + t * t * p2.y,
        )
    }

    fun tangentAt(t: Float): Offset {
        val c = ctrl ?: return Offset(p2.x - p1.x, p2.y - p1.y)
        val u = 1f - t
        return Offset(
            2f * u * (c.x - p1.x) + 2f * t * (p2.x - c.x),
            2f * u * (c.y - p1.y) + 2f * t * (p2.y - c.y),
        )
    }

    fun midpoint(): Offset = pointAt(0.5f)
}

/** Etiqueta de una relación para dibujarla encima de las fichas y detectar clics sobre ella. */
data class EdgeLabelItem(
    val edge: BoardEdge,
    val pos: Offset,
    val text: String,
    val color: Color,
    val alpha: Float,
)

/**
 * Curva de una relación: las mutuas son rectas y las de una dirección se doblan hacia la derecha
 * de origen→destino (~18 % del largo, tope 60 px × escala), así A→B y B→A quedan de lados opuestos.
 */
fun relationCurve(p1: Offset, p2: Offset, directed: Boolean, scale: Float): EdgeCurve {
    if (!directed) return EdgeCurve(p1, null, p2)
    val dx = p2.x - p1.x
    val dy = p2.y - p1.y
    val len = hypot(dx, dy)
    if (len < 1f) return EdgeCurve(p1, null, p2)
    // En pantalla (+Y hacia abajo), (-dy, dx) apunta a la derecha mirando de p1 hacia p2.
    val nx = -dy / len
    val ny = dx / len
    val bend = (len * 0.18f).coerceAtMost(60f * scale)
    val ctrl = Offset((p1.x + p2.x) / 2f + nx * bend, (p1.y + p2.y) / 2f + ny * bend)
    return EdgeCurve(p1, ctrl, p2)
}

/** Grosor del lazo según los rombos (nivel 1..5): 1.5 + (level - 1) * 0.9 px × escala. */
fun relationStrokeWidth(level: Int, scale: Float, ui: Float = 1f, focused: Boolean = false): Float {
    val base = (1.5f + (level.coerceIn(1, 5) - 1) * 0.9f) * ui * max(0.6f, scale.coerceAtMost(1.4f))
    return if (focused) base * 1.15f else base
}

/** Dibuja la punta de flecha recortada al borde de la ficha destino. */
fun DrawScope.drawArrowHead(
    curve: EdgeCurve,
    target: DrawNode,
    skin: Skin,
    scale: Float,
    ui: Float,
    strokeWidth: Float,
    color: Color,
) {
    val t = arrowTipT(curve, target, skin, scale, ui)
    val tip = curve.pointAt(t)
    val tan = curve.tangentAt(t)
    val tLen = hypot(tan.x, tan.y)
    if (tLen < 0.001f) return
    val ux = tan.x / tLen
    val uy = tan.y / tLen
    val px = -uy
    val py = ux
    val arrowLen = (8f + strokeWidth * 1.8f).coerceIn(9f, 20f)
    val wing = arrowLen * 0.46f
    val backX = tip.x - ux * arrowLen
    val backY = tip.y - uy * arrowLen
    val head = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(backX + px * wing, backY + py * wing)
        lineTo(backX - px * wing, backY - py * wing)
        close()
    }
    drawPath(head, color, style = Fill)
}

/** Parámetro t en [0, 1] donde la curva toca el borde exterior de la ficha destino. */
private fun arrowTipT(curve: EdgeCurve, target: DrawNode, skin: Skin, scale: Float, ui: Float): Float {
    val cards = skin == Skin.CORK
    val cardHalfW: Float
    val cardHalfH: Float
    val circleR: Float
    if (cards) {
        val s = cardSize(target)
        cardHalfW = s.width * scale / 2f + 2f
        cardHalfH = s.height * scale / 2f + 2f
        circleR = 0f
    } else if (skin == Skin.SNOW || skin == Skin.MANUAL) {
        cardHalfW = 0f
        cardHalfH = 0f
        circleR = target.radius * scale + 3f * ui * scale
    } else {
        cardHalfW = 0f
        cardHalfH = 0f
        circleR = target.radius * scale.coerceIn(0.35f, 2.5f) + 3f
    }
    fun inside(p: Offset): Boolean = if (cards) {
        abs(p.x - curve.p2.x) <= cardHalfW && abs(p.y - curve.p2.y) <= cardHalfH
    } else {
        hypot(p.x - curve.p2.x, p.y - curve.p2.y) <= circleR
    }
    var lo = 0f
    var hi = 1f
    repeat(10) {
        val mid = (lo + hi) * 0.5f
        if (inside(curve.pointAt(mid))) hi = mid else lo = mid
    }
    return lo
}

/** Dibuja las etiquetas de relaciones encima de las fichas y devuelve sus rectángulos para detectar clics. */
fun DrawScope.drawRelationLabels(
    labels: List<EdgeLabelItem>,
    colors: YgColors,
    skin: Skin,
    scale: Float,
    ui: Float,
    text: TextMeasurer,
): List<Pair<BoardEdge, Rect>> {
    if (labels.isEmpty()) return emptyList()
    val hits = ArrayList<Pair<BoardEdge, Rect>>(labels.size)
    val pillBg = if (skin == Skin.CORK) colors.bg else colors.surface
    for (item in labels) {
        val layout = text.measure(
            item.text,
            TextStyle(
                color = colors.text.copy(alpha = item.alpha.coerceAtLeast(0.85f)),
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = max((11.5f * ui * scale.coerceIn(0.85f, 1.3f)).toSp().value, 11f).sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val dotR = 3.5f * ui
        val dotGap = 5f * ui
        val padH = 6f * ui
        val padV = 3f * ui
        val boxW = layout.size.width + padH * 2 + dotR * 2 + dotGap
        val boxH = layout.size.height + padV * 2
        val tl = freeSpot(Offset(item.pos.x - boxW / 2f, item.pos.y - boxH / 2f), Size(boxW, boxH), hits)
        drawRoundRect(pillBg.copy(alpha = 0.94f), tl, Size(boxW, boxH), CornerRadius(4f))
        drawRoundRect(item.color.copy(alpha = item.alpha.coerceAtLeast(0.75f)), tl, Size(boxW, boxH), CornerRadius(4f), style = Stroke(1.4f))
        drawCircle(item.color.copy(alpha = item.alpha.coerceAtLeast(0.85f)), dotR, Offset(tl.x + padH + dotR, tl.y + boxH / 2f))
        drawText(layout, topLeft = Offset(tl.x + padH + dotR * 2 + dotGap, tl.y + padV))
        hits += item.edge to Rect(tl, Size(boxW, boxH))
    }
    return hits
}

/** Distancia mínima en píxeles de un punto [p] a la curva [curve]. */
fun distanceToCurve(p: Offset, curve: EdgeCurve, steps: Int = 16): Float {
    if (curve.ctrl == null) return distanceToSegment(p, curve.p1, curve.p2)
    var best = Float.MAX_VALUE
    var prev = curve.p1
    for (i in 1..steps) {
        val next = curve.pointAt(i.toFloat() / steps)
        val d = distanceToSegment(p, prev, next)
        if (d < best) best = d
        prev = next
    }
    return best
}

private fun distanceToSegment(p: Offset, a: Offset, b: Offset): Float {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val lenSq = dx * dx + dy * dy
    if (lenSq < 0.0001f) return hypot(p.x - a.x, p.y - a.y)
    val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / lenSq).coerceIn(0f, 1f)
    return hypot(p.x - (a.x + t * dx), p.y - (a.y + t * dy))
}

/**
 * Busca la relación bajo un clic en pantalla: primero en sus etiquetas, luego a [tolerancePx] de la curva.
 * Los hilos de pertenencia (`relationId == null`) se ignoran.
 */
fun hitTestRelationEdge(
    tap: Offset,
    edges: List<BoardEdge>,
    nodes: Map<String, DrawNode>,
    toScreen: (Offset) -> Offset,
    scale: Float,
    tolerancePx: Float,
    labelHits: List<Pair<BoardEdge, Rect>>,
): BoardEdge? {
    for (i in labelHits.indices.reversed()) {
        val (edge, rect) = labelHits[i]
        if (edge.relationId != null && tap in rect) return edge
    }
    var bestEdge: BoardEdge? = null
    var bestDist = tolerancePx
    for (e in edges) {
        if (e.relationId == null) continue
        val a = nodes[e.sourceId] ?: continue
        val b = nodes[e.targetId] ?: continue
        val curve = relationCurve(toScreen(a.pos), toScreen(b.pos), e.directed, scale)
        val d = distanceToCurve(tap, curve)
        if (d <= bestDist) {
            bestDist = d
            bestEdge = e
        }
    }
    return bestEdge
}

/**
 * Esquina para una etiqueta que no tape a las ya puestas: prueba su lugar y luego se recorre media o una altura
 * hacia abajo y hacia arriba, alternando. Si no cabe en ninguna, se queda en su lugar.
 */
internal fun freeSpot(tl: Offset, size: Size, placed: List<Pair<BoardEdge, Rect>>): Offset {
    val gap = 2f
    for (k in 0..8) {
        val step = (k + 1) / 2 * (if (k % 2 == 1) 1 else -1)
        val cand = Offset(tl.x, tl.y + step * (size.height + gap))
        val r = Rect(cand, size)
        if (placed.none { it.second.inflate(gap).overlaps(r) }) return cand
    }
    return tl
}
