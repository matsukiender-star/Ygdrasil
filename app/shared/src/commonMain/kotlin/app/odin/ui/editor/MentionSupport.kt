@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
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

/**
 * Buscador flotante `@` anclado al bloque activo (no arriba del editor):
 * - Chips de filtro por categoría (`Todas` + categorías presentes).
 * - Scroll con todos los resultados y contador (`N fichas`).
 * - No roba el foco del teclado (`PopupProperties(focusable = false)`).
 */
@Composable
internal fun MentionSearchPopup(
    campaign: Campaign,
    query: String,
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

    Popup(
        alignment = Alignment.TopStart,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false),
    ) {
        Column(
            Modifier
                .fillMaxWidth(0.75f)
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
                "${items.size} ficha${if (items.size == 1) "" else "s"} · escribe @categoría nombre (ej. @criatura dragón)",
                style = Yg.type.small,
                color = colors.muted,
            )
            if (items.isEmpty()) {
                YText("Sin resultados para \"$query\".", style = Yg.type.small, color = colors.muted)
            } else {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items.forEach { e ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .focusProperties { canFocus = false }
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
