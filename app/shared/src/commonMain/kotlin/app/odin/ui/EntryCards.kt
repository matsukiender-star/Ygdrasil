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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.LifeState
import app.odin.core.StoryRole
import app.odin.core.classText
import app.odin.core.contrastRatio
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
) {
    val colors = Yg.c
    val categoryColor = Yg.run { cat(e.category) }
    val categoryArgb = categoryColor.toArgb().toLong() and 0xFFFFFFFFL
    val initialsInk = if (
        contrastRatio(0xFF000000, categoryArgb) >= contrastRatio(0xFFFFFFFF, categoryArgb)
    ) {
        Color(0xFF000000)
    } else {
        Color(0xFFFFFFFF)
    }
    val resolved = e.portraitPath?.let(state::filePath)
    val image: ImageBitmap? = remember(resolved) {
        resolved?.let { runCatching { state.platform.loadImage(it) }.getOrNull() }
    }
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = 108.dp)
            .clip(YShape).background(colors.bg)
            .border(if (selected) 2.dp else 1.dp, if (selected) colors.accent else colors.line, YShape)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(5.dp).fillMaxHeight().background(categoryColor))
        Box(
            Modifier.padding(9.dp).size(76.dp).clip(YShape).background(categoryColor),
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
                ).joinToString(" · ").ifBlank { e.category.singular }
                YText(subtitle, style = Yg.type.small, color = colors.muted, maxLines = 1)
                e.stats?.let { stats ->
                    YText(
                        "PG ${stats.hitPoints} · CA ${stats.armorClass}",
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
                e.npc?.takeIf { it.life != LifeState.UNKNOWN }?.let { npc ->
                    YText(
                        npc.life.label,
                        style = Yg.type.small,
                        color = if (npc.life == LifeState.DEAD) colors.danger else colors.muted,
                    )
                }
                val subtitle = listOfNotNull(
                    c.entries.firstOrNull { it.id == e.factionId }?.name,
                    c.entries.firstOrNull { it.id == e.placeId }?.name,
                ).joinToString(" · ")
                if (subtitle.isNotBlank()) {
                    YText(subtitle, style = Yg.type.small, color = colors.muted, maxLines = 1)
                }
            }
            val description = e.summary.ifBlank { e.npc?.fields?.get("occupation").orEmpty() }
            if (description.isNotBlank()) YText(description, style = Yg.type.small, maxLines = 2)
            if (e.isPrivate) YText("SECRETO", style = Yg.type.small, color = colors.danger, maxLines = 1)
        }
    }
}

@Composable
internal fun EntryTable(
    entries: List<Entry>,
    c: Campaign,
    modifier: Modifier = Modifier,
    onOpen: (Entry) -> Unit,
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
                Row(
                    Modifier.fillMaxWidth().clickable { onOpen(entry) }
                        .border(0.5.dp, colors.line).padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf(
                        entry.name,
                        entry.npc?.role?.takeIf { it != StoryRole.NONE }?.label.orEmpty(),
                        entry.npc?.life?.takeIf { it != LifeState.UNKNOWN }?.label.orEmpty(),
                        c.entries.firstOrNull { it.id == entry.factionId }?.name.orEmpty(),
                        c.entries.firstOrNull { it.id == entry.placeId }?.name.orEmpty(),
                        entry.summary,
                    ).forEach { value ->
                        YText(value, Modifier.weight(1f), style = Yg.type.small, maxLines = 2)
                    }
                }
            }
        }
    }
}
