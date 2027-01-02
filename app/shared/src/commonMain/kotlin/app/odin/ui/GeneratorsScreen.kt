@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Save
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.CampaignGenerators
import app.odin.core.CampaignOps
import app.odin.core.GenField
import app.odin.core.GenState
import app.odin.core.GeneratorKind
import app.odin.core.nowMillis
import app.odin.ui.kit.YButton
import app.odin.ui.tools.MakerPanel
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDivider
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg

/**
 * Pestaña de Generadores (diseño 6.8): NPC, tabernas y tiendas, lugares, botín, encuentros, rumores y ganchos.
 * Cada campo tiene chincheta (fijar) y dado (volver a tirar solo ese campo), y el resultado se guarda como ficha.
 */
@Composable
fun GeneratorsScreen(state: AppState, c: Campaign) {
    val colors = Yg.c
    var activeKind by remember(state.requestedGeneratorKind) {
        mutableStateOf(state.requestedGeneratorKind ?: GeneratorKind.TAVERN_SHOP)
    }
    var tables by remember { mutableStateOf(false) }
    var maker by remember { mutableStateOf<app.odin.ui.tools.Maker?>(null) }
    val drafts = remember {
        mutableStateMapOf<GeneratorKind, GenState>().apply {
            GeneratorKind.entries.forEach { put(it, CampaignGenerators.initial(it)) }
        }
    }
    val current = drafts[activeKind] ?: CampaignGenerators.initial(activeKind).also { drafts[activeKind] = it }
    val fields = remember(activeKind) { CampaignGenerators.fields(activeKind) }

    Column(
        Modifier.fillMaxSize().clip(YShape).background(colors.surface).border(1.dp, colors.line, YShape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Selector de tipo de generador
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!state.tableView) Chip("Mis tablas", tables) { tables = true; maker = null }
            GeneratorKind.entries.forEach { kind -> Chip(kind.label, !tables && maker == null && kind == activeKind) { activeKind = kind; tables = false; maker = null } }
            app.odin.ui.tools.Maker.entries.forEach { m -> Chip(m.label, maker == m) { maker = m; tables = false } }
        }
        if (tables) return@Column app.odin.ui.tools.TablesPanel(state, c)
        maker?.let { m -> MakerPanel(state, c, m); return@Column }

        // Encabezado y acciones principales
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f, fill = false)) {
                YText(activeKind.label.uppercase(), style = Yg.type.title)
                YText(activeKind.description, style = Yg.type.small, color = colors.muted)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (current.pinned.isNotEmpty()) {
                    YButton("Soltar chinchetas (${current.pinned.size})", onClick = {
                        drafts[activeKind] = current.copy(pinned = emptySet())
                    })
                }
                YButton(
                    "Tirar todo",
                    onClick = { drafts[activeKind] = CampaignGenerators.roll(current, overwrite = true) },
                    icon = Icons.Outlined.Casino,
                )
                val saveLabel = if (activeKind == GeneratorKind.TAVERN_SHOP) "Guardar como tienda" else "Guardar como ${activeKind.targetCategory.singular}"
                YButton(
                    saveLabel,
                    onClick = {
                        val now = nowMillis()
                        val entry = CampaignGenerators.toEntry(current, now)
                        state.upsert(entry)
                        state.openEntryId = entry.id
                        val kindText = if (activeKind == GeneratorKind.TAVERN_SHOP) "tienda (con ${entry.inventory.items.size} objetos)" else entry.category.singular
                        state.notify("\"${entry.name}\" guardado como $kindText")
                    },
                    icon = Icons.Outlined.Save,
                    kind = YButtonKind.FILLED,
                )
            }
        }

        YDivider()

        // Campos con chincheta y dado individual
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            fields.forEach { field ->
                GeneratorFieldRow(
                    field = field,
                    value = current.values[field.key].orEmpty(),
                    pinned = field.key in current.pinned,
                    onValue = { drafts[activeKind] = CampaignGenerators.setValue(current, field.key, it) },
                    onTogglePin = { drafts[activeKind] = CampaignGenerators.togglePin(current, field.key) },
                    onRollOne = {
                        drafts[activeKind] = CampaignGenerators.roll(current, overwrite = true, only = field.key)
                    },
                )
            }
            YText(
                "La chincheta fija un campo para que \"Tirar todo\" no lo cambie. Puedes editar cualquier texto antes de guardarlo como ficha.",
                style = Yg.type.small,
                color = colors.muted,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
internal fun Chip(label: String, active: Boolean, onClick: () -> Unit) {
    val colors = Yg.c
    Row(
        Modifier.clip(YShape).background(if (active) colors.accent else colors.bg).border(1.dp, if (active) colors.accent else colors.line, YShape)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
    ) { YText(label, style = Yg.type.label, color = if (active) colors.onAccent else colors.text, maxLines = 1) }
}

@Composable
private fun GeneratorFieldRow(
    field: GenField,
    value: String,
    pinned: Boolean,
    onValue: (String) -> Unit,
    onTogglePin: () -> Unit,
    onRollOne: () -> Unit,
) {
    val colors = Yg.c
    Row(
        Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, if (pinned) colors.accent else colors.line, YShape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        YTextField(
            value = value,
            onChange = onValue,
            modifier = Modifier.weight(1f),
            label = field.label,
            singleLine = !field.multiline,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            YIconButton(
                icon = Icons.Outlined.PushPin,
                description = if (pinned) "Quitar chincheta de ${field.label}" else "Fijar ${field.label}",
                onClick = onTogglePin,
                modifier = if (pinned) Modifier.background(colors.accent.copy(alpha = 0.2f), YShape).border(1.dp, colors.accent, YShape) else Modifier,
            )
            Spacer(Modifier.width(2.dp))
            YIconButton(
                icon = Icons.Outlined.Casino,
                description = "Volver a tirar ${field.label}",
                onClick = onRollOne,
            )
        }
    }
}
