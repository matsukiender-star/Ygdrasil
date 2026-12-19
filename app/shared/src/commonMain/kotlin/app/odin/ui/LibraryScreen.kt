@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.CampaignOps
import app.odin.core.LibraryItem
import app.odin.core.LibraryKind
import app.odin.core.newId
import app.odin.core.nowMillis
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YTagField
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat

private fun libraryIcon(kind: LibraryKind): ImageVector = when (kind) {
    LibraryKind.PDF -> Icons.Outlined.PictureAsPdf
    LibraryKind.BOOK -> Icons.AutoMirrored.Outlined.MenuBook
    LibraryKind.LINK -> Icons.Outlined.Link
    LibraryKind.FILE -> Icons.AutoMirrored.Outlined.InsertDriveFile
}

/** Biblioteca: PDFs, libros y enlaces de referencia, enlazados a fichas. Se abren con el programa del sistema. */
@Composable
fun LibraryScreen(state: AppState, c: Campaign) {
    var query by remember { mutableStateOf("") }
    var kindFilter by remember { mutableStateOf<LibraryKind?>(null) }
    var link by remember { mutableStateOf("") }
    val allTags = remember(c.library) { c.library.flatMap { it.tags }.distinct().sorted() }
    val list = c.library.filter { l ->
        (kindFilter == null || l.kind == kindFilter) &&
            (query.isBlank() ||
                l.title.contains(query, true) ||
                l.note.contains(query, true) ||
                l.location.contains(query, true) ||
                l.tags.any { it.contains(query, true) })
    }
    fun save(l: LibraryItem) = state.update("lib:${l.id}") { CampaignOps.upsertLibrary(it, l, nowMillis()) }
    val colors = Yg.c

    Column(
        Modifier.fillMaxSize().clip(YShape).background(colors.surface).border(1.dp, colors.line, YShape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            YText("BIBLIOTECA (${list.size})", style = Yg.type.title)
            YTextField(query, { query = it }, Modifier.width(240.dp), placeholder = "Buscar por título, nota o etiqueta…")
            YButton("Archivo o PDF", onClick = { state.addLibraryFile() }, kind = YButtonKind.FILLED, icon = Icons.Outlined.Add)
            YTextField(link, { link = it }, Modifier.width(260.dp), placeholder = "https://… (enlace de referencia)")
            YButton("Enlace", onClick = {
                val url = link.trim()
                if (!url.startsWith("http://") && !url.startsWith("https://")) {
                    state.notify("El enlace debe empezar con http:// o https://")
                    return@YButton
                }
                save(LibraryItem(newId("lib"), LibraryKind.LINK, url.removePrefix("https://").removePrefix("http://").take(60), url))
                link = ""
            }, icon = Icons.Outlined.Link)
        }
        // Filtro por tipo de recurso
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Seal("Todos (${c.library.size})", colors.accent, selected = kindFilter == null) { kindFilter = null }
            LibraryKind.entries.forEach { k ->
                val count = c.library.count { it.kind == k }
                if (count > 0 || kindFilter == k) {
                    Seal("${k.label} ($count)", colors.accent, selected = kindFilter == k) {
                        kindFilter = if (kindFilter == k) null else k
                    }
                }
            }
        }
        if (list.isEmpty()) {
            YText(
                if (c.library.isEmpty()) "Guarda aquí manuales, PDFs de aventuras, mapas y enlaces. Luego enlázalos a las fichas donde los necesites."
                else "Ningún recurso coincide con el filtro actual.",
                color = colors.muted,
            )
        }
        LazyVerticalGrid(
            GridCells.Adaptive(340.dp),
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(list, key = { it.id }) { l ->
                Column(
                    Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.clip(YShape).background(colors.accent).padding(horizontal = 7.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            YIcon(libraryIcon(l.kind), null, tint = colors.onAccent, size = 14.dp)
                            YText(l.kind.label.uppercase(), style = Yg.type.small, color = colors.onAccent)
                        }
                        YTextField(l.title, { save(l.copy(title = it)) }, Modifier.weight(1f))
                    }
                    YText(l.location, style = Yg.type.small, color = colors.muted, maxLines = 1)
                    YTagField(
                        tags = l.tags,
                        onAdd = { added -> save(l.copy(tags = (l.tags + added).distinct())) },
                        onRemove = { tag -> save(l.copy(tags = l.tags - tag)) },
                        suggest = { q -> allTags.filter { it.contains(q, true) && it !in l.tags }.take(6) },
                        placeholder = "Etiqueta…",
                    )
                    YTextField(l.note, { save(l.copy(note = it)) }, placeholder = "Nota: página, capítulo, para qué sirve…", singleLine = false)
                    YPicker("Enlazar ficha", "Elegir…", c.entries.sortedBy { it.name }, { it.name }, onPick = { e -> save(l.copy(entryIds = (l.entryIds + e.id).distinct())) })
                    if (l.entryIds.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            l.entryIds.forEach { id ->
                                c.entries.firstOrNull { it.id == id }?.let { e ->
                                    val cCat = Yg.cat(e.category)
                                    Row(
                                        Modifier.clip(YShape).background(colors.surface).border(1.dp, cCat, YShape)
                                            .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        YText(
                                            e.name,
                                            style = Yg.type.small,
                                            modifier = Modifier.clickable { state.openEntryId = e.id },
                                        )
                                        YIcon(
                                            Icons.Outlined.Close,
                                            "Desenlazar ${e.name}",
                                            tint = colors.muted,
                                            size = 14.dp,
                                            modifier = Modifier.clickable { save(l.copy(entryIds = l.entryIds - id)) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    var confirmRemove by remember(l.id) { mutableStateOf(false) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        YButton(
                            "Abrir",
                            onClick = {
                                val resolved = state.filePath(l.location)
                                if (!state.platform.open(resolved)) state.notify("No se pudo abrir: ${l.location}")
                            },
                            icon = Icons.AutoMirrored.Outlined.OpenInNew,
                        )
                        if (l.kind == LibraryKind.PDF && state.platform.pdf() != null) {
                            YButton("Abrir en panel", { state.tab = Tab.NOTEBOOK; state.notebook.openPdf(l.id) })
                        }
                        YButton("Eliminar", { confirmRemove = true }, kind = YButtonKind.DANGER)
                        if (confirmRemove) ConfirmDeleteDialog(state, "Eliminar recurso", "\"${l.title}\"", {
                            state.update { it.copy(library = it.library.filter { x -> x.id != l.id }) }
                        }, { confirmRemove = false })
                    }
                }
            }
        }
    }
}
