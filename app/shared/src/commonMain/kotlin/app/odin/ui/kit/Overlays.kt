package app.odin.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Pila de lo que se puede cerrar con Esc (menús y ventanas). Esc cierra solo lo de hasta arriba.
 * La registran [YMenu] y [YDialog] mientras están abiertos.
 */
class EscapeStack {
    // Lista observable: el editor Libre (Chromium) se esconde mientras haya un menú o ventana abierta encima.
    private val closers = androidx.compose.runtime.mutableStateListOf<Pair<Any, () -> Unit>>()

    fun push(close: () -> Unit): Any = Any().also { closers += it to close }

    fun remove(token: Any) {
        closers.removeAll { it.first === token }
    }

    /** True si no hay ningún menú ni ventana abierta. */
    fun isEmpty(): Boolean = closers.isEmpty()

    /** Cierra lo de hasta arriba. Devuelve false si no había nada abierto. */
    fun closeTop(): Boolean {
        val top = closers.removeLastOrNull() ?: return false
        top.second()
        return true
    }
}

/** Sin proveedor (por ejemplo en capturas) hay una pila vacía: Esc no hace nada, pero nada truena. */
val LocalEscapeStack = staticCompositionLocalOf { EscapeStack() }

/** Mientras [active], Esc llama a [onDismiss]. */
@Composable
fun EscapeEffect(active: Boolean, onDismiss: () -> Unit) {
    if (!active) return
    val stack = LocalEscapeStack.current
    val current by rememberUpdatedState(onDismiss)
    DisposableEffect(stack) {
        val token = stack.push { current() }
        onDispose { stack.remove(token) }
    }
}

/** Esc dentro de una capa enfocada (menú o ventana): cierra lo de hasta arriba de la pila. */
@Composable
internal fun Modifier.escapeKeys(): Modifier {
    val stack = LocalEscapeStack.current
    return onPreviewKeyEvent { ev ->
        ev.type == KeyEventType.KeyDown && ev.key == Key.Escape && stack.closeTop()
    }
}

/** Abajo del elemento que lo abre; si no cabe, arriba. Nunca se sale de la ventana. */
private class BelowAnchor(private val gap: Int = 0, private val placed: ((IntRect) -> Unit)? = null) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = anchorBounds.left.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val below = anchorBounds.bottom + gap
        val y = if (below + popupContentSize.height <= windowSize.height) below else (anchorBounds.top - gap - popupContentSize.height).coerceAtLeast(0)
        placed?.invoke(IntRect(x, y, x + popupContentSize.width, y + popupContentSize.height))
        return IntOffset(x, y)
    }
}

private object WholeWindow : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) = IntOffset.Zero
}

private class BottomCenter(private val margin: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) =
        IntOffset((windowSize.width - popupContentSize.width) / 2, windowSize.height - popupContentSize.height - margin)
}

/** Menú desplegable propio, abajo del elemento que lo contiene. */
@Composable
fun YMenu(open: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    if (!open) return
    EscapeEffect(true, onDismiss)
    // Antes de acomodarse no tapa nada; al saber su lugar, solo esconde el editor si cae encima.
    val area = CountFloating(androidx.compose.ui.geometry.Rect.Zero)
    val c = Yg.c
    val focus = remember { FocusRequester() }
    val anchor = remember { BelowAnchor { r -> area.value = androidx.compose.ui.geometry.Rect(r.left.toFloat(), r.top.toFloat(), r.right.toFloat(), r.bottom.toFloat()) } }
    Popup(popupPositionProvider = anchor, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true, dismissOnBackPress = false)) {
        Column(
            Modifier.widthIn(min = 180.dp, max = 360.dp).heightIn(max = 420.dp).background(c.surface, YShape)
                .border(1.dp, c.line, YShape).escapeKeys().focusRequester(focus).focusable()
                .verticalScroll(rememberScrollState()).padding(vertical = 4.dp),
            content = content,
        )
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

@Composable
fun YMenuItem(text: String, onClick: () -> Unit, icon: ImageVector? = null, selected: Boolean = false, enabled: Boolean = true) {
    val c = Yg.c
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val fg = when {
        !enabled -> c.muted
        selected -> c.accent
        else -> c.text
    }
    Row(
        Modifier.fillMaxWidth().background(if (hovered && enabled) c.line else Color.Transparent).hoverable(src)
            .clickable(src, null, enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) YIcon(icon, null, tint = fg, size = 18.dp)
        YText(text, color = fg, maxLines = 1)
    }
}

private const val SEARCH_FROM = 8

private fun plain(s: String) = s.lowercase()
    .replace('á', 'a').replace('é', 'e').replace('í', 'i').replace('ó', 'o').replace('ú', 'u').replace('ü', 'u').replace('ñ', 'n')

/** ¿[text] contiene todas las palabras de [query]? Sin distinguir mayúsculas ni acentos; vacío = todo. */
fun matchesQuery(text: String, query: String): Boolean {
    val words = plain(query).split(' ').filter { it.isNotBlank() }
    val target = plain(text)
    return words.all { it in target }
}

/** Selector: muestra el valor actual y abre un [YMenu] con las opciones (con buscador si son muchas). */
@Composable
fun <T> YPicker(label: String?, current: String, options: List<T>, optionLabel: (T) -> String, onPick: (T) -> Unit, modifier: Modifier = Modifier) {
    val c = Yg.c
    var open by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (label != null) YText(label, style = Yg.type.small, color = c.muted)
        Box {
            Row(
                Modifier.background(c.bg, YShape).border(1.dp, if (open) c.accent else c.line, YShape)
                    .clickable(role = Role.DropdownList) { open = true }.padding(start = 10.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                YText(current, maxLines = 1)
                YIcon(Icons.Outlined.ExpandMore, null, tint = c.muted, size = 18.dp)
            }
            YMenu(open, { open = false }) {
                // Con muchas opciones (60 NPC…) la lista sola se vuelve infinita: arriba va un buscador.
                var query by remember(open) { mutableStateOf("") }
                if (options.size > SEARCH_FROM) {
                    YTextField(query, { query = it }, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), placeholder = "Buscar…")
                }
                val shown = options.filter { matchesQuery(optionLabel(it), query) }
                shown.forEach { o ->
                    val text = optionLabel(o)
                    YMenuItem(text, { open = false; onPick(o) }, selected = text == current)
                }
                if (shown.isEmpty()) YText("Sin resultados", Modifier.padding(12.dp), color = c.muted)
            }
        }
    }
}

/**
 * Ventana propia sobre toda la app, con velo oscuro. Esc o un clic en el velo la cierran.
 * [actions] van abajo a la derecha (normalmente [YButton]).
 */
@Composable
fun YDialog(
    title: String,
    onDismiss: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    maxWidth: Dp = 560.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    EscapeEffect(true, onDismiss)
    CountFloating()
    val c = Yg.c
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(6.dp)
    Popup(popupPositionProvider = WholeWindow, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true, dismissOnBackPress = false, dismissOnClickOutside = false)) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).escapeKeys()
                .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier.widthIn(min = 320.dp, max = maxWidth).padding(24.dp).background(c.surface, shape).border(1.dp, c.line, shape)
                    .clickable(remember { MutableInteractionSource() }, null) {}.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                YText(title.uppercase(), style = Yg.type.title)
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), content = actions)
            }
        }
    }
}

/** Descripción corta abajo del elemento: al pasar el mouse o al mantener presionado en pantalla táctil. */
@Composable
fun YTooltip(text: String, preview: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    val c = Yg.c
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    var pressed by remember { mutableStateOf(false) }
    Box(
        Modifier.hoverable(src).pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (down.type == PointerType.Touch) {
                    val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation(PointerEventPass.Initial) }
                    if (up == null) {
                        pressed = true
                        waitForUpOrCancellation(PointerEventPass.Initial)
                        pressed = false
                    }
                }
            }
        },
    ) {
        content()
        if (hovered || pressed) {
            val gap = with(LocalDensity.current) { 6.dp.roundToPx() }
            Popup(popupPositionProvider = BelowAnchor(gap), properties = PopupProperties(focusable = false)) {
                if (preview == null) {
                    YText(text, Modifier.widthIn(max = 280.dp).background(c.text, YShape).padding(horizontal = 8.dp, vertical = 5.dp), style = Yg.type.small, color = c.bg)
                } else {
                    preview()
                }
            }
        }
    }
}

/** Aviso corto abajo al centro de la ventana. */
@Composable
fun YToast(text: String?) {
    if (text == null) return
    val c = Yg.c
    val margin = with(LocalDensity.current) { 96.dp.roundToPx() }
    Popup(popupPositionProvider = BottomCenter(margin), properties = PopupProperties(focusable = false)) {
        YText(text, Modifier.widthIn(max = 520.dp).background(c.text, YShape).padding(horizontal = 16.dp, vertical = 10.dp), color = c.bg)
    }
}


/**
 * Ventana grande sobre casi toda la app (por ejemplo, para leer un PDF), con velo oscuro alrededor.
 * Esc la cierra; un clic en el velo no, para no perder lo que se está leyendo.
 */
@Composable
fun YLargeOverlay(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    EscapeEffect(true, onDismiss)
    CountFloating()
    val c = Yg.c
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(6.dp)
    Popup(popupPositionProvider = WholeWindow, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true, dismissOnBackPress = false, dismissOnClickOutside = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.7f)).escapeKeys().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(Modifier.fillMaxSize().background(c.surface, shape).border(1.dp, c.line, shape).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        }
    }
}

/**
 * Las zonas que tapan los menús, diálogos y ventanas grandes abiertos, en píxeles de la ventana. El editor Libre
 * (Chromium, una ventana nativa) se esconde solo si alguna cae encima de él, para no taparla. Los diálogos tapan todo;
 * un menú, solo su rectángulo. Los paneles fijos (por ejemplo, la tirada del panel) no cuentan.
 */
object FloatingLayers {
    val ALL = androidx.compose.ui.geometry.Rect(-1e6f, -1e6f, 1e6f, 1e6f)
    internal val areas = androidx.compose.runtime.mutableStateListOf<androidx.compose.runtime.MutableState<androidx.compose.ui.geometry.Rect>>()
    fun covers(r: androidx.compose.ui.geometry.Rect) = areas.any { it.value.overlaps(r) }
}

/** Registra una capa flotante mientras está abierta; devuelve su zona para que el menú la ajuste al acomodarse. */
@Composable
internal fun CountFloating(initial: androidx.compose.ui.geometry.Rect = FloatingLayers.ALL): androidx.compose.runtime.MutableState<androidx.compose.ui.geometry.Rect> {
    val area = remember { mutableStateOf(initial) }
    DisposableEffect(area) {
        FloatingLayers.areas.add(area)
        onDispose { FloatingLayers.areas.remove(area) }
    }
    return area
}

/** Para capas que se dibujan dentro de la app y no como ventana aparte (la tirada, la nota rápida): avisan al editor Libre dónde caen. */
@Composable
fun Modifier.floatsOverEditor(): Modifier {
    val area = CountFloating(androidx.compose.ui.geometry.Rect.Zero)
    return this.then(Modifier.onGloballyPositioned { area.value = it.boundsInWindow() })
}
