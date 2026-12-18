package app.odin

import app.odin.core.Ability
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.ItemType
import app.odin.core.Nivel20Import
import app.odin.core.saveTotal
import app.odin.core.withCategory
import app.odin.core.withNivel20
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class Nivel20GearTest {
    private val sample = """
    {"info": {"name": "Aria", "race_name": "Elfa", "hit_points": 20, "player": "Ana"},
     "ability": {"fue": 10, "des": 18, "con": 12, "int": 10, "sab": 16, "car": 8},
     "saving_throw": {"des": {"total": 7, "proficiency": "proficient"}, "sab": {"total": 3, "proficiency": "none"}},
     "proficiencies": {"items": {"proficient": ["Arco largo", "Daga"]}, "item_groups": {"proficient": ["Armadura ligera", "Armas sencillas"]}},
     "items": {
       "armas": [{"name": "Arco del bosque", "description": "Rama y cuerda.", "group": "Armas marciales", "slot": "Dos manos",
                  "location": "equipped", "tags": ["Distancia", "Munición"], "fields": {"versatil": null},
                  "attack": {"range": "150/600", "to_hit": {"value": 7}, "damage": {"value": "1d8 +4", "type": "perforante"}}}],
       "armaduras": [{"name": "Cuero", "group": "Armadura ligera", "slot": "Armadura", "location": "equipped", "tags": [],
                      "armor": {"value": "11"}}],
       "equipo_de_aventuras": [{"name": "Foco druídico", "group": "Equipo de aventuras", "location": "backpack", "tags": []}]
     },
     "equipment": "oro: 15\n* Mochila\n* Mapa viejo",
     "spell_books": [{"profession_name": "Druida", "spell_ability_name": "Sabiduría", "spell_save_dc": 13, "spell_attack_bonus": 5,
                      "known_spells": null, "prepared_spells": 4,
                      "spells": [[1, [{"name": "Buenas bayas", "level": 1, "spell_school_name": "Transmutación",
                                       "short_components": "V, S, M", "ritual": true, "prepared": true}]]]}]}
    """.trimIndent()

    private fun imported() = Entry("pj", Category.PLAYER, "").withCategory(Category.PLAYER).withNivel20(Nivel20Import.parse(sample), "", 10)

    @Test
    fun itemsArriveWithTheirDetailsAndEquippedState() {
        val rows = imported().inventory.items
        val bow = rows.single { it.name == "Arco del bosque" }
        val p = bow.profile!!
        assertEquals(ItemType.WEAPON, p.type)
        assertEquals("Armas marciales", p.category)
        assertEquals("Dos manos", p.slot)
        assertEquals("150/600", p.range)
        assertEquals("+7", p.attackBonus)
        assertEquals("1d8 +4", p.damage)
        assertEquals("perforante", p.damageType)
        assertEquals(listOf("Distancia", "Munición"), p.tags)
        assertEquals("Rama y cuerda.", p.description)
        assertTrue(bow.equipped)
        assertEquals(ItemType.ARMOR, rows.single { it.name == "Cuero" }.profile!!.type)
        assertEquals("11", rows.single { it.name == "Cuero" }.profile!!.armorClass)
        assertFalse(rows.single { it.name == "Foco druídico" }.equipped)
        assertEquals(null, rows.single { it.name == "Mochila" }.profile)
    }

    @Test
    fun equipmentTextAlsoBecomesOtherPossessions() =
        assertEquals("oro: 15\n* Mochila\n* Mapa viejo", imported().inventory.otherPossessions)

    @Test
    fun savesAndOtherProficienciesAreRead() {
        val e = imported()
        assertEquals(7, e.saveTotal(Ability.DEX))
        assertEquals(3, e.saveTotal(Ability.WIS))
        assertEquals(listOf("Armadura ligera", "Armas sencillas", "Arco largo", "Daga"), e.player!!.otherProficiencies)
    }

    @Test
    fun spellDetailsAndCastingPerClass() {
        val sc = imported().player!!.spellcasting!!
        val s = sc.spells.single()
        assertEquals("Transmutación", s.school)
        assertEquals("V, S, M", s.components)
        assertTrue(s.ritual)
        val k = sc.classes.single()
        assertEquals("Druida", k.name)
        assertEquals("Sabiduría", k.ability)
        assertEquals(13, k.saveDc)
        assertEquals(5, k.attackBonus)
        assertEquals(null, k.known)
        assertEquals(4, k.prepared)
    }

    @Test
    fun aNewPlayerTakesTheNameFromNivel20() {
        val fresh = Entry("pj", Category.PLAYER, "Personaje sin nombre").withCategory(Category.PLAYER)
        assertEquals("Aria", fresh.withNivel20(Nivel20Import.parse(sample), "", 10).name)
        val named = Entry("pj", Category.PLAYER, "Aria la Roja").withCategory(Category.PLAYER)
        assertEquals("Aria la Roja", named.withNivel20(Nivel20Import.parse(sample), "", 10).name)
    }
}
