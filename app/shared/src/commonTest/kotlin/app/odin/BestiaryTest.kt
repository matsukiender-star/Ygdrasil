package app.odin

import app.odin.core.Category
import app.odin.core.CreatureTextParser
import app.odin.core.DiceFormula
import app.odin.core.SrdCreatures
import kotlin.test.Test
import kotlin.test.assertEquals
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
}
