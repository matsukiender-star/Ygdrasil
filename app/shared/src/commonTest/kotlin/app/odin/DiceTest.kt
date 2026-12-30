package app.odin

import app.odin.core.Dice
import app.odin.core.DiceFormula
import app.odin.core.DiceRoll
import app.odin.core.RollMode
import app.odin.core.DistanceUnit
import app.odin.core.RollHistory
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
    fun advantageKeepsTheBestAndDisadvantageTheWorstOfTheSameTwoDice() {
        val plain = DiceRoll("Sigilo", DiceFormula.parse("1d20+3")!!, listOf(20 to 9), 12)
        val adv = plain.with(RollMode.ADVANTAGE, Random(1))
        val other = if (adv.dice.single().second == 9) adv.dropped!! else adv.dice.single().second
        assertEquals(maxOf(9, other) + 3, adv.total)
        assertEquals(minOf(9, other), adv.dropped)
        val dis = adv.with(RollMode.DISADVANTAGE)
        assertEquals(minOf(9, other) + 3, dis.total)
        assertEquals(adv, dis.with(RollMode.ADVANTAGE))
        assertEquals(adv, adv.with(RollMode.ADVANTAGE))
        // El daño y las tiradas de varios d20 no llevan ventaja.
        val damage = Dice.roll("Daño", DiceFormula.parse("2d6+3")!!)
        assertEquals(damage, damage.with(RollMode.ADVANTAGE))
        // De mil, la ventaja nunca queda por debajo del primer dado.
        val rnd = Random(7)
        repeat(1000) { val r = Dice.roll("", DiceFormula.parse("1d20")!!, rnd); assertTrue(r.with(RollMode.ADVANTAGE, rnd).total >= r.total) }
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

    @Test
    fun rollExpressionAndDetails() {
        assertEquals(listOf(4, 6, 8, 10, 12, 20, 100), Dice.QUICK_SIDES)
        val r = Dice.rollExpression("2d6+3", rnd = Random(3))!!
        assertEquals("2d6+3", r.displayLabel())
        assertTrue(r.detail().startsWith("2d6+3 = ["))
        assertEquals("${r.displayLabel()}: ${r.detail()} = ${r.total}", r.describe())
        assertEquals(r.dice.sumOf { it.second } + 3, r.total)

        val custom = Dice.rollExpression("1d20+5", label = "Ataque", rnd = Random(5))!!
        assertEquals("Ataque", custom.displayLabel())
        assertEquals(1, custom.dice.size)
        assertTrue(custom.dice[0].second in 1..20)

        assertNull(Dice.rollExpression(""))
        assertNull(Dice.rollExpression("texto sin dados"))
        assertNull(Dice.rollExpression("1d7"))
    }

    @Test
    fun rollHistoryKeepsNewestFirstRespectsMaxAndClears() {
        val h = RollHistory(maxSize = 3)
        val r1 = Dice.rollExpression("1d6", "Primera", Random(1))!!
        val r2 = Dice.rollExpression("1d8", "Segunda", Random(2))!!
        val r3 = Dice.rollExpression("1d10", "Tercera", Random(3))!!
        val r4 = Dice.rollExpression("1d20", "Cuarta", Random(4))!!
        h.record(listOf(r1))
        h.record(listOf(r2, r3))
        assertEquals(listOf("Segunda", "Tercera", "Primera"), h.entries.map { it.displayLabel() })
        h.record(listOf(r4))
        assertEquals(3, h.entries.size)
        assertEquals("Cuarta", h.entries.first().displayLabel())
        h.clear()
        assertTrue(h.entries.isEmpty())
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

    @Test
    fun transposeAndSlerpBehaveAsRotations() {
        val a = app.odin.core.M3.axis(app.odin.core.V3(1f, 0.5f, -0.3f), 1.1f)
        val id = a * a.transpose()
        assertTrue(kotlin.math.abs(id.m[0] - 1f) < 1e-4f && kotlin.math.abs(id.m[4] - 1f) < 1e-4f && kotlin.math.abs(id.m[8] - 1f) < 1e-4f)
        val b = app.odin.core.M3.axis(app.odin.core.V3(0f, 0f, 1f), 1.6f)
        val start = a.slerpTo(b, 0f)
        val end = a.slerpTo(b, 1f)
        val mid = a.slerpTo(b, 0.5f)
        val v = app.odin.core.V3(1f, 0f, 0f)
        assertTrue(((start * v) - (a * v)).len() < 1e-4f)
        assertTrue(((end * v) - (b * v)).len() < 1e-4f)
        assertTrue((mid * v).len() in 0.99f..1.01f)
    }
}
