package app.odin.core

enum class EntryListSort { NAME, UPDATED, ROLE }

/** Filtra y ordena fichas para las listas. Los valores nulos indican que no se aplica ese filtro. */
fun filterAndSortEntries(
    entries: List<Entry>, query: String = "", role: StoryRole? = null,
    factionId: String? = null, placeId: String? = null, life: LifeState? = null,
    sort: EntryListSort = EntryListSort.NAME,
): List<Entry> {
    val q = query.trim()
    val filtered = entries.filter { e ->
        (q.isEmpty() || e.name.contains(q, true) || e.nicknames.contains(q, true) || e.tags.any { it.contains(q, true) }) &&
            (role == null || e.npc?.role == role) && (factionId == null || e.factionId == factionId) &&
            (placeId == null || e.placeId == placeId) && (life == null || e.npc?.life == life)
    }
    return when (sort) {
        EntryListSort.NAME -> filtered.sortedBy { it.name.lowercase() }
        EntryListSort.UPDATED -> filtered.sortedByDescending { it.updatedAt }
        EntryListSort.ROLE -> filtered.sortedWith(compareBy<Entry> { it.npc?.role?.label ?: "" }.thenBy { it.name.lowercase() })
    }
}
