@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.odin.core.Campaign
import app.odin.core.Entry
import app.odin.core.RankedRelation
import app.odin.core.RelationDirection
import app.odin.core.RelationOps
import app.odin.core.nowMillis
import app.odin.core.text
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YRelationSeal
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTooltip
import app.odin.ui.kit.Yg

/** Sección Relaciones de una ficha: ranking en números romanos, sellos de dos lados y reordenar arrastrando o con flechas. */
@Composable
internal fun RelationsSection(state: AppState, c: Campaign, e: Entry) {
    val colors = Yg.c
    val rels = RelationOps.ranked(c, e.id)
    val currentRels by rememberUpdatedState(rels)
    var draggingId by remember(e.id) { mutableStateOf<String?>(null) }
    var dragOffsetY by remember(e.id) { mutableFloatStateOf(0f) }
    val rowCenters = remember(e.id) { mutableStateMapOf<String, Float>() }

    SectionTitle("Relaciones")
    if (rels.isEmpty()) {
        YText("Sin relaciones todavía.", style = Yg.type.small, color = colors.muted)
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rels.forEachIndexed { idx, rr ->
                val relId = rr.relation.id
                val isDragging = draggingId == relId
                key(relId) {
                    RelationRankRow(
                        state = state,
                        ownerId = e.id,
                        rank = idx + 1,
                        total = rels.size,
                        rr = rr,
                        isDragging = isDragging,
                        dragOffsetY = if (isDragging) dragOffsetY else 0f,
                        onPositioned = { centerY -> rowCenters[relId] = centerY },
                        onDragStart = {
                            draggingId = relId
                            dragOffsetY = 0f
                        },
                        onDragBy = { dy -> dragOffsetY += dy },
                        onDragEnd = {
                            val list = currentRels
                            val startCenter = rowCenters[relId]
                            if (startCenter != null && list.size > 1) {
                                val dropY = startCenter + dragOffsetY
                                val targetIdx = list.indices.minByOrNull { i ->
                                    val cY = rowCenters[list[i].relation.id] ?: dropY
                                    kotlin.math.abs(cY - dropY)
                                } ?: idx
                                if (targetIdx != idx) {
                                    state.update { RelationOps.move(it, e.id, relId, targetIdx, nowMillis()) }
                                }
                            }
                            draggingId = null
                            dragOffsetY = 0f
                        },
                        onDragCancel = {
                            draggingId = null
                            dragOffsetY = 0f
                        },
                        onMoveTo = { dest ->
                            state.update { RelationOps.move(it, e.id, relId, dest, nowMillis()) }
                        },
                    )
                }
            }
        }
    }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        YButton("Nueva relación", { state.relationDraft = RelationDraft(e.id, null) }, icon = Icons.Outlined.Add)
    }
}

@Composable
private fun RelationRankRow(
    state: AppState,
    ownerId: String,
    rank: Int,
    total: Int,
    rr: RankedRelation,
    isDragging: Boolean,
    dragOffsetY: Float,
    onPositioned: (Float) -> Unit,
    onDragStart: () -> Unit,
    onDragBy: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onMoveTo: (Int) -> Unit,
) {
    val colors = Yg.c
    val r = rr.relation
    val index = rank - 1

    Row(
        Modifier
            .fillMaxWidth()
            .zIndex(if (isDragging) 1f else 0f)
            .graphicsLayer { translationY = dragOffsetY }
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    val b = coords.boundsInWindow()
                    onPositioned((b.top + b.bottom) / 2f)
                }
            }
            .clip(YShape)
            .background(colors.bg)
            .border(if (isDragging) 2.dp else 1.dp, if (isDragging) colors.accent else colors.line, YShape)
            .clickable { state.relationDraft = RelationDraft(r.sourceId, r.targetId, r.id) }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Asa de arrastre para reordenar el ranking (mínimo 24 dp)
        YTooltip("Arrastra para cambiar el lugar en el ranking") {
            Box(
                Modifier
                    .size(26.dp)
                    .clip(YShape)
                    .pointerInput(ownerId, r.id) {
                        detectDragGestures(
                            onDragStart = { onDragStart() },
                            onDragEnd = { onDragEnd() },
                            onDragCancel = { onDragCancel() },
                            onDrag = { change, amount ->
                                change.consume()
                                onDragBy(amount.y)
                            },
                        )
                    }
                    .semantics { contentDescription = "Reordenar relación" },
                contentAlignment = Alignment.Center,
            ) {
                YIcon(Icons.Outlined.DragIndicator, null, tint = colors.muted, size = 24.dp)
            }
        }

        // Lugar en números romanos
        YText(
            toRoman(rank),
            style = Yg.type.heading,
            color = colors.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 26.dp),
        )

        // Sello con rombos de intensidad
        YRelationSeal(r.kind, r.level, size = 34.dp)

        // Nombre del otro + dirección + subtipo
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                YText(
                    when (rr.direction) {
                        RelationDirection.MUTUAL -> "↔"
                        RelationDirection.OUTGOING -> "→"
                        RelationDirection.INCOMING -> "←"
                    },
                    style = Yg.type.label,
                    color = colors.muted,
                )
                YTooltip("Abrir ficha de ${rr.other.name}") {
                    YText(
                        rr.other.name,
                        style = Yg.type.label,
                        color = colors.accent,
                        modifier = Modifier.clip(YShape)
                            .clickable(role = Role.Button) { state.openEntryId = rr.other.id },
                    )
                }
                YText("· ${r.text()}", style = Yg.type.small, color = colors.text)
                if (r.secret) YIcon(Icons.Outlined.Lock, "Secreto", tint = colors.danger, size = 15.dp)
            }
            YText(
                when (rr.direction) {
                    RelationDirection.MUTUAL -> "Mutua"
                    RelationDirection.OUTGOING -> "Lo que siente por ${rr.other.name}"
                    RelationDirection.INCOMING -> "Lo que ${rr.other.name} siente por esta ficha"
                },
                style = Yg.type.small,
                color = colors.muted,
            )
        }

        // Botones subir/bajar para quien no arrastra
        if (total > 1) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                RankMoveButton(
                    icon = Icons.Outlined.KeyboardArrowUp,
                    description = "Subir en el ranking",
                    enabled = index > 0,
                    onClick = { onMoveTo(index - 1) },
                )
                RankMoveButton(
                    icon = Icons.Outlined.KeyboardArrowDown,
                    description = "Bajar en el ranking",
                    enabled = index < total - 1,
                    onClick = { onMoveTo(index + 1) },
                )
            }
        }
    }
}

@Composable
private fun RankMoveButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = Yg.c
    YTooltip(description) {
        Box(
            Modifier.size(24.dp).clip(YShape)
                .border(1.dp, colors.line, YShape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            YIcon(icon, null, tint = if (enabled) colors.text else colors.line, size = 18.dp)
        }
    }
}

/** Convierte un entero positivo a números romanos (1 → I, 2 → II, 4 → IV…). */
internal fun toRoman(n: Int): String {
    if (n <= 0) return ""
    val table = listOf(
        1000 to "M", 900 to "CM", 500 to "D", 400 to "CD",
        100 to "C", 90 to "XC", 50 to "L", 40 to "XL",
        10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I",
    )
    var rem = n
    val sb = StringBuilder()
    for ((value, sym) in table) {
        while (rem >= value) {
            sb.append(sym)
            rem -= value
        }
    }
    return sb.toString()
}
