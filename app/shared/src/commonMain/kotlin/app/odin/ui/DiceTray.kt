package app.odin.ui

import app.odin.ui.kit.floatsOverEditor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.odin.core.DiceRoll
import app.odin.core.DiceShapes
import app.odin.core.RollMode
import app.odin.core.system.rules
import app.odin.core.M3
import app.odin.core.V3
import app.odin.ui.kit.EscapeEffect
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.random.Random

private const val ROLL_SECONDS = 1.35f
private const val MAX_SHOWN = 20
private const val GRAVITY = 980f

/** Un dado en la bandeja: posición, altura, velocidad, giro físico y cara en la que cae. */
private class TrayDie(
    val sides: Int,
    val face: Int,
    val label: (Int) -> String,
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var rot: M3,
    var omegaZ: Float,
    val delay: Float,
    val final: M3,
) {
    fun rotation(t: Float): M3 {
        if (t >= 1f) return final
        val u = ((t - 0.58f) / 0.42f).coerceIn(0f, 1f)
        val smooth = u * u * (3f - 2f * u)
        return rot.slerpTo(final, smooth)
    }
}

/**
 * Bandeja con los dados 3D de la última tirada (6.9b). El resultado ya lo decidió un sorteo justo ([DiceRoll]);
 * la animación solo hace que cada dado caiga en su cara. Esc o la X la cierran.
 */
@Composable
fun DiceTray(state: AppState, modifier: Modifier = Modifier) {
    val rolls = state.rolls
    if (rolls.isEmpty()) return
    if (state.tableView && rolls.any { it.hidden }) return HiddenRoll(state, modifier)
    val colors = Yg.c
    val rPx = with(LocalDensity.current) { 30.dp.toPx() }
    val dieColor = state.settings.diceColor?.let { Color(it) } ?: colors.accent
    val ink = when (state.settings.diceColor) {
        null -> colors.onAccent
        // De las dos tintas del tema (la oscura y la clara), la que más contraste dé con el dado.
        else -> listOf(colors.bg, colors.text).maxBy { ink -> val a = ink.luminance() + 0.05f; val b = dieColor.luminance() + 0.05f; maxOf(a, b) / minOf(a, b) }
    }
    val text = rememberTextMeasurer()
    val still = app.odin.ui.kit.LocalReduceMotion.current
    var t by remember(state.rollSeq) { mutableFloatStateOf(0f) }
    val dice = remember(state.rollSeq) { mutableListOf<TrayDie>() }
    var trayW by remember { mutableFloatStateOf(0f) }
    var trayH by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(state.rollSeq) {
        var last = withFrameNanos { it }
        var elapsed = 0f
        // Con movimiento reducido el vuelo se calcula de golpe y solo se ve dónde cayeron.
        while (still && elapsed < ROLL_SECONDS) { elapsed += 1 / 60f; step(dice, 1 / 60f, elapsed, trayW, trayH, rPx) }
        while (elapsed < ROLL_SECONDS) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1e9f).coerceAtMost(0.05f)
            last = now
            elapsed += dt
            step(dice, dt, elapsed, trayW, trayH, rPx)
            t = (elapsed / ROLL_SECONDS).coerceAtMost(1f)
        }
        t = 1f
    }
    EscapeEffect(true) { state.rolls = emptyList() }

    Column(
        modifier.floatsOverEditor().widthIn(max = 640.dp).clip(YShape).background(colors.surface).border(1.dp, colors.accent, YShape).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val title = if (rolls.size == 1) rolls[0].label.ifBlank { "Tirada" } else "Tiradas"
            YText(title.uppercase(), style = Yg.type.heading, color = colors.text, modifier = Modifier.weight(1f))
            YButton("Otra vez", { state.reroll() })
            YIconButton(Icons.Outlined.Close, "Cerrar los dados", onClick = { state.rolls = emptyList() })
        }
        Box(Modifier.fillMaxWidth().height(190.dp).clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape)) {
            Canvas(Modifier.fillMaxWidth().height(190.dp)) {
                if (dice.isEmpty() && size.width > 0) {
                    trayW = size.width; trayH = size.height
                    dice += spawn(rolls, size.width, size.height, rPx, state.rollSeq)
                }
                val elapsed = t * ROLL_SECONDS
                val shadowColor = colors.text.copy(alpha = 0.16f)
                dice.filter { elapsed >= it.delay }.forEach { d ->
                    drawDie(d, d.rotation(t), rPx, dieColor, ink, colors.line, shadowColor, text, t >= 1f)
                }
            }
        }
        rolls.forEach { roll ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                YText(if (t >= 1f) "${roll.total}" else "…", style = Yg.type.title, color = colors.accent)
                YText(roll.describe(), style = Yg.type.small, color = colors.muted)
            }
        }
        if (rolls.any { it.canHaveMode } && state.campaign?.rules?.dados?.ventaja != false) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RollMode.entries.forEach { m ->
                YButton(m.label, { state.rollWith(m) }, kind = if (rolls.any { it.mode == m }) YButtonKind.FILLED else YButtonKind.OUTLINE)
            }
        }
        val hidden = rolls.sumOf { it.dice.size } - MAX_SHOWN
        if (hidden > 0) YText("Y $hidden dados más (ya sumados).", style = Yg.type.small, color = colors.muted)
    }
}

/** En la pantalla de la mesa, una tirada oculta solo avisa que hubo una. */
@Composable
private fun HiddenRoll(state: AppState, modifier: Modifier) {
    EscapeEffect(true) { state.rolls = emptyList() }
    Row(
        modifier.floatsOverEditor().clip(YShape).background(Yg.c.surface).border(1.dp, Yg.c.accent, YShape).padding(12.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        YText("TIRADA OCULTA", style = Yg.type.heading)
        YIconButton(Icons.Outlined.Close, "Cerrar los dados", onClick = { state.rolls = emptyList() })
    }
}

private fun spawn(rolls: List<DiceRoll>, w: Float, h: Float, r: Float, seed: Int): List<TrayDie> {
    val rnd = Random(seed * 7919 + 13)
    val all = rolls.flatMap { roll -> roll.dice + listOfNotNull(roll.dropped?.let { 20 to it }) }.take(MAX_SHOWN)
    val lanes = (all.size.coerceAtLeast(1)).coerceAtMost(4)
    val usableH = (h - 2f * r).coerceAtLeast(1f)
    return all.mapIndexed { i, (sides, value) ->
        val faces = DiceShapes.faces(sides)
        val idx = if (sides == 100) 0 else (value - 1).coerceIn(0, faces.size - 1)
        val label: (Int) -> String = { f -> if (sides == 100) (if (f == idx) "$value" else "${(f + 1) * 10}") else "${f + 1}" }
        // La cara del resultado mira a la cámara; un giro al azar sobre el eje de la vista para que no salgan iguales.
        val final = M3.axis(V3(0f, 0f, 1f), rnd.nextFloat() * 2f * PI.toFloat()) * M3.align(DiceShapes.normal(faces[idx]), V3(0f, 0f, 1f))
        val lane = if (lanes == 1) 0.5f else (i % lanes) / (lanes - 1f)
        val startY = (r + lane * usableH + (rnd.nextFloat() - 0.5f) * r * 0.8f).coerceIn(r, (h - r).coerceAtLeast(r))
        val initialRot = M3.axis(
            V3(rnd.nextFloat() - 0.5f, rnd.nextFloat() - 0.5f, rnd.nextFloat() - 0.5f),
            rnd.nextFloat() * 2f * PI.toFloat(),
        )
        TrayDie(
            sides, idx, label,
            x = r * 0.6f,
            y = startY,
            z = 12f + rnd.nextFloat() * 16f,
            vx = w * (1.25f + rnd.nextFloat() * 0.75f),
            vy = (rnd.nextFloat() - 0.5f) * h * 2.2f,
            vz = 80f + rnd.nextFloat() * 70f,
            rot = initialRot,
            omegaZ = (rnd.nextFloat() - 0.5f) * 9f,
            delay = (i * 0.025f).coerceAtMost(0.14f),
            final = final,
        )
    }
}

/** Física de lanzamiento: entran rodando desde un lado, botan, rebotan en las orillas y frenan con fricción. */
private fun step(dice: List<TrayDie>, dt: Float, elapsed: Float, w: Float, h: Float, r: Float) {
    if (w <= 0f) return
    val active = dice.filter { elapsed >= it.delay }
    for (d in active) {
        val dx = d.vx * dt
        val dy = d.vy * dt
        d.x += dx
        d.y += dy
        d.vz -= GRAVITY * dt
        d.z += d.vz * dt
        if (d.z <= 0f) {
            d.z = 0f
            d.vz = if (-d.vz * 0.42f < 25f) 0f else -d.vz * 0.42f
        }
        val onTable = d.z <= 0.5f
        val drag = if (onTable) 2.6f else 0.4f
        val friction = exp(-drag * dt)
        val spinFriction = exp(-(if (onTable) 2.4f else 0.5f) * dt)

        if (d.x < r) { d.x = r; d.vx = -d.vx * 0.58f; d.omegaZ += d.vy / r * 0.18f }
        if (d.x > w - r) { d.x = w - r; d.vx = -d.vx * 0.58f; d.omegaZ -= d.vy / r * 0.18f }
        if (d.y < r) { d.y = r; d.vy = -d.vy * 0.58f; d.omegaZ -= d.vx / r * 0.18f }
        if (d.y > h - r) { d.y = h - r; d.vy = -d.vy * 0.58f; d.omegaZ += d.vx / r * 0.18f }

        val dist = hypot(dx, dy)
        if (dist > 1e-3f) {
            d.rot = M3.axis(V3(-dy, dx, 0f), dist / r.coerceAtLeast(1f)) * d.rot
        }
        if (kotlin.math.abs(d.omegaZ) > 1e-3f) {
            d.rot = M3.axis(V3(0f, 0f, 1f), d.omegaZ * dt) * d.rot
        }

        d.vx *= friction
        d.vy *= friction
        d.omegaZ *= spinFriction
    }
    for (i in active.indices) for (j in i + 1 until active.size) {
        val a = active[i]; val b = active[j]
        val dx = b.x - a.x; val dy = b.y - a.y
        val dist = hypot(dx, dy).coerceAtLeast(0.01f)
        val min = 2f * r * 0.95f
        if (dist < min) {
            val push = (min - dist) / 2f
            val nx = dx / dist; val ny = dy / dist
            a.x -= nx * push; a.y -= ny * push; b.x += nx * push; b.y += ny * push
            val rel = (b.vx - a.vx) * nx + (b.vy - a.vy) * ny
            if (rel < 0f) {
                val imp = rel * 0.8f
                a.vx += imp * nx; a.vy += imp * ny; b.vx -= imp * nx; b.vy -= imp * ny
                val tan = (b.vx - a.vx) * -ny + (b.vy - a.vy) * nx
                a.omegaZ += tan / r * 0.12f
                b.omegaZ -= tan / r * 0.12f
            }
        }
    }
}

private fun DrawScope.drawDie(d: TrayDie, rot: M3, r: Float, color: Color, ink: Color, edge: Color, shadow: Color, text: TextMeasurer, settled: Boolean) {
    val scale = 1f + d.z * 0.004f
    val drawR = r * scale
    val drawX = d.x
    val drawY = d.y - d.z * 0.45f
    drawOval(
        color = shadow,
        topLeft = Offset(d.x - r * 0.85f + d.z * 0.35f, d.y - r * 0.55f + d.z * 0.35f + r * 0.25f),
        size = androidx.compose.ui.geometry.Size(r * 1.7f, r * 0.9f),
    )
    val faces = DiceShapes.faces(d.sides)
    val light = V3(-0.35f, 0.45f, 0.82f).norm()
    val visible = faces.indices.map { i -> Triple(i, faces[i].map { rot * it }, rot * DiceShapes.normal(faces[i])) }
        .filter { it.third.z > 0.02f }
        .sortedBy { (_, pts, _) -> pts.sumOf { it.z.toDouble() } / pts.size }
    for ((i, pts, n) in visible) {
        val path = Path().apply {
            pts.forEachIndexed { k, p -> val o = Offset(drawX + p.x * drawR, drawY - p.y * drawR); if (k == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }
            close()
        }
        val shade = (0.45f + 0.55f * (n dot light).coerceAtLeast(0f)).coerceIn(0f, 1f)
        drawPath(path, Color(color.red * shade, color.green * shade, color.blue * shade, color.alpha))
        drawPath(path, lerp(color, edge, 0.5f), style = Stroke(1.5f))
        if (n.z > 0.45f) {
            val c = pts.reduce { a, b -> a + b } * (1f / pts.size)
            val big = settled && i == d.face
            val layout = text.measure(d.label(i), TextStyle(color = ink, fontSize = (if (d.sides <= 8) 13 else 11).sp, fontWeight = FontWeight.Bold))
            val k = n.z * scale * (if (big) 1.35f else 1f)
            withTransform({
                translate(drawX + c.x * drawR - layout.size.width / 2f, drawY - c.y * drawR - layout.size.height / 2f)
                scale(k, k, Offset(layout.size.width / 2f, layout.size.height / 2f))
            }) { drawText(layout) }
        }
    }
}
