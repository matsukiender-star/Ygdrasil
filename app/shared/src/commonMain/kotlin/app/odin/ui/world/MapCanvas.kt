package app.odin.ui.world

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.odin.core.world.*
import app.odin.ui.AppState
import app.odin.ui.kit.*

private val pinIcons: Map<PinKind, ImageVector> = mapOf(
    PinKind.PLACE to Icons.Outlined.Place, PinKind.ROOM to Icons.Outlined.MeetingRoom, PinKind.PERSON to Icons.Outlined.Person, PinKind.CREATURE to Icons.Outlined.Pets, PinKind.TRAP to Icons.Outlined.Warning,
    PinKind.TREASURE to Icons.Outlined.Paid, PinKind.PORTAL to Icons.Outlined.DoorFront, PinKind.NOTE to Icons.Outlined.Description,
)

/** La imagen con su cuadrícula, capa, ruta y pines. Se arrastra para moverla y se acerca con la rueda, con dos dedos o con los botones. */
@Composable
internal fun MapCanvas(
    state: AppState, map: WorldMap, tool: MapTool, selected: String?, edit: Boolean, modifier: Modifier,
    onPin: (MapPin) -> Unit, onTap: (MapPoint) -> Unit, onMove: (MapPin, MapPoint) -> Unit,
) {
    val colors = Yg.c
    val image = remember(map.image) { state.pageImage(map.image) }
    if (image == null) return Box(modifier.background(colors.bg), Alignment.Center) { YText("No se encontró la imagen de este mapa. Cámbiala en Opciones.", color = colors.muted) }
    BoxWithConstraints(modifier.background(colors.bg, YShape).border(1.dp, colors.line, YShape).clipToBounds()) {
        val density = LocalDensity.current
        val view = with(density) { Size(maxWidth.toPx(), maxHeight.toPx()) }
        var zoom by remember(map.id) { mutableFloatStateOf(1f) }
        var pan by remember(map.id) { mutableStateOf(Offset.Zero) }
        val fit = minOf(view.width / image.width, view.height / image.height)
        val size = Size(image.width * fit * zoom, image.height * fit * zoom)
        // Nunca se pierde el mapa: a lo más se ve una orilla.
        val limit = Offset((size.width + view.width) / 2 - view.width * .2f, (size.height + view.height) / 2 - view.height * .2f).let { Offset(it.x.coerceAtLeast(0f), it.y.coerceAtLeast(0f)) }
        val shift = Offset(pan.x.coerceIn(-limit.x, limit.x), pan.y.coerceIn(-limit.y, limit.y))
        val rect = Rect(Offset((view.width - size.width) / 2 + shift.x, (view.height - size.height) / 2 + shift.y), size)
        fun scale(by: Float, at: Offset = Offset(view.width / 2, view.height / 2)) {
            val next = (zoom * by).coerceIn(.5f, 12f)
            val fromCenter = at - Offset(view.width / 2, view.height / 2) - shift
            pan = shift + fromCenter * (1 - next / zoom)
            zoom = next
        }
        val now by rememberUpdatedState(rect)
        val zoomBy by rememberUpdatedState(::scale)
        val current by rememberUpdatedState(shift)
        val tapped by rememberUpdatedState(onTap)
        fun point(at: Offset) = MapPoint(((at.x - now.left) / now.width).coerceIn(0f, 1f), ((at.y - now.top) / now.height).coerceIn(0f, 1f))
        Canvas(
            Modifier.fillMaxSize().semantics { contentDescription = "Mapa ${map.name}" }
                .pointerInput(map.id) { detectTapGestures { if (now.contains(it)) tapped(point(it)) } }
                .pointerInput(map.id) { detectTransformGestures { at, move, by, _ -> pan = current + move; if (by != 1f) zoomBy(by, at) } }
                .pointerInput(map.id) {
                    awaitPointerEventScope {
                        while (true) {
                            val e = awaitPointerEvent()
                            val ch = e.changes.first()
                            if (e.type == PointerEventType.Scroll && ch.scrollDelta.y != 0f) { zoomBy(if (ch.scrollDelta.y < 0) 1.2f else 1 / 1.2f, ch.position); ch.consume() }
                        }
                    }
                },
        ) {
            drawImage(image, dstOffset = IntOffset(rect.left.toInt(), rect.top.toInt()), dstSize = IntSize(rect.width.toInt(), rect.height.toInt()), filterQuality = FilterQuality.Medium)
            clipRect(rect.left, rect.top, rect.right, rect.bottom) {
                if (map.grid > 0) {
                    val step = rect.width / map.grid
                    for (i in 1 until map.grid) line(Offset(rect.left + i * step, rect.top), Offset(rect.left + i * step, rect.bottom))
                    for (i in 1..(rect.height / step).toInt()) line(Offset(rect.left, rect.top + i * step), Offset(rect.right, rect.top + i * step))
                }
                layer(map.layer, rect)
            }
            val route = map.route.map { Offset(rect.left + it.x * rect.width, rect.top + it.y * rect.height) }
            route.zipWithNext { a, b ->
                drawLine(Color.Black, a, b, 6.dp.toPx())
                drawLine(colors.accent, a, b, 3.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 6.dp.toPx())))
            }
            route.lastOrNull()?.let { drawCircle(Color.Black, 8.dp.toPx(), it); drawCircle(colors.accent, 6.dp.toPx(), it) }
        }
        val side = 34.dp
        val half = with(density) { side.toPx() / 2 }
        map.pins.forEach { p ->
            key(p.id) {
                var drag by remember { mutableStateOf(Offset.Zero) }
                val at = Offset(rect.left + p.x * rect.width, rect.top + p.y * rect.height) + drag
                val pin by rememberUpdatedState(p)
                val move by rememberUpdatedState(onMove)
                if (at.x in -half..view.width + half && at.y in -half..view.height + half) {
                    val on = p.id == selected
                    val name = p.name.ifBlank { p.kind.label }
                    Box(
                        Modifier.offset { IntOffset((at.x - half).toInt(), (at.y - half).toInt()) }.size(side).alpha(if (p.done) .55f else 1f)
                            .background(if (on) colors.accent else colors.surface, CircleShape).border(2.dp, if (p.secret && edit) colors.danger else colors.accent, CircleShape)
                            .then(if (!edit || tool != MapTool.MOVE) Modifier else Modifier.pointerInput(p.id) {
                                detectDragGestures(onDragEnd = { move(pin, point(Offset(now.left + pin.x * now.width, now.top + pin.y * now.height) + drag)); drag = Offset.Zero }, onDragCancel = { drag = Offset.Zero }) { ch, d -> ch.consume(); drag += d }
                            })
                            .clickable(role = Role.Button) { onPin(p) }.semantics { contentDescription = "Pin $name" },
                        Alignment.Center,
                    ) { YIcon(if (p.done) Icons.Outlined.Check else pinIcons.getValue(p.kind), null, tint = if (on) colors.onAccent else colors.text, size = 18.dp) }
                    YText(name, Modifier.offset { IntOffset((at.x + half + 4).toInt(), (at.y - half / 2).toInt()) }.background(colors.surface, YShape).padding(horizontal = 5.dp, vertical = 1.dp), style = Yg.type.small, maxLines = 1)
                }
            }
        }
        Row(Modifier.align(Alignment.BottomEnd).padding(8.dp).background(colors.surface, YShape).padding(4.dp), Arrangement.spacedBy(6.dp)) {
            YIconButton(Icons.Outlined.Remove, "Alejar", { scale(1 / 1.4f) })
            YIconButton(Icons.Outlined.Add, "Acercar", { scale(1.4f) })
            YIconButton(Icons.Outlined.FitScreen, "Ver todo el mapa", { zoom = 1f; pan = Offset.Zero })
        }
    }
}

/** Línea de cuadrícula que se ve sobre cualquier imagen: clara con orilla oscura. */
private fun DrawScope.line(a: Offset, b: Offset) {
    drawLine(Color.Black.copy(alpha = .35f), a, b, 2.dp.toPx())
    drawLine(Color.White.copy(alpha = .45f), a, b, 1f)
}

/** Ambiente ligero sobre el mapa; siempre igual, para no gastar en animarlo. */
private fun DrawScope.layer(layer: MapLayer, r: Rect) {
    val seed = kotlin.random.Random(7)
    fun spot() = Offset(r.left + seed.nextFloat() * r.width, r.top + seed.nextFloat() * r.height)
    when (layer) {
        MapLayer.NONE -> Unit
        MapLayer.NIGHT -> drawRect(Color.Black.copy(alpha = .55f), r.topLeft, r.size)
        MapLayer.FOG -> drawRect(Color.White.copy(alpha = .45f), r.topLeft, r.size)
        MapLayer.RAIN -> {
            drawRect(Color.Black.copy(alpha = .25f), r.topLeft, r.size)
            val d = Offset(-4.dp.toPx(), 14.dp.toPx())
            repeat(450) { spot().let { drawLine(Color.White.copy(alpha = .45f), it, it + d, 1.dp.toPx()) } }
        }
        MapLayer.SNOW -> {
            drawRect(Color.White.copy(alpha = .15f), r.topLeft, r.size)
            repeat(450) { drawCircle(Color.White.copy(alpha = .8f), (1 + seed.nextFloat() * 1.5f).dp.toPx(), spot()) }
        }
    }
}
