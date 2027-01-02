package app.odin.core

import app.odin.core.api.CampaignApi
import app.odin.core.api.Audience
import app.odin.core.world.*
import app.odin.ui.DiceParty
import app.odin.ui.kit.*
import kotlin.random.Random
import kotlin.test.*

class CoverAndShelfTest {
    private fun b(id: String, wide: Boolean = false, kind: CoverKind = CoverKind.NOTE, dm: Boolean = false) = CoverBlock(id, kind, wide = wide, dmOnly = dm)

    @Test fun blocksFillRowsInPairs() {
        val l = listOf(b("a"), b("b"), b("c"), b("d", true), b("e"))
        assertEquals(listOf("ab", "c", "d", "e"), Cover.rows(l).map { r -> r.joinToString("") { it.id } })
        assertEquals("bacde", Cover.move(l, "b", -1).joinToString("") { it.id }); assertEquals(l, Cover.move(l, "a", -1)); assertEquals(l, Cover.move(l, "e", 1))
    }

    @Test fun theTableNeverSeesTheDmsBlocks() {
        val c = Campaign("c", "C", cover = listOf(b("a", dm = true), b("b"), b("h", kind = CoverKind.THREADS)))
        assertEquals(listOf("b"), TableView.mask(c).cover!!.map { it.id }); assertEquals(listOf("b"), CampaignApi.view(c, Audience.MESA).cover!!.map { it.id })
        assertNull(TableView.mask(Campaign("c", "C")).cover); assertTrue(Cover.of(Campaign("c", "C")).isNotEmpty())
    }

    @Test fun ownThemesTravelInAFile() {
        val t = OwnTheme("Mar", Backdrop.NIGHT, Accent.CYAN, "laton", "Yo")
        assertEquals(t, ThemeFile.read(ThemeFile.write(t)))
        assertNull(ThemeFile.read(ThemeFile.write(t.copy(texture = "../algo"))).texture)
        listOf("", "{}", "hola", ThemeFile.write(t).replace("CYAN", "NEON")).forEach { assertFailsWith<IllegalArgumentException>(it) { ThemeFile.read(it) } }
        assertNull(Campaign("c", "C").look); assertEquals(CampaignTheme.COSMIC, Campaign("c", "C", theme = CampaignTheme.COSMIC).look); assertEquals(t, Campaign("c", "C", theme = CampaignTheme.COSMIC, ownTheme = t).look)
    }

    @Test fun shelfOrders() {
        val l = listOf(Campaign("a", "zorro", createdAt = 3, updatedAt = 1), Campaign("b", "Árbol", createdAt = 1, updatedAt = 3), Campaign("c", "mar", createdAt = 2, updatedAt = 2, entries = listOf(Entry("e", Category.CREATURE, "Lobo"))))
        fun ids(s: ShelfSort, m: List<String> = emptyList()) = Shelf.sorted(l, s, m).joinToString("") { it.id }
        assertEquals("bca", ids(ShelfSort.RECENT)); assertEquals("acb", ids(ShelfSort.CREATED)); assertEquals('c', ids(ShelfSort.SIZE).first()); assertEquals("cba", ids(ShelfSort.MANUAL, listOf("c", "borrada")))
        assertEquals("bca", ids(ShelfSort.NAME), "el acento no manda el nombre al final")
        assertEquals(listOf("b", "c", "a"), Shelf.moved(listOf("a", "b", "c"), "a", "c")); assertEquals(listOf("c", "a", "b"), Shelf.moved(listOf("a", "b", "c"), "c", "a")); assertEquals(listOf("a"), Shelf.moved(listOf("a"), "x", "a"))
        assertEquals("c", Shelf.beasts(l, "lob").single().campaign.id); assertTrue(Shelf.beasts(l, "oso").isEmpty())
    }

    @Test fun partiesDoNotTouchTheRoll() {
        fun roll(f: String, seed: Int = 1) = Dice.roll("", DiceFormula.parse(f)!!, Random(seed))
        assertEquals(DiceParty.SIX_SEVEN, DiceParty.of(listOf(roll("67d6")))); assertEquals(DiceParty.SIX_SEVEN, DiceParty.of(listOf(roll("60d4+7d8+3"))))
        assertEquals(DiceParty.RAIN, DiceParty.of(listOf(roll("101d20")))); assertNull(DiceParty.of(listOf(roll("66d6")))); assertNull(DiceFormula.parse("102d6"))
        val twenty = generateSequence(0) { it + 1 }.map { roll("1d20", it) }.first { it.total == 20 }
        assertEquals(DiceParty.NATURAL_20, DiceParty.of(listOf(twenty))); assertNull(DiceParty.of(listOf(twenty.copy(target = 50)))); assertNull(DiceParty.of(emptyList()))
    }
}
