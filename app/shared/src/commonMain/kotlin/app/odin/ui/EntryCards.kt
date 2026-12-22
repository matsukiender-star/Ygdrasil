package app.odin.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.RemoveRedEye
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Whatshot
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.LifeState
import app.odin.core.StoryRole
import app.odin.core.classText
import app.odin.ui.kit.mentionDisplay
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat

/** Devuelve un ícono de línea propio para cada papel de la historia. */
internal fun roleIcon(role: StoryRole): ImageVector = when (role) {
    StoryRole.NONE -> Icons.Outlined.HelpOutline
    StoryRole.ALLY -> Icons.Outlined.Handshake
    StoryRole.ANTAGONIST -> Icons.Outlined.Whatshot
    StoryRole.MENTOR -> Icons.Outlined.School
    StoryRole.RIVAL -> Icons.Outlined.Flag
    StoryRole.HENCHMAN -> Icons.Outlined.Groups
    StoryRole.LOVE -> Icons.Outlined.FavoriteBorder
    StoryRole.NEUTRAL -> Icons.Outlined.RemoveRedEye
    StoryRole.PATRON -> Icons.Outlined.AccountBalance
}

@Composable
internal fun EntryCard(
    e: Entry,
    c: Campaign,
    state: AppState,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onContextMenu: (() -> Unit)? = null,
    onSelect: ((ctrl: Boolean, shift: Boolean) -> Unit)? = null,
) {
    val colors = Yg.c
    val categoryColor = Yg.run { cat(e.category) }
    val initialsInk = Yg.inkOn(categoryColor)
    val resolved = e.portraitPath?.let(state::filePath)
    val image: ImageBitmap? = remember(resolved) {
        resolved?.let { runCatching { state.platform.loadImage(it) }.getOrNull() }
    }
    var menuOpen by remember(e.id) { androidx.compose.runtime.mutableStateOf(false) }
    var confirmDelete by remember(e.id) { androidx.compose.runtime.mutableStateOf(false) }
    var ctrlDown by remember(e.id) { androidx.compose.runtime.mutableStateOf(false) }
    var shiftDown by remember(e.id) { androidx.compose.runtime.mutableStateOf(false) }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    Box(modifier.pointerInput(e.id, onContextMenu) {
        if (onContextMenu != null) awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                ctrlDown = event.keyboardModifiers.isCtrlPressed
                shiftDown = event.keyboardModifiers.isShiftPressed
                if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                    menuOpen = true
                    onContextMenu?.invoke()
                    event.changes.forEach { it.consume() }
                }
            }
        }
    }) {
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = 124.dp)
            .clip(YShape).background(colors.bg)
            .border(if (selected) 2.dp else 1.dp, if (selected) colors.accent else colors.line, YShape)
            .clickable { if (onSelect != null) onSelect(ctrlDown, shiftDown) else onClick() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(5.dp).fillMaxHeight().background(categoryColor))
        Box(
            // Cuadro fijo: un retrato viejo sin recortar (alto o ancho) no estira la tarjeta.
            Modifier.padding(8.dp).size(104.dp).clip(YShape).background(categoryColor),
            contentAlignment = Alignment.Center,
        ) {
            if (image != null) {
                Image(image, e.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                YText(e.name.firstOrNull()?.uppercase() ?: "?", style = Yg.type.heading, color = initialsInk)
            }
        }
        Column(
            Modifier.weight(1f).padding(vertical = 8.dp, horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            YText(e.name.uppercase(), style = Yg.type.heading, maxLines = 2)
            if (e.category == Category.PLAYER) {
                val subtitle = listOfNotNull(
                    e.player?.playerName?.takeIf { it.isNotBlank() }?.let { "Jugador: $it" },
                    e.player?.race?.takeIf { it.isNotBlank() },
                    e.player?.classText()?.takeIf { it.isNotBlank() }
                        ?: e.stats?.level?.takeIf { it.isNotBlank() },
                ).joinToString(" · ").ifBlank { e.category.displaySingular() }
                YText(subtitle, style = Yg.type.small, color = colors.muted, maxLines = 1)
                e.stats?.let { stats ->
                    YText(
                        "${termShort("hp")} ${stats.hitPoints} · ${termShort("ac")} ${stats.armorClass}",
                        style = Yg.type.small,
                        color = colors.text,
                        maxLines = 1,
                    )
                }
            } else {
                e.npc?.takeIf { it.role != StoryRole.NONE }?.let { npc ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        app.odin.ui.kit.YIcon(
                            roleIcon(npc.role), null, tint = colors.accent, size = 16.dp,
                        )
                        YText(npc.role.label, style = Yg.type.small)
                    }
                }
                // Estado, importancia y última sesión en la que salió, en un renglón.
                val status = listOfNotNull(
                    e.npc?.life?.takeIf { it != LifeState.UNKNOWN }?.label,
                    e.npc?.importance?.takeIf { it != app.odin.core.Importance.NONE }?.label,
                    app.odin.core.CampaignOps.lastSession(c, e.id)?.let { "Visto en la sesión ${it.number}" },
                ).joinToString(" · ")
                if (status.isNotBlank()) {
                    YText(
                        status,
                        style = Yg.type.small,
                        color = if (e.npc?.life == LifeState.DEAD) colors.danger else colors.muted,
                        maxLines = 1,
                    )
                }
                val subtitle = listOfNotNull(
                    c.entries.firstOrNull { it.id == e.factionId }?.name,
                    c.entries.firstOrNull { it.id == e.placeId }?.name,
                ).joinToString(" · ")
                if (subtitle.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        app.odin.ui.kit.YIcon(Icons.Outlined.Place, null, tint = colors.muted, size = 15.dp)
                        YText(subtitle, style = Yg.type.small, color = colors.muted, maxLines = 1)
                    }
                }
                e.npc?.fields?.get("occupation")?.takeIf { it.isNotBlank() }?.let { occupation ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        app.odin.ui.kit.YIcon(Icons.Outlined.WorkOutline, null, tint = colors.muted, size = 15.dp)
                        YText(occupation, style = Yg.type.small, color = colors.text, maxLines = 1)
                    }
                }
            }
            if (e.summary.isNotBlank()) YText(mentionDisplay(e.summary), style = Yg.type.small, maxLines = 2)
            if (e.isPrivate) YText("SECRETO", style = Yg.type.small, color = colors.danger, maxLines = 1)
        }
    }
    app.odin.ui.kit.YMenu(menuOpen, { menuOpen = false }) {
        app.odin.ui.kit.YMenuItem("Abrir", onClick = { menuOpen = false; onClick() })
        app.odin.ui.kit.YMenuItem(if (e.archived) "Desarchivar" else "Archivar", onClick = {
            menuOpen = false
            toggleArchive(state, e.id)
        })
        app.odin.ui.kit.YMenuItem("Duplicar", onClick = { menuOpen = false; duplicateEntry(state, e.id) })
        app.odin.ui.kit.YMenuItem("Copiar nombre", onClick = {
            menuOpen = false
            clipboard.setText(androidx.compose.ui.text.AnnotatedString(e.name))
        })
        app.odin.ui.kit.YMenuItem("Eliminar", onClick = { menuOpen = false; confirmDelete = true })
    }
    if (confirmDelete) app.odin.ui.kit.YDialog("Eliminar ficha", { confirmDelete = false }, actions = {
        app.odin.ui.kit.YButton("Eliminar", onClick = { confirmDelete = false; state.deleteEntry(e.id) }, kind = app.odin.ui.kit.YButtonKind.DANGER)
        app.odin.ui.kit.YButton("Cancelar", onClick = { confirmDelete = false })
    }) { YText("Se eliminará ${e.name}. Puedes deshacerlo con ${state.undoKey()}.") }
    }
}

@Composable
internal fun EntryTable(
    entries: List<Entry>,
    c: Campaign,
    state: AppState,
    selectedIds: Set<String>,
    modifier: Modifier = Modifier,
    onOpen: (Entry) -> Unit,
    onSelect: (Entry, Boolean, Boolean) -> Unit,
) {
    val colors = Yg.c
    Column(modifier.border(1.dp, colors.line, YShape)) {
        Row(Modifier.fillMaxWidth().background(colors.bg).padding(8.dp)) {
            listOf("Nombre", "Papel", "Estado", "Facción", "Lugar", "Resumen").forEach { heading ->
                YText(heading, Modifier.weight(1f), style = Yg.type.small)
            }
        }
        LazyColumn {
            items(entries, key = { it.id }) { entry ->
                var menuOpen by remember(entry.id) { androidx.compose.runtime.mutableStateOf(false) }
                var confirmDelete by remember(entry.id) { androidx.compose.runtime.mutableStateOf(false) }
                var ctrlDown by remember(entry.id) { androidx.compose.runtime.mutableStateOf(false) }
                var shiftDown by remember(entry.id) { androidx.compose.runtime.mutableStateOf(false) }
                val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                Box(Modifier.pointerInput(entry.id) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            ctrlDown = event.keyboardModifiers.isCtrlPressed
                            shiftDown = event.keyboardModifiers.isShiftPressed
                            if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                                menuOpen = true
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                }) {
                Row(
                        Modifier.fillMaxWidth()
                            .background(if (entry.id in selectedIds) colors.accent.copy(alpha = 0.16f) else Color.Transparent)
                            .clickable { onSelect(entry, ctrlDown, shiftDown) }
                        .border(0.5.dp, colors.line).padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf(
                        entry.name,
                        entry.npc?.role?.takeIf { it != StoryRole.NONE }?.label.orEmpty(),
                        entry.npc?.life?.takeIf { it != LifeState.UNKNOWN }?.label.orEmpty(),
                        c.entries.firstOrNull { it.id == entry.factionId }?.name.orEmpty(),
                        c.entries.firstOrNull { it.id == entry.placeId }?.name.orEmpty(),
                        mentionDisplay(entry.summary),
                    ).forEach { value ->
                        YText(value, Modifier.weight(1f), style = Yg.type.small, maxLines = 2)
                    }
                }
                app.odin.ui.kit.YMenu(menuOpen, { menuOpen = false }) {
                    app.odin.ui.kit.YMenuItem("Abrir", onClick = { menuOpen = false; onOpen(entry) })
                    app.odin.ui.kit.YMenuItem(if (entry.archived) "Desarchivar" else "Archivar", onClick = {
                        menuOpen = false
                        toggleArchive(state, entry.id)
                    })
                    app.odin.ui.kit.YMenuItem("Duplicar", onClick = { menuOpen = false; duplicateEntry(state, entry.id) })
                    app.odin.ui.kit.YMenuItem("Copiar nombre", onClick = { menuOpen = false; clipboard.setText(androidx.compose.ui.text.AnnotatedString(entry.name)) })
                    app.odin.ui.kit.YMenuItem("Eliminar", onClick = { menuOpen = false; confirmDelete = true })
                }
                if (confirmDelete) app.odin.ui.kit.YDialog("Eliminar ficha", { confirmDelete = false }, actions = {
                    app.odin.ui.kit.YButton("Eliminar", onClick = { confirmDelete = false; state.deleteEntry(entry.id) }, kind = app.odin.ui.kit.YButtonKind.DANGER)
                    app.odin.ui.kit.YButton("Cancelar", onClick = { confirmDelete = false })
                }) { YText("Se eliminará ${entry.name}. Puedes deshacerlo con ${state.undoKey()}.") }
                }
            }
        }
    }
}
