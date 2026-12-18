@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.TableRows
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.odin.core.BestiarySort
import app.odin.core.Campaign
import app.odin.core.CampaignOps
import app.odin.core.Category
import app.odin.core.CreatureTextParser
import app.odin.core.Entry
import app.odin.core.NpcProfile
import app.odin.core.SrdCreatures
import app.odin.core.filterAndSortBestiary
import app.odin.core.newId
import app.odin.core.nowMillis
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YCheckbox
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YMenu
import app.odin.ui.kit.YMenuItem
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat

/** Pestaña Bestiario (6.9): criaturas de la campaña con filtros por VD, tipo y fuente, más SRD y texto pegado. */
@Composable
fun BestiaryScreen(state: AppState, c: Campaign) {
    var query by remember { mutableStateOf("") }
    var crFilter by remember { mutableStateOf<String?>(null) }
    var typeFilter by remember { mutableStateOf<String?>(null) }
    var sourceFilter by remember { mutableStateOf<String?>(null) }
    var sort by remember { mutableStateOf(BestiarySort.NAME) }
    var table by remember { mutableStateOf(false) }
    var showArchived by remember { mutableStateOf(false) }
    var srdOpen by remember { mutableStateOf(false) }
    var pasteOpen by remember { mutableStateOf(false) }

    val allCreatures = c.entries.filter { it.category == Category.CREATURE && (showArchived || !it.archived) }
    val availableCrs = allCreatures.map { SrdCreatures.effectiveCr(it) }
        .filter { it.isNotBlank() }.distinct().sortedBy { SrdCreatures.crToNumeric(it) }
    val availableTypes = allCreatures.map { SrdCreatures.effectiveType(it) }
        .filter { it.isNotBlank() }.distinct().sortedBy { it.lowercase() }
    val list = filterAndSortBestiary(allCreatures, query, crFilter, typeFilter, sourceFilter, sort)
    val colors = Yg.c
    val crLabel = termShort("cr")

    Column(
        Modifier.fillMaxSize().clip(YShape).background(colors.surface)
            .border(1.dp, colors.line, YShape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            YText("BESTIARIO", style = Yg.type.title, modifier = Modifier.align(Alignment.CenterVertically))
            YTextField(query, { query = it }, Modifier.width(240.dp), placeholder = "Filtrar por nombre, tipo o etiqueta…")
            YButton(
                Category.CREATURE.singular,
                onClick = { state.newEntry(Category.CREATURE) },
                kind = YButtonKind.FILLED,
                icon = Icons.Outlined.Add,
            )
            YButton("Del SRD", { srdOpen = true }, icon = Icons.Outlined.MenuBook)
            YButton("Pegar bloque", { pasteOpen = true }, icon = Icons.Outlined.ContentPaste)
            YPicker("Ordenar", sort.label, BestiarySort.entries, { it.label }, { sort = it })
            BestiaryViewToggle(table = table, onSelect = { table = it })
            YCheckbox(showArchived, { showArchived = it }, "Ver archivadas")
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            YPicker(crLabel, crFilter ?: "Todos", listOf(null) + availableCrs, { it ?: "Todos" }, { crFilter = it })
            YPicker("Tipo", typeFilter ?: "Todos", listOf(null) + availableTypes, { it ?: "Todos" }, { typeFilter = it })
            YPicker(
                "Fuente",
                sourceFilter ?: "Todas",
                listOf(null, SrdCreatures.SOURCE_SRD, SrdCreatures.SOURCE_CUSTOM),
                { it ?: "Todas" },
                { sourceFilter = it },
            )
        }
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val emptyMsg = if (allCreatures.isEmpty()) "No hay criaturas en el bestiario todavía." else "No hay criaturas que coincidan con el filtro."
                YText(emptyMsg, color = colors.muted)
            }
        } else if (table) {
            BestiaryTable(
                entries = list,
                state = state,
                modifier = Modifier.weight(1f),
                onOpen = { state.openEntryId = it.id },
                onVariant = { createVariant(state, it) },
            )
        } else {
            LazyVerticalGrid(
                GridCells.Adaptive(280.dp),
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(list, key = { it.id }) { entry ->
                    BestiaryCard(
                        entry = entry,
                        state = state,
                        selected = entry.id == state.openEntryId,
                        onOpen = { state.openEntryId = entry.id },
                        onVariant = { createVariant(state, entry) },
                    )
                }
            }
        }
    }

    if (srdOpen) SrdCreatureDialog(state) { srdOpen = false }
    if (pasteOpen) PasteCreatureDialog(state) { pasteOpen = false }
}

private fun addCreature(state: AppState, e: Entry) {
    state.update { CampaignOps.upsertEntry(it, e, nowMillis()) }
    state.openEntryId = e.id
    state.notify("Se agregó ${e.name} al bestiario")
}

private fun createVariant(state: AppState, entry: Entry) {
    val now = nowMillis()
    val variant = SrdCreatures.duplicateAsVariant(entry, now)
    state.update { CampaignOps.upsertEntry(it, variant, now) }
    state.openEntryId = variant.id
    state.notify("Se creó la variante ${variant.name}")
}

@Composable
private fun BestiaryCard(
    entry: Entry,
    state: AppState,
    selected: Boolean,
    onOpen: () -> Unit,
    onVariant: () -> Unit,
) {
    val colors = Yg.c
    val categoryColor = Yg.cat(Category.CREATURE)
    val initialsInk = Yg.inkOn(categoryColor)
    val resolved = entry.portraitPath?.let(state::filePath)
    val image: ImageBitmap? = remember(resolved) {
        resolved?.let { runCatching { state.platform.loadImage(it) }.getOrNull() }
    }
    var menuOpen by remember(entry.id) { mutableStateOf(false) }
    var confirmDelete by remember(entry.id) { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current

    val cr = SrdCreatures.effectiveCr(entry).ifBlank { "—" }
    val hp = entry.stats?.hitPoints?.toString() ?: "—"
    val ac = entry.stats?.armorClass?.toString() ?: "—"
    val size = SrdCreatures.effectiveSize(entry)
    val type = SrdCreatures.effectiveType(entry)
    val source = SrdCreatures.effectiveSource(entry)
    val typeSizeText = listOf(size, type).filter { it.isNotBlank() }.joinToString(" · ")

    Box(Modifier.pointerInput(entry.id) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                    menuOpen = true
                    event.changes.forEach { it.consume() }
                }
            }
        }
    }) {
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = 124.dp)
                .clip(YShape).background(colors.bg)
                .border(if (selected) 2.dp else 1.dp, if (selected) colors.accent else colors.line, YShape)
                .clickable(onClick = onOpen),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(5.dp).fillMaxHeight().background(categoryColor))
            Box(
                Modifier.padding(8.dp).width(88.dp).fillMaxHeight().clip(YShape).background(categoryColor),
                contentAlignment = Alignment.Center,
            ) {
                if (image != null) {
                    Image(image, entry.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    YText(entry.name.firstOrNull()?.uppercase() ?: "?", style = Yg.type.heading, color = initialsInk)
                }
            }
            Column(
                Modifier.weight(1f).padding(vertical = 8.dp, horizontal = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                YText(entry.name.uppercase(), style = Yg.type.heading, maxLines = 2)
                YText(
                    "${termShort("cr")} $cr · ${termShort("hp")} $hp · ${termShort("ac")} $ac",
                    style = Yg.type.small,
                    color = colors.text,
                    maxLines = 1,
                )
                if (typeSizeText.isNotBlank()) {
                    YText(typeSizeText, style = Yg.type.small, color = colors.muted, maxLines = 1)
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    YText(source, style = Yg.type.small, color = colors.muted, maxLines = 1)
                    YButton("Variante", onClick = onVariant, icon = Icons.Outlined.ContentCopy)
                }
                if (entry.isPrivate) YText("SECRETO", style = Yg.type.small, color = colors.danger, maxLines = 1)
            }
        }
        YMenu(menuOpen, { menuOpen = false }) {
            YMenuItem("Abrir", onClick = { menuOpen = false; onOpen() })
            YMenuItem("Crear variante", onClick = { menuOpen = false; onVariant() })
            YMenuItem(if (entry.archived) "Desarchivar" else "Archivar", onClick = {
                menuOpen = false
                toggleArchive(state, entry.id)
            })
            YMenuItem("Copiar nombre", onClick = {
                menuOpen = false
                clipboard.setText(AnnotatedString(entry.name))
            })
            YMenuItem("Eliminar", onClick = { menuOpen = false; confirmDelete = true })
        }
        if (confirmDelete) ConfirmDeleteDialog(
            state = state,
            title = "Eliminar criatura",
            what = entry.name,
            onConfirm = { confirmDelete = false; state.deleteEntry(entry.id) },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun BestiaryTable(
    entries: List<Entry>,
    state: AppState,
    modifier: Modifier = Modifier,
    onOpen: (Entry) -> Unit,
    onVariant: (Entry) -> Unit,
) {
    val colors = Yg.c
    val clipboard = LocalClipboardManager.current
    Column(modifier.border(1.dp, colors.line, YShape)) {
        Row(
            Modifier.fillMaxWidth().background(colors.bg).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            YText("Nombre", Modifier.weight(2f), style = Yg.type.small, color = colors.muted)
            YText(termShort("cr"), Modifier.weight(0.7f), style = Yg.type.small, color = colors.muted)
            YText(termShort("hp"), Modifier.weight(0.7f), style = Yg.type.small, color = colors.muted)
            YText("Tamaño", Modifier.weight(1f), style = Yg.type.small, color = colors.muted)
            YText("Tipo", Modifier.weight(1.3f), style = Yg.type.small, color = colors.muted)
            YText("Fuente", Modifier.weight(0.9f), style = Yg.type.small, color = colors.muted)
            YText("", Modifier.width(116.dp), style = Yg.type.small, color = colors.muted)
        }
        LazyColumn {
            items(entries, key = { it.id }) { entry ->
                var menuOpen by remember(entry.id) { mutableStateOf(false) }
                var confirmDelete by remember(entry.id) { mutableStateOf(false) }
                val selected = entry.id == state.openEntryId
                Box(Modifier.pointerInput(entry.id) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                                menuOpen = true
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                }) {
                    Row(
                        Modifier.fillMaxWidth()
                            .background(if (selected) colors.surface else colors.bg)
                            .border(if (selected) 1.dp else 0.dp, if (selected) colors.accent else Color.Transparent)
                            .clickable { onOpen(entry) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        YText(entry.name, Modifier.weight(2f), style = Yg.type.label, maxLines = 1)
                        YText(SrdCreatures.effectiveCr(entry).ifBlank { "—" }, Modifier.weight(0.7f), style = Yg.type.small, maxLines = 1)
                        YText(entry.stats?.hitPoints?.toString() ?: "—", Modifier.weight(0.7f), style = Yg.type.small, maxLines = 1)
                        YText(SrdCreatures.effectiveSize(entry).ifBlank { "—" }, Modifier.weight(1f), style = Yg.type.small, color = colors.muted, maxLines = 1)
                        YText(SrdCreatures.effectiveType(entry).ifBlank { "—" }, Modifier.weight(1.3f), style = Yg.type.small, color = colors.muted, maxLines = 1)
                        YText(SrdCreatures.effectiveSource(entry), Modifier.weight(0.9f), style = Yg.type.small, color = colors.muted, maxLines = 1)
                        Box(Modifier.width(116.dp), contentAlignment = Alignment.CenterEnd) {
                            YButton("Variante", onClick = { onVariant(entry) }, icon = Icons.Outlined.ContentCopy)
                        }
                    }
                    YMenu(menuOpen, { menuOpen = false }) {
                        YMenuItem("Abrir", onClick = { menuOpen = false; onOpen(entry) })
                        YMenuItem("Crear variante", onClick = { menuOpen = false; onVariant(entry) })
                        YMenuItem(if (entry.archived) "Desarchivar" else "Archivar", onClick = {
                            menuOpen = false
                            toggleArchive(state, entry.id)
                        })
                        YMenuItem("Copiar nombre", onClick = {
                            menuOpen = false
                            clipboard.setText(AnnotatedString(entry.name))
                        })
                        YMenuItem("Eliminar", onClick = { menuOpen = false; confirmDelete = true })
                    }
                    if (confirmDelete) ConfirmDeleteDialog(
                        state = state,
                        title = "Eliminar criatura",
                        what = entry.name,
                        onConfirm = { confirmDelete = false; state.deleteEntry(entry.id) },
                        onDismiss = { confirmDelete = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun BestiaryViewToggle(table: Boolean, onSelect: (Boolean) -> Unit) {
    val colors = Yg.c
    Row(
        Modifier.clip(YShape).border(1.dp, colors.line, YShape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BestiaryViewOption("Tabla", Icons.Outlined.TableRows, selected = table) { onSelect(true) }
        Box(Modifier.width(1.dp).height(34.dp).background(colors.line))
        BestiaryViewOption("Tarjetas", Icons.Outlined.GridView, selected = !table) { onSelect(false) }
    }
}

@Composable
private fun BestiaryViewOption(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val colors = Yg.c
    Row(
        Modifier.background(if (selected) colors.accent else Color.Transparent)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        YIcon(icon, null, tint = if (selected) colors.onAccent else colors.text, size = 18.dp)
        YText(label, style = Yg.type.label, color = if (selected) colors.onAccent else colors.text, maxLines = 1)
    }
}

@Composable
private fun SrdCreatureDialog(state: AppState, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val colors = Yg.c
    YDialog(title = "Criaturas del SRD", onDismiss = onDismiss, actions = { YButton("Cerrar", onClick = onDismiss) }) {
        YTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = "Buscar: lobo, no muerto, gigante…")
        Column(Modifier.fillMaxWidth().height(380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SrdCreatures.search(query).forEach { cr ->
                Row(
                    Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape).padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        YText(cr.name, style = Yg.type.label, color = colors.text)
                        YText("${cr.type} · ${termShort("cr")} ${cr.cr} · ${termShort("ac")} ${cr.stats.armorClass} · ${termShort("hp")} ${cr.stats.hitPoints}", style = Yg.type.small, color = colors.muted)
                    }
                    YButton("Agregar", { addCreature(state, cr.toEntry(nowMillis())) }, icon = Icons.Outlined.Add)
                }
            }
        }
        YText("Contenido del SRD 5.1 de Wizards of the Coast (CC-BY-4.0).", style = Yg.type.small, color = colors.muted)
    }
}

@Composable
private fun PasteCreatureDialog(state: AppState, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val parsed = remember(text) { if (text.isBlank()) null else runCatching { CreatureTextParser.parse(text) }.getOrNull() }
    val colors = Yg.c
    val abilityNames = listOf(termShort("str"), termShort("dex"), termShort("con"), termShort("int"), termShort("wis"), termShort("cha")).joinToString(" ")
    YDialog(
        title = "Pegar el bloque de una criatura",
        onDismiss = onDismiss,
        actions = {
            YButton("Cancelar", onClick = onDismiss)
            YButton("Crear criatura", {
                val p = parsed ?: return@YButton
                addCreature(state, Entry(newId("e"), Category.CREATURE, p.name, summary = p.type, stats = p.stats, npc = NpcProfile(), updatedAt = nowMillis()))
                onDismiss()
            }, kind = YButtonKind.FILLED, enabled = parsed != null)
        },
    ) {
        YText(
            "Copia todo el bloque de la criatura (desde el nombre hasta las acciones) y pégalo aquí. La app lo separa por sus etiquetas: ${term("ac")}, ${term("hp")}, ${term("speed")}, $abilityNames…",
            style = Yg.type.small,
            color = colors.muted,
        )
        YTextField(text, { text = it }, Modifier.fillMaxWidth().height(220.dp), placeholder = "Goblin\nHumanoide pequeño…\nClase de armadura 15…", singleLine = false)
        parsed?.let { p ->
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                YText(p.name, style = Yg.type.label, color = colors.text)
                YText("${termShort("ac")} ${p.stats.armorClass} · ${termShort("hp")} ${p.stats.hitPoints} · ${p.stats.level.ifBlank { "sin ${termShort("cr")}" }} · ${p.stats.attacks.size} ataque(s)", style = Yg.type.small, color = colors.muted)
            }
            if (p.missing.isNotEmpty()) YText("No encontré: ${p.missing.joinToString(", ")}. Puedes llenarlo a mano después.", style = Yg.type.small, color = colors.danger)
        }
    }
}

/** Tirada libre: dados rápidos o una fórmula escrita. */
@Composable
fun DiceRollerDialog(state: AppState) {
    var formula by remember { mutableStateOf("1d20") }
    val close = { state.diceRollerOpen = false }
    YDialog(
        title = "Tirar dados",
        onDismiss = close,
        actions = {
            YButton("Cerrar", onClick = close)
            YButton("Tirar", { state.roll("Tirada" to formula); close() }, kind = YButtonKind.FILLED)
        },
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(4, 6, 8, 10, 12, 20, 100).forEach { s -> YButton("d$s", { state.roll("d$s" to "1d$s"); close() }) }
        }
        YTextField(formula, { formula = it }, Modifier.fillMaxWidth(), label = "Fórmula", placeholder = "8d6, 1d20+5, 2d8+1d6+3…")
        val last = state.rollLog.take(8)
        if (last.isNotEmpty()) {
            YText("ÚLTIMAS TIRADAS", style = Yg.type.small, color = Yg.c.muted)
            last.forEach { YText(it.describe(), style = Yg.type.small, color = Yg.c.text) }
        }
    }
}
