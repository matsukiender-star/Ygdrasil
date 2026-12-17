@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.Entry
import app.odin.core.ItemProfile
import app.odin.core.ItemType
import app.odin.core.Rarity
import app.odin.ui.kit.YCheckbox
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YTextField

/** Detalle de una ficha de Objeto: tipo, rareza, sintonización, propiedades/efectos y ataque/daño. */
@Composable
fun ItemSection(e: Entry, save: (Entry) -> Unit) {
    val p = e.item ?: ItemProfile()
    fun set(np: ItemProfile) = save(e.copy(item = np))

    SectionTitle("Objeto")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        YPicker("Tipo", p.type.label, ItemType.entries.toList(), { it.label }, { set(p.copy(type = it)) })
        YPicker("Rareza", p.rarity.label, Rarity.entries.toList(), { it.label }, { set(p.copy(rarity = it)) })
    }
    YCheckbox(p.attunement, { set(p.copy(attunement = it)) }, "Requiere sintonización")
    YTextField(
        p.properties,
        { set(p.copy(properties = it)) },
        label = "Propiedades y efectos",
        placeholder = "Bonificadores, cargas, efectos especiales…",
        singleLine = false,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        YTextField(
            p.attackBonus,
            { set(p.copy(attackBonus = it)) },
            Modifier.width(120.dp),
            label = "Ataque",
            placeholder = "+5",
        )
        YTextField(
            p.damage,
            { set(p.copy(damage = it)) },
            Modifier.width(220.dp),
            label = "Daño",
            placeholder = "1d8+3 cortante",
        )
    }
}
