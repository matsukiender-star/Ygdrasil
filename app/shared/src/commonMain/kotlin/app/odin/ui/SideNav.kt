package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.odin.ui.kit.YDivider
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTooltip
import app.odin.ui.kit.Yg

@Composable
internal fun SideNav(selected: Tab, collapsedByDefault: Boolean, onSelect: (Tab) -> Unit) {
    var expanded by remember(collapsedByDefault) { mutableStateOf(!collapsedByDefault) }
    val colors = Yg.c
    val width = if (expanded) 208.dp else 56.dp
    Column(
        Modifier.width(width).fillMaxHeight().clip(YShape)
            .background(colors.surface).border(1.dp, colors.line, YShape)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SideNavItem(
            label = if (expanded) "Plegar navegación" else "Expandir navegación",
            icon = if (expanded) Icons.Outlined.ChevronLeft else Icons.Outlined.ChevronRight,
            selected = false,
            expanded = expanded,
            onClick = { expanded = !expanded },
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val primary = listOf(
                Tab.BOARD,
                Tab.PLAYERS,
                Tab.NPCS,
                Tab.PLACES,
                Tab.BESTIARY,
                Tab.ENTRIES,
                Tab.GENERATORS,
            )
            primary.forEach { tab ->
                SideNavItem(tab.label, tabIcons.getValue(tab), tab == selected, expanded) { onSelect(tab) }
            }
            Spacer(Modifier.padding(vertical = 2.dp))
            YDivider()
            listOf(Tab.TIME, Tab.LIBRARY).forEach { tab ->
                SideNavItem(tab.label, tabIcons.getValue(tab), tab == selected, expanded) { onSelect(tab) }
            }
        }
    }
}

@Composable
private fun SideNavItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, expanded: Boolean, onClick: () -> Unit) {
    val colors = Yg.c
    val shape = RoundedCornerShape(4.dp)
    YTooltip(label) {
        Row(
            Modifier.fillMaxWidth().size(40.dp).clip(shape)
                .background(if (selected) colors.accent else colors.surface)
                .border(1.dp, if (selected) colors.accent else colors.line, shape)
                .clickable(role = Role.Tab, onClick = onClick)
                .semantics { contentDescription = label }
                .padding(horizontal = if (expanded) 10.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (expanded) Arrangement.spacedBy(10.dp) else Arrangement.Center,
        ) {
            YIcon(icon, null, tint = if (selected) colors.onAccent else colors.text, size = 20.dp)
            if (expanded) YText(label, color = if (selected) colors.onAccent else colors.text, maxLines = 1)
        }
    }
}
