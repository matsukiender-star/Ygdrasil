package app.odin

import app.odin.core.system.Formula
import app.odin.core.system.FormulaEnv
import app.odin.core.system.FormulaError
import app.odin.core.system.FormulaFunction
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class FormulaTest {
    private val env = FormulaEnv(
        values = mapOf("valor" to 15.0, "nivel" to 5.0, "fue" to 8.0, "des" to 14.0),
        functions = mapOf("mod" to FormulaFunction(listOf("x"), Formula.parse("floor((x-10)/2)"))),
    )

    private fun eval(src: String) = Formula.parse(src).eval(env)

    @Test
    fun arithmeticAndPrecedence() {
        assertEquals(7.0, eval("1 + 2 * 3"))
        assertEquals(9.0, eval("(1 + 2) * 3"))
        assertEquals(-4.0, eval("-(2 + 2)"))
        assertEquals(2.5, eval("5 / 2"))
    }

    @Test
    fun builtins() {
        assertEquals(2.0, eval("floor((valor-10)/2)"))
        assertEquals(3.0, eval("2 + floor((nivel-1)/4)"))
        assertEquals(-1.0, eval("floor((fue-10)/2)"))
        assertEquals(3.0, eval("ceil(2.1)"))
        assertEquals(1.0, eval("min(4, 1, 9)"))
        assertEquals(9.0, eval("max(4, 1, 9)"))
        assertEquals(10.0, eval("si(nivel >= 5, 10, 20)"))
        assertEquals(20.0, eval("si(nivel > 5, 10, 20)"))
        assertEquals(1.0, eval("nivel == 5"))
    }

    @Test
    fun templateFunctions() {
        assertEquals(2.0, eval("mod(des)"))
        assertEquals(-1.0, eval("mod(fue)"))
        assertEquals(5.0, eval("mod(des) + 3"))
    }

    @Test
    fun diceRollWithinRangeAndAverageWithoutRandom() {
        val f = Formula.parse("1d20 + mod(des)")
        repeat(50) {
            val r = f.eval(env, Random(it))
            assertTrue(r in 3.0..22.0, "fuera de rango: $r")
        }
        assertEquals(12.5, f.average(env)) // 10.5 + 2
        assertTrue(f.hasDice)
        assertTrue(!Formula.parse("mod(des)").hasDice)
        assertEquals(7.0, Formula.parse("2d6").average(env))
    }

    @Test
    fun referencesAreListed() {
        assertEquals(setOf("des", "nivel"), Formula.parse("1d20 + mod(des) + nivel").references)
    }

    @Test
    fun errorsSayWhereAndWhat() {
        val e = assertFailsWith<FormulaError> { Formula.parse("1 + * 2") }
        assertEquals(4, e.position)
        assertFailsWith<FormulaError> { Formula.parse("floor(1") }
        assertFailsWith<FormulaError> { Formula.parse("2 3") }
        val unknown = assertFailsWith<FormulaError> { Formula.parse("sab + 1").eval(env) }
        assertTrue("sab" in unknown.message.orEmpty())
        val badFn = assertFailsWith<FormulaError> { Formula.parse("nada(2)").eval(env) }
        assertTrue("nada" in badFn.message.orEmpty())
    }
}
