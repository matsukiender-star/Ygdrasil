package app.odin

import app.odin.core.*
import app.odin.core.system.*
import kotlin.random.Random
import kotlin.test.*

class ProgressionTest {
    private val r14 = BuiltInSystems.dnd5e2014
    private val r24 = BuiltInSystems.dnd5e2024
    private fun SystemTemplate.clase(id: String) = clases.first { it.id == id }
    private val scores = mapOf("str" to 8, "dex" to 14, "con" to 14, "int" to 16, "wis" to 12, "cha" to 10)

    private fun SystemTemplate.hero(id: String, s: Map<String, Int> = scores, raza: String? = null) =
        Progression.create(this, "pj", NewPlayer("Lía", clase(id), razas.firstOrNull { it.id == raza }, s, setOf("arcanos", "historia")), 1)

    private fun SystemTemplate.up(e: Entry, id: String, to: Int): Entry = (1..to).fold(e) { x, _ ->
        val n = Progression.next(this, x, clase(id))!!
        Progression.levelUp(this, x, n.clase, LevelChoice(n.averageHp, if (n.pickSubclass) n.clase.subclases.first().nombre else ""))
    }

    /** Los datos salen de una tabla larga: que no falte ningún nivel ni apunte a algo que no existe. */
    @Test fun everyClassIsComplete() {
        for (r in listOf(r14, r24)) {
            assertEquals(12, r.clases.size); assertEquals(9, r.razas.size)
            val skills = r.habilidades.map { it.id }.toSet()
            val attrs = r.atributos.map { it.id }.toSet()
            for (c in r.clases) {
                listOf(c.trucos, c.conocidos, c.preparados).plus(c.recursos.map { it.tabla }).filter { it.isNotEmpty() }.forEach { assertEquals(20, it.size, "${r.id} ${c.id}") }
                assertTrue(skills.containsAll(c.habilidades), c.id); assertTrue(attrs.containsAll(c.salvaciones), c.id); assertEquals(2, c.salvaciones.size)
                assertTrue(c.aptitud.isEmpty() == c.magia.isEmpty(), c.id)
                assertTrue(c.subclase.isNotEmpty() && c.mejoras.containsAll(listOf(4, 8, 12, 16)), c.id)
                assertTrue(c.rasgos[1].orEmpty().isNotEmpty(), c.id)
                assertTrue(c.recursos.all { it.tabla.isNotEmpty() || it.maximo.isNotBlank() }, c.id)
                // Cada clase llega al 20 y todos sus recursos se pueden calcular.
                val top = r.up(r.hero(c.id), c.id, 19)
                assertEquals(20, top.player!!.totalLevel()); assertNull(Progression.next(r, top, c))
                top.player!!.resources.forEach { assertNotNull(PartyRest.resourceMax(r, top, it.id), "${c.id}: ${it.id}") }
            }
            r.razas.forEach { z -> assertTrue(attrs.containsAll(z.sumas.keys) && skills.containsAll(z.habilidades), z.id) }
        }
        assertEquals(r14.combate.estados.map { it.id }.toSet(), r24.combate.estados.map { it.id }.toSet(), "los estados marcados siguen valiendo al cambiar de reglas")
    }

    @Test fun aNewWizardIsReadyToPlay() {
        val e = r14.hero("mago", raza = "enano")
        assertEquals(6 + 2 + 1, e.stats!!.hitPoints, "dado, Constitución y dureza enana")
        assertEquals(12, e.stats!!.armorClass); assertEquals(setOf("int", "wis"), e.stats!!.savingThrows)
        val sc = e.player!!.spellcasting!!
        assertEquals(listOf<Any?>("Inteligencia", 13, 5, mapOf(1 to 2)), listOf(sc.ability, sc.saveDc, sc.attackBonus, sc.slots))
        val v = r14.computeFor(e)
        assertEquals(5.0, v["arcanos"]); assertEquals(5.0, v[r14.salvaciones.first { it.atributo == "int" }.id])
        assertTrue(e.player!!.features.any { it.name == "Recuperación arcana" && it.source == "Mago 1" })
    }

    @Test fun levellingUpRaisesWhatItShould() {
        val five = r14.up(r14.hero("mago"), "mago", 4)
        assertEquals(8 + 4 * 6, five.stats!!.hitPoints)
        assertEquals(mapOf(1 to 4, 2 to 3, 3 to 2), five.player!!.spellcasting!!.slots)
        assertEquals(14, five.player!!.spellcasting!!.saveDc, "la competencia sube en el nivel 5")
        assertEquals("Escuela de evocación", five.player!!.classes.single().subclass)
        assertTrue(five.player!!.features.any { it.name == "Esculpir conjuros" })
        // Mejora de característica en el 8: +2 Inteligencia sube la CD; +2 Constitución da PG de todos los niveles.
        val seven = r14.up(five, "mago", 2)
        val n = Progression.next(r14, seven, r14.clase("mago"))!!
        assertTrue(n.improves)
        val int = Progression.levelUp(r14, seven, n.clase, LevelChoice(6, boosts = mapOf("int" to 2)))
        assertEquals(15, int.player!!.spellcasting!!.saveDc); assertEquals(18, int.stats!!.abilities["int"])
        val con = Progression.levelUp(r14, seven, n.clase, LevelChoice(6, boosts = mapOf("con" to 2)))
        assertEquals(seven.stats!!.hitPoints + 6 + 8, con.stats!!.hitPoints)
    }

    @Test fun damageAndHandWrittenThingsSurvive() {
        val e = r14.hero("guerrero").let { it.copy(stats = it.stats!!.copy(currentHp = 5), player = it.player!!.copy(
            resources = it.player!!.resources + Recurso("mio", "Amuleto", "3"), skillOverrides = mapOf("arcana" to 9), proficiencyBonus = null)) }
        val two = r14.up(e, "guerrero", 1)
        assertEquals(5 + 8, two.stats!!.currentHp, "sube lo mismo que el máximo")
        assertEquals(setOf("Segundo aliento", "Amuleto", "Oleada de acción"), two.player!!.resources.map { it.nombre }.toSet())
        assertEquals(9, two.player!!.skillOverrides["arcana"])
    }

    @Test fun multiclassAndPactSlots() {
        fun slots(r: SystemTemplate, vararg c: Pair<String, Int>) = Progression.slots(r, c.map { ClassLevel(it.first, it.second) })
        assertEquals(mapOf(1 to 4, 2 to 2), slots(r14, "Paladín" to 5))
        assertEquals(emptyMap(), slots(r14, "Paladín" to 1)); assertEquals(mapOf(1 to 2), slots(r24, "Paladín" to 1))
        assertEquals(mapOf(1 to 4, 2 to 3), slots(r14, "Paladín" to 3, "Hechicero" to 3), "3 + 1 niveles de lanzador")
        assertEquals(emptyMap(), slots(r14, "Brujo" to 9))
        val w = r14.up(r14.hero("brujo"), "brujo", 4)
        assertEquals("2" to "Espacios de pacto (nivel 3)", w.player!!.resources.single { it.id == "clase_brujo_pacto" }.let { it.maximo to it.nombre })
        val multi = r14.up(w, "guerrero", 1)
        assertEquals(6, multi.player!!.totalLevel()); assertEquals(listOf("Brujo", "Guerrero"), multi.player!!.classes.map { it.name })
    }

    @Test fun shortRestOf2024GivesBackOneRage() {
        val e = r24.up(r24.hero("barbaro"), "barbaro", 2)
        val id = "clase_barbaro_furias"
        val c = Campaign("c", "C", systemId = r24.id, entries = listOf(e.copy(player = e.player!!.copy(resourcesUsed = mapOf(id to 3)))))
        fun used(x: Campaign) = x.entries.single().player!!.resourcesUsed[id] ?: 0
        assertEquals(2, used(PartyRest.rest(c, "pj", "corto", 1))); assertEquals(0, used(PartyRest.rest(c, "pj", "largo", 1)))
    }

    @Test fun scoresByPointsAndByDice() {
        assertEquals(27, Progression.pointCost(listOf(15, 15, 15, 8, 8, 8))); assertEquals(27, Progression.pointCost(Progression.standardArray)); assertNull(Progression.pointCost(listOf(16)))
        repeat(50) { i -> Progression.rollScores(Random(i)).let { s -> assertEquals(6, s.size); assertTrue(s.all { it in 3..18 }) } }
    }
}
