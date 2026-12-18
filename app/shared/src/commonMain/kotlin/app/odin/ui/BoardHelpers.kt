package app.odin.ui

import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.foundation.layout.BoxScope

import app.odin.ui.kit.YgColors

import androidx.compose.ui.graphics.drawscope.DrawScope

import androidx.compose.animation.core.tween

import androidx.compose.animation.core.rememberInfiniteTransition

import androidx.compose.animation.core.infiniteRepeatable

import androidx.compose.animation.core.animateFloat

import androidx.compose.animation.core.RepeatMode

import androidx.compose.ui.graphics.drawscope.Stroke

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress

import androidx.compose.ui.unit.IntOffset

import androidx.compose.foundation.layout.offset

import app.odin.ui.kit.YMenuItem

import app.odin.ui.kit.YMenu

import app.odin.core.Hierarchy

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Link
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.outlined.Person
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.odin.board.BoardEdge
import app.odin.board.BoardFilter
import app.odin.board.BoardGraph
import app.odin.board.SnowNode
import app.odin.board.ColorMode
import app.odin.board.ForceLayout
import app.odin.core.BoardNode
import app.odin.core.Campaign
import app.odin.core.CampaignOps
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.LifeState
import app.odin.core.newId
import app.odin.core.nowMillis
import app.odin.core.withCategory
import app.odin.ui.kit.EscapeEffect
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YCheckbox
import app.odin.ui.kit.YDivider
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import kotlin.math.exp

/** Línea de abajo del tablero: modo relaciones, campaña o ficha bajo el mouse, o la ayuda de la vista. */
@Composable
internal fun BoxScope.BoardStatusLine(
    c: Campaign,
    skin: Skin,
    linkMode: Boolean,
    fromName: String?,
    hoverCenter: Boolean,
    hoveredEntry: Entry?,
) {
    val colors = Yg.c
    if (linkMode) {
        YText(
            if (fromName == null) "Editar relaciones: haz clic en la primera ficha"
            else "Ahora haz clic en la ficha con la que se relaciona $fromName · Esc: elegir otra",
            maxLines = 2,
            modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp).clip(YShape).background(colors.surface)
                .border(1.dp, colors.accent, YShape).padding(horizontal = 12.dp, vertical = 8.dp),
        )
    } else if (hoverCenter && skin == Skin.SNOW) {
        // El núcleo del Copo es la campaña: al pasar el mouse se lee su descripción.
        YText(
            "${c.name} · ${c.summary.ifBlank { "Escribe la descripción de la campaña en la repisa" }}",
            maxLines = 3,
            modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp).clip(YShape).background(colors.surface)
                .border(1.dp, colors.line, YShape).padding(horizontal = 12.dp, vertical = 8.dp),
        )
    } else if (hoveredEntry != null) {
        // Descripción al pasar el mouse, como en el boceto aprobado.
        val desc = hoveredEntry.summary.ifBlank { hoveredEntry.npc?.role?.takeIf { it.name != "NONE" }?.label ?: hoveredEntry.category.displaySingular() }
        val flags = buildList {
            if (hoveredEntry.npc?.life == LifeState.DEAD) add("Muerto")
            if (hoveredEntry.isPrivate) add("Secreto")
        }.joinToString(" · ")
        val line = if (flags.isBlank()) "${hoveredEntry.name} · $desc" else "${hoveredEntry.name} · $desc · $flags"
        YText(
            line,
            maxLines = 2,
            modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp).clip(YShape).background(colors.surface)
                .border(1.dp, colors.line, YShape).padding(horizontal = 12.dp, vertical = 8.dp),
        )
    } else {
        val hint = when (skin) {
            Skin.SNOW -> "Rueda: zoom · Arrastrar fondo: mover · Arrastrar ficha: cambiarla de rama · Clic: abrir · (+): agregar"
            Skin.MANUAL -> "Rueda: zoom · Arrastrar ficha: acomodar · Doble clic: quitar del mapa · Clic en una línea: editarla"
            else -> "Rueda: zoom · Arrastrar fondo: mover · Arrastrar ficha: clavarla · Doble clic: soltar · Clic en una línea: editarla"
        }
        // Ayuda plegable: un clic la esconde y queda solo el "?" para volver a verla.
        var helpOpen by remember { mutableStateOf(true) }
        Row(
            Modifier.align(Alignment.BottomStart).padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            YIconButton(Icons.AutoMirrored.Outlined.HelpOutline, if (helpOpen) "Ocultar la ayuda" else "Ver la ayuda", onClick = { helpOpen = !helpOpen })
            if (helpOpen) YText(hint, style = Yg.type.small, color = colors.muted)
        }
    }
}

internal fun buildDrawNodes(
    c: Campaign,
    layout: ForceLayout,
    entries: Map<String, app.odin.core.Entry>,
    degrees: Map<String, Int>,
    mode: ColorMode,
    images: Map<String, ImageBitmap?>,
): List<DrawNode> = layout.nodes.values.mapNotNull { n ->
    val e = entries[n.id] ?: return@mapNotNull null
    DrawNode(e, Offset(n.x, n.y), BoardGraph.radius(e, degrees[n.id] ?: 0), Color(BoardGraph.color(c, e, mode)), n.fixed, images[n.id])
}

/** Fichas del Copo, directo de su acomodo: una sola fuente para fichas y ramas. */
internal fun snowDrawNodes(
    c: Campaign,
    snow: List<SnowNode>,
    entries: Map<String, app.odin.core.Entry>,
    mode: ColorMode,
    images: Map<String, ImageBitmap?>,
    ui: Float,
): List<DrawNode> = snow.mapNotNull { n ->
    val e = entries[n.entryId ?: return@mapNotNull null] ?: return@mapNotNull null
    DrawNode(e, Offset(n.x, n.y), snowRadius(e, ui), Color(BoardGraph.color(c, e, mode)), false, images[e.id])
}

internal fun unpin(state: AppState, layout: ForceLayout, id: String) {
    layout.nodes[id]?.fixed = false
    state.updateQuiet { c -> c.copy(board = c.board.filter { it.entryId != id }) }
    layout.reheat(0.5f)
}

/** Guarda las posiciones al terminar de acomodarse, para que el tablero abra igual la próxima vez. */
internal fun saveUnpinnedPositions(state: AppState, layout: ForceLayout) {
    state.updateQuiet { c ->
        val pinned = c.board.filter { it.pinned }.associateBy { it.entryId }
        val nodes = layout.nodes.values.map { n -> pinned[n.id] ?: BoardNode(n.id, n.x, n.y, pinned = false) }
        val others = c.board.filter { b -> b.entryId !in layout.nodes }
        c.copy(board = nodes + others)
    }
}

/** Zoom y desplazamiento para que todo el tablero quepa en el lienzo, con margen. */
internal fun fitView(nodes: List<Offset>, size: IntSize, skin: Skin): Pair<Float, Offset>? {
    if (nodes.isEmpty() || size.width == 0 || size.height == 0) return null
    val margin = 120f
    val minX = nodes.minOf { it.x } - margin
    val maxX = nodes.maxOf { it.x } + margin
    val minY = nodes.minOf { it.y } - margin
    val maxY = nodes.maxOf { it.y } + margin
    // En el Copo y Manual no se aleja tanto que la letra deje de leerse: mejor desplazarse.
    val minZoom = when (skin) { Skin.CORK -> 0.35f; Skin.SNOW, Skin.MANUAL -> 0.6f }
    val maxZoom = if (skin == Skin.MANUAL) 1.05f else 1.6f
    val s = minOf(size.width / (maxX - minX), size.height / (maxY - minY)).coerceIn(minZoom, maxZoom)
    val cx = (minX + maxX) / 2f
    val cy = (minY + maxY) / 2f
    return s to Offset(-cx * s, -cy * s)
}

/** Crea una ficha nueva colgada de [parent] al pulsar (+) en el Copo (o un Lugar si es el (+) del centro). */
