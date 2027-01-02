@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package app.odin.ui.shelf

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.CampaignStatus
import app.odin.core.UiScale
import app.odin.core.contrastRatio
import app.odin.resources.Res
import app.odin.resources.textura_madera
import app.odin.ui.AppState
import app.odin.ui.coverImage
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.zIndex
import app.odin.core.Shelf
import app.odin.core.ShelfSort
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YOnBar
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import app.odin.ui.kit.YgColors
import org.jetbrains.compose.resources.imageResource

private sealed interface ShelfItem {
    data class Book(val campaign: Campaign) : ShelfItem
    data object NewCampaign : ShelfItem
    data object Beasts : ShelfItem
    data class Trash(val count: Int) : ShelfItem
}

/** Ancho del libro en la repisa según el tamaño de accesibilidad (alto = ancho × 1.5, proporción 2:3). */
internal fun bookWidthFor(scale: UiScale): Dp = when (scale) {
    UiScale.NORMAL -> 130.dp
    UiScale.LARGE -> 150.dp
    UiScale.XLARGE -> 170.dp
}

/**
 * Mueble con repisas: los libros se reparten en filas según el ancho disponible, con una tabla debajo de cada fila.
 * Al final del último estante van "+ Nueva campaña" y "Papelera". Si hay más abajo, el borde inferior se difumina.
 */
@Composable
internal fun ShelfBooks(
    state: AppState,
    selectedId: String?,
    onSelect: (Campaign) -> Unit,
    onOpen: (Campaign) -> Unit,
    onCreate: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenBeasts: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Yg.c
    val bookWidth = bookWidthFor(state.settings.scale)
    val bookHeight = bookWidth * 1.5f
    val gap = 18.dp
    val scrollState = rememberScrollState()
    val settings = state.settings
    val shown = remember(state.campaigns, settings.shelfSort, settings.shelfOrder) { Shelf.sorted(state.campaigns, settings.shelfSort, settings.shelfOrder) }
    // Dónde quedó dibujado cada libro, para saber sobre cuál se suelta.
    val places = remember { mutableMapOf<String, Rect>() }
    fun drop(id: String, at: Offset) {
        val onto = shown.firstOrNull { it.id != id && places[it.id]?.contains(at) == true } ?: return
        state.changeAppSettings(settings.copy(shelfSort = ShelfSort.MANUAL, shelfOrder = Shelf.moved(shown.map { it.id }, id, onto.id)))
    }
    val items = remember(shown, state.trashed.size, settings.beastsFree) {
        buildList {
            shown.forEach { add(ShelfItem.Book(it)) }
            if (settings.beastsFree) add(ShelfItem.Beasts)
            add(ShelfItem.NewCampaign)
            add(ShelfItem.Trash(state.trashed.size))
        }
    }

    Box(modifier) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val cols = ((maxWidth + gap) / (bookWidth + gap)).toInt().coerceAtLeast(1)
            val rows = items.chunked(cols)

            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                if (state.campaigns.size > 1) Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    YPicker(null, "Orden: ${settings.shelfSort.label.lowercase()}", ShelfSort.entries, { it.label }, { s ->
                        // Al pasar a mano se queda como está a la vista.
                        state.changeAppSettings(settings.copy(shelfSort = s, shelfOrder = if (s == ShelfSort.MANUAL && settings.shelfOrder.isEmpty()) shown.map { it.id } else settings.shelfOrder))
                    })
                    YText("Los libros también se acomodan arrastrándolos.", style = Yg.type.small, color = c.muted)
                }
                rows.forEach { rowItems ->
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(gap),
                            verticalAlignment = Alignment.Top,
                        ) {
                            rowItems.forEach { item ->
                                when (item) {
                                    ShelfItem.Beasts -> BeastsBook(bookWidth, bookHeight, onOpenBeasts)
                                    is ShelfItem.Book -> CampaignBook(
                                        campaign = item.campaign,
                                        state = state,
                                        selected = item.campaign.id == selectedId,
                                        width = bookWidth,
                                        height = bookHeight,
                                        onSelect = { onSelect(item.campaign) },
                                        onOpen = { onOpen(item.campaign) },
                                        modifier = Modifier.shelfDrag(item.campaign.id, places, ::drop),
                                    )
                                    ShelfItem.NewCampaign -> NewCampaignBook(
                                        width = bookWidth,
                                        height = bookHeight,
                                        onClick = onCreate,
                                    )
                                    is ShelfItem.Trash -> TrashShelfObject(
                                        count = item.count,
                                        width = bookWidth,
                                        height = bookHeight,
                                        onClick = onOpenTrash,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        ShelfPlank()
                    }
                }

                if (state.campaigns.isEmpty()) {
                    YText(
                        "Todavía no hay campañas. Crea la primera con el libro \"Nueva campaña\".",
                        color = c.muted,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
                state.lastError?.let {
                    YText(it, color = c.danger, modifier = Modifier.padding(horizontal = 6.dp))
                }
            }
        }

        ShelfLock(state, Modifier.align(Alignment.BottomEnd))
        if (scrollState.canScrollForward) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(52.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, c.bg))),
            )
        }
    }
}

/** Tabla horizontal que separa cada repisa. Usa el color de línea del tema con textura de madera tenue. */
@Composable
private fun ShelfPlank() {
    val c = Yg.c
    val wood = imageResource(Res.drawable.textura_madera)
    val brush = remember(wood) { ShaderBrush(ImageShader(wood, TileMode.Repeated, TileMode.Repeated)) }
    val alpha = if (c.isDark) 0.24f else 0.16f
    Box(
        Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(YShape)
            .background(c.line)
            .drawBehind { drawRect(brush, alpha = alpha) }
            .border(1.dp, c.muted.copy(alpha = 0.25f), YShape),
    )
}

@Composable
private fun CampaignBook(
    campaign: Campaign,
    state: AppState,
    selected: Boolean,
    width: Dp,
    height: Dp,
    onSelect: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Yg.c
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val cover = remember(campaign.id, campaign.coverPath) { state.coverImage(campaign) }
    val borderColor = when {
        selected -> c.accent
        hovered -> c.muted
        else -> c.line
    }
    val borderWidth = if (selected) 2.dp else 1.dp

    Column(
        modifier
            .width(width)
            .hoverable(src)
            .onPreviewKeyEvent { e ->
                // Enter con el libro enfocado lo abre (el clic solo lo elige).
                val enter = e.key == Key.Enter || e.key == Key.NumPadEnter
                if (enter && e.type == KeyEventType.KeyDown) onOpen()
                enter
            }
            .combinedClickable(
                interactionSource = src,
                indication = null,
                role = Role.Button,
                onClick = onSelect,
                onDoubleClick = onOpen,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .width(width)
                .height(height)
                .clip(YShape)
                .background(if (cover == null) Color(campaign.coverColor) else c.surface)
                .border(borderWidth, borderColor, YShape),
        ) {
            if (cover != null) {
                Image(
                    bitmap = cover,
                    contentDescription = campaign.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                val ink = remember(campaign.coverColor, c) { bestContrastInk(campaign.coverColor, c) }
                // Franja lateral que sugiere el lomo del libro.
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .width(6.dp)
                        .background(ink.copy(alpha = 0.18f)),
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    YText(
                        campaign.name,
                        style = Yg.type.title,
                        color = ink,
                        maxLines = 3,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        YText(
            campaign.name,
            style = Yg.type.label,
            color = if (selected) c.accent else c.text,
            maxLines = 2,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        if (campaign.status != CampaignStatus.ACTIVE) {
            YText(
                campaign.status.label,
                style = Yg.type.small,
                color = c.muted,
                maxLines = 1,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Arrastrar un libro y soltarlo sobre otro lo pone en su lugar. */
@Composable
private fun Modifier.shelfDrag(id: String, places: MutableMap<String, Rect>, onDrop: (String, Offset) -> Unit): Modifier {
    var moved by remember(id) { mutableStateOf<Offset?>(null) }
    val drop by rememberUpdatedState(onDrop)
    return onGloballyPositioned { places[id] = it.boundsInRoot() }
        .zIndex(if (moved == null) 0f else 1f)
        .graphicsLayer { moved?.let { translationX = it.x; translationY = it.y; alpha = 0.85f } }
        .pointerInput(id) {
            var at = Offset.Zero
            detectDragGestures(onDragStart = { at = it; moved = Offset.Zero }, onDragCancel = { moved = null }, onDragEnd = { moved = null; places[id]?.let { drop(id, it.topLeft + at) } }) { change, by ->
                change.consume(); at += by; moved = (moved ?: Offset.Zero) + by
            }
        }
}

@Composable
private fun BeastsBook(width: Dp, height: Dp, onClick: () -> Unit) {
    val c = Yg.c
    Column(Modifier.width(width).clickable(role = Role.Button, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.width(width).height(height).clip(YShape).background(c.surface).border(2.dp, c.danger, YShape).padding(12.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                YIcon(Icons.Outlined.Pets, null, tint = c.danger, size = 34.dp)
                YText("LIBRO DE MONSTRUOS", style = Yg.type.heading, textAlign = TextAlign.Center, maxLines = 3)
            }
        }
        YText("Libro de Monstruos", style = Yg.type.label, maxLines = 1, textAlign = TextAlign.Center)
    }
}

@Composable
private fun NewCampaignBook(width: Dp, height: Dp, onClick: () -> Unit) {
    val c = Yg.c
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val strokeColor = if (hovered) c.accent else c.muted

    Column(
        Modifier
            .width(width)
            .hoverable(src)
            .clickable(src, null, role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .width(width)
                .height(height)
                .clip(YShape)
                .background(if (hovered) c.surface else c.bg)
                .drawBehind {
                    drawRoundRect(
                        color = strokeColor,
                        cornerRadius = CornerRadius(4.dp.toPx()),
                        style = Stroke(
                            width = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                        ),
                    )
                }
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                YIcon(Icons.Outlined.Add, "Nueva campaña", tint = c.accent, size = 32.dp)
                YText(
                    "NUEVA CAMPAÑA",
                    style = Yg.type.heading,
                    color = c.text,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
        }
        YText(
            "Nueva campaña",
            style = Yg.type.label,
            color = c.muted,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun TrashShelfObject(count: Int, width: Dp, height: Dp, onClick: () -> Unit) {
    val c = Yg.c
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val borderColor = if (hovered) c.accent else c.line

    Column(
        Modifier
            .width(width)
            .hoverable(src)
            .clickable(src, null, role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .width(width)
                .height(height)
                .clip(YShape)
                .background(if (hovered) c.surface else c.bg)
                .border(1.dp, borderColor, YShape)
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                YIcon(
                    Icons.Outlined.DeleteOutline,
                    "Papelera",
                    tint = if (count > 0) c.text else c.muted,
                    size = 34.dp,
                )
                YText(
                    "PAPELERA",
                    style = Yg.type.heading,
                    color = if (count > 0) c.text else c.muted,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
                if (count > 0) {
                    Box(
                        Modifier
                            .clip(YShape)
                            .background(c.accent)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        YText(
                            count.toString(),
                            style = Yg.type.label,
                            color = c.onAccent,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        YText(
            if (count > 0) "Papelera ($count)" else "Papelera",
            style = Yg.type.label,
            color = if (count > 0) c.text else c.muted,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

/** Elige el color del tema con mayor contraste (>= 4.5:1) sobre [coverColor]. */
private fun bestContrastInk(coverColor: Long, c: YgColors): Color {
    val candidates = listOf(YOnBar, c.text, c.bg, c.surface)
    return candidates.maxBy { color ->
        val argb = color.toArgb().toLong() and 0xFFFFFFFFL
        contrastRatio(argb, coverColor)
    }
}
