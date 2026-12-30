package app.odin

import app.odin.core.system.rules
import app.odin.core.Ability
import app.odin.core.Category
import app.odin.core.ClassLevel
import app.odin.core.Entry
import app.odin.core.PlayerProfile
import app.odin.core.Proficiency
import app.odin.core.Skill
import app.odin.core.StatBlock
import app.odin.core.proficiency
import app.odin.core.saveTotal
import app.odin.core.skillTotal
import app.odin.core.system.BuiltInSystems
import app.odin.core.system.computeFor
import app.odin.core.system.term
import app.odin.core.withCategory
import kotlin.test.Test
import kotlin.test.assertEquals

/** La plantilla 5e tiene que dar exactamente los mismos números que el código de 5e que ya existía. */
class Dnd5eTemplateTest {
    private val t = BuiltInSystems.dnd5e2014

    private fun pj(level: Int, overrides: Boolean) = Entry("l", Category.PLAYER, "Liriel").withCategory(Category.PLAYER).copy(
        stats = StatBlock(
            abilities = mapOf("str" to 10, "dex" to 18, "con" to 12, "int" to 9, "wis" to 20, "cha" to 7),
            savingThrows = setOf("wis", "int"),
        ),
        player = PlayerProfile(
            classes = listOf(ClassLevel("Druida", level)),
            skills = mapOf("percepcion" to Proficiency.PROFICIENT, "sigilo" to Proficiency.EXPERTISE, "arcanos" to Proficiency.PROFICIENT),
            skillOverrides = if (overrides) mapOf("naturaleza" to 9) else emptyMap(),
            saveOverrides = if (overrides) mapOf("cha" to 4) else emptyMap(),
            proficiencyBonus = if (overrides) 5 else null,
        ),
    )

    @Test
    fun sameNumbersAsTheOld5eCode() {
        for (level in listOf(1, 4, 5, 9, 13, 17, 20)) for (overrides in listOf(false, true)) {
            val e = pj(level, overrides)
            val v = t.computeFor(e)
            assertEquals(e.player!!.proficiency().toDouble(), v.getValue("bc"), "bc nivel $level")
            for (s in Skill.entries) assertEquals(e.skillTotal(s).toDouble(), v.getValue(s.key), "${s.key} nivel $level")
            for (a in Ability.entries) assertEquals(e.saveTotal(a).toDouble(), v.getValue("salv_${a.key}"), "salv ${a.key} nivel $level")
        }
    }

    @Test
    fun passivesAndVocabulary() {
        val v = t.computeFor(pj(5, overrides = false))
        assertEquals(10 + 5 + 3.0, v.getValue("percepcion_pasiva"))
        assertEquals(4.0, v.getValue("iniciativa"))
        assertEquals("PG", t.term("hp").corto)
        assertEquals("VD", t.term("cr").corto)
        assertEquals(18, t.habilidades.size)
    }

    @Test
    fun everyConditionExplainsItselfAndTheReferenceIsSearchable() {
        val t = app.odin.core.Campaign("c", "C").rules
        assertEquals(app.odin.core.standardConditions, t.combate.estados.map { it.nombre })
        assertEquals(emptyList(), t.combate.estados.filter { it.texto.isBlank() }.map { it.nombre })
        fun find(q: String) = app.odin.ui.rulesFor(t, q).associate { it.titulo to it.renglones.map { r -> r.nombre } }
        assertEquals(listOf("Caída"), find("caida")["Entorno"]) // sin acento también
        assertEquals(3, find("COBERTURA").getValue("Cobertura").size) // por el título sale la tabla completa
        assertEquals(emptyMap(), find("zzz"))
        assertEquals(t.referencia.size + 1, find("").size)
    }
}
