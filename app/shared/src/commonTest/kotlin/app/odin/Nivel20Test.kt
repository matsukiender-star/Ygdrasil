package app.odin

import app.odin.core.Category
import app.odin.core.ClassLevel
import app.odin.core.Entry
import app.odin.core.Feature
import app.odin.core.Inventory
import app.odin.core.InventoryItem
import app.odin.core.Nivel20Import
import app.odin.core.NpcField
import app.odin.core.Proficiency
import app.odin.core.classText
import app.odin.core.proficiency
import app.odin.core.withCategory
import app.odin.core.withNivel20
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Importación de una ficha de Nivel 20. El JSON de prueba está escrito aquí a mano: no se usa
 * ninguna ficha real. La app solo lee archivos que la persona guardó, nunca la red.
 */
class Nivel20Test {

    private val sample = """
        {
          "info": {
            "name": "Liriel",
            "race_name": "Elfo",
            "player": "MatsukaDM",
            "hit_points": 27,
            "level_desc": "Explorador 2, Druida 5"
          },
          "items": {
            "armas": [
              { "name": "Arco básico" },
              { "name": "Espada familiar" }
            ]
          },
          "equipment": "oro: 610\r\n\r\n---\r\n\r\n* Mochila\r\n* mochila\r\n- Cuerda de seda\r\n"
        }
    """.trimIndent()

    @Test
    fun readsPlayerItemsAndGold() {
        val r = Nivel20Import.parse(sample)
        assertEquals("MatsukaDM", r.player)
        assertEquals(610, r.gold)
        // Los 2 nombres del JSON y luego las líneas de equipment, tal cual.
        assertEquals(listOf("Arco básico", "Espada familiar", "Mochila", "mochila", "Cuerda de seda"), r.items.map { it.first })
    }

    @Test
    fun fillsAnEmptyPlayerInventory() {
        val pj = Entry("pj", Category.PLAYER, "").withCategory(Category.PLAYER)
        val e = pj.withNivel20(Nivel20Import.parse(sample), "", 10)
        val player = e.player!!
        assertEquals("MatsukaDM", player.playerName)
        assertEquals("Elfo", player.race)
        assertEquals(2, e.inventory.items.single { it.name == "Mochila" }.quantity)
        assertEquals(610, e.inventory.money["Oro"])
        assertEquals("Importado desde .json", e.inventory.ledger.single().note)
        // Un PJ no usa el perfil de NPC: la raza no se escribe ahí y no aparece esa sección.
        assertNull(e.npc)
        assertNull(e.npc?.fields?.get(NpcField.RACE.key))
    }

    @Test
    fun neverOverwritesAnInventoryThatHasItems() {
        val pj = Entry("pj", Category.PLAYER, "", inventory = Inventory(listOf(InventoryItem("i", "Poción", 3))))
            .withCategory(Category.PLAYER)
        val e = pj.withNivel20(Nivel20Import.parse(sample), "", 10)
        assertEquals(listOf("Poción"), e.inventory.items.map { it.name })
        // El aviso dice que el inventario no se cambió: tampoco sus monedas.
        assertEquals(null, e.inventory.money["Oro"])
    }

    @Test
    fun npcImportStillWritesRaceToNpcFields() {
        val npc = Entry(
            "varn",
            Category.CHARACTER,
            "Varn",
            npc = app.odin.core.NpcProfile(),
            inventory = Inventory(listOf(InventoryItem("i", "Espada", 1))),
        ).withCategory(Category.CHARACTER)
        val e = npc.withNivel20(Nivel20Import.parse(sample), "", 10)
        assertEquals("Elfo", e.npc?.fields?.get(NpcField.RACE.key))
        assertEquals(listOf("Espada"), e.inventory.items.map { it.name })
        assertNull(e.player)
    }

    @Test
    fun goldWithASuffixIsRead() {
        val r = Nivel20Import.parse(sample.replace("oro: 610", "Oro: 1.250 po"))
        assertEquals(1250, r.gold)
    }

    @Test
    fun readsEquipmentWithoutBullets() {
        val text = sample.replace(
            "* Mochila\\r\\n* mochila\\r\\n- Cuerda de seda\\r\\n",
            "Mochila, cuerda",
        )
        val r = Nivel20Import.parse(text)
        assertEquals(listOf("Arco básico", "Espada familiar", "Mochila", "cuerda"), r.items.map { it.first })
    }

    @Test
    fun repeatedStacksNeverPassTheLimit() {
        val pj = Entry("pj", Category.PLAYER, "").withCategory(Category.PLAYER)
        val e = pj.withNivel20(Nivel20Import.parse(sample.replace("* Mochila", "* Flecha x9999\r\n* Flecha x9999")), "", 10)
        assertEquals(9999, e.inventory.items.single { it.name == "Flecha" }.quantity)
    }

    /** Ficha de prueba con los bloques de la hoja completa; los nombres y textos son inventados. */
    private val full = """
        {
          "info": {
            "name": "Liriel",
            "race_name": "Elfo",
            "player": "Jugadora",
            "hit_points": 27,
            "level_desc": "Explorador 2, Druida 5"
          },
          "equipment": "oro: 610",
          "professions": [
            { "name": "Explorador", "level": 2, "archetype_name": "",
              "feats": [ { "name": "Rasgo de explorador", "description": "Texto del rasgo" } ] },
            { "name": "Druida", "level": 5, "archetype_name": "Círculo de la Luna",
              "feats": [ { "name": "Forma salvaje", "description": "Texto de la forma" } ] }
          ],
          "background": { "name": "Forastera", "description": "Texto del trasfondo" },
          "fields": {
            "alineamiento": "Neutral buena",
            "edad": "120",
            "idiomas": "Común, élfico",
            "apariencia": "Ojos verdes",
            "historia": "Creció en el bosque",
            "notas": "Nota del DM",
            "puntos_de_experiencia": 6500
          },
          "proficiency": { "none": 0, "proficient": 4, "expertise": 8 },
          "skill": {
            "arcanos": { "proficiency": "none", "total": 2 },
            "percepcion": { "proficiency": "proficient", "total": 7 },
            "sigilo": { "proficiency": "expertise", "total": 9 }
          },
          "race_feats": [ { "name": "Visión en la oscuridad", "description": "Ve en la oscuridad" } ],
          "feats": [ { "name": "Alerta", "description": "Suma al iniciativa" } ],
          "resources": { "spell_slots": { "1": 4, "2": 3 } },
          "spell_books": [
            {
              "profession_name": "Druida",
              "spell_save_dc": 15,
              "spell_attack_bonus": 7,
              "spells": [
                [0, [ { "name": "Guía", "level": 0, "description": "Texto del conjuro", "prepared": true,
                        "short_casting_time": "1 acción", "range": "Toque", "duration": "1 minuto" } ]],
                [1, [ { "name": "Curar heridas", "level": 1, "description": "Otro texto", "prepared": false } ]]
              ]
            }
          ]
        }
    """.trimIndent()

    @Test
    fun readsClassesBackgroundAndSheetFields() {
        val s = Nivel20Import.parse(full).sheet
        assertEquals(listOf(ClassLevel("Explorador", 2), ClassLevel("Druida", 5, "Círculo de la Luna")), s.classes)
        assertEquals("Forastera", s.background)
        assertEquals("Texto del trasfondo", s.backgroundText)
        assertEquals("Neutral buena", s.alignment)
        assertEquals(6500, s.xp)
        assertEquals("120", s.age)
        assertEquals("Común, élfico", s.languages)
        assertEquals("Ojos verdes", s.appearance)
        assertEquals("Creció en el bosque", s.story)
    }

    @Test
    fun withoutClassesTheLevelDescriptionStays() {
        val r = Nivel20Import.parse(sample)
        assertTrue(r.sheet.classes.isEmpty())
        assertEquals("Explorador 2, Druida 5", r.stats.level)
    }

    @Test
    fun fillsTheFullPlayerSheetAndOnlyNotesGoToTheBody() {
        val pj = Entry("pj", Category.PLAYER, "").withCategory(Category.PLAYER)
        val e = pj.withNivel20(Nivel20Import.parse(full), "", 10)
        val p = e.player!!
        assertEquals("Explorador 2 / Druida 5 (Círculo de la Luna)", p.classText())
        assertEquals("Forastera", p.background)
        assertEquals("Neutral buena", p.alignment)
        assertEquals(6500, p.xp)
        assertEquals(4, p.proficiency())
        assertEquals("Nota del DM", e.body)
    }

    @Test
    fun readsSkillsAndImportedTotals() {
        val s = Nivel20Import.parse(full).sheet
        assertEquals(Proficiency.PROFICIENT, s.skills["percepcion"])
        assertEquals(Proficiency.EXPERTISE, s.skills["sigilo"])
        assertNull(s.skills["arcanos"])
        assertEquals(7, s.skillOverrides["percepcion"])
        assertEquals(9, s.skillOverrides["sigilo"])
        assertEquals(2, s.skillOverrides["arcanos"])
    }

    @Test
    fun readsFeaturesWithTheirSource() {
        assertEquals(
            listOf(
                Feature("Visión en la oscuridad", "Raza", "Ve en la oscuridad"),
                Feature("Alerta", "Dote", "Suma al iniciativa"),
                Feature("Rasgo de explorador", "Explorador", "Texto del rasgo"),
                Feature("Forma salvaje", "Druida", "Texto de la forma"),
            ),
            Nivel20Import.parse(full).sheet.features,
        )
    }

    @Test
    fun readsSpellsSlotsAndCastingNumbers() {
        val cast = Nivel20Import.parse(full).sheet.spellcasting!!
        assertEquals(15, cast.saveDc)
        assertEquals(7, cast.attackBonus)
        assertEquals(mapOf(1 to 4, 2 to 3), cast.slots)
        assertEquals(listOf("Guía", "Curar heridas"), cast.spells.map { it.name })
        val guia = cast.spells.first()
        assertEquals(0, guia.level)
        assertEquals("Texto del conjuro", guia.text)
        assertEquals("Druida", guia.source)
        assertTrue(guia.prepared)
        assertEquals("1 acción", guia.castingTime)
        assertEquals("Toque", guia.range)
        assertEquals("1 minuto", guia.duration)
    }

    @Test
    fun reimportKeepsSpentSlotsAndInventory() {
        val pj = Entry("pj", Category.PLAYER, "").withCategory(Category.PLAYER)
        val first = pj.withNivel20(Nivel20Import.parse(full), "", 10)
        val casting = first.player!!.spellcasting!!
        val spent = first.copy(
            player = first.player!!.copy(spellcasting = casting.copy(used = mapOf(1 to 2))),
            inventory = first.inventory.copy(items = listOf(InventoryItem("i", "Poción", 3))),
        )
        val again = spent.withNivel20(
            Nivel20Import.parse(full.replace("Círculo de la Luna", "Círculo de las Estrellas")), "", 20,
        )
        val player = again.player!!
        assertEquals(mapOf(1 to 2), player.spellcasting!!.used)
        assertEquals("Círculo de las Estrellas", player.classes.last().subclass)
        assertEquals(listOf("Poción"), again.inventory.items.map { it.name })
    }
}
