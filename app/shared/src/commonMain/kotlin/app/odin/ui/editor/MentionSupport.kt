package app.odin.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Entry
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat

/** Filtra fichas activas de la campaña por la consulta escrita después de `@`. */
internal fun filterMentionCandidates(campaign: Campaign, query: String): List<Entry> {
    val q = query.trim().lowercase()
    return campaign.entries
        .filter { !it.archived && (q.isEmpty() || it.name.lowercase().contains(q)) }
        .sortedBy { it.name.lowercase() }
        .take(8)
}

/** Lista desplegable de autocompletado `@` sin robar el foco del editor. */
@Composable
internal fun MentionSuggestions(
    campaign: Campaign,
    query: String,
    onPick: (Entry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Yg.c
    val items = filterMentionCandidates(campaign, query)
    if (items.isEmpty()) return
    Column(
        modifier
            .fillMaxWidth()
            .background(colors.surface, YShape)
            .border(1.dp, colors.line, YShape)
            .focusProperties { canFocus = false },
    ) {
        items.forEach { e ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .focusProperties { canFocus = false }
                    .clickable(role = Role.Button) { onPick(e) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.border(1.dp, Yg.cat(e.category), YShape).padding(horizontal = 6.dp, vertical = 2.dp)) {
                    YText("@${e.name}", style = Yg.type.small, color = colors.text)
                }
                YText(e.category.singular, style = Yg.type.small, color = colors.muted)
            }
        }
    }
}
