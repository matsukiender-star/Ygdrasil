package app.odin

import app.odin.core.system.SystemRegistry
import app.odin.core.system.computeFor
import app.odin.core.system.TemplateError
import app.odin.core.system.term
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SystemTemplateTest {
    /** Sistema de mentira estilo d100: sin modificadores, habilidades en porcentaje, nombres propios. */
    private val d100 = """
        {
          "id": "prueba-d100", "nombre": "Percentil de prueba", "licencia": "CC0", "autor": "Ygdrasil",
          "vocabulario": { "hp": { "nombre": "Aguante", "corto": "AG" } },
          "atributos": [
            { "id": "fue", "nombre": "Fuerza", "inicial": 50 },
            { "id": "des", "nombre": "Destreza", "inicial": 50 }
          ],
          "habilidades": [ { "id": "esquivar", "nombre": "Esquivar", "atributo": "des", "total": "floor(des / 2) + entrenado" } ],
          "derivados": [ { "id": "aguante", "formula": "floor((fue + des) / 10)" } ],
          "dados": { "prueba": "1d100", "lectura": "bajo" }
        }
    """.trimIndent()

    private val d20 = """
        {
          "id": "prueba-d20", "nombre": "d20 de prueba",
          "funciones": [ { "nombre": "mod", "parametros": ["x"], "formula": "floor((x-10)/2)" } ],
          "atributos": [ { "id": "des", "nombre": "Destreza", "modificador": "mod(valor)" } ],
          "entrenamiento": [ { "id": "no", "nombre": "Sin", "suma": "0" }, { "id": "si", "nombre": "Competente", "suma": "bc" } ],
          "habilidades": [ { "id": "sigilo", "nombre": "Sigilo", "atributo": "des" } ],
          "derivados": [
            { "id": "bc", "formula": "2 + floor((nivel-1)/4)" },
            { "id": "pasiva", "formula": "10 + sigilo" }
          ]
        }
    """.trimIndent()

    @Test
    fun anotherSystemWorksWithoutCode() {
        val t = SystemRegistry.parse(d100)
        assertEquals("AG", t.term("hp").corto)
        val v = SystemRegistry.compute(t, mapOf("fue" to 60.0, "des" to 40.0, "entrenado" to 10.0))
        assertEquals(30.0, v.getValue("esquivar"))
        assertEquals(10.0, v.getValue("aguante"))
        assertEquals("1d100", t.dados.prueba)
    }

    /** Una ficha de otro sistema guarda sus valores en `sheet` y el motor los lee de ahí. */
    @Test
    fun otherSystemReadsTheGenericSheet() {
        val t = SystemRegistry.parse(d100)
        val e = app.odin.core.Entry("x", app.odin.core.Category.CHARACTER, "Ana", sheet = mapOf("fue" to "60", "sheet.des" to "40", "entrenado" to "10"))
        val v = t.computeFor(e)
        assertEquals(30.0, v.getValue("esquivar"))
        assertEquals(10.0, v.getValue("aguante"))
    }

    @Test
    fun d20SkillsUseModifierAndTraining() {
        val t = SystemRegistry.parse(d20)
        // Des 14 (+2), nivel 5 (bc 3), competente en sigilo: 2 + 3 = 5; pasiva 15.
        val v = SystemRegistry.compute(t, mapOf("des" to 14.0, "nivel" to 5.0), training = mapOf("sigilo" to "si"))
        assertEquals(2.0, v.getValue("mod_des"))
        assertEquals(3.0, v.getValue("bc"))
        assertEquals(5.0, v.getValue("sigilo"))
        assertEquals(15.0, v.getValue("pasiva"))
        val sinEntrenar = SystemRegistry.compute(t, mapOf("des" to 14.0, "nivel" to 5.0))
        assertEquals(2.0, sinEntrenar.getValue("sigilo"))
    }

    @Test
    fun unknownTermFallsBackToItsId() {
        assertEquals("cr", SystemRegistry.parse(d100).term("cr").nombre)
    }

    @Test
    fun validationCatchesMistakes() {
        val badFormula = d20.replace("2 + floor((nivel-1)/4)", "2 + * 4")
        assertTrue("bc" in assertFailsWith<TemplateError> { SystemRegistry.parse(badFormula) }.message.orEmpty())
        val dup = d100.replace("\"id\": \"des\"", "\"id\": \"fue\"")
        assertTrue("repetido" in assertFailsWith<TemplateError> { SystemRegistry.parse(dup) }.message.orEmpty())
        val cycle = d20.replace("\"2 + floor((nivel-1)/4)\"", "\"pasiva - 10\"")
        assertTrue("ciclo" in assertFailsWith<TemplateError> { SystemRegistry.parse(cycle) }.message.orEmpty())
        val missingAttr = d20.replace("\"atributo\": \"des\"", "\"atributo\": \"sab\"")
        assertTrue("sab" in assertFailsWith<TemplateError> { SystemRegistry.parse(missingAttr) }.message.orEmpty())
        assertFailsWith<TemplateError> { SystemRegistry.parse("{ no es json") }
    }
}
