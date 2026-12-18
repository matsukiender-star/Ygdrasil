package app.odin

import app.odin.core.BestiarySort
import app.odin.core.Category
import app.odin.core.CreatureTextParser
import app.odin.core.DiceFormula
import app.odin.core.Entry
import app.odin.core.SrdCreatures
import app.odin.core.StatBlock
import app.odin.core.filterAndSortBestiary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BestiaryTest {
    private val goblin = """
        Goblin
        Humanoide pequeño (goblinoide), neutral malvado
        Clase de armadura 15 (armadura de cuero, escudo)
        Puntos de golpe 7 (2d6)
        Velocidad 30 pies
        FUE DES CON INT SAB CAR
        8 (−1) 14 (+2) 10 (+0) 10 (+0) 8 (−1) 8 (−1)
        Habilidades Sigilo +6
        Sentidos visión en la oscuridad 60 pies, Percepción pasiva 9
        Idiomas común, goblin
        Desafío 1/4 (50 PX)
        Escape ágil. El goblin puede retirarse o esconderse como acción adicional.
        Acciones
        Cimitarra. Ataque con arma cuerpo a cuerpo: +4 al ataque, alcance 5 pies, un objetivo. Impacto: 5 (1d6 + 2) de daño cortante.
        Arco corto. Ataque con arma a distancia: +4 al ataque, alcance 80/320 pies. Impacto: 5 (1d6 + 2) de daño perforante.
    """.trimIndent()

    @Test
    fun pastedBlockIsRead() {
        val r = CreatureTextParser.parse(goblin)
        assertEquals("Goblin", r.name)
        assertEquals("Humanoide pequeño (goblinoide), neutral malvado", r.type)
        assertEquals(15, r.stats.armorClass)
        assertEquals(7, r.stats.hitPoints)
        assertEquals("30 pies", r.stats.speed)
        assertEquals(mapOf("str" to 8, "dex" to 14, "con" to 10, "int" to 10, "wis" to 8, "cha" to 8), r.stats.abilities)
        assertEquals("Sigilo +6", r.stats.skills)
        assertEquals("VD 1/4 (50 PX)", r.stats.level)
        assertEquals(listOf("Cimitarra", "Arco corto"), r.stats.attacks.map { it.name })
        assertEquals("+4", r.stats.attacks.first().bonus)
        assertEquals("1d6+2", r.stats.attacks.first().damage)
        assertTrue("Escape ágil" in r.stats.traits)
        assertTrue("Idiomas común, goblin" in r.stats.traits)
        assertTrue(r.missing.isEmpty(), r.missing.toString())
    }

    @Test
    fun abilitiesOnSeparateLinesAndSavesAreRead() {
        val r = CreatureTextParser.parse(
            "Ogro\nClase de armadura 11\nPuntos de golpe 59 (7d10 + 21)\nFUE DES CON INT SAB CAR\n19 (+4)\n8 (−1)\n16 (+3)\n5 (−3)\n7 (−2)\n7 (−2)\nTiradas de salvación Con +5, Sab +0",
        )
        assertEquals("", r.type)
        assertEquals(19, r.stats.abilities["str"]); assertEquals(7, r.stats.abilities["cha"])
        assertEquals(setOf("con", "wis"), r.stats.savingThrows)
        assertEquals(listOf<String>(), r.missing)
    }

    @Test
    fun missingPartsAreReported() {
        assertEquals(listOf("Clase de armadura", "Puntos de golpe", "Características"), CreatureTextParser.parse("Cosa rara\nSolo un nombre").missing)
    }

    @Test
    fun srdCreaturesAreCompleteAndTheirDamageRolls() {
        assertTrue(SrdCreatures.all.size >= 30)
        assertEquals(SrdCreatures.all.size, SrdCreatures.all.map { it.name }.toSet().size)
        SrdCreatures.all.forEach { c ->
            assertEquals(6, c.stats.abilities.size, c.name)
            assertTrue(c.stats.attacks.isNotEmpty(), c.name)
            c.stats.attacks.forEach { a -> assertNotNull(DiceFormula.parse(a.damage), "${c.name}: ${a.damage}") }
        }
        val e = SrdCreatures.search("lobo").first().toEntry(1L)
        assertEquals(Category.CREATURE, e.category)
        assertEquals("VD 1/4 (50 PX)", e.stats!!.level)
    }

    /** "Generar al azar" en una Criatura saca un monstruo del bestiario, no un NPC, y respeta lo que el DM editó. */
    @Test
    fun rerollGivesACreatureAndRespectsEdits() {
        val blank = app.odin.core.Entry("c", app.odin.core.Category.CREATURE, "Criatura sin nombre", npc = app.odin.core.NpcProfile())
        val r = app.odin.core.SrdCreatures.reroll(blank, kotlin.random.Random(1))!!
        val cr = app.odin.core.SrdCreatures.all.first { it.name == r.name }
        kotlin.test.assertEquals(cr.stats, r.stats)
        kotlin.test.assertEquals(cr.type, r.summary)
        kotlin.test.assertTrue(r.npc!!.fields.isEmpty())
        val again = app.odin.core.SrdCreatures.reroll(r, kotlin.random.Random(2))!!
        kotlin.test.assertNotEquals(r.stats, again.stats)
        val named = app.odin.core.SrdCreatures.reroll(blank.copy(name = "Bestia del pantano"))!!
        kotlin.test.assertEquals("Bestia del pantano", named.name)
        val edited = r.copy(stats = r.stats!!.copy(armorClass = r.stats!!.armorClass + 5))
        kotlin.test.assertNull(app.odin.core.SrdCreatures.reroll(edited))
    }

    @Test
    fun creatureFieldsAreFilledBySrdParserAndReroll() {
        SrdCreatures.all.forEach { c ->
            assertTrue(c.stats.cr.isNotBlank(), "${c.name}: falta VD")
            assertTrue(c.stats.size.isNotBlank(), "${c.name}: falta tamaño")
            assertTrue(c.stats.creatureType.isNotBlank(), "${c.name}: falta tipo")
            assertEquals(SrdCreatures.SOURCE_SRD, c.stats.creatureSource, c.name)
        }
        val goblinEntry = SrdCreatures.search("Goblin").first().toEntry(10L)
        assertEquals("1/4", goblinEntry.stats!!.cr)
        assertEquals("Pequeño", goblinEntry.stats!!.size)
        assertEquals("Humanoide", goblinEntry.stats!!.creatureType)
        assertEquals("SRD", goblinEntry.stats!!.creatureSource)

        val parsed = CreatureTextParser.parse(goblin)
        assertEquals("1/4", parsed.stats.cr)
        assertEquals("Pequeño", parsed.stats.size)
        assertEquals("Humanoide", parsed.stats.creatureType)
        assertEquals("Propia", parsed.stats.creatureSource)

        val rerolled = SrdCreatures.reroll(Entry("c1", Category.CREATURE, "Criatura sin nombre"), kotlin.random.Random(3))!!
        assertTrue(rerolled.stats!!.cr.isNotBlank())
        assertTrue(rerolled.stats!!.size.isNotBlank())
        assertTrue(rerolled.stats!!.creatureType.isNotBlank())
        assertEquals("SRD", rerolled.stats!!.creatureSource)
    }

    @Test
    fun bestiaryFiltersAndSortsByCrAndSource() {
        val kobold = SrdCreatures.search("Kobold").first().toEntry(1L) // VD 1/8, Humanoide, SRD
        val lobo = SrdCreatures.search("Lobo").first().toEntry(2L) // VD 1/4, Bestia, SRD
        val dragon = SrdCreatures.search("Dragón rojo").first().toEntry(3L) // VD 10, Dragón, SRD
        val propia = Entry(
            id = "e_propia",
            category = Category.CREATURE,
            name = "Bestia del pantano",
            stats = StatBlock(hitPoints = 45, cr = "2", size = "Grande", creatureType = "Bestia", creatureSource = "Propia"),
            updatedAt = 4L,
        )
        val sinVd = Entry(
            id = "e_sinvd",
            category = Category.CREATURE,
            name = "Sombra misteriosa",
            stats = StatBlock(hitPoints = 12, creatureSource = "Propia"),
            updatedAt = 5L,
        )
        val all = listOf(dragon, propia, sinVd, lobo, kobold)

        assertEquals(
            listOf("Kobold", "Lobo", "Bestia del pantano", "Dragón rojo joven", "Sombra misteriosa"),
            filterAndSortBestiary(all, sort = BestiarySort.CR_ASC).map { it.name },
        )
        assertEquals(
            listOf("Dragón rojo joven", "Bestia del pantano", "Lobo", "Kobold", "Sombra misteriosa"),
            filterAndSortBestiary(all, sort = BestiarySort.CR_DESC).map { it.name },
        )
        assertEquals(listOf("Bestia del pantano"), filterAndSortBestiary(all, type = "Bestia", source = "Propia").map { it.name })
        assertEquals(listOf("Lobo"), filterAndSortBestiary(all, cr = "1/4", type = "Bestia", source = "SRD").map { it.name })
        assertTrue(filterAndSortBestiary(emptyList(), cr = "1", type = "Bestia").isEmpty())
    }

    @Test
    fun variantDuplicatesCreatureAsCustomAndLegacyFallbackWorks() {
        val lobo = SrdCreatures.search("Lobo terrible").first().toEntry(1L)
        val variant = SrdCreatures.duplicateAsVariant(lobo, 99L)
        assertNotEquals(lobo.id, variant.id)
        assertEquals("Lobo terrible (variante)", variant.name)
        assertEquals(99L, variant.updatedAt)
        assertEquals("1", variant.stats!!.cr)
        assertEquals("Grande", variant.stats!!.size)
        assertEquals("Bestia", variant.stats!!.creatureType)
        assertEquals("Propia", variant.stats!!.creatureSource)
        assertEquals(lobo.stats!!.hitPoints, variant.stats!!.hitPoints)

        // Criatura guardada antes de E1 (sin cr/size/creatureType explícitos).
        val legacy = Entry(
            id = "old",
            category = Category.CREATURE,
            name = "Esqueleto viejo",
            summary = "No muerto mediano, legal malvado",
            stats = StatBlock(level = "VD 1/4 (50 PX)", source = "srd", cr = "", size = "", creatureType = "", creatureSource = ""),
        )
        assertEquals("1/4", SrdCreatures.effectiveCr(legacy))
        assertEquals("Mediano", SrdCreatures.effectiveSize(legacy))
        assertEquals("No muerto", SrdCreatures.effectiveType(legacy))
        assertEquals("SRD", SrdCreatures.effectiveSource(legacy))
    }
}
