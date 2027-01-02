package app.odin

import app.odin.core.*
import app.odin.core.table.InfiniteDie
import app.odin.core.table.Markov
import kotlin.test.*

class MakersTest {
    private fun item(id: String, name: String, n: Int, price: String) = InventoryItem(id, name, n, profile = ItemProfile(price = price))
    private fun camp(vararg money: Pair<String, Int>, currencies: List<String> = listOf("Oro", "Plata", "Cobre")) = Campaign("c", "x", currencies = currencies, entries = listOf(
        Entry("s", Category.SHOP, "Forja", inventory = Inventory(listOf(item("i1", "Daga", 3, "2 po"), item("i2", "Clavo", 20, "5 pc"), item("i3", "Adorno", 1, "")))),
        Entry("p", Category.PLAYER, "Ana", inventory = Inventory(listOf(item("p1", "Rubí", 1, "50 po")), money = mapOf(*money))),
    ))
    private fun Campaign.purse(id: String) = Money.worth(this, entries.first { it.id == id }.inventory)

    @Test fun readsPrices() {
        assertEquals(listOf<Long?>(1500, 150_000, 150_000, 250, 50, 20, null, 3000, null), listOf("15 po", "1,500 po", "1.500 po", "2 po y 5 pp", "0.5 po", "2 pp", "caro", "3 ppt", "7 conchas").map(Money::price))
    }

    @Test fun buyingPaysWithChangeAndMovesTheGoods() {
        val c = camp("Oro" to 3, "Plata" to 2)
        val x = ShopSale.sell(c, "s", "p", mapOf("i1" to 1, "i2" to 3), 100, false, 1)
        val (s, p) = x.entries
        assertEquals(2, s.inventory.items.first { it.name == "Daga" }.quantity); assertEquals(listOf("Rubí" to 1, "Daga" to 1, "Clavo" to 3), p.inventory.items.map { it.name to it.quantity })
        assertEquals(320L - 215, x.purse("p")); assertEquals(215, x.purse("s")); assertTrue(p.inventory.money.values.all { it >= 0 })
        assertEquals(320, x.purse("p") + x.purse("s"), "no se crea ni se pierde dinero")
        assertFailsWith<IllegalArgumentException> { ShopSale.sell(c, "s", "p", mapOf("i1" to 2), 100, false, 1) }
        assertFailsWith<IllegalArgumentException> { ShopSale.sell(c, "s", "p", mapOf("i1" to 99), 200, false, 1) }
    }

    @Test fun sellingHaggleAndOddCurrencies() {
        val c = camp("Oro" to 1)
        val x = ShopSale.sell(c, "p", "s", mapOf("p1" to 1), 50, true, 1)
        assertEquals(100L + 2500, x.purse("p")); assertEquals(0, x.purse("s"))
        // Solo hay oro: 5 pc se redondean a una pieza.
        val gold = camp("Oro" to 1, currencies = listOf("Oro"))
        assertEquals(0, ShopSale.sell(gold, "s", "p", mapOf("i2" to 1), 100, false, 1).purse("p"))
        assertFailsWith<IllegalArgumentException> { ShopSale.sell(camp("Conchas" to 9, currencies = listOf("Conchas")), "s", "p", mapOf("i2" to 1), 100, false, 1) }
    }

    @Test fun payingAlwaysAddsUp() {
        val r = SeededRandom(7)
        repeat(300) {
            val c = camp("Oro" to r.int(0, 5), "Plata" to r.int(0, 12), "Cobre" to r.int(0, 12)); val inv = c.entries[1].inventory; val cost = r.int(0, 600).toLong()
            val d = Money.pay(c, inv, cost)
            if (Money.worth(c, inv) < cost) assertNull(d) else {
                assertEquals(-cost, d!!.entries.sumOf { it.value.toLong() * Money.value(it.key)!! }); d.forEach { (n, q) -> assertTrue((inv.money[n] ?: 0) + q >= 0) }
            }
        }
    }

    @Test fun inventsNewNames() {
        for ((base, list) in NpcGenerator.nameBases) {
            val n = Markov.names(list, 12, SeededRandom(3))
            assertTrue(n.size >= 5, "$base: $n"); assertTrue(n.none { it in list }); assertEquals(n.size, n.toSet().size); assertEquals(n, Markov.names(list, 12, SeededRandom(3)))
        }
        assertTrue(Markov.names(listOf("Ana", "Bo"), 5, SeededRandom(1)).isEmpty()); assertTrue(Markov.names(List(5) { "Ana" }, 5, SeededRandom(1)).isEmpty())
    }

    @Test fun citiesScaleWithTheirPeople() {
        repeat(40) { s -> for (pop in listOf(20, 150, 1200, 9000, 60000)) { val x = Cities.roll("X", pop, SeededRandom(s)); assertEquals(100, x.people.sumOf { it.second }, x.people.toString()); assertTrue(x.guards >= 1) } }
        val big = Cities.roll("Gran", 30000, SeededRandom(1)); val small = Cities.roll("Chica", 120, SeededRandom(1))
        assertEquals("Gran ciudad", big.size); assertEquals("Aldea", small.size); assertTrue(big.trades.sumOf { it.second } > 50 * small.trades.sumOf { it.second }.coerceAtLeast(1))
        val place = Cities.toEntry(big, 1); val shops = Cities.shops(big, place, 1)
        assertEquals(ShopGenerator.shopTypes.size, shops.size); assertTrue(shops.all { it.placeId == place.id && it.inventory.items.isNotEmpty() && ShopSale.unitPrice(Campaign("c", "x"), it.inventory.items[0], 100) != null })
    }

    @Test fun treasureGrowsAndIsGivenOut() {
        fun average(level: Int, size: Treasures.Size) = (1..60).sumOf { Treasures.roll(level, size, SeededRandom(it)).copper } / 60
        assertTrue(average(1, Treasures.Size.POCKETS) < average(1, Treasures.Size.CHEST)); assertTrue(average(3, Treasures.Size.LAIR) < average(12, Treasures.Size.LAIR))
        val t = Treasures.roll(8, Treasures.Size.LAIR, SeededRandom(2)); val x = Treasures.give(camp(), t, "p", 1)
        assertEquals(t.copper, x.purse("p")); assertEquals(t.items.sumOf { it.quantity } + 1, x.entries[1].inventory.items.sumOf { it.quantity })
    }

    @Test fun theInfiniteDieMixesTheCampaign() {
        assertTrue(listOf("inf", "Infinito", " infi ", "dinf", "1d infinit".replace(" ", "")).all(InfiniteDie::wakes)); assertFalse(InfiniteDie.wakes("1d20")); assertFalse(InfiniteDie.wakes("info"))
        val c = Campaign("c", "x", entries = listOf(Entry("a", Category.CHARACTER, "Bram"), Entry("l", Category.PLACE, "Puerto")))
        var used = false
        repeat(80) { s ->
            val e = InfiniteDie.roll(c, SeededRandom(s), 1); val x = InfiniteDie.save(c, e, 1)
            assertFalse('{' in e.text); used = used || "@[Bram](a)" in e.text
            val ids = x.entries.map { it.id }.toSet()
            Regex("""]\(([^)]+)\)""").findAll(e.text).forEach { assertTrue(it.groupValues[1] in ids) }
            assertTrue(x.entries.drop(2).all { InfiniteDie.TAG in it.tags })
        }
        assertTrue(used)
    }
}
