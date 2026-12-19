package app.odin.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Entry
import app.odin.core.LifeState
import app.odin.core.StoryRole
import app.odin.ui.kit.mentionDisplay
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTooltip
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat

@Composable
internal fun EntryHoverSeal(entry: Entry, campaign: Campaign, state: AppState, onClick: () -> Unit) {
    YTooltip(entry.name, preview = { EntryPreview(entry, campaign, state) }) {
        Seal(entry.name, Yg.cat(entry.category), onClick = onClick)
    }
}

@Composable
private fun EntryPreview(entry: Entry, campaign: Campaign, state: AppState) {
    val colors = Yg.c
    val categoryColor = Yg.cat(entry.category)
    val initialInk = Yg.inkOn(categoryColor)
    val path = entry.portraitPath?.let(state::filePath)
    val portrait: ImageBitmap? = remember(path) { path?.let { runCatching { state.platform.loadImage(it) }.getOrNull() } }
    Row(
        Modifier.widthIn(max = 340.dp).clip(YShape).background(colors.surface).border(1.dp, colors.line, YShape).padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top,
    ) {
        if (portrait != null) {
            Image(portrait, entry.name, Modifier.size(56.dp).clip(YShape), contentScale = ContentScale.Crop)
        } else {
            YText(entry.name.firstOrNull()?.uppercase() ?: "?", Modifier.size(56.dp).background(categoryColor, YShape).padding(14.dp), color = initialInk, style = Yg.type.heading)
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            YText(entry.name, style = Yg.type.heading, maxLines = 2)
            YText(entry.category.displaySingular(), style = Yg.type.small, color = colors.muted)
            entry.npc?.let { npc ->
                if (npc.role != StoryRole.NONE) YText("Papel: ${npc.role.label}", style = Yg.type.small)
                if (npc.life != LifeState.UNKNOWN) YText("Estado: ${npc.life.label}", style = Yg.type.small, color = if (npc.life == LifeState.DEAD) colors.danger else colors.text)
            }
            campaign.entries.firstOrNull { it.id == entry.factionId }?.let { YText("Facción: ${it.name}", style = Yg.type.small) }
            campaign.entries.firstOrNull { it.id == entry.placeId }?.let { YText("Lugar: ${it.name}", style = Yg.type.small) }
            entry.summary.lineSequence().take(3).joinToString("\n").takeIf { it.isNotBlank() }?.let {
                YText(mentionDisplay(it), style = Yg.type.small, color = colors.muted, maxLines = 3)
            }
        }
    }
}
