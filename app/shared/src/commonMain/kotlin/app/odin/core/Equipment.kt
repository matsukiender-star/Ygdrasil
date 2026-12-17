package app.odin.core

/** Daño de crítico de 5e: se duplican los dados y el bono se queda ("1d8 + 4" → "2d8 + 4"). */
fun criticalOf(damage: String): String =
    Regex("""(\d+)d(\d+)""").replace(damage) { m -> "${m.groupValues[1].toInt() * 2}d${m.groupValues[2]}" }

/** Los datos del objeto: los de su ficha de Objeto si está enlazado, si no los suyos. */
fun InventoryItem.profile(c: Campaign): ItemProfile? =
    itemEntryId?.let { id -> c.entries.firstOrNull { it.id == id }?.item } ?: profile

/** De qué se puede partir al crear un objeto: el catálogo, las fichas de Objeto y lo que ya hay en inventarios. */
object ItemBases {
    fun forCampaign(c: Campaign, catalog: List<Pair<String, ItemProfile>>): List<Pair<String, ItemProfile>> {
        val fromEntries = c.entries.filter { it.category == Category.ITEM }.map { it.name to (it.item ?: ItemProfile()) }
        val fromRows = c.entries.flatMap { e -> e.inventory.items.mapNotNull { r -> r.profile?.let { r.name to it } } }
        return (catalog + fromEntries + fromRows).distinctBy { it.first.trim().lowercase() }
    }
}
