package app.odin.ui.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ColorFilter
import app.odin.resources.Res
import app.odin.resources.ygdrasil
import org.jetbrains.compose.resources.painterResource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Una opción del menú de crear: círculo con ícono y el nombre abajo. [color] es el aro (por ejemplo, el de la categoría). */
data class FanItem(val label: String, val icon: ImageVector, val color: Color, val onClick: () -> Unit)

/**
 * Posiciones del abanico relativas al centro del botón: un semicírculo por arriba, de izquierda a derecha.
 * Con un solo elemento queda justo arriba.
 */
fun fanOffsets(count: Int, radius: Float): List<Pair<Float, Float>> =
    if (count == 1) listOf(0f to -radius)
    else List(count) { i ->
        val angle = PI - i * PI / (count - 1)
        (radius * cos(angle)).toFloat() to (-radius * sin(angle)).toFloat()
    }

/** Posiciones horizontales centradas alrededor de 0, de izquierda a derecha, para escritorio. */
fun horizontalFanOffsets(count: Int, step: Float): List<Float> {
    if (count <= 0) return emptyList()
    val half = (count - 1) / 2f
    return List(count) { i -> (i - half) * step }
}

/** Botón redondo con el logo; al abrir el menú cambia a "+" girado 45° ("×"). */
@Composable
fun YFab(open: Boolean, description: String, onClick: () -> Unit) {
    val c = Yg.c
    val rotation by animateFloatAsState(
        targetValue = if (open) 45f else 0f,
        animationSpec = if (LocalReduceMotion.current) androidx.compose.animation.core.snap() else spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
    )
    YTooltip(description) {
        Box(
            // Dos círculos, uno dentro del otro: un borde encima del relleno dejaba un halo dentado en la orilla.
            Modifier.size(56.dp).clip(CircleShape).background(c.bg).padding(2.dp).background(c.accent, CircleShape)
                .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painterResource(Res.drawable.ygdrasil),
                contentDescription = null,
                modifier = Modifier.size(34.dp).graphicsLayer { alpha = if (open) 0f else 1f },
                colorFilter = ColorFilter.tint(c.onAccent),
            )
            YIcon(
                Icons.Outlined.Add,
                null,
                modifier = Modifier.graphicsLayer { rotationZ = rotation; alpha = if (open) 1f else 0f },
                tint = c.onAccent,
                size = 30.dp,
            )
        }
    }
}

/** Centrado sobre el botón que lo abre. */
private class AboveCenter(private val baseOffset: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = (anchorBounds.center.x - popupContentSize.width / 2).coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val y = (anchorBounds.center.y - popupContentSize.height + baseOffset).coerceAtLeast(0)
        return IntOffset(x, y)
    }
}

private val ITEM = 76.dp
private val CIRCLE = 52.dp
private val RADIUS = 190.dp

/**
 * Menú de opciones redondas sobre [YFab].
 * En computadora ([horizontal] = true) se despliega en barra horizontal animada; en celular, en semicírculo.
 * Esc, clic afuera o elegir una opción lo cierran.
 */
@Composable
fun YFanMenu(open: Boolean, onDismiss: () -> Unit, items: List<FanItem>, horizontal: Boolean = false) {
    if (!open || items.isEmpty()) return
    EscapeEffect(true, onDismiss)
    val focus = remember { FocusRequester() }
    val still = LocalReduceMotion.current
    val progress = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) {
        runCatching { focus.requestFocus() }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        )
    }

    if (horizontal) {
        HorizontalBarMenu(items, progress.value, focus, onDismiss)
    } else {
        RadialFanMenu(items, progress.value, focus, onDismiss)
    }
}

@Composable
private fun HorizontalBarMenu(
    items: List<FanItem>,
    progress: Float,
    focus: FocusRequester,
    onDismiss: () -> Unit,
) {
    val c = Yg.c
    val density = LocalDensity.current
    val base = with(density) { -(28.dp + 12.dp).roundToPx() }
    val shape = RoundedCornerShape(6.dp)
    val centerIdx = (items.size - 1) / 2f
    val maxDist = centerIdx.coerceAtLeast(1f)
    val p = progress.coerceIn(0f, 1.15f)
    val containerAlpha = progress.coerceIn(0f, 1f)

    Popup(
        popupPositionProvider = AboveCenter(base),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true, dismissOnBackPress = false),
    ) {
        Row(
            Modifier
                .graphicsLayer {
                    alpha = containerAlpha
                    translationY = (1f - p) * 18f
                    scaleX = 0.88f + 0.12f * p
                    scaleY = 0.92f + 0.08f * p
                }
                .clip(shape)
                .background(c.surface.copy(alpha = 0.97f))
                .border(1.dp, c.line, shape)
                .escapeKeys()
                .focusRequester(focus)
                .focusable()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { i, item ->
                // Aparición escalonada desde el centro hacia las orillas.
                val distNorm = abs(i - centerIdx) / maxDist
                val delay = distNorm * 0.28f
                val t = ((progress - delay) / (1f - delay)).coerceIn(0f, 1.12f)
                val slideFromCenter = (centerIdx - i) * 18f * (1f - t.coerceAtMost(1f))
                FanOption(
                    item = item,
                    onClick = { onDismiss(); item.onClick() },
                    modifier = Modifier.graphicsLayer {
                        alpha = t.coerceIn(0f, 1f)
                        translationX = slideFromCenter
                        translationY = (1f - t) * 14f
                        val s = 0.72f + 0.28f * t
                        scaleX = s
                        scaleY = s
                    },
                )
            }
        }
    }
}

@Composable
private fun RadialFanMenu(
    items: List<FanItem>,
    progress: Float,
    focus: FocusRequester,
    onDismiss: () -> Unit,
) {
    val width = RADIUS * 2 + ITEM
    val height = RADIUS + ITEM + 20.dp
    // La base del abanico queda arriba del botón, así las puntas no tapan la barra de abajo.
    val base = with(LocalDensity.current) { -(28.dp + 6.dp).roundToPx() }
    val p = progress.coerceIn(0f, 1.15f)

    Popup(
        popupPositionProvider = AboveCenter(base),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true, dismissOnBackPress = false),
    ) {
        Box(Modifier.size(width, height).escapeKeys().focusRequester(focus).focusable()) {
            fanOffsets(items.size, RADIUS.value).forEachIndexed { i, (dx, dy) ->
                val item = items[i]
                val curDx = dx * p
                val curDy = dy * p
                FanOption(
                    item = item,
                    onClick = { onDismiss(); item.onClick() },
                    modifier = Modifier
                        .offset(x = width / 2 + curDx.dp - ITEM / 2, y = height - ITEM / 2 + curDy.dp - CIRCLE / 2 - 4.dp)
                        .graphicsLayer {
                            alpha = progress.coerceIn(0f, 1f)
                            val s = 0.65f + 0.35f * p
                            scaleX = s
                            scaleY = s
                        },
                )
            }
        }
    }
}

@Composable
private fun FanOption(item: FanItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Yg.c
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val hoverScale by animateFloatAsState(
        targetValue = if (hovered) 1.08f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
    )
    Column(
        modifier
            .width(ITEM)
            .clip(YShape)
            .background(if (hovered) c.bg.copy(alpha = 0.65f) else Color.Transparent)
            .hoverable(src)
            .clickable(src, null, role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(CIRCLE)
                .graphicsLayer { scaleX = hoverScale; scaleY = hoverScale }
                .clip(CircleShape)
                .background(c.surface)
                .border(if (hovered) 3.dp else 2.dp, item.color, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            YIcon(item.icon, null, tint = if (hovered) item.color else c.text, size = 24.dp)
        }
        YText(
            item.label,
            Modifier.padding(top = 4.dp).background(c.bg.copy(alpha = 0.85f), YShape).padding(horizontal = 4.dp),
            style = Yg.type.small,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}
