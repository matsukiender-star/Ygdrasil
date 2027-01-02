package app.odin.ui

import app.odin.ui.kit.YgColors

import androidx.compose.ui.graphics.drawscope.DrawScope

import androidx.compose.animation.core.tween

import androidx.compose.animation.core.rememberInfiniteTransition

import androidx.compose.animation.core.infiniteRepeatable

import androidx.compose.animation.core.animateFloat

import androidx.compose.animation.core.RepeatMode

import androidx.compose.ui.graphics.drawscope.Stroke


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

@Composable
fun BoardScreen(state: AppState, c: Campaign) {
    var colorMode by remember { mutableStateOf(ColorMode.CATEGORY) }
    var filter by remember {
        mutableStateOf(BoardFilter(
            showMembership = state.settings.boardShowMembership,
            showSecrets = state.settings.boardShowSecrets,
        ))
    }
    var showAllSnowRelations by remember { mutableStateOf(state.settings.boardShowAllRelations) }
    var scale by remember { mutableStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var hovered by remember { mutableStateOf<String?>(null) }
    var hoveredPlusParent by remember { mutableStateOf<String?>(null) }
    // Menú del (+): de qué ficha cuelga lo nuevo (null = la campaña) y dónde se abrió.
    var plusMenu by remember { mutableStateOf<Pair<String?, Offset>?>(null) }
    var hoverCenter by remember { mutableStateOf(false) }
    // Copo: arrastrar una ficha sobre otra para colgarla de ella (id y posición en el mundo).
    var reparent by remember { mutableStateOf<Pair<String, Offset>?>(null) }
    // Ficha en la que centrar la vista cuando el Copo se reacomode (la que se movió o se acaba de crear).
    var focusOn by remember { mutableStateOf<String?>(null) }
    // Destinos válidos de la ficha que se arrastra (null mientras no se arrastra nada).
    val validTargets = remember(reparent?.first, c.entries) {
        reparent?.first?.let { id -> c.entries.firstOrNull { it.id == id }?.let { e -> Hierarchy.possibleParents(c, e).mapTo(HashSet()) { it.id } } }
    }
    val pulse = if (reparent != null && !app.odin.ui.kit.LocalReduceMotion.current) {
        val t = rememberInfiniteTransition()
        t.animateFloat(0f, 1f, infiniteRepeatable(tween(650), RepeatMode.Reverse)).value
    } else 0f
    var hoveredPlusBtn by remember { mutableStateOf<SnowPlusButton?>(null) }
    // Modo "Editar relaciones" (como Campfire): clic en una ficha, clic en otra y se abre la ventana del vínculo.
    var linkMode by remember { mutableStateOf(false) }
    var linkFrom by remember { mutableStateOf<String?>(null) }
    var dragging by remember { mutableStateOf<String?>(null) }
    var manualDragPos by remember { mutableStateOf<Pair<String, Offset>?>(null) }
    var frame by remember { mutableStateOf(0L) }
    val layout = remember { ForceLayout() }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var fitted by remember { mutableStateOf(false) }
    // El Copo y Manual se centran con sus propias posiciones; las demás vistas, con las de la simulación.
    var snowPoints: List<Offset> = emptyList()
    val visibleEntries = remember(c.entries, filter) { BoardGraph.visibleEntries(c, filter) }
    val visibleIds = remember(visibleEntries) { visibleEntries.mapTo(HashSet()) { it.id } }
    val sessionParticipantIds = remember(c.sessions, filter.sessionNumber) {
        c.sessions.firstOrNull { it.number == filter.sessionNumber }?.entryIds?.toSet().orEmpty()
    }
    val sessionDimIds = remember(c.entries, sessionParticipantIds) {
        if (filter.sessionNumber == null) emptySet() else c.entries.mapTo(HashSet()) { it.id } - sessionParticipantIds
    }
    fun fit() {
        val points = when (state.boardSkin) {
            Skin.SNOW -> snowPoints
            Skin.MANUAL -> c.manualBoard.filter { it.entryId in visibleIds }.map { Offset(it.x, it.y) }
            else -> layout.nodes.values.map { Offset(it.x, it.y) }
        }
        val v = fitView(points, canvasSize, state.boardSkin)
        if (v != null) {
            scale = v.first
            pan = v.second
        }
    }
    val images = remember { mutableStateMapOf<String, ImageBitmap?>() }
    val text = rememberTextMeasurer()
    val skin = state.boardSkin
    val colors = Yg.c

    val allEdges = remember(c.entries, c.relations, filter) { BoardGraph.edges(c, filter) }
    // Copo: posiciones fijas por anillos, ramas del árbol y curvas de relaciones entre fichas.
    val ui = state.settings.scale.factor
    BoardGraph.categoryColors = state.settings.categoryColors
    // En la vista para la mesa no se agrega nada, así que el Copo va sin las bolitas (+).
    val snowFull = remember(c.entries, filter, skin, ui, state.tableView) { if (skin == Skin.SNOW) BoardGraph.snowTree(c, filter, ui, withPlus = !state.tableView) else emptyList() }
    // Ramas plegadas: se vuelve a acomodar sin lo que cuelga de ellas.
    val snowHidden = remember(snowFull, state.snowCollapsed) { BoardGraph.snowHidden(snowFull, state.snowCollapsed) }
    val snow = remember(snowFull, snowHidden) {
        if (snowHidden.isEmpty()) snowFull
        else {
            val gone = snowHidden.values.flatten().toSet()
            BoardGraph.snowTree(c.copy(entries = c.entries.filter { it.id !in gone }), filter, ui, withPlus = !state.tableView)
        }
    }
    val snowParents = remember(snowFull) { BoardGraph.snowParents(snowFull) }
    snowPoints = snow.map { Offset(it.x, it.y) }
    val edges = if (skin == Skin.SNOW || skin == Skin.MANUAL) allEdges.filter { it.type != null } else allEdges
    val snowIcons = Category.entries.associateWith { rememberVectorPainter(if (it == Category.CHARACTER) Icons.Outlined.Person else categoryIcons.getValue(it)) }
    val bookIcon = rememberVectorPainter(Icons.AutoMirrored.Outlined.MenuBook)
    val campaignCover = remember(c.coverPath) { state.coverImage(c) }
    val titleFont = Yg.type.title.fontFamily
    val graphKey = remember(c.entries, c.relations, filter, skin) {
        c.entries.joinToString { it.id + it.factionId + it.placeId + it.familyId + it.parentId + it.category + it.archived } +
            c.relations.joinToString { it.toString() } + filter + skin
    }
    // Copo y Manual no usan la simulación (así no pisan lo acomodado en Cartas).
    LaunchedEffect(graphKey) {
        if (skin == Skin.CORK) BoardGraph.toLayout(c, filter, layout, cards = skin == Skin.CORK)
    }
    LaunchedEffect(skin) { fitted = false; hoveredPlusBtn = null; hoveredPlusParent = null }
    // Cada vez que cambia el acomodo del Copo o se entra a Manual se vuelve a centrar.
    // El Copo se centra entero solo al entrar; si después cambia (se movió o se creó una ficha), se centra en esa ficha
    // y no salta todo el tablero (pedido de Matsuki).
    LaunchedEffect(snow, canvasSize == IntSize.Zero) {
        if (skin != Skin.SNOW || canvasSize == IntSize.Zero) return@LaunchedEffect
        val target = focusOn?.let { id -> snow.firstOrNull { it.entryId == id } }
        when {
            !fitted -> { fit(); fitted = true }
            target != null -> pan = -Offset(target.x, target.y) * scale
        }
        focusOn = null
    }
    LaunchedEffect(skin, c.manualBoard.size, canvasSize == IntSize.Zero) { if (skin == Skin.MANUAL && !fitted) { fit(); fitted = true } }

    // Bucle de animación: avanza la física mientras esté "caliente" y guarda posiciones al enfriarse.
    LaunchedEffect(layout) {
        var wasRunning = true
        while (true) {
            withFrameNanos { }
            if (layout.isRunning) {
                layout.tick(2)
                frame++
                wasRunning = true
            } else if (wasRunning) {
                wasRunning = false
                saveUnpinnedPositions(state, layout)
                if (!fitted && state.boardSkin == Skin.CORK) {
                    fit()
                    fitted = true
                }
            }
        }
    }

    val entries = remember(c.entries) { c.entries.associateBy { it.id } }
    val degrees = remember(edges) { BoardGraph.degrees(edges) }
    val currentNodes = rememberUpdatedState({
        when (skin) {
            Skin.SNOW -> snowDrawNodes(c, snow, entries, colorMode, images, ui)
            Skin.MANUAL -> {
                val base = manualDrawNodes(c, entries, colorMode, images, ui, visibleIds)
                val drag = manualDragPos
                if (drag == null) base else base.map { if (it.entry.id == drag.first) DrawNode(it.entry, drag.second, it.radius, it.color, true, it.image) else it }
            }
            else -> buildDrawNodes(c, layout, entries, degrees, colorMode, images)
        }
    })
    val focusId = hovered ?: state.openEntryId
    val focus: Set<String>? = focusId?.let { id ->
        val inView = when (skin) {
            Skin.SNOW -> false
            Skin.MANUAL -> c.manualBoard.any { it.entryId == id }
            else -> id in layout.nodes
        }
        if (!inView) null else (edges.filter { it.sourceId == id || it.targetId == id }.flatMap { listOf(it.sourceId, it.targetId) } + id).toSet()
    }
    val currentEdges = rememberUpdatedState(edges)
    val currentFocusId = rememberUpdatedState(focusId)
    val currentPlusButtons = rememberUpdatedState({
        if (skin == Skin.SNOW) snowPlusButtons(snow, ui) else emptyList()
    })
    // Botón de plegar: en cada ficha con rama; se ve al pasar el mouse o si ya está plegada ("+N").
    val foldButtons = if (skin == Skin.SNOW && !state.tableView) {
        snow.mapNotNull { n ->
            val id = n.entryId?.takeIf { !n.plus && it in snowParents } ?: return@mapNotNull null
            val e = entries[id] ?: return@mapNotNull null
            snowFoldButton(id, Offset(n.x, n.y), snowRadius(e, ui), snowHidden[id]?.size ?: 0, ui)
        }
    } else emptyList()
    val currentFoldButtons = rememberUpdatedState(foldButtons)
    val labelHits = remember { ArrayList<Pair<BoardEdge, Rect>>() }

    Box(
        Modifier.fillMaxSize().clip(YShape)
            .background(if (skin == Skin.CORK) colors.surface else colors.bg)
            .border(1.dp, colors.line, YShape),
    ) {
        Canvas(
            Modifier.fillMaxSize()
                .onSizeChanged { canvasSize = it }
                .pointerInput(skin) {
                    awaitPointerEventScope {
                        while (true) {
                            val ev = awaitPointerEvent()
                            val pos = ev.changes.first().position
                            val center = Offset(size.width / 2f, size.height / 2f)
                            when (ev.type) {
                                PointerEventType.Scroll -> {
                                    val dy = ev.changes.first().scrollDelta.y
                                    val factor = exp(-dy * 0.12f)
                                    val newScale = (scale * factor).coerceIn(0.2f, 3f)
                                    // Zoom hacia el cursor: el punto bajo el mouse se queda quieto.
                                    val world = (pos - center - pan) / scale
                                    pan = pos - center - world * newScale
                                    scale = newScale
                                }
                                PointerEventType.Move -> {
                                    if (ev.changes.count { it.pressed } >= 2) {
                                        val centroid = ev.calculateCentroid()
                                        val newScale = (scale * ev.calculateZoom()).coerceIn(0.2f, 3f)
                                        val world = (centroid - center - pan) / scale
                                        pan = centroid - center - world * newScale
                                        scale = newScale
                                    } else if (dragging == null) {
                                        val world = (pos - center - pan) / scale
                                        val foldHit = if (skin == Skin.SNOW) hitTestSnowFold(currentFoldButtons.value, world) else null
                                        if (foldHit != null) {
                                            hoveredPlusBtn = null
                                            hovered = foldHit.entryId
                                            hoveredPlusParent = foldHit.entryId
                                        } else if (skin == Skin.SNOW) {
                                            val plusHit = hitTestSnowPlus(currentPlusButtons.value(), world)
                                            if (plusHit != null) {
                                                hoveredPlusBtn = plusHit
                                                hoveredPlusParent = plusHit.parentId ?: SNOW_CENTER
                                                hovered = null
                                            } else {
                                                hoveredPlusBtn = null
                                                val h = hitTest(currentNodes.value(), world, skin, scale)?.entry?.id
                                                hovered = h
                                                hoverCenter = h == null && world.getDistance() < 48f * ui
                                                // La rama que enseña su (+) se queda hasta pasar por otra ficha o el núcleo:
                                                // así da tiempo de llegar a la bolita, que está lejos de su ficha.
                                                if (h != null) hoveredPlusParent = h else if (hoverCenter) hoveredPlusParent = SNOW_CENTER
                                            }
                                        } else {
                                            hoveredPlusBtn = null
                                            hovered = hitTest(currentNodes.value(), world, skin, scale)?.entry?.id
                                        }
                                    }
                                }
                                PointerEventType.Exit -> { hovered = null; hoveredPlusBtn = null; hoveredPlusParent = null }
                                else -> {}
                            }
                        }
                    }
                }
                .pointerInput(skin, graphKey) {
                    detectDragGestures(
                        onDragStart = { start ->
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val world = (start - center - pan) / scale
                            if (skin == Skin.SNOW) {
                                // Copo: arrastrar una ficha la mueve de rama (antes pedía mantener presionado y con mouse
                                // casi siempre ganaba el arrastre del fondo). Arrastrar el fondo mueve el tablero.
                                reparent = hitTest(currentNodes.value(), world, skin, scale)?.let { it.entry.id to it.pos }
                                return@detectDragGestures
                            }
                            val hitNode = hitTest(currentNodes.value(), world, skin, scale)
                            dragging = hitNode?.entry?.id
                            if (skin == Skin.MANUAL && hitNode != null) {
                                manualDragPos = hitNode.entry.id to hitNode.pos
                            } else {
                                dragging?.let { layout.nodes[it]?.fixed = true }
                            }
                        },
                        onDragEnd = {
                            reparent?.let { (id, pos) -> if (dropUnder(state, c, id, pos, currentNodes.value(), ui)) focusOn = id }
                            reparent = null
                            val id = dragging
                            if (id != null) {
                                if (skin == Skin.MANUAL) {
                                    manualDragPos?.let { (_, p) ->
                                        state.updateQuiet { CampaignOps.setManualBoardNode(it, BoardNode(id, p.x, p.y, pinned = true)) }
                                    }
                                    manualDragPos = null
                                } else {
                                    layout.nodes[id]?.let { n -> state.updateQuiet { CampaignOps.setBoardNode(it, BoardNode(id, n.x, n.y, pinned = true)) } }
                                    layout.reheat(0.3f)
                                }
                            }
                            dragging = null
                        },
                        onDragCancel = { dragging = null; manualDragPos = null; reparent = null },
                    ) { change, amount ->
                        change.consume()
                        reparent?.let { r ->
                            reparent = r.first to (r.second + amount / scale)
                            return@detectDragGestures
                        }
                        val id = dragging
                        if (id != null) {
                            if (skin == Skin.MANUAL) {
                                val cur = manualDragPos?.second
                                if (cur != null) manualDragPos = id to Offset(cur.x + amount.x / scale, cur.y + amount.y / scale)
                            } else {
                                layout.nodes[id]?.let { n ->
                                    n.x += amount.x / scale
                                    n.y += amount.y / scale
                                }
                                layout.reheat(0.15f)
                                frame++
                            }
                        } else {
                            pan += amount
                        }
                    }
                }
                .pointerInput(skin, graphKey) {
                    detectTapGestures(
                        onTap = { p ->
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val world = (p - center - pan) / scale
                            // Una ficha tocada gana sobre los botones (-)/(+) que se le encimen: antes el clic "no abría".
                            val onNode = hitTest(currentNodes.value(), world, skin, scale) != null
                            if (skin == Skin.SNOW && !linkMode && !onNode) {
                                hitTestSnowFold(currentFoldButtons.value, world)?.let { f ->
                                    state.snowCollapsed = if (f.entryId in state.snowCollapsed) state.snowCollapsed - f.entryId else state.snowCollapsed + f.entryId
                                    return@detectTapGestures
                                }
                                val plusHit = hitTestSnowPlus(currentPlusButtons.value(), world)
                                if (plusHit != null) {
                                    plusMenu = plusHit.parentId to p
                                    return@detectTapGestures
                                }
                            }
                            val nodeList = currentNodes.value()
                            val hit = hitTest(nodeList, world, skin, scale)
                            if (hit == null && skin == Skin.SNOW && !linkMode && world.getDistance() < 56f * ui) {
                                state.openEntryId = null
                                state.campaignInfoOpen = true
                                return@detectTapGestures
                            }
                            if (hit != null) {
                                val from = linkFrom
                                when {
                                    !linkMode -> state.openEntryId = hit.entry.id
                                    from == null || from == hit.entry.id -> linkFrom = if (from == hit.entry.id) null else hit.entry.id
                                    else -> {
                                        state.dropRelation(from, hit.entry.id)
                                        linkFrom = null
                                    }
                                }
                                return@detectTapGestures
                            }
                            if (!linkMode || linkFrom == null) {
                                val nodeMap = nodeList.associateBy { it.entry.id }
                                val toScreenTap = { w: Offset -> center + pan + w * scale }
                                val visibleEdges = if (skin == Skin.SNOW) {
                                    val sf = currentFocusId.value?.takeIf { it in nodeMap }
                                    currentEdges.value.filter { e ->
                                        e.relationId != null && (showAllSnowRelations || (sf != null && (e.sourceId == sf || e.targetId == sf)))
                                    }
                                } else {
                                    currentEdges.value
                                }
                                val edgeHit = hitTestRelationEdge(p, visibleEdges, nodeMap, toScreenTap, scale, 14.dp.toPx(), labelHits)
                                val relId = edgeHit?.relationId
                                if (relId != null) {
                                    state.relationDraft = RelationDraft(edgeHit.sourceId, edgeHit.targetId, editId = relId)
                                }
                            }
                        },
                        onDoubleTap = { p ->
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val hit = hitTest(currentNodes.value(), (p - center - pan) / scale, skin, scale)
                            if (hit != null) {
                                if (skin == Skin.MANUAL) {
                                    state.updateQuiet { CampaignOps.removeManualBoardNode(it, hit.entry.id) }
                                } else if (hit.pinned && skin != Skin.SNOW) {
                                    unpin(state, layout, hit.entry.id)
                                }
                            }
                        },
                    )
                },
        ) {
            @Suppress("UNUSED_EXPRESSION")
            frame
            val center = Offset(size.width / 2f, size.height / 2f)
            val toScreen = { w: Offset -> center + pan + w * scale }
            val nodes = currentNodes.value().associateBy { it.entry.id }
            labelHits.clear()
            if (skin == Skin.SNOW) {
                val snowFocus = focusId?.takeIf { it in nodes }
                val activeNeighbors = if (snowFocus != null) {
                    (edges.filter { it.sourceId == snowFocus || it.targetId == snowFocus }.flatMap { listOf(it.sourceId, it.targetId) } + snowFocus).toSet()
                } else {
                    null
                }
                val hasFocusedRel = activeNeighbors != null && activeNeighbors.size > 1
                // Las bolitas (+) solo se ven al pasar el mouse por su ficha (o por el núcleo); en el celular, siempre.
                val plusVisible = { parent: String? ->
                    state.platform.isMobile || hoveredPlusBtn?.parentId == parent && hoveredPlusBtn != null ||
                        (parent ?: SNOW_CENTER) == hoveredPlusParent
                }
                drawSnowBranches(snow, colors, toScreen, scale, ui, dim = hasFocusedRel, plusVisible = plusVisible)
                val relLabels = drawSnowRelations(edges, nodes, snowFocus, showAllSnowRelations, toScreen, scale, ui)
                drawSnowCenter(bookIcon, campaignCover, colors, toScreen, scale, ui, c.name, text, titleFont)
                drawSnowGroupNodes(snow, colors, toScreen, scale, text, titleFont, ui, dim = hasFocusedRel)
                nodes.values.forEach { n ->
                    val sel = n.entry.id == state.openEntryId || n.entry.id == hovered || n.entry.id == linkFrom
                    val dim = (hasFocusedRel && n.entry.id !in activeNeighbors) || n.entry.id in sessionDimIds
                    drawSnowToken(n, toScreen(n.pos), scale, sel, dim, snowIcons.getValue(n.entry.category), colors, text, titleFont, ui)
                }
                // Ficha que se está moviendo de rama: línea desde su lugar y aro en el puntero; el destino se marca.
                reparent?.let { (id, pos) ->
                    val from = nodes[id] ?: return@let
                    val valid = validTargets.orEmpty()
                    val target = nodes.values.firstOrNull { it.entry.id != id && (it.pos - pos).getDistance() <= it.radius * 1.3f }
                    for (n in nodes.values) {
                        if (n.entry.id == id) continue
                        drawTargetMark(toScreen(n.pos), n.radius * scale, n.entry.id in valid, n === target, pulse, colors, scale, ui)
                    }
                    // La campaña siempre acepta.
                    drawTargetMark(toScreen(Offset.Zero), 44f * ui * scale, true, target == null && pos.getDistance() <= 56f * ui, pulse, colors, scale, ui)
                    val ring = if (target == null || target.entry.id in valid) colors.ok else colors.danger
                    drawLine(ring, toScreen(from.pos), toScreen(pos), 2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f)))
                    drawCircle(colors.bg.copy(alpha = 0.85f), from.radius * scale, toScreen(pos))
                    drawCircle(ring, from.radius * scale, toScreen(pos), style = Stroke(3f))
                }
                val plusButtons = snowPlusButtons(snow, ui)
                foldButtons.forEach { f -> if (f.hidden > 0 || f.entryId == hovered) drawSnowFoldButton(f, colors, text, toScreen, scale, ui) }
                plusButtons.filter { plusVisible(it.parentId) }.forEach { btn ->
                    drawSnowPlusButton(btn, hovered = hoveredPlusBtn?.parentId == btn.parentId && hoveredPlusBtn != null, colors, toScreen, scale, ui)
                }
                labelHits += drawRelationLabels(relLabels, colors, skin, scale, ui, text)
            } else {
                val relLabels = drawEdges(edges, nodes, skin, colors, focus, toScreen, scale, ui)
                drawNodes(nodes.values, skin, colors, focus, linkFrom ?: state.openEntryId, toScreen, scale, text, snowIcons, titleFont, ui, sessionDimIds)
                labelHits += drawRelationLabels(relLabels, colors, skin, scale, ui, text)
            }
            // Vista previa del hilo nuevo: de la primera ficha elegida a la que está bajo el mouse.
            val a = linkFrom?.let { nodes[it] }
            val b = hovered?.takeIf { it != linkFrom }?.let { nodes[it] }
            if (a != null && b != null) {
                drawLine(colors.accent, toScreen(a.pos), toScreen(b.pos), 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f)))
            }
        }
        EscapeEffect(state.boardFiltersOpen) { state.boardFiltersOpen = false }
        plusMenu?.let { (pid, at) ->
            val parent = pid?.let { entries[it] }
            Box(Modifier.offset { IntOffset(at.x.toInt(), at.y.toInt()) }) {
                YMenu(true, { plusMenu = null }) {
                    YText(
                        "Agregar en ${parent?.name ?: c.name}".uppercase(),
                        style = Yg.type.small,
                        color = colors.muted,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                    Hierarchy.childOptions().forEach { cat ->
                        YMenuItem(cat.singular, { plusMenu = null; focusOn = addEntryUnder(state, parent, cat) }, categoryIcons.getValue(cat))
                    }
                }
            }
        }
        EscapeEffect(linkMode) { if (linkFrom != null) linkFrom = null else linkMode = false }
        BoardLegend(
            c, skin, colorMode, filter, showAllSnowRelations,
            filtersOpen = state.boardFiltersOpen,
            onToggleFilters = { state.boardFiltersOpen = !state.boardFiltersOpen },
            onSkin = {
                state.boardSkin = it
                state.changeAppSettings(state.settings.copy(boardLayout = it.toBoardLayout()))
            },
            onColorMode = { colorMode = it },
            onFilter = {
                filter = it
                if (state.settings.boardShowSecrets != it.showSecrets || state.settings.boardShowMembership != it.showMembership) {
                    state.changeAppSettings(state.settings.copy(boardShowSecrets = it.showSecrets, boardShowMembership = it.showMembership))
                }
            },
            onShowAllSnowRelations = {
                showAllSnowRelations = it
                state.changeAppSettings(state.settings.copy(boardShowAllRelations = it))
            },
            onRelayout = {
                state.updateQuiet { camp -> camp.copy(board = emptyList()) }
                layout.nodes.values.forEach { it.fixed = false; it.x = 0f; it.y = 0f }
                BoardGraph.toLayout(c.copy(board = emptyList()), filter, layout, cards = skin == Skin.CORK)
            },
            onCenter = { fit() },
            linkMode = linkMode,
            onToggleLink = { linkMode = !linkMode; linkFrom = null },
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
        )
        if (c.entries.isEmpty()) {
            // Abajo y en su propia caja, para no encimarse con la campaña del centro del Copo.
            YText(
                if (skin == Skin.SNOW) "El tablero está vacío. Pasa el ratón sobre la campaña y pica el (+), o usa el dado de abajo para crear la primera ficha."
                else "El tablero está vacío. Crea un NPC, un lugar o una trama con los botones de abajo.",
                color = colors.text,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 48.dp).clip(YShape).background(colors.surface)
                    .border(1.dp, colors.line, YShape).padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
        if (skin == Skin.MANUAL) {
            val placedIds = remember(c.manualBoard) { c.manualBoard.mapTo(HashSet()) { it.entryId } }
            val unplaced = remember(visibleEntries, placedIds) { visibleEntries.filter { it.id !in placedIds }.sortedBy { it.name.lowercase() } }
            ManualUnplacedPanel(
                unplaced = unplaced,
                onPlaceOne = { e ->
                    val worldCenter = -pan / scale
                    val offset = (c.manualBoard.size % 6) * 28f
                    state.updateQuiet { CampaignOps.setManualBoardNode(it, BoardNode(e.id, worldCenter.x + offset, worldCenter.y + offset, pinned = true)) }
                },
                onPlaceAll = {
                    val existing = c.manualBoard.mapTo(HashSet()) { it.entryId }
                    val allIds = (c.manualBoard.map { it.entryId } + unplaced.map { it.id }).distinct()
                    val grid = manualGridPositions(allIds, ui)
                    state.updateQuiet { camp ->
                        val kept = camp.manualBoard
                        val added = grid.filter { it.entryId !in existing }
                        camp.copy(manualBoard = kept + added)
                    }
                    fitted = false
                },
                modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
            )
        }
        BoardStatusLine(c, skin, linkMode, linkFrom?.let { entries[it]?.name }, hoverCenter, hovered?.let { entries[it] })
    }
    LaunchedEffect(c.entries) {
        c.entries.filter { it.portraitPath != null && it.id !in images }.forEach { e ->
            val path = state.filePath(e.portraitPath!!)
            images[e.id] = runCatching { state.platform.loadImage(path) }.getOrNull()
        }
    }
}

/** Marca del núcleo del Copo en [hoveredPlusParent] (su bolita (+) no tiene ficha padre). */
private const val SNOW_CENTER = "@centro"
