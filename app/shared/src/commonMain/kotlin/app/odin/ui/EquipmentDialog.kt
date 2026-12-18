@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.InventoryItem
import app.odin.core.CampaignOps
import app.odin.core.InventoryOps
import app.odin.core.ItemBases
import app.odin.core.ItemProfile
import app.odin.core.ItemType
import app.odin.core.Rarity
import app.odin.core.SrdItems
import app.odin.core.newId
import app.odin.core.nowMillis
import app.odin.core.profile
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YCheckbox
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YTagField
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg

/** Ventana para añadir o editar un objeto del equipo, con buscador de objeto base (SRD + campaña). */
@Composable
internal fun EquipmentDialog(
    state: AppState,
    c: Campaign,
    ownerId: String,
    editing: InventoryItem?,
    onDismiss: () -> Unit,
) {
    val bases = remember(c.entries) { ItemBases.forCampaign(c, SrdItems.all) }
    val initialProfile = editing?.profile(c) ?: ItemProfile()
    var baseName by remember(editing?.id) { mutableStateOf(editing?.baseName.orEmpty()) }
    var name by remember(editing?.id) { mutableStateOf(editing?.name.orEmpty()) }
    var quantity by remember(editing?.id) { mutableStateOf(editing?.quantity ?: 1) }
    var note by remember(editing?.id) { mutableStateOf(editing?.note.orEmpty()) }
    var equipped by remember(editing?.id) { mutableStateOf(editing?.equipped ?: false) }
    var profile by remember(editing?.id) { mutableStateOf(initialProfile) }
    val allTags = remember(c.entries, bases) {
        (bases.flatMap { it.second.tags } + c.entries.flatMap { it.inventory.items.flatMap { i -> i.profile?.tags.orEmpty() } })
            .distinctBy { it.lowercase() }.sortedBy { it.lowercase() }
    }

    YDialog(
        title = if (editing == null) "Añadir objeto" else "Editar objeto",
        onDismiss = onDismiss,
        actions = {
            YButton("Cancelar", onClick = onDismiss)
            YButton(
                if (editing == null) "Añadir" else "Guardar",
                onClick = {
                    val finalName = name.trim().ifBlank { baseName.ifBlank { "Objeto sin nombre" } }
                    state.update { camp ->
                        if (editing == null) {
                            InventoryOps.addItem(
                                camp,
                                ownerId,
                                InventoryItem(
                                    id = newId("inv"),
                                    name = finalName,
                                    quantity = quantity.coerceIn(1, 9999),
                                    note = note.trim(),
                                    equipped = equipped,
                                    profile = profile,
                                    baseName = baseName,
                                ),
                                nowMillis(),
                            )
                        } else {
                            val linkedId = editing.itemEntryId
                            val updated = InventoryOps.updateItem(
                                camp,
                                ownerId,
                                editing.copy(
                                    name = finalName,
                                    quantity = quantity.coerceIn(0, 9999),
                                    note = note.trim(),
                                    equipped = equipped,
                                    // Enlazado: el detalle vive en la ficha de Objeto, que es lo que se enseña.
                                    profile = if (linkedId == null) profile else editing.profile,
                                    baseName = baseName,
                                ),
                                nowMillis(),
                            )
                            val itemEntry = linkedId?.let { id -> updated.entries.firstOrNull { it.id == id } }
                            if (itemEntry == null) updated else CampaignOps.upsertEntry(updated, itemEntry.copy(item = profile), nowMillis())
                        }
                    }
                    onDismiss()
                },
                kind = YButtonKind.FILLED,
                enabled = name.isNotBlank() || baseName.isNotBlank(),
            )
        },
    ) {
        YPicker(
            label = "Objeto base (SRD y campaña)",
            current = baseName.ifBlank { "Elegir objeto base…" },
            options = bases,
            optionLabel = { (n, p) -> if (p.category.isNotBlank()) "$n · ${p.category}" else n },
            onPick = { (pickedName, pickedProfile) ->
                val wasDefault = name.isBlank() || name == baseName
                baseName = pickedName
                if (wasDefault) name = pickedName
                profile = pickedProfile
            },
            modifier = Modifier.fillMaxWidth(),
        )
        if (baseName.isNotBlank()) {
            YText("Basado en $baseName", style = Yg.type.small, color = Yg.c.muted)
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.Bottom,
        ) {
            YTextField(name, { name = it }, Modifier.width(240.dp), label = "Nombre", placeholder = "Arco básico, Espada larga…")
            NumberBox("Cantidad", quantity, Modifier.width(84.dp), maxDigits = 4) { quantity = it }
            YCheckbox(equipped, { equipped = it }, "Equipado")
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            YPicker("Tipo", profile.type.label, ItemType.entries.toList(), { it.label }, { profile = profile.copy(type = it) })
            YPicker("Rareza", profile.rarity.label, Rarity.entries.toList(), { it.label }, { profile = profile.copy(rarity = it) })
            YTextField(profile.category, { profile = profile.copy(category = it) }, Modifier.width(170.dp), label = "Categoría", placeholder = "Armas marciales…")
            YTextField(profile.slot, { profile = profile.copy(slot = it) }, Modifier.width(130.dp), label = "Ranura", placeholder = "Una mano, Armadura…")
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            YTextField(profile.attackBonus, { profile = profile.copy(attackBonus = it) }, Modifier.width(100.dp), label = "Para golpear", placeholder = "+5")
            YTextField(profile.damage, { profile = profile.copy(damage = it) }, Modifier.width(110.dp), label = "Daño", placeholder = "1d8 + 3")
            YTextField(profile.damageType, { profile = profile.copy(damageType = it) }, Modifier.width(120.dp), label = "Tipo daño", placeholder = "Cortante")
            YTextField(profile.versatile, { profile = profile.copy(versatile = it) }, Modifier.width(110.dp), label = "Versátil", placeholder = "1d10 + 3")
            YTextField(profile.range, { profile = profile.copy(range = it) }, Modifier.width(120.dp), label = "Alcance", placeholder = "150/600 pies")
            YTextField(profile.armorClass, { profile = profile.copy(armorClass = it) }, Modifier.width(110.dp), label = termShort("ac"), placeholder = "12 + ${termShort("dex")}")
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            YTextField(profile.price, { profile = profile.copy(price = it) }, Modifier.width(110.dp), label = "Precio", placeholder = "50 po")
            YTextField(profile.weight, { profile = profile.copy(weight = it) }, Modifier.width(110.dp), label = "Peso", placeholder = "2 lb")
            YTextField(note, { note = it }, Modifier.width(220.dp), label = "Nota rápida", placeholder = "Cargas, estado…")
        }

        YTagField(
            tags = profile.tags,
            onAdd = { raws ->
                val fresh = raws.map { it.trim() }.filter { t -> t.isNotEmpty() }
                    .filter { t -> profile.tags.none { it.equals(t, ignoreCase = true) } }.distinctBy { it.lowercase() }
                if (fresh.isNotEmpty()) profile = profile.copy(tags = profile.tags + fresh)
            },
            onRemove = { tag -> profile = profile.copy(tags = profile.tags.filterNot { it == tag }) },
            suggest = { q ->
                val ql = q.trim().lowercase()
                allTags.filter { ql in it.lowercase() && profile.tags.none { cur -> cur.equals(it, ignoreCase = true) } }.take(8)
            },
            label = "Etiquetas",
        )

        YTextField(
            profile.properties,
            { profile = profile.copy(properties = it) },
            Modifier.fillMaxWidth(),
            label = "Propiedades",
            placeholder = "Sutil, ligera, a dos manos…",
        )
        YTextField(
            profile.description,
            { profile = profile.copy(description = it) },
            Modifier.fillMaxWidth(),
            label = "Descripción",
            placeholder = "Efectos, historia del objeto…",
            singleLine = false,
        )
    }
}
