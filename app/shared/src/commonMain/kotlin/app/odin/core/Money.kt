package app.odin.core

/** Cuentas con las monedas de la campaña. Todo se compara en piezas de cobre. */
object Money {
    /** Cuánto vale en cobre una moneda por su nombre o abreviatura; null si no es de las conocidas. */
    fun value(name: String): Int? = name.trim().lowercase().removeSuffix(".").let { n ->
        when {
            n.startsWith("platino") || n.startsWith("plat.") || n == "ppt" || n == "pl" -> 1000
            n.startsWith("oro") || n == "po" -> 100
            n.startsWith("electr") || n == "pe" -> 50
            n.startsWith("plata") || n == "pp" -> 10
            n.startsWith("cobre") || n == "pc" -> 1
            else -> null
        }
    }

    /** Las monedas de la campaña que se pueden cambiar entre sí, de la más cara a la más barata. */
    fun coins(c: Campaign): List<Pair<String, Int>> = c.currencies.mapNotNull { n -> value(n)?.let { n to it } }.sortedByDescending { it.second }

    private val amount = Regex("""(\d+(?:[.,\s]\d{3}(?!\d))*(?:[.,]\d+)?)\s*(\p{L}+)""")

    /** «15 po», «1,500 po», «2 po y 5 pp» en cobre; null si no dice ningún precio. */
    fun price(text: String): Long? = amount.findAll(text).mapNotNull { m ->
        val unit = value(m.groupValues[2]) ?: return@mapNotNull null
        val n = m.groupValues[1].replace(Regex("""[.,\s](?=\d{3}(?!\d))"""), "").replace(',', '.').toDoubleOrNull() ?: return@mapNotNull null
        kotlin.math.round(n * unit).toLong()
    }.toList().takeIf { it.isNotEmpty() }?.sum()

    fun worth(c: Campaign, inv: Inventory): Long = coins(c).sumOf { (n, v) -> (inv.money[n] ?: 0).toLong() * v }

    /** [copper] en las monedas de la campaña, con las menos piezas posibles. Lo que no alcance para la moneda más chica se pierde. */
    fun purse(c: Campaign, copper: Long): Map<String, Int> {
        var left = copper
        return buildMap { for ((n, v) in coins(c)) { val k = (left / v).toInt(); if (k > 0) put(n, k); left -= k.toLong() * v } }
    }

    /** «3 Oro y 5 Plata». */
    fun text(c: Campaign, copper: Long): String = purse(c, copper).entries.map { "${it.value} ${it.key}" }.let { p ->
        if (p.size < 2) p.firstOrNull() ?: "nada" else p.dropLast(1).joinToString(", ") + " y " + p.last()
    }

    /** Hacia arriba, hasta algo que se pueda pagar con las monedas de la campaña. */
    fun payable(c: Campaign, copper: Long): Long { val min = (coins(c).lastOrNull()?.second ?: 1).toLong(); return (copper + min - 1) / min * min }

    /** Cuánto cambia cada moneda al pagar [copper]: negativo lo que sale, positivo el cambio que regresa. null si no alcanza. */
    fun pay(c: Campaign, inv: Inventory, copper: Long): Map<String, Int>? {
        if (worth(c, inv) < copper) return null
        val out = mutableMapOf<String, Int>()
        var left = copper
        val coins = coins(c)
        for ((n, v) in coins) { val k = minOf((inv.money[n] ?: 0).toLong(), left / v).toInt(); if (k > 0) out[n] = -k; left -= k.toLong() * v }
        if (left > 0) {
            val (n, v) = coins.asReversed().first { (n, v) -> v > left && (inv.money[n] ?: 0) + (out[n] ?: 0) > 0 }
            out[n] = (out[n] ?: 0) - 1
            purse(c, v - left).forEach { (k, q) -> out[k] = (out[k] ?: 0) + q }
        }
        return out.filterValues { it != 0 }
    }
}

/** Comprar y vender en una tienda: se mueven los objetos y el dinero en un solo paso. */
object ShopSale {
    /** Precio de una pieza en cobre: el de su ficha o su perfil, con el ajuste de regateo en [percent]. null si no tiene precio. */
    fun unitPrice(c: Campaign, item: InventoryItem, percent: Int): Long? {
        val text = item.profile?.price?.ifBlank { null } ?: c.entries.firstOrNull { it.id == item.itemEntryId }?.item?.price ?: return null
        return Money.price(text)?.let { (it * percent + 99) / 100 }
    }

    fun total(c: Campaign, from: Entry, cart: Map<String, Int>, percent: Int): Long =
        from.inventory.items.sumOf { (unitPrice(c, it, percent) ?: 0) * (cart[it.id] ?: 0).coerceIn(0, it.quantity) }.let { Money.payable(c, it) }

    /**
     * [buyerId] se lleva de [sellerId] lo que dice [cart] (renglón a cantidad). Si el que paga es la tienda ([shopPays]) y no le alcanza,
     * igual paga: el dinero de una tienda es el que el DM quiera.
     */
    fun sell(c: Campaign, sellerId: String, buyerId: String, cart: Map<String, Int>, percent: Int, shopPays: Boolean, now: Long): Campaign {
        val seller = c.entries.first { it.id == sellerId }
        val buyer = c.entries.first { it.id == buyerId }
        require(Money.coins(c).isNotEmpty()) { "Las monedas de esta campaña no tienen cambio conocido; usa Intercambiar" }
        val total = total(c, seller, cart, percent)
        val change = Money.pay(c, buyer.inventory, total)
        require(change != null || shopPays) { "A ${buyer.name} no le alcanza: cuesta ${Money.text(c, total)}" }
        var x = InventoryOps.trade(c, sellerId, buyerId, TradeOffer(cart.filterValues { it > 0 }), TradeOffer(), now)
        fun move(id: String, coins: Map<String, Int>, note: String) = coins.forEach { (n, q) -> if (q != 0) x = InventoryOps.moveMoney(x, id, n, q, note, now) }
        if (total == 0L) return x
        move(buyerId, change ?: buyer.inventory.money.filter { (n, q) -> q > 0 && Money.value(n) != null }.mapValues { -it.value }, "Compra a ${seller.name}")
        move(sellerId, Money.purse(c, total), "Venta a ${buyer.name}")
        return x
    }
}
