@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.runtime.Composable
import app.odin.core.api.CampaignApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.RelationKind
import app.odin.core.RelationOps
import app.odin.core.nowMillis
import app.odin.core.relationSuggestions
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YCheckbox
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YDivider
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YLevelDiamonds
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YRelationSeal
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg

/**
 * Ventana de relación al estilo StoryCamp: 1) Tipo (Escalera y Otras) y si es mutua, 2) Subtipo con sugerencias,
 * 3) Intensidad en 5 rombos, 4) Opcionales plegados (nota y Secreto).
 */
@Composable
fun RelationDialog(state: AppState, c: Campaign, draft: RelationDraft) {
    val initialExisting = remember(draft) {
        c.relations.firstOrNull { it.id == draft.editId }
            ?: if (draft.sourceId != null && draft.targetId != null && draft.sourceId != draft.targetId) {
                RelationOps.find(c, draft.sourceId, draft.targetId, mutual = false)
            } else {
                null
            }
    }
    val colors = Yg.c
    val sorted = remember(c.entries) { c.entries.filter { !it.archived }.sortedBy { it.name.lowercase() } }

    var activeEditId by remember(draft) { mutableStateOf(initialExisting?.id) }
    var sourceId by remember(draft) { mutableStateOf(initialExisting?.sourceId ?: draft.sourceId) }
    var targetId by remember(draft) { mutableStateOf(initialExisting?.targetId ?: draft.targetId) }
    var kind by remember(draft) { mutableStateOf(initialExisting?.kind) }
    var label by remember(draft) { mutableStateOf(initialExisting?.label ?: "") }
    var level by remember(draft) { mutableStateOf(initialExisting?.level ?: 1) }
    var mutual by remember(draft) { mutableStateOf(initialExisting?.mutual ?: false) }
    var note by remember(draft) { mutableStateOf(initialExisting?.note ?: "") }
    var secret by remember(draft) { mutableStateOf(initialExisting?.secret ?: false) }
    var showOptional by remember(draft) {
        mutableStateOf(initialExisting != null && (initialExisting.note.isNotBlank() || initialExisting.secret))
    }
    var confirmDelete by remember(draft) { mutableStateOf(false) }

    fun syncSlot(nextSource: String?, nextTarget: String?, nextMutual: Boolean) {
        sourceId = nextSource
        targetId = nextTarget
        mutual = nextMutual
        confirmDelete = false
        val found = if (nextSource != null && nextTarget != null && nextSource != nextTarget) {
            RelationOps.find(c, nextSource, nextTarget, nextMutual)
        } else {
            null
        }
        if (found != null) {
            activeEditId = found.id
            kind = found.kind
            label = found.label
            level = found.level
            note = found.note
            secret = found.secret
            if (found.note.isNotBlank() || found.secret) showOptional = true
        } else if (activeEditId != null) {
            // Lugar vacío: es una relación nueva. La que estaba abierta se queda como estaba (StoryCamp guarda la
            // mutua y cada flecha aparte; antes se movía y nunca se llegaba a tener las tres).
            activeEditId = null
            kind = null
            label = ""
            level = 1
            note = ""
            secret = false
            showOptional = false
        }
    }

    fun entryName(id: String?) = c.entries.firstOrNull { it.id == id }?.name ?: "Elegir…"
    val canSave = sourceId != null && targetId != null && sourceId != targetId && kind != null
    val arrow = if (mutual) "↔" else "→"

    YDialog(
        title = if (activeEditId == null) "Nueva relación" else "Editar relación",
        onDismiss = { state.relationDraft = null },
        actions = {
            if (activeEditId != null && !confirmDelete) {
                YButton("Eliminar esta", onClick = { confirmDelete = true }, kind = YButtonKind.DANGER)
            }
            YButton("Cancelar", onClick = { state.relationDraft = null })
            YButton(
                "Guardar relación",
                onClick = {
                    val s = sourceId ?: return@YButton
                    val t = targetId ?: return@YButton
                    state.saveRelationDraft(s, t, kind ?: return@YButton, label, level, mutual, note, secret, activeEditId)
                    state.relationDraft = null
                },
                kind = YButtonKind.FILLED,
                enabled = canSave,
            )
        },
    ) {
        YText(
            "${entryName(sourceId)} $arrow ${entryName(targetId)}",
            style = Yg.type.label,
            color = colors.text,
            modifier = Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape)
                .padding(horizontal = 10.dp, vertical = 7.dp),
        )

        if (confirmDelete && activeEditId != null) {
            Row(
                Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.danger, YShape).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                YText("¿Eliminar esta relación?", style = Yg.type.small, color = colors.danger, modifier = Modifier.weight(1f))
                YButton("Sí, eliminar", onClick = {
                    val idToDelete = activeEditId ?: return@YButton
                    state.api { c, now -> CampaignApi.deleteRelation(c, idToDelete, now) }
                    state.relationDraft = null
                }, kind = YButtonKind.DANGER)
                YButton("No", onClick = { confirmDelete = false })
            }
        }

        // Selección de fichas
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            YPicker("De", entryName(sourceId), sorted.map { it.id }, ::entryName, onPick = { syncSlot(it, targetId, mutual) })
            YPicker("A", entryName(targetId), sorted.map { it.id }, ::entryName, onPick = { syncSlot(sourceId, it, mutual) })
        }
        // Invertir: la misma relación, al revés (se guarda al dar Guardar). Si ya había una flecha de vuelta, se avisa.
        if (!mutual && sourceId != null && targetId != null) {
            val s = sourceId
            val t = targetId
            YButton("Invertir sentido", onClick = { sourceId = t; targetId = s; confirmDelete = false })
            val back = if (s != null && t != null) RelationOps.find(c, s, t, false) else null
            if (back != null && back.id != activeEditId) {
                YText(
                    "Ya hay una flecha de ${entryName(s)} a ${entryName(t)}; al guardar, esta la reemplaza.",
                    style = Yg.type.small,
                    color = colors.danger,
                )
            }
        }

        // Paso 1: Tipo
        YText("1. TIPO DE RELACIÓN", style = Yg.type.small, color = colors.muted)
        KindGroup("Escalera", RelationKind.entries.filter { it.ladder }, kind) { kind = it }
        KindGroup("Otras", RelationKind.entries.filter { !it.ladder }, kind) { kind = it }
        YCheckbox(mutual, { syncSlot(sourceId, targetId, it) }, "Relación mutua (sin flecha)")
        YText(
            if (mutual) "Los dos sienten lo mismo. Se dibuja con una línea sólida."
            else "Solo lo que ${entryName(sourceId)} siente por ${entryName(targetId)}. Para lo que siente ${entryName(targetId)}, únelos otra vez empezando por ${entryName(targetId)}. Entre los dos caben una mutua y una flecha de cada lado.",
            style = Yg.type.small,
            color = colors.muted,
        )

        // Paso 2: Etiqueta y sugerencias
        val activeKind = kind
        if (activeKind != null) {
            YDivider()
            YText("2. SUBTIPO (OPCIONAL)", style = Yg.type.small, color = colors.muted)
            val suggestions = relationSuggestions[activeKind].orEmpty()
            if (suggestions.isNotEmpty()) {
                FlowRow {
                    suggestions.forEach { sug ->
                        Seal(sug, Color(activeKind.color), selected = label.equals(sug, ignoreCase = true)) { label = sug }
                    }
                }
            }
            YTextField(
                label,
                { label = it },
                Modifier.fillMaxWidth(),
                placeholder = "p. ej. Amor no correspondido, Hermanos, Rival…",
            )

            // Paso 3: Nivel
            YDivider()
            YText("3. INTENSIDAD ($level DE 5)", style = Yg.type.small, color = colors.muted)
            YLevelDiamonds(
                level = level,
                color = Color(activeKind.color),
                onSelect = { level = it },
                diamondSize = 22.dp,
            )
        }

        // Paso 4: Opcionales plegados
        YDivider()
        Row(
            Modifier.fillMaxWidth().clip(YShape).clickable { showOptional = !showOptional }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            YIcon(if (showOptional) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = colors.muted, size = 18.dp)
            YText("4. OPCIONALES (NOTA Y SECRETO)", style = Yg.type.small, color = colors.muted)
        }
        if (showOptional) {
            Column(
                Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                YTextField(note, { note = it }, Modifier.fillMaxWidth(), label = "Nota", placeholder = "Detalle opcional…", singleLine = false)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    YCheckbox(secret, { secret = it }, "Secreto: los jugadores aún no lo saben")
                }
            }
        }
    }
}

@Composable
private fun KindGroup(title: String, kinds: List<RelationKind>, selected: RelationKind?, onPick: (RelationKind) -> Unit) {
    val colors = Yg.c
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        YText(title, style = Yg.type.small, color = colors.muted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            kinds.forEach { k ->
                val active = k == selected
                val c = Color(k.color)
                Row(
                    Modifier.widthIn(min = 148.dp).clip(YShape)
                        .background(if (active) c.copy(alpha = 0.16f) else colors.bg)
                        .border(if (active) 2.dp else 1.dp, if (active) c else colors.line, YShape)
                        .clickable { onPick(k) }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    YRelationSeal(k, level = 0, size = 28.dp)
                    YText(k.label, style = Yg.type.label, color = colors.text, maxLines = 1)
                }
            }
        }
    }
}
