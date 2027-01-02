package app.odin

import app.odin.core.*
import app.odin.core.system.*
import kotlinx.serialization.json.Json
import kotlin.random.Random
import kotlin.test.*

class OwnSystemTest {
    private val draft = SystemDraft(
        name = "Brumas", attributes = "Trato con bestias = 3\nAgilidad = 2", skills = "Sigilo = Agilidad\nDomar = Trato con bestias * 2 + 1\nCantar",
        derived = "Carga = 10 + Agilidad", resources = "Suerte = Agilidad + 1 | Noche larga", rests = "Siesta = mitad\nNoche larga = todo",
        states = "Aturdido = Pierde su turno.", fields = "Motivación\nApariencia = largo", check = "2d6", initiative = "1d6 + Agilidad", hp = "Aliento",
    )
    private fun pj(t: SystemTemplate, sheet: Map<String, String> = emptyMap()) =
        Campaign("c", "C", systemId = t.id, ownSystem = t, entries = listOf(Entry("a", Category.PLAYER, "Ana", sheet = sheet, stats = StatBlock(hitPoints = 10, currentHp = 3), player = PlayerProfile())))

    @Test fun aSystemWrittenByHandWorks() {
        val t = draft.build("propio", BuiltInSystems.universal)
        val c = pj(t, mapOf("agilidad" to "4", "cantar" to "7"))
        val e = c.entries.single()
        assertEquals("Brumas", c.rules.nombre)
        assertEquals(listOf(4, 7, 7, 14, 4), listOf(c.checkValue(e, "Sigilo"), c.checkValue(e, "domar"), c.checkValue(e, "Cantar"), t.computeFor(e)["carga"]!!.toInt(), c.checkValue(e, "Agilidad")))
        assertEquals(5, PartyRest.resourceMax(t, e, "suerte"))
        assertEquals("1d6+4", SystemRegistry.rollable(t, t.combate.iniciativa, t.computeFor(e)).toString())
        assertEquals(10, PartyRest.rest(c, "a", "noche_larga", 1).entries.single().stats!!.effectiveHp())
        assertEquals("Aliento", t.term("hp").nombre)
        // Se vuelve a abrir en el editor igual que se escribió, y se guarda y se lee de un archivo sin cambiar.
        assertEquals(t, SystemDraft.of(t).build("propio", t))
        assertEquals(t, SystemRegistry.checked(SystemRegistry.parse(SystemRegistry.write(t))))
        assertEquals(t, Json.decodeFromString(Campaign.serializer(), Json.encodeToString(Campaign.serializer(), c)).ownSystem)
    }

    @Test fun mistakesAreExplainedInsteadOfBreakingTheSheet() {
        fun fails(d: SystemDraft) = assertFailsWith<TemplateError> { d.build("x", BuiltInSystems.universal) }.message!!
        assertTrue("fuerza" in fails(draft.copy(derived = "Carga = Fuerza * 2")))
        assertTrue("Agilidad" in fails(draft.copy(attributes = "Agilidad = mucha")))
        assertTrue("Luna" in fails(draft.copy(resources = "Suerte = 1 | Luna")))
        assertTrue("dado" in fails(draft.copy(check = "moneda")))
        assertTrue("repetido" in fails(draft.copy(skills = "Agilidad")))
        fails(draft.copy(attributes = "")); fails(draft.copy(name = " ")); fails(draft.copy(derived = "A = B\nB = A"))
    }

    @Test fun theBuiltInsCanBeEditedAndCalculated() {
        for (t in listOf(BuiltInSystems.universal, BuiltInSystems.percentil, BuiltInSystems.pf2e)) {
            assertTrue(t.isGeneric); SystemRegistry.checked(t); SystemDraft.of(t).build("propio", t)
        }
        assertFalse(BuiltInSystems.dnd5e2024.isGeneric)
        val p = BuiltInSystems.percentil
        val v = p.computeFor(Entry("a", Category.PLAYER, "Ana", sheet = mapOf("reflejos" to "14", "observar" to "60")))
        assertEquals(listOf(28.0, 60.0, 70.0), listOf(v["esquivar"], v["observar"], v["res_reflejos"]))
    }

    @Test fun pathfinderAddsTheLevelOnlyWhenTrained() {
        val v = BuiltInSystems.pf2e.computeFor(Entry("a", Category.PLAYER, "Ana", sheet = mapOf("nivel" to "5", "destreza" to "4", "sabiduria" to "-1", GRADE + "sigilo" to "experto", GRADE + "voluntad" to "entrenado")))
        assertEquals(listOf(13.0, 4.0, 6.0, 9.0), listOf(v["sigilo"], v["acrobacias"], v["voluntad"], v["cd_de_percepcion"]))
        assertTrue(BuiltInSystems.pf2e.combate.estados.any { it.id == "asustado" && it.niveles == 4 })
    }

    @Test fun rollingUnderSaysHowItWent() {
        fun roll(total: Int, target: Int) = DiceRoll("x", DiceFormula.parse("1d100")!!, listOf(100 to total), total, target = target).outcome
        assertEquals(listOf("Fallo", "Éxito", "Éxito difícil", "Éxito extremo"), listOf(roll(51, 50), roll(50, 50), roll(25, 50), roll(10, 50)))
        assertNull(Dice.roll("x", DiceFormula.parse("1d20")!!, Random(1)).outcome)
    }

    @Test fun theSystemTravelsWithThePlayerFileAndTheNumbersComeBack() {
        val t = draft.build("propio", BuiltInSystems.universal)
        val c = pj(t, mapOf("agilidad" to "2"))
        val dm = c.entries.single()
        val f = PlayerExchange.read(PlayerExchange.export(dm, "C", 1, rules = c))
        assertEquals(t, f.ownSystem); assertEquals("propio", f.systemId)
        val back = PlayerExchange.merge(dm, f.entry.copy(sheet = mapOf("agilidad" to "5", "campo_motivacion" to "Volver")), 2)
        assertEquals("5", back.sheet["agilidad"])
        assertEquals(setOf("Agilidad", "Motivacion"), PlayerDiff.diff(dm, back).map { it.label }.toSet())
    }
}
