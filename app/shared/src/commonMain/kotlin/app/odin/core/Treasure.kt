package app.odin.core

/** Un tesoro ya tirado: dinero en cobre y objetos listos para el inventario. */
data class Treasure(val copper: Long, val items: List<InventoryItem>)

/** Cantidades propias (el SRD no trae tablas de tesoro): crecen con el nivel y el DM las cambia antes de entregarlas. */
object Treasures {
    enum class Size(val label: String, internal val coins: Int, internal val goods: IntRange, internal val magic: Int) {
        POCKETS("Bolsillos", 1, 0..1, 5), CHEST("Cofre", 8, 1..3, 35), LAIR("Guarida", 30, 2..5, 90)
    }

    /** Oro promedio de unos bolsillos en los niveles 1 a 4, 5 a 10, 11 a 16 y 17 a 20. */
    private val gold = listOf(8, 45, 220, 900)
    private val goods = listOf(
        "Anillo de plata con una inicial" to 25, "Copa de peltre con piedras falsas" to 15, "Collar de ámbar" to 60, "Estatuilla de jade" to 120, "Candelabro de plata" to 90, "Tapiz de una batalla perdida" to 150,
        "Puñado de granates" to 100, "Perla negra" to 300, "Máscara de oro batido" to 450, "Corona de un reino que ya no existe" to 1200, "Zafiro del tamaño de un huevo" to 1000, "Cofre de sándalo con marfil" to 250, "Rubí en bruto" to 700, "Libro de horas iluminado" to 180,
    )

    fun tier(level: Int): Int = when { level < 5 -> 0; level < 11 -> 1; level < 17 -> 2; else -> 3 }

    fun roll(level: Int, size: Size, r: SeededRandom): Treasure {
        val t = tier(level)
        val average = gold[t] * size.coins
        val copper = (average * r.int(50, 150)).toLong() + r.int(0, 99)
        val fair = goods.filter { it.second <= maxOf(25, average * 2) && it.second >= average / 60 }.ifEmpty { goods.takeLast(3) }
        val things = List(r.int(size.goods.first, size.goods.last)) { r.pick(fair) }.groupBy { it }.map { (g, n) ->
            InventoryItem(newId("inv"), g.first, n.size, profile = ItemProfile(type = ItemType.TREASURE, price = "${g.second} po"))
        }
        val magic = List(if (r.int(1, 100) <= size.magic) (if (size == Size.LAIR) r.int(1, 2) else 1) else 0) {
            val rarity = listOf(Rarity.COMMON, Rarity.UNCOMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.VERY_RARE)[(t + r.int(0, 1)).coerceAtMost(4)]
            val g = CampaignGenerators.roll(GenState(GeneratorKind.LOOT, mapOf("rarity" to rarity.label), setOf("rarity")), seedFor = { r.nextInt() })
            CampaignGenerators.toEntry(g, 0).let { InventoryItem(newId("inv"), it.name, 1, profile = it.item) }
        }
        return Treasure(copper, things + magic)
    }

    /** Lo guarda en el inventario de una ficha. */
    fun give(c: Campaign, t: Treasure, entryId: String, now: Long): Campaign {
        var x = t.items.fold(c) { acc, i -> InventoryOps.addItem(acc, entryId, i, now) }
        Money.purse(c, t.copper).forEach { (n, q) -> x = InventoryOps.moveMoney(x, entryId, n, q, "Tesoro", now) }
        return x
    }
}
