package app.odin.core

/** Oferta de un lado en un intercambio estilo Pokémon: objetos (itemId -> cantidad) y dinero (moneda -> monto). */
data class TradeOffer(
    val items: Map<String, Int> = emptyMap(),
    val money: Map<String, Int> = emptyMap(),
) {
    fun isEmpty(): Boolean = items.values.none { it > 0 } && money.values.none { it > 0 }
}

/**
 * Cambios al inventario de PJ, NPC y criaturas. Funciones puras como [CampaignOps]: la pantalla las llama dentro de
 * `state.update`, así un cambio se deshace entero con Ctrl+Z. Los errores son `IllegalArgumentException` con un
 * mensaje que se le puede enseñar a la persona.
 */
object InventoryOps {
    private const val MAX_QUANTITY = 9999
    private const val MAX_MONEY = 9_999_999

    fun addItem(c: Campaign, entryId: String, item: InventoryItem, now: Long): Campaign =
        editItems(c, entryId, now) { it + clamp(item) }

    fun updateItem(c: Campaign, entryId: String, item: InventoryItem, now: Long): Campaign =
        editItems(c, entryId, now) { items -> items.map { if (it.id == item.id) clamp(item) else it } }

    fun removeItem(c: Campaign, entryId: String, itemId: String, now: Long): Campaign =
        editItems(c, entryId, now) { items -> items.filter { it.id != itemId } }

    fun setMoney(c: Campaign, entryId: String, currency: String, amount: Int, now: Long): Campaign =
        edit(c, entryId, now) { it.copy(money = it.money + (currency to amount.coerceIn(0, MAX_MONEY))) }

    /**
     * Suma los objetos de una lista pegada a mano a los renglones sin enlace del mismo nombre (sin distinguir
     * mayúsculas) o crea renglones nuevos. Las cantidades se limitan a 1..[MAX_QUANTITY].
     */
    fun addFromText(c: Campaign, entryId: String, text: String, now: Long): Campaign {
        val parsed = ItemListParser.parse(text)
        if (parsed.isEmpty()) return c
        return editItems(c, entryId, now) { items ->
            var rows = items
            for ((rawName, rawQuantity) in parsed) {
                val name = rawName.trim()
                if (name.isEmpty()) continue
                val quantity = rawQuantity.coerceIn(1, MAX_QUANTITY)
                val index = rows.indexOfFirst { it.itemEntryId == null && it.name.trim().equals(name, ignoreCase = true) }
                rows = if (index >= 0) {
                    rows.mapIndexed { i, row ->
                        if (i == index) row.copy(quantity = (row.quantity + quantity).coerceAtMost(MAX_QUANTITY)) else row
                    }
                } else {
                    rows + InventoryItem(newId("inv"), name, quantity)
                }
            }
            rows
        }
    }

    /** Agrega un renglón copiado de un objeto base ("Arco largo") con otro nombre ("Arco básico"). */
    fun addFromBase(c: Campaign, entryId: String, name: String, baseName: String, profile: ItemProfile, now: Long): Campaign =
        addItem(c, entryId, InventoryItem(newId("inv"), name.trim().ifBlank { baseName }, profile = profile, baseName = baseName), now)

    /** Gasta (negativo) o recibe dinero y lo anota en el registro con la sesión más reciente. */
    fun moveMoney(c: Campaign, entryId: String, currency: String, delta: Int, note: String, now: Long): Campaign {
        if (delta == 0) return c
        val e = entryOf(c, entryId)
        val have = e.inventory.money[currency] ?: 0
        require(have + delta >= 0) { "${e.name} solo tiene $have $currency" }
        val total = (have.toLong() + delta).coerceAtMost(MAX_MONEY.toLong()).toInt()
        if (total == have) return c // ya está en el tope: no se anota un movimiento de 0
        val log = MoneyEntry(newId("mov"), currency, total - have, note.trim(), now, c.sessions.maxOfOrNull { it.number })
        return edit(c, entryId, now) { it.copy(money = it.money + (currency to total), ledger = it.ledger + log) }
    }

    /** Fija la cantidad exacta y anota la diferencia como "Ajuste". */
    fun setMoneyExact(c: Campaign, entryId: String, currency: String, amount: Int, now: Long): Campaign {
        val have = entryOf(c, entryId).inventory.money[currency] ?: 0
        return moveMoney(c, entryId, currency, amount.coerceIn(0, MAX_MONEY) - have, "Ajuste", now)
    }

    /**
     * Pasa [quantity] (limitada a 1..lo que hay) del renglón [itemId] de [fromId] a [toId]. En el destino se junta
     * con un renglón igual (mismo enlace, o mismo nombre si los dos van sin enlace) y se queda la nota del destino.
     */
    fun give(c: Campaign, fromId: String, itemId: String, toId: String, quantity: Int, now: Long): Campaign {
        require(fromId != toId) { "No se puede dar a la misma ficha" }
        val from = entryOf(c, fromId)
        val to = entryOf(c, toId)
        require(to.category.hasInventory) { "La ficha de tipo ${to.category.singular} no lleva inventario" }
        val row = from.inventory.items.firstOrNull { it.id == itemId } ?: throw IllegalArgumentException("Ese objeto ya no está")
        require(row.quantity >= 1) { "No queda ninguno de ese objeto" }
        val same = to.inventory.items.firstOrNull { sameThing(it, row) }
        // Si el destino ya está lleno, solo pasa lo que cabe: nunca se pierden unidades en el camino.
        val room = MAX_QUANTITY - (same?.quantity ?: 0)
        require(room >= 1) { "${to.name} ya no puede cargar más de ese objeto" }
        val n = quantity.coerceIn(1, minOf(row.quantity, room))
        val left = if (n >= row.quantity) from.inventory.items.filter { it.id != itemId }
        else from.inventory.items.map { if (it.id == itemId) it.copy(quantity = it.quantity - n) else it }
        val arrived = if (same != null) {
            to.inventory.items.map { if (it.id == same.id) it.copy(quantity = it.quantity + n) else it }
        } else {
            to.inventory.items + row.copy(id = newId("inv"), quantity = n)
        }
        val moved = editItems(c, fromId, now) { left }
        return editItems(moved, toId, now) { arrived }
    }

    /**
     * Intercambio atómico estilo Pokémon entre [leftId] y [rightId]: mueve objetos y dinero de ambos lados
     * en una sola operación (un solo paso de deshacer).
     */
    fun trade(
        c: Campaign,
        leftId: String,
        rightId: String,
        leftOffer: TradeOffer,
        rightOffer: TradeOffer,
        now: Long,
    ): Campaign {
        require(leftId != rightId) { "Elige dos fichas distintas para intercambiar" }
        require(!leftOffer.isEmpty() || !rightOffer.isEmpty()) { "Agrega al menos un objeto o moneda al intercambio" }
        val left = entryOf(c, leftId)
        val right = entryOf(c, rightId)
        require(left.category.hasInventory || left.category == Category.PLACE) { "${left.name} no lleva inventario" }
        require(right.category.hasInventory || right.category == Category.PLACE) { "${right.name} no lleva inventario" }

        // Validaciones previas de dinero y cantidades para que todo sea atómico.
        for ((cur, amt) in leftOffer.money) if (amt > 0) require((left.inventory.money[cur] ?: 0) >= amt) { "${left.name} no tiene $amt $cur" }
        for ((cur, amt) in rightOffer.money) if (amt > 0) require((right.inventory.money[cur] ?: 0) >= amt) { "${right.name} no tiene $amt $cur" }

        // Capturar instantáneas de los renglones antes de mover para evitar interferencia si ambos ofrecen objetos del mismo nombre.
        val leftRows = leftOffer.items.filterValues { it > 0 }.map { (id, qty) ->
            val row = left.inventory.items.firstOrNull { it.id == id } ?: throw IllegalArgumentException("Un objeto de ${left.name} ya no está")
            row to qty.coerceIn(1, row.quantity)
        }
        val rightRows = rightOffer.items.filterValues { it > 0 }.map { (id, qty) ->
            val row = right.inventory.items.firstOrNull { it.id == id } ?: throw IllegalArgumentException("Un objeto de ${right.name} ya no está")
            row to qty.coerceIn(1, row.quantity)
        }

        fun applyTransfers(start: List<InventoryItem>, outMap: Map<String, Int>, incoming: List<Pair<InventoryItem, Int>>): List<InventoryItem> {
            val remaining = start.mapNotNull { row ->
                val giveQty = outMap[row.id] ?: 0
                if (giveQty <= 0) row
                else if (giveQty >= row.quantity) null
                else row.copy(quantity = row.quantity - giveQty)
            }.toMutableList()
            for ((row, qty) in incoming) {
                val idx = remaining.indexOfFirst { sameThing(it, row) }
                if (idx >= 0) {
                    val existing = remaining[idx]
                    remaining[idx] = existing.copy(quantity = (existing.quantity + qty).coerceAtMost(MAX_QUANTITY))
                } else {
                    remaining += row.copy(id = newId("inv"), quantity = qty)
                }
            }
            return remaining
        }

        val leftOutMap = leftRows.associate { it.first.id to it.second }
        val rightOutMap = rightRows.associate { it.first.id to it.second }
        var cur = editItems(c, leftId, now) { applyTransfers(it, leftOutMap, rightRows) }
        cur = editItems(cur, rightId, now) { applyTransfers(it, rightOutMap, leftRows) }

        for ((currency, amt) in leftOffer.money) {
            if (amt <= 0) continue
            cur = moveMoney(cur, leftId, currency, -amt, "Intercambio con ${right.name}", now)
            cur = moveMoney(cur, rightId, currency, amt, "Intercambio con ${left.name}", now)
        }
        for ((currency, amt) in rightOffer.money) {
            if (amt <= 0) continue
            cur = moveMoney(cur, rightId, currency, -amt, "Intercambio con ${left.name}", now)
            cur = moveMoney(cur, leftId, currency, amt, "Intercambio con ${right.name}", now)
        }
        return cur
    }

    /** Quién tiene la ficha de Objeto [itemEntryId] y en qué renglón. */
    fun holdersOf(c: Campaign, itemEntryId: String): List<Pair<Entry, InventoryItem>> =
        c.entries.flatMap { e -> e.inventory.items.filter { it.itemEntryId == itemEntryId }.map { e to it } }

    /** Crea una ficha de Objeto con el nombre del renglón y lo enlaza. Devuelve la campaña y el id de la ficha nueva. */
    fun createItemEntry(c: Campaign, ownerId: String, itemId: String, now: Long): Pair<Campaign, String> {
        val row = entryOf(c, ownerId).inventory.items.firstOrNull { it.id == itemId } ?: throw IllegalArgumentException("Ese objeto ya no está")
        // La ficha nueva se lleva el detalle del renglón (daño, CA, etiquetas…): si no, al enlazarlo se perdería de vista.
        val item = Entry(id = newId("e"), category = Category.ITEM, name = row.name.trim().ifBlank { "Objeto sin nombre" })
            .withCategory(Category.ITEM).let { it.copy(item = row.profile ?: it.item) }
        val withItem = CampaignOps.upsertEntry(c, item, now)
        return updateItem(withItem, ownerId, row.copy(itemEntryId = item.id), now) to item.id
    }

    private fun sameThing(a: InventoryItem, b: InventoryItem): Boolean =
        if (b.itemEntryId != null) a.itemEntryId == b.itemEntryId
        else a.itemEntryId == null && a.name.trim().equals(b.name.trim(), ignoreCase = true)

    private fun clamp(item: InventoryItem) = item.copy(quantity = item.quantity.coerceIn(0, MAX_QUANTITY))

    private fun entryOf(c: Campaign, id: String): Entry =
        c.entries.firstOrNull { it.id == id } ?: throw IllegalArgumentException("La ficha ya no existe")

    private fun editItems(c: Campaign, entryId: String, now: Long, change: (List<InventoryItem>) -> List<InventoryItem>) =
        edit(c, entryId, now) { it.copy(items = change(it.items)) }

    private fun edit(c: Campaign, entryId: String, now: Long, change: (Inventory) -> Inventory): Campaign {
        val e = entryOf(c, entryId)
        return CampaignOps.upsertEntry(c, e.copy(inventory = change(e.inventory)), now)
    }
}

/** Nombre que se enseña: el de la ficha de Objeto enlazada si existe; si no, el del renglón. */
fun InventoryItem.label(c: Campaign): String =
    itemEntryId?.let { id -> c.entries.firstOrNull { it.id == id }?.name } ?: name

/** Movimientos de [currency], lo más nuevo primero. */
fun Inventory.history(currency: String): List<MoneyEntry> = ledger.filter { it.currency == currency }.asReversed()

/** Las monedas de la campaña en su orden y, después, las que esta ficha tenga con dinero aunque ya no estén. */
fun Inventory.moneyRows(c: Campaign): List<Pair<String, Int>> =
    c.currencies.map { it to (money[it] ?: 0) } + money.filter { (k, v) -> v > 0 && k !in c.currencies }.toList()

/** Monedas de la campaña: agregar, renombrar (mueve el dinero de todas las fichas) y quitar. */
object CurrencyOps {
    fun add(c: Campaign, name: String, now: Long): Campaign = c.copy(currencies = c.currencies + checked(c, name), updatedAt = now)

    fun rename(c: Campaign, old: String, new: String, now: Long): Campaign {
        val n = checked(c, new, except = old)
        if (n == old) return c
        return c.copy(
            currencies = c.currencies.map { if (it == old) n else it },
            entries = c.entries.map { e ->
                val inv = e.inventory
                if (old !in inv.money && inv.ledger.none { it.currency == old }) return@map e
                val v = inv.money[old] ?: 0
                e.copy(
                    inventory = e.inventory.copy(
                        money = if (old in inv.money) inv.money - old + (n to v + (inv.money[n] ?: 0)) else inv.money,
                        ledger = e.inventory.ledger.map { if (it.currency == old) it.copy(currency = n) else it },
                    ),
                    updatedAt = now,
                )
            },
            updatedAt = now,
        )
    }

    fun remove(c: Campaign, name: String, now: Long): Campaign {
        if (name !in c.currencies) return c
        require(c.entries.none { (it.inventory.money[name] ?: 0) > 0 }) { "Todavía hay quien tiene $name" }
        return c.copy(currencies = c.currencies - name, updatedAt = now)
    }

    private fun checked(c: Campaign, name: String, except: String? = null): String {
        val n = name.trim()
        require(n.isNotEmpty()) { "La moneda necesita un nombre" }
        require(c.currencies.none { it != except && it.equals(n, ignoreCase = true) }) { "Ya existe la moneda $n" }
        return n
    }
}
