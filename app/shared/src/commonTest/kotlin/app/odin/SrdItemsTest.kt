package app.odin

import app.odin.core.ItemType
import app.odin.core.SrdItems
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SrdItemsTest {
    @Test
    fun catalogHasEverySrdWeaponAndArmorOnce() {
        assertEquals(37, SrdItems.weapons.size)
        assertEquals(13, SrdItems.armor.size)
        val names = SrdItems.all.map { it.first.lowercase() }
        assertEquals(names.size, names.toSet().size)
        assertTrue(SrdItems.all.all { it.second.price.isNotBlank() && it.second.weight.isNotBlank() })
    }

    @Test
    fun valuesMatchTheSrd() {
        val bow = SrdItems.all.toMap().getValue("Arco largo")
        assertEquals(ItemType.WEAPON, bow.type)
        assertEquals("1d8", bow.damage); assertEquals("150/600", bow.range); assertEquals("50 po", bow.price); assertEquals("Dos manos", bow.slot)
        assertEquals("1d10", SrdItems.all.toMap().getValue("Espada larga").versatile)
        assertEquals("18", SrdItems.all.toMap().getValue("Armadura de placas").armorClass)
        assertEquals(ItemType.POTION, SrdItems.all.toMap().getValue("Poción de curación").type)
    }
}
