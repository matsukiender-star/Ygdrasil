package app.odin

import app.odin.core.Dice
import app.odin.core.DiceFormula
import app.odin.core.DistanceUnit
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DiceTest {
    @Test
    fun parsesCommonFormulas() {
        assertEquals(DiceFormula(listOf(2 to 6), 3), DiceFormula.parse("2d6+3"))
        assertEquals(DiceFormula(listOf(1 to 20), -1), DiceFormula.parse("1d20 − 1"))
        assertEquals(DiceFormula(listOf(1 to 8), 0), DiceFormula.parse("d8"))
        assertEquals(DiceFormula(listOf(1 to 8, 2 to 6), 2), DiceFormula.parse("1d8 + 2d6 + 2"))
        assertEquals(DiceFormula(listOf(1 to 20), 2), DiceFormula.parse("+2"))
        assertEquals(DiceFormula(listOf(8 to 6), 0), DiceFormula.parse("8d6"))
        assertEquals("2d6+3", DiceFormula.parse("2d6+3").toString())
    }

    @Test
    fun findsTheFormulaInsideText() {
        assertEquals(DiceFormula(listOf(1 to 8), 3), DiceFormula.find("1d8+3 cortante"))
        assertEquals(DiceFormula(listOf(2 to 6, 1 to 4), 1), DiceFormula.find("Impacto: 2d6 + 1 + 1d4 de fuego"))
        assertNull(DiceFormula.find("sin dados"))
    }

    @Test
    fun rejectsWhatIsNotAFormula() {
        assertNull(DiceFormula.parse("Espada"))
        assertNull(DiceFormula.parse("1d7"))
        assertNull(DiceFormula.parse("200d6"))
        assertNull(DiceFormula.parse(""))
    }

    @Test
    fun rollStaysInRangeAndAddsTheModifier() {
        val f = DiceFormula.parse("3d6+2")!!
        val rnd = Random(7)
        repeat(300) {
            val r = Dice.roll("Daño", f, rnd)
            assertEquals(3, r.dice.size)
            assertTrue(r.dice.all { it.first == 6 && it.second in 1..6 })
            assertEquals(r.dice.sumOf { it.second } + 2, r.total)
        }
        assertTrue(Dice.roll("Daño", f, Random(1)).describe().startsWith("Daño: 3d6+2 = ["))
    }

    @Test
    fun distancesConvert() {
        assertEquals("9 m", DistanceUnit.METERS.format(30))
        assertEquals("6 casillas", DistanceUnit.SQUARES.format(30))
        assertEquals("1 casilla", DistanceUnit.SQUARES.format(5))
        assertEquals("9 m, nadar 6 m", DistanceUnit.METERS.convertText("30 pies, nadar 20 pies"))
        assertEquals("30 pies", DistanceUnit.FEET.convertText("30 pies"))
    }
}

class DiceShapesTest {
    @Test
    fun everyDieHasItsFacesPointingOut() {
        for ((sides, faces) in mapOf(4 to 4, 6 to 6, 8 to 8, 10 to 10, 12 to 12, 20 to 20)) {
            val fs = app.odin.core.DiceShapes.faces(sides)
            assertEquals(faces, fs.size, "d$sides")
            fs.forEach { f ->
                val n = app.odin.core.DiceShapes.normal(f)
                assertTrue(n dot app.odin.core.DiceShapes.center(f) > 0f, "d$sides: cara hacia dentro")
            }
        }
    }

    @Test
    fun alignTurnsAFaceToTheCamera() {
        val face = app.odin.core.DiceShapes.faces(20)[7]
        val r = app.odin.core.M3.align(app.odin.core.DiceShapes.normal(face), app.odin.core.V3(0f, 0f, 1f))
        val n = r * app.odin.core.DiceShapes.normal(face)
        assertTrue(n.z > 0.999f, "$n")
        val flipped = app.odin.core.M3.align(app.odin.core.V3(0f, 0f, -1f), app.odin.core.V3(0f, 0f, 1f)) * app.odin.core.V3(0f, 0f, -1f)
        assertTrue(flipped.z > 0.999f, "$flipped")
    }
}
