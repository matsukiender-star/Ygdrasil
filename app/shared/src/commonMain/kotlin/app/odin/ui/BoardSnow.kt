package app.odin.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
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
import app.odin.board.SnowNode
import app.odin.core.Entry
import app.odin.core.LifeState
import app.odin.ui.kit.YgColors
import kotlin.math.hypot
import kotlin.math.max

/** Botón (+) en el Copo: [parentId] null es el fijo junto a la campaña; si no, cuelga de esa ficha. */
data class SnowPlusButton(val parentId: String?, val worldPos: Offset, val radius: Float)

/** Radio de la ficha redonda del Copo y Manual, en unidades del mundo, ya multiplicado por el tamaño de la interfaz. */
fun snowRadius(e: Entry, ui: Float): Float = (if (e.category.isHub) 40f else 32f) * ui

/** Las bolitas (+) del Copo: una por rama, ya acomodadas por [app.odin.board.SnowflakeLayout] como el último hijo. */
fun snowPlusButtons(snow: List<SnowNode>, ui: Float): List<SnowPlusButton> =
    snow.filter { it.plus }.map { SnowPlusButton(parentId = it.parentId, worldPos = Offset(it.x, it.y), radius = 17f * ui) }

fun hitTestSnowPlus(buttons: List<SnowPlusButton>, world: Offset): SnowPlusButton? =
    buttons.lastOrNull { (it.worldPos - world).getDistance() <= it.radius + 6f }

/** Botón para plegar o desplegar la rama de una ficha; [hidden] = cuántas oculta (0 = está abierta). */
data class SnowFoldButton(val entryId: String, val worldPos: Offset, val radius: Float, val hidden: Int)

/** Va abajo a la izquierda de la ficha, del lado contrario al nombre. */
fun snowFoldButton(id: String, pos: Offset, entryRadius: Float, hidden: Int, ui: Float) =
    SnowFoldButton(id, pos + Offset(-entryRadius * 0.85f, entryRadius * 0.85f), 13f * ui, hidden)

fun hitTestSnowFold(buttons: List<SnowFoldButton>, world: Offset): SnowFoldButton? =
    buttons.lastOrNull { (it.worldPos - world).getDistance() <= it.radius + 4f }

/** "−" para plegar; "+N" (cuántas oculta) para desplegar. */
fun DrawScope.drawSnowFoldButton(btn: SnowFoldButton, colors: YgColors, text: TextMeasurer, toScreen: (Offset) -> Offset, scale: Float, ui: Float) {
    val c = toScreen(btn.worldPos)
    val r = btn.radius * scale
    if (c.x < -r || c.x > size.width + r || c.y < -r || c.y > size.height + r) return
    val folded = btn.hidden > 0
    drawCircle(if (folded) colors.accent else colors.surface, r, c)
    drawCircle(colors.accent, r, c, style = Stroke(1.6f * ui * scale.coerceIn(0.7f, 1.4f)))
    val layout = text.measure(
        if (folded) "+${btn.hidden}" else "−",
        TextStyle(color = if (folded) colors.onAccent else colors.text, fontWeight = FontWeight.Bold, fontSize = max((11f * ui * scale).toSp().value, 9f).sp),
        maxLines = 1,
    )
    drawText(layout, topLeft = Offset(c.x - layout.size.width / 2f, c.y - layout.size.height / 2f))
}

/** Dibuja el círculo punteado (+) para agregar fichas en el Copo. */
fun DrawScope.drawSnowPlusButton(
    btn: SnowPlusButton,
    hovered: Boolean,
    colors: YgColors,
    toScreen: (Offset) -> Offset,
    scale: Float,
    ui: Float,
) {
    val c = toScreen(btn.worldPos)
    val r = btn.radius * scale
    if (c.x < -r || c.x > size.width + r || c.y < -r || c.y > size.height + r) return
    val strokeColor = if (hovered) colors.accent else colors.muted
    val fillColor = if (hovered) colors.accent.copy(alpha = 0.16f) else colors.bg.copy(alpha = 0.92f)
    drawCircle(fillColor, r, c)
    drawCircle(
        strokeColor,
        r,
        c,
        style = Stroke(width = 2f * ui * scale.coerceIn(0.7f, 1.4f), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f * scale, 4f * scale))),
    )
    val arm = r * 0.45f
    val lw = 2.2f * ui * scale.coerceIn(0.7f, 1.4f)
    drawLine(strokeColor, Offset(c.x - arm, c.y), Offset(c.x + arm, c.y), strokeWidth = lw)
    drawLine(strokeColor, Offset(c.x, c.y - arm), Offset(c.x, c.y + arm), strokeWidth = lw)
}

/** Ramas del árbol: de cada ficha a su padre, o a la campaña si no tiene. */
fun DrawScope.drawSnowBranches(
    snow: List<SnowNode>,
    colors: YgColors,
    toScreen: (Offset) -> Offset,
    scale: Float,
    ui: Float,
    dim: Boolean = false,
    plusVisible: (String?) -> Boolean = { true },
) {
    val pos = snow.associate { it.entryId to Offset(it.x, it.y) }
    val width = 2f * ui * scale.coerceIn(0.6f, 1.6f)
    val alpha = if (dim) 0.22f else 0.55f
    for (n in snow) {
        if (n.entryId == null) continue
        val parent = pos[n.parentId] ?: Offset.Zero
        if (n.plus) {
            if (!plusVisible(n.parentId)) continue
            drawLine(colors.muted.copy(alpha = alpha * 0.7f), toScreen(parent), toScreen(Offset(n.x, n.y)), strokeWidth = width * 0.8f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f * scale, 5f * scale)))
        } else {
            drawLine(colors.muted.copy(alpha = alpha), toScreen(parent), toScreen(Offset(n.x, n.y)), strokeWidth = width)
        }
    }
}

/**
 * Relaciones entre fichas en el Copo: mutuas rectas y sólidas; de una dirección en curva punteada con flecha.
 * Devuelve las etiquetas a dibujar encima de las fichas.
 */
fun DrawScope.drawSnowRelations(
    relations: List<BoardEdge>,
    nodes: Map<String, DrawNode>,
    focusId: String?,
    showAll: Boolean,
    toScreen: (Offset) -> Offset,
    scale: Float,
    ui: Float,
): List<EdgeLabelItem> {
    if (!showAll && focusId == null) return emptyList()
    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 7f))
    val labels = ArrayList<EdgeLabelItem>()

    for (e in relations) {
        val type = e.type ?: continue
        val lit = focusId != null && (e.sourceId == focusId || e.targetId == focusId)
        if (!showAll && !lit) continue
        val a = nodes[e.sourceId] ?: continue
        val b = nodes[e.targetId] ?: continue
        val p1 = toScreen(a.pos)
        val p2 = toScreen(b.pos)
        val curve = relationCurve(p1, p2, e.directed, scale)

        val color = Color(type.color)
        val alpha = when {
            focusId != null && !lit -> 0.14f
            lit -> 0.95f
            else -> 0.78f
        }
        val width = relationStrokeWidth(e.level, scale, ui, focused = lit)
        val strokeColor = color.copy(alpha = alpha)
        val effect = if (e.directed) dash else null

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
            drawArrowHead(curve, b, Skin.SNOW, scale, ui, width, strokeColor)
        }

        if ((lit || (showAll && focusId == null && scale >= 0.95f)) && e.label.isNotBlank()) {
            labels += EdgeLabelItem(e, curve.midpoint(), e.shownLabel(), color, alpha)
        }
    }
    return labels
}

/** Dibuja los nodos virtuales de las ramas fijas del Copo (Jugadores, Facciones, Tramas, Sin lugar). */
fun DrawScope.drawSnowGroupNodes(
    snow: List<SnowNode>,
    colors: YgColors,
    toScreen: (Offset) -> Offset,
    scale: Float,
    text: TextMeasurer,
    font: FontFamily?,
    ui: Float,
    dim: Boolean = false,
) {
    val alpha = if (dim) 0.35f else 1f
    for (n in snow) {
        val label = n.groupLabel ?: continue
        val p = toScreen(Offset(n.x, n.y))
        val layout = text.measure(
            label.uppercase(),
            TextStyle(
                color = colors.text.copy(alpha = alpha),
                fontFamily = font,
                fontWeight = FontWeight.Bold,
                fontSize = max((13f * ui * scale).toSp().value, 11f).sp,
                textAlign = TextAlign.Center,
            ),
            maxLines = 1,
        )
        val padH = 12f * ui * scale.coerceIn(0.75f, 1.3f)
        val padV = 6f * ui * scale.coerceIn(0.75f, 1.3f)
        val w = layout.size.width + padH * 2
        val h = layout.size.height + padV * 2
        if (p.x < -w || p.x > size.width + w || p.y < -h || p.y > size.height + h) continue
        val tl = Offset(p.x - w / 2f, p.y - h / 2f)
        drawRoundRect(colors.surface.copy(alpha = 0.95f * alpha), tl, Size(w, h), CornerRadius(6f))
        drawRoundRect(colors.line.copy(alpha = alpha), tl, Size(w, h), CornerRadius(6f), style = Stroke(2f * ui * scale.coerceIn(0.7f, 1.3f)))
        drawText(layout, topLeft = Offset(tl.x + padH, tl.y + padV))
    }
}

/** La campaña al centro: aro del color de acento con su carátula (recortada al centro) o, sin carátula, el libro. */
fun DrawScope.drawSnowCenter(
    icon: Painter,
    cover: ImageBitmap?,
    colors: YgColors,
    toScreen: (Offset) -> Offset,
    scale: Float,
    ui: Float,
    name: String,
    text: TextMeasurer,
    font: FontFamily?,
) {
    val c = toScreen(Offset.Zero)
    val r = 56f * ui * scale
    if (c.x < -r || c.x > size.width + r || c.y < -r || c.y > size.height + r) return
    drawCircle(colors.bg, r, c)
    if (cover != null) {
        val side = minOf(cover.width, cover.height)
        clipPath(Path().apply { addOval(Rect(c, r)) }) {
            drawImage(
                cover,
                srcOffset = IntOffset((cover.width - side) / 2, (cover.height - side) / 3),
                srcSize = IntSize(side, side),
                dstOffset = IntOffset((c.x - r).toInt(), (c.y - r).toInt()),
                dstSize = IntSize((2 * r).toInt(), (2 * r).toInt()),
            )
        }
    } else {
        drawIcon(icon, c, r * 1.2f, colors.accent)
    }
    drawCircle(colors.accent, r, c, style = Stroke(7f * ui * scale))
    // El nombre de la campaña debajo del núcleo, con fondo para que se lea sobre las líneas.
    val layout = text.measure(
        name.uppercase(),
        TextStyle(color = colors.text, fontFamily = font, fontWeight = FontWeight.Bold, fontSize = max((14f * ui * scale).toSp().value, 11f).sp, textAlign = TextAlign.Center),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        constraints = Constraints(maxWidth = (r * 4f).toInt().coerceAtLeast(1)),
    )
    val tl = Offset(c.x - layout.size.width / 2f, c.y + r + 8f * ui * scale)
    drawRoundRect(colors.bg.copy(alpha = 0.85f), tl - Offset(6f, 3f), Size(layout.size.width + 12f, layout.size.height + 6f), CornerRadius(4f))
    drawText(layout, topLeft = tl)
}

/** Ficha redonda de tablero 2D: aro de categoría, retrato o silueta "???" si es secreta, esquinas al seleccionar y nombre arriba. */
fun DrawScope.drawSnowToken(
    n: DrawNode,
    p: Offset,
    scale: Float,
    selected: Boolean,
    dim: Boolean,
    icon: Painter,
    colors: YgColors,
    text: TextMeasurer,
    font: FontFamily?,
    ui: Float,
    showLabel: Boolean = true,
) {
    val r = n.radius * scale
    val margin = r + 60f * ui * scale
    if (p.x < -margin || p.x > size.width + margin || p.y < -margin || p.y > size.height + margin) return
    val alpha = if (dim) 0.32f else 1f
    if (selected) {
        drawCircle(colors.accent.copy(alpha = 0.22f), r + 7f * scale, p)
        drawSelectionCorners(p, r + 9f * scale, colors.accent, 2.5f * ui * scale.coerceIn(0.7f, 1.4f))
    }
    drawCircle(colors.bg, r, p)
    val hidden = n.entry.isPrivate
    val img = if (hidden) null else n.image
    if (hidden) {
        drawIcon(icon, p, r * 1.15f, colors.muted.copy(alpha = alpha * 0.35f))
        val qLayout = text.measure(
            "???",
            TextStyle(
                color = colors.text.copy(alpha = alpha),
                fontFamily = font,
                fontWeight = FontWeight.Bold,
                fontSize = max((14f * ui * scale).toSp().value, 10f).sp,
                textAlign = TextAlign.Center,
            ),
            maxLines = 1,
        )
        drawText(qLayout, topLeft = Offset(p.x - qLayout.size.width / 2f, p.y - qLayout.size.height / 2f))
    } else if (img != null) {
        clipPath(Path().apply { addOval(Rect(p, r)) }) {
            drawImage(
                img,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(img.width, img.height),
                dstOffset = IntOffset((p.x - r).toInt(), (p.y - r).toInt()),
                dstSize = IntSize((2 * r).toInt(), (2 * r).toInt()),
                alpha = alpha,
            )
        }
    } else {
        drawIcon(icon, p, r * 1.25f, colors.muted.copy(alpha = alpha))
    }
    drawCircle(n.color.copy(alpha = alpha), r, p, style = Stroke(max(2.5f, 5f * ui * scale)))
    if (!showLabel) return
    val dead = n.entry.npc?.life == LifeState.DEAD
    val label = text.measure(
        n.entry.name.uppercase(),
        TextStyle(
            color = (if (dead) colors.danger else colors.text).copy(alpha = alpha),
            fontFamily = font,
            fontWeight = FontWeight.Bold,
            // Crece con el zoom, pero nunca baja de 12 para que se lea.
            fontSize = max((15f * ui * scale).toSp().value, 12f).sp,
            textAlign = TextAlign.Center,
            textDecoration = if (dead) TextDecoration.LineThrough else null,
        ),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        constraints = Constraints(maxWidth = max(200f * ui * scale, 120f).toInt()),
    )
    drawText(label, topLeft = Offset(p.x - label.size.width / 2f, p.y - r - 6f * ui * scale - label.size.height))
}

/** Cuatro escuadras alrededor de una ficha seleccionada, al estilo tablero 2D. */
fun DrawScope.drawSelectionCorners(center: Offset, half: Float, color: Color, strokeWidth: Float) {
    val leg = (half * 0.34f).coerceIn(6f, 18f)
    val l = center.x - half
    val r = center.x + half
    val t = center.y - half
    val b = center.y + half
    drawLine(color, Offset(l, t), Offset(l + leg, t), strokeWidth)
    drawLine(color, Offset(l, t), Offset(l, t + leg), strokeWidth)
    drawLine(color, Offset(r, t), Offset(r - leg, t), strokeWidth)
    drawLine(color, Offset(r, t), Offset(r, t + leg), strokeWidth)
    drawLine(color, Offset(l, b), Offset(l + leg, b), strokeWidth)
    drawLine(color, Offset(l, b), Offset(l, b - leg), strokeWidth)
    drawLine(color, Offset(r, b), Offset(r - leg, b), strokeWidth)
    drawLine(color, Offset(r, b), Offset(r, b - leg), strokeWidth)
}

private fun DrawScope.drawIcon(icon: Painter, center: Offset, side: Float, tint: Color) {
    translate(center.x - side / 2f, center.y - side / 2f) {
        with(icon) { draw(Size(side, side), colorFilter = ColorFilter.tint(tint)) }
    }
}
