@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat

private fun foldText(s: String): String = s
    .lowercase()
    .replace('á', 'a').replace('é', 'e').replace('í', 'i').replace('ó', 'o').replace('ú', 'u').replace('ü', 'u').replace('ñ', 'n')

/**
 * Filtra fichas activas sin límite arbitrario (todos los resultados en lista scrollable).
 * Soporta `@criatura dragon`, `@pj kael`, `@lugar`, etc. y chip de categoría explícito.
 */
internal fun filterMentionCandidates(
    campaign: Campaign,
    rawQuery: String,
    categoryFilter: Category? = null,
): List<Entry> {
    val trimmed = rawQuery.trim()
    val parts = trimmed.split(Regex("\\s+"), limit = 2)
    val firstFold = foldText(parts.firstOrNull().orEmpty())
    val matchedCat = if (categoryFilter == null && firstFold.isNotEmpty()) {
        Category.entries.firstOrNull {
            foldText(it.singular) == firstFold || foldText(it.plural) == firstFold
        }
    } else null
    val activeCat = categoryFilter ?: matchedCat
    val search = foldText(if (matchedCat != null) parts.getOrElse(1) { "" } else trimmed)

    return campaign.entries
        .filter { e ->
            !e.archived &&
                (activeCat == null || e.category == activeCat) &&
                (search.isEmpty() || foldText(e.name).contains(search) || foldText(e.summary).contains(search))
        }
        .sortedWith(
            compareBy<Entry>(
                { if (search.isEmpty()) 0 else foldText(it.name).indexOf(search).let { i -> if (i < 0) 999 else i } },
                { it.name.lowercase() },
            ),
        )
}

/** Posiciona el popup justo debajo del cursor (o arriba si no cabe), sin tapar la línea que se escribe. */
internal class BelowCursorProvider(private val cursorOffsetPx: IntOffset, private val maxHeightPx: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val desiredX = anchorBounds.left + cursorOffsetPx.x
        val x = desiredX.coerceIn(4, (windowSize.width - popupContentSize.width - 4).coerceAtLeast(4))
        val belowY = anchorBounds.top + cursorOffsetPx.y + 24
        // Se decide con el alto máximo de la lista, no con el de ahora: si no, al escribir cambia el número de
        // resultados y la lista brinca de abajo a arriba del renglón.
        val y = if (belowY + maxOf(popupContentSize.height, maxHeightPx) <= windowSize.height - 4) {
            belowY
        } else {
            (anchorBounds.top + cursorOffsetPx.y - popupContentSize.height - 8).coerceAtLeast(4)
        }
        return IntOffset(x, y)
    }
}

/**
 * Buscador flotante `@` posicionado junto al cursor:
 * - Navegable con `↑`/`↓` (`highlightedIndex`), `Enter`/`Tab` y `Esc`.
 * - Chips de filtro por categoría (`Todas` + categorías presentes).
 * - No roba el foco del teclado (`PopupProperties(focusable = false)`).
 */
@Composable
internal fun MentionSearchPopup(
    campaign: Campaign,
    query: String,
    highlightedIndex: Int = 0,
    anchorOffsetPx: IntOffset = IntOffset.Zero,
    onPick: (Entry) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = Yg.c
    var selectedCategory by remember { mutableStateOf<Category?>(null) }
    val availableCategories = remember(campaign.entries) {
        campaign.entries.filter { !it.archived }.map { it.category }.distinct().sortedBy { it.singular }
    }
    val items = remember(campaign.entries, query, selectedCategory) {
        filterMentionCandidates(campaign, query, selectedCategory)
    }
    val safeHighlight = if (items.isEmpty()) -1 else highlightedIndex.coerceIn(0, items.lastIndex)

    Popup(
        popupPositionProvider = BelowCursorProvider(
            anchorOffsetPx, with(androidx.compose.ui.platform.LocalDensity.current) { 340.dp.roundToPx() },
        ),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false),
    ) {
        Column(
            Modifier
                .widthIn(min = 280.dp, max = 460.dp)
                .background(colors.surface, YShape)
                .border(1.dp, colors.accent, YShape)
                .focusProperties { canFocus = false }
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip("Todas", selectedCategory == null, colors.accent) { selectedCategory = null }
                availableCategories.forEach { cat ->
                    FilterChip(cat.plural, selectedCategory == cat, Yg.cat(cat)) {
                        selectedCategory = if (selectedCategory == cat) null else cat
                    }
                }
            }
            YText(
                "${items.size} ficha${if (items.size == 1) "" else "s"} · ↑/↓ elegir · Enter insertar · Esc cerrar",
                style = Yg.type.small,
                color = colors.muted,
            )
            if (items.isEmpty()) {
                YText("Sin resultados para \"$query\".", style = Yg.type.small, color = colors.muted)
            } else {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items.forEachIndexed { idx, e ->
                        val active = idx == safeHighlight
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .focusProperties { canFocus = false }
                                .background(if (active) colors.accent.copy(alpha = 0.18f) else colors.surface, YShape)
                                .border(if (active) 1.dp else 0.dp, if (active) colors.accent else colors.surface, YShape)
                                .clickable(role = Role.Button) { onPick(e) }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(Modifier.border(1.dp, Yg.cat(e.category), YShape).padding(horizontal = 6.dp, vertical = 2.dp)) {
                                YText("@${e.name}", style = Yg.type.small, color = colors.text, maxLines = 1)
                            }
                            YText(e.category.singular, style = Yg.type.small, color = colors.muted, maxLines = 1)
                            if (e.summary.isNotBlank()) {
                                YText(
                                    e.summary.lineSequence().firstOrNull().orEmpty(),
                                    style = Yg.type.small,
                                    color = colors.muted,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Cápsula de mención con color de categoría y vista previa al pasar el mouse. */
@Composable
internal fun MentionChipWithPreview(
    entry: Entry,
    onOpen: () -> Unit,
) {
    val colors = Yg.c
    val catColor = Yg.cat(entry.category)
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Box {
        Box(
            Modifier
                .focusProperties { canFocus = false }
                .hoverable(interaction)
                .background(catColor.copy(alpha = 0.14f), YShape)
                .border(1.dp, catColor, YShape)
                .clickable(role = Role.Button, onClick = onOpen)
                .padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            YText("@${entry.name}", style = Yg.type.small, color = colors.text, maxLines = 1)
        }
        if (hovered) {
            Popup(
                alignment = Alignment.TopStart,
                offset = IntOffset(0, -84),
                properties = PopupProperties(focusable = false),
            ) {
                Column(
                    Modifier
                        .widthIn(min = 200.dp, max = 320.dp)
                        .background(colors.surface, YShape)
                        .border(1.dp, catColor, YShape)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    YText(entry.name, style = Yg.type.label, color = colors.text)
                    YText(entry.category.singular, style = Yg.type.small, color = catColor)
                    YText(
                        entry.summary.ifBlank { "Sin descripción todavía." },
                        style = Yg.type.small,
                        color = colors.muted,
                        maxLines = 3,
                    )
                    YText("Clic para abrir la ficha", style = Yg.type.small, color = colors.accent)
                }
            }
        }
    }
}

@Composable
private fun FilterChip(
    label: String,
    active: Boolean,
    color: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    val colors = Yg.c
    Box(
        Modifier
            .focusProperties { canFocus = false }
            .background(if (active) color.copy(alpha = 0.2f) else colors.bg, YShape)
            .border(1.dp, if (active) color else colors.line, YShape)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        YText(label, style = Yg.type.small, color = if (active) colors.text else colors.muted, maxLines = 1)
    }
}
