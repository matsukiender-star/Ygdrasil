package app.odin.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import app.odin.core.DiceRoll
import app.odin.ui.kit.LocalReduceMotion
import app.odin.ui.kit.Yg
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Lo que celebra una tirada. Nada de esto cambia el resultado. */
enum class DiceParty(val seconds: Float, val said: String) {
    SIX_SEVEN(3.4f, "Six seven"), RAIN(4.2f, "Lluvia de dados"), NATURAL_20(2.2f, "¡20 natural!");

    companion object {
        /** Cuentan todos los dados de la tirada, sean del tipo que sean. */
        fun of(rolls: List<DiceRoll>): DiceParty? = when (rolls.sumOf { r -> r.formula.groups.sumOf { it.first } }) {
            67 -> SIX_SEVEN
            101 -> RAIN
            // Donde gana el número bajo, un 20 no se festeja.
            else -> NATURAL_20.takeIf { rolls.any { r -> r.target == null && r.canHaveMode && r.dice.any { it.first == 20 && it.second == 20 } } }
        }
    }
}

private const val MAX_PIECES = 60
private const val LANDING = 1.3f

/** Se dibuja encima de todo sin estorbar: no recibe clics y se quita solo. Con movimiento reducido es una imagen quieta. */
@Composable
internal fun DiceSurprise(state: AppState, modifier: Modifier = Modifier.fillMaxSize(), ownWindow: Boolean = false) {
    // Si la tirada es oculta, la mesa tampoco debe adivinarla por la fiesta.
    val party = remember(state.rollSeq) { if (state.rolls.any { it.hidden } && state.tableView && !ownWindow) null else DiceParty.of(state.rolls) } ?: return
    if (party == DiceParty.NATURAL_20 && !state.settings.celebrate) return
    val still = LocalReduceMotion.current
    var t by remember(state.rollSeq) { mutableFloatStateOf(-1f) }
    LaunchedEffect(state.rollSeq) {
        if (state.rollSeq == state.partySeen) return@LaunchedEffect
        val wait = if (party == DiceParty.NATURAL_20) LANDING else 0f
        val start = withFrameNanos { it }
        while (true) {
            val s = (withFrameNanos { it } - start) / 1e9f - wait
            if (s > party.seconds) break
            if (s >= 0) t = if (still) 0.45f else s / party.seconds
        }
        t = -1f
        state.partySeen = state.rollSeq
    }
    if (t < 0) return
    val colors = Yg.c
    val seed = state.rollSeq
    val tints = listOf(colors.accent, colors.text, colors.ok, colors.barStart)
    val big = Yg.type.title.copy(shadow = Shadow(colors.bg, blurRadius = 12f))
    val measurer = rememberTextMeasurer()
    Canvas(modifier.semantics { contentDescription = party.said }) {
        when (party) {
            DiceParty.SIX_SEVEN -> sixSeven(t, still, measurer, big, colors.accent, colors.text)
            DiceParty.RAIN -> rain(t, still, seed, tints, colors.bg)
            DiceParty.NATURAL_20 -> if (still) centered(measurer, party.said, big.copy(fontSize = 34.sp, color = colors.accent), center) else confetti(t, seed, tints)
        }
    }
}

private fun DrawScope.centered(m: TextMeasurer, text: String, style: TextStyle, at: Offset) {
    val r = m.measure(text, style, softWrap = false, maxLines = 1)
    drawText(r, topLeft = Offset(at.x - r.size.width / 2f, at.y - r.size.height / 2f))
}

/** El 6 y el 7 suben y bajan al revés uno del otro, como las manos. */
private fun DrawScope.sixSeven(t: Float, still: Boolean, m: TextMeasurer, style: TextStyle, accent: Color, text: Color) {
    val alpha = (minOf(t, 1f - t) * 8f).coerceIn(0f, 1f)
    val swing = if (still) 0.5f else sin(t * 7 * 2 * PI.toFloat())
    val unit = minOf(size.width, size.height)
    val digit = style.copy(fontSize = (unit * 0.3f).toSp(), color = accent.copy(alpha = alpha))
    centered(m, "6", digit, center + Offset(-unit * 0.17f, swing * unit * 0.07f - unit * 0.06f))
    centered(m, "7", digit, center + Offset(unit * 0.17f, -swing * unit * 0.07f - unit * 0.06f))
    centered(m, "SIX SEVEN", style.copy(fontSize = (unit * 0.07f).toSp(), color = text.copy(alpha = alpha)), center + Offset(0f, unit * 0.24f))
}

/** Ciento un dados de todas formas: cada uno cae a su paso y con su giro. */
private fun DrawScope.rain(t: Float, still: Boolean, seed: Int, tints: List<Color>, edge: Color) {
    val rnd = Random(seed)
    repeat(101) {
        val x = rnd.nextFloat() * size.width; val r = (10 + rnd.nextInt(14)) * density
        val delay = rnd.nextFloat() * 0.45f; val spin = (rnd.nextFloat() - 0.5f) * 900f; val rest = rnd.nextFloat()
        val p = ((t - delay) / 0.55f)
        val y = if (still) rest * size.height else -r * 2 + p * p.coerceAtLeast(0f) * (size.height + r * 4)
        val sides = intArrayOf(3, 4, 4, 5, 6, 8)[rnd.nextInt(6)]; val tint = tints[rnd.nextInt(tints.size)]
        if (still || p in 0f..1f) rotate(if (still) spin else spin * p, Offset(x, y)) {
            val path = Path().apply {
                repeat(sides) { i -> val a = 2 * PI.toFloat() * i / sides - PI.toFloat() / 2; val q = Offset(x + cos(a) * r, y + sin(a) * r); if (i == 0) moveTo(q.x, q.y) else lineTo(q.x, q.y) }
                close()
            }
            drawPath(path, tint); drawPath(path, edge, style = Stroke(1.5f * density))
        }
    }
}

private fun DrawScope.confetti(t: Float, seed: Int, tints: List<Color>) {
    val rnd = Random(seed)
    val from = Offset(size.width / 2, size.height * 0.72f)
    repeat(MAX_PIECES) {
        val a = (-PI / 2 + (rnd.nextDouble() - 0.5) * 1.9).toFloat(); val v = (0.55f + rnd.nextFloat() * 0.9f) * size.height
        val spin = rnd.nextFloat() * 1200f; val w = (5 + rnd.nextInt(6)) * density; val tint = tints[rnd.nextInt(tints.size)]
        val at = from + Offset(cos(a) * v * t, sin(a) * v * t + size.height * 1.1f * t * t)
        rotate(spin * t, at) { drawRect(tint.copy(alpha = ((1f - t) * 3f).coerceIn(0f, 1f)), at - Offset(w / 2, w / 4), androidx.compose.ui.geometry.Size(w, w / 2)) }
    }
}
