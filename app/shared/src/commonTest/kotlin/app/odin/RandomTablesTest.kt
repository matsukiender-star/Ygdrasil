package app.odin

import app.odin.core.table.RandomTable
import app.odin.core.table.RandomTables
import app.odin.core.table.TableRow
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RandomTablesTest {
    @Test
    fun numbersAreReadOnlyWhenTheyRunFromOne() {
        assertEquals(listOf(TableRow("Lobos", 3), TableRow("Nada"), TableRow("Un oso", 2)), RandomTables.parse("1-3 Lobos\n4. Nada\n\n5–6: Un oso"))
        assertEquals(listOf(TableRow("3 goblins"), TableRow("2 lobos")), RandomTables.parse("3 goblins\n2 lobos"))
        assertEquals(listOf(TableRow("Goblins", 3), TableRow("Nada")), RandomTables.parse("Goblins x3\nNada"))
        assertEquals(100, RandomTable("t", "d100", RandomTables.parse("1-98 Nada\n99-00 Dragón")).faces)
    }

    @Test
    fun writingAndReadingGivesTheSameRows() {
        for (rows in listOf(
            listOf(TableRow("Lobos", 3), TableRow("Nada")), listOf(TableRow("a"), TableRow("b")),
            listOf(TableRow("1 lobo"), TableRow("2 lobos")), // sin cuidado se leerían como números
            listOf(TableRow("Flechas x20")),
        )) assertEquals(rows, RandomTables.parse(RandomTables.write(rows)))
        RandomTables.starters.forEach { assertEquals(it.rows, RandomTables.parse(RandomTables.write(it.rows)), it.name) }
    }

    @Test
    fun theNumberPicksItsRow() {
        val t = RandomTable("t", "T", listOf(TableRow("a", 2), TableRow("b")))
        assertEquals(listOf("a", "a", "b"), (1..3).map { RandomTables.rowAt(t, it).text })
    }

    @Test
    fun diceAndOtherTablesAreFilledIn() {
        val beasts = RandomTable("b", "Bestias", listOf(TableRow("{1d4+10} lobos")))
        val road = RandomTable("c", "Camino", listOf(TableRow("Salen [bestias] de @[Aria](e1)")))
        val text = RandomTables.roll(road, listOf(beasts, road), Random(1))!!.text
        assertTrue(Regex("""Salen 1[1-4] lobos de @\[Aria]\(e1\)""").matches(text), text)
        assertEquals(listOf("Dragones"), RandomTables.missing(RandomTable("x", "X", listOf(TableRow("[Dragones] o [Bestias]"))), listOf(beasts)))
    }

    @Test
    fun aTableThatCallsItselfStops() {
        val loop = RandomTable("l", "Vuelta", listOf(TableRow("más [Vuelta]")))
        assertTrue(RandomTables.roll(loop, listOf(loop))!!.text.endsWith("[Vuelta]"))
        assertEquals(null, RandomTables.roll(RandomTable("v", "Vacía"), emptyList()))
    }

    @Test
    fun startersSayWhereTheyComeFromAndFindTheirTables() {
        assertFalse(RandomTables.starters.isEmpty())
        RandomTables.starters.forEach {
            assertTrue(it.fuente.isNotBlank() && it.licencia.isNotBlank() && it.autor.isNotBlank(), it.name)
            assertEquals(emptyList(), RandomTables.missing(it, RandomTables.starters))
        }
    }
}
