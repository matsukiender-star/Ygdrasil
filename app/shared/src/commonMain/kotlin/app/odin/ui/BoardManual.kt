package app.odin.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Link
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.odin.board.BoardFilter
import app.odin.board.BoardGraph
import app.odin.board.ColorMode
import app.odin.core.BoardNode
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YCheckbox
import app.odin.ui.kit.YDivider
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat
import kotlin.math.ceil
import kotlin.math.sqrt

/** Fichas colocadas en la vista Manual, con sus posiciones guardadas aparte de las otras vistas. */
fun manualDrawNodes(
    c: Campaign,
    entries: Map<String, Entry>,
    mode: ColorMode,
    images: Map<String, ImageBitmap?>,
    ui: Float,
    visibleIds: Set<String>,
): List<DrawNode> = c.manualBoard.mapNotNull { b ->
    if (b.entryId !in visibleIds) return@mapNotNull null
    val e = entries[b.entryId] ?: return@mapNotNull null
    DrawNode(e, Offset(b.x, b.y), snowRadius(e, ui), Color(BoardGraph.color(c, e, mode)), pinned = true, images[e.id])
}

/** Acomoda una lista de fichas en cuadrícula limpia para "Traer todas" en la vista Manual. */
fun manualGridPositions(ids: List<String>, ui: Float): List<BoardNode> {
    if (ids.isEmpty()) return emptyList()
    val cols = ceil(sqrt(ids.size.toDouble())).toInt().coerceAtLeast(1)
    val rows = ceil(ids.size.toDouble() / cols).toInt().coerceAtLeast(1)
    val gapX = 230f * ui
    val gapY = 200f * ui
    return ids.mapIndexed { idx, id ->
        val col = idx % cols
        val row = idx / cols
        val x = (col - (cols - 1) / 2f) * gapX
        val y = (row - (rows - 1) / 2f) * gapY
        BoardNode(id, x, y, pinned = true)
    }
}

/** Panel lateral de la vista Manual para colocar fichas en el lienzo (al estilo StoryCamp). */
@Composable
fun ManualUnplacedPanel(
    unplaced: List<Entry>,
    onPlaceOne: (Entry) -> Unit,
    onPlaceAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Yg.c
    var open by remember { mutableStateOf(true) }
    if (!open) {
        Row(
            modifier.clip(YShape).background(colors.surface).border(1.dp, colors.line, YShape)
                .clickable { open = true }.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            YIcon(Icons.Outlined.ChevronRight, null, tint = colors.text, size = 16.dp)
            YText("Sin colocar (${unplaced.size})", style = Yg.type.small)
        }
        return
    }
    Column(
        modifier.width(230.dp).clip(YShape).background(colors.surface).border(1.dp, colors.line, YShape).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { open = false },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            YText("SIN COLOCAR (${unplaced.size})", style = Yg.type.small, color = colors.muted)
            YIcon(Icons.Outlined.ChevronLeft, "Ocultar lista", tint = colors.muted, size = 16.dp)
        }
        if (unplaced.isEmpty()) {
            YText("Todas las fichas visibles están en el lienzo.", style = Yg.type.small, color = colors.muted)
        } else {
            YButton("Traer todas", onPlaceAll, Modifier.fillMaxWidth())
            YDivider()
            Column(
                Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                unplaced.forEach { e ->
                    Row(
                        Modifier.fillMaxWidth().clip(YShape).background(colors.bg)
                            .clickable { onPlaceOne(e) }.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(Modifier.size(9.dp).clip(CircleShape).background(Yg.cat(e.category)))
                        YText(e.name, style = Yg.type.small, maxLines = 1, modifier = Modifier.weight(1f))
                        YIcon(Icons.Outlined.Add, "Colocar", tint = colors.muted, size = 15.dp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun BoardLegend(
    c: Campaign,
    skin: Skin,
    colorMode: ColorMode,
    filter: BoardFilter,
    showAllSnowRelations: Boolean,
    filtersOpen: Boolean,
    onToggleFilters: () -> Unit,
    onSkin: (Skin) -> Unit,
    onColorMode: (ColorMode) -> Unit,
    onFilter: (BoardFilter) -> Unit,
    onShowAllSnowRelations: (Boolean) -> Unit,
    onRelayout: () -> Unit,
    onCenter: () -> Unit,
    linkMode: Boolean,
    onToggleLink: () -> Unit,
    modifier: Modifier,
) {
    val colors = Yg.c
    Column(
        modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LinkModeButton(linkMode, onToggleLink)
            Row(
                Modifier.clip(YShape).background(colors.surface).border(1.dp, colors.line, YShape).padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Skin.entries.forEach { s ->
                    val active = s == skin
                    Box(
                        Modifier.clip(YShape).background(if (active) colors.accent else Color.Transparent)
                            .clickable { onSkin(s) }.padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        YText(s.label, style = Yg.type.label, color = if (active) colors.onAccent else colors.text, maxLines = 1)
                    }
                }
            }
            if (skin == Skin.CORK) YIconButton(
                Icons.Outlined.AutoFixHigh, "Reacomodar", onClick = onRelayout,
                modifier = Modifier.background(colors.surface, YShape),
            )
            YIconButton(
                Icons.Outlined.CenterFocusStrong, "Centrar", onClick = onCenter,
                modifier = Modifier.background(colors.surface, YShape),
            )
            YIconButton(
                Icons.Outlined.FilterAlt,
                if (filtersOpen) "Ocultar filtros y leyenda" else "Filtros y leyenda",
                onClick = onToggleFilters,
                modifier = Modifier.background(colors.surface, YShape)
                    .then(if (filtersOpen) Modifier.border(1.dp, colors.accent, YShape) else Modifier),
            )
        }
        if (filtersOpen) {
            var secFilters by remember { mutableStateOf(true) }
            var secColors by remember { mutableStateOf(false) }
            var secDisplay by remember { mutableStateOf(false) }
            Column(
                Modifier.width(300.dp).heightIn(max = 520.dp).clip(YShape).background(colors.surface)
                    .border(1.dp, colors.line, YShape).verticalScroll(rememberScrollState()).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterSectionHeader("Filtros", secFilters) { secFilters = !secFilters }
                if (secFilters) {
                    YTextField(filter.query, { onFilter(filter.copy(query = it)) }, Modifier.fillMaxWidth(), placeholder = "Buscar ficha o etiqueta…")
                    if (c.sessions.isNotEmpty()) {
                        val sessionOptions: List<Int?> = listOf(null) + c.sessions.sortedByDescending { it.number }.map { it.number }
                        YPicker(
                            "Sesión",
                            filter.sessionNumber?.let { "Sesión $it" } ?: "Todas las fichas",
                            sessionOptions,
                            { it?.let { n -> "Sesión $n" } ?: "Todas las fichas" },
                            { onFilter(filter.copy(sessionNumber = it)) },
                        )
                    }
                    Category.entries.filter { cat -> c.entries.any { it.category == cat } }.forEach { cat ->
                        val on = cat in filter.categories
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                onFilter(filter.copy(categories = if (on) filter.categories - cat else filter.categories + cat))
                            }.padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(Modifier.size(11.dp).clip(CircleShape).background(Yg.cat(cat).copy(alpha = if (on) 1f else 0.25f)))
                            YText(cat.plural, style = Yg.type.small, color = if (on) colors.text else colors.muted)
                        }
                    }
                    YCheckbox(filter.showSecrets, { onFilter(filter.copy(showSecrets = it)) }, "Mostrar secretos")
                    YCheckbox(filter.showArchived, { onFilter(filter.copy(showArchived = it)) }, "Mostrar archivadas")
                }
                YDivider()
                FilterSectionHeader("Grupos de color", secColors) { secColors = !secColors }
                if (secColors) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ColorMode.entries.forEach { m ->
                            val active = m == colorMode
                            YText(
                                m.label,
                                style = Yg.type.small,
                                color = if (active) colors.accent else colors.muted,
                                modifier = Modifier.clickable { onColorMode(m) },
                            )
                        }
                    }
                    if (colorMode == ColorMode.FACTION) {
                        val factions = c.entries.filter { it.category == Category.FACTION }
                        if (factions.isEmpty()) {
                            YText("No hay facciones creadas todavía.", style = Yg.type.small, color = colors.muted)
                        } else {
                            factions.forEach { f ->
                                Row(
                                    Modifier.padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(Modifier.size(11.dp).clip(CircleShape).background(Color(BoardGraph.color(c, f, ColorMode.FACTION))))
                                    YText(f.name, style = Yg.type.small)
                                }
                            }
                        }
                    } else {
                        YText("Usa el color configurado para cada categoría en Configuración.", style = Yg.type.small, color = colors.muted)
                    }
                }
                YDivider()
                FilterSectionHeader("Visualización", secDisplay) { secDisplay = !secDisplay }
                if (secDisplay) {
                    if (skin == Skin.SNOW) YCheckbox(showAllSnowRelations, onShowAllSnowRelations, "Ver todas las relaciones")
                    if (skin == Skin.CORK) YCheckbox(filter.showMembership, { onFilter(filter.copy(showMembership = it)) }, "Hilos de pertenencia")
                }
            }
        }
    }
}

@Composable
private fun FilterSectionHeader(title: String, open: Boolean, onToggle: () -> Unit) {
    val c = Yg.c
    Row(
        Modifier.fillMaxWidth().clip(YShape).clickable(onClick = onToggle).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        YText(title.uppercase(), style = Yg.type.small, color = c.text)
        YIcon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = c.muted, size = 16.dp)
    }
}

/** Ícono de enlace que se abre con animación al pasar el mouse ("Editar relaciones"); activo, se queda abierto con "Terminar". */
@Composable
private fun LinkModeButton(active: Boolean, onClick: () -> Unit) {
    val c = Yg.c
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val fg = if (active) c.onAccent else c.text
    val label = if (active) "Terminar" else "Editar relaciones"
    Row(
        Modifier.height(36.dp).clip(YShape).background(if (active) c.accent else if (hovered) c.line else c.surface)
            .border(1.dp, if (active) c.accent else c.line, YShape).hoverable(src)
            .clickable(src, null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        YIcon(Icons.Outlined.Link, null, tint = fg, size = 18.dp)
        AnimatedVisibility(hovered || active, enter = expandHorizontally() + fadeIn(), exit = shrinkHorizontally() + fadeOut()) {
            YText(label, style = Yg.type.label, color = fg, maxLines = 1, modifier = Modifier.padding(start = 6.dp))
        }
    }
}
