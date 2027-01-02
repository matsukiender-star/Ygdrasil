package app.odin.core

import kotlinx.serialization.Serializable

private const val ACCENTED = "áéíóúü"

/** Para ordenar y comparar: en minúsculas y sin acentos. */
fun foldAccents(s: String): String = s.lowercase().map { ch -> ACCENTED.indexOf(ch).let { if (it < 0) ch else "aeiouu"[it] } }.joinToString("")

@Serializable
enum class ShelfSort(val label: String) { RECENT("Lo más reciente"), NAME("Por nombre"), CREATED("Por fecha de creación"), SIZE("Por contenido"), MANUAL("A mano") }

object Shelf {
    /** En el orden a mano, las que nunca se han movido van al final, de la más reciente a la más vieja. */
    fun sorted(list: List<Campaign>, sort: ShelfSort, manual: List<String>): List<Campaign> = when (sort) {
        ShelfSort.RECENT -> list.sortedByDescending { it.updatedAt }
        ShelfSort.NAME -> list.sortedBy { foldAccents(it.name) }
        ShelfSort.CREATED -> list.sortedByDescending { it.createdAt }
        ShelfSort.SIZE -> list.sortedByDescending { it.entries.size + it.pages.size }
        ShelfSort.MANUAL -> list.sortedByDescending { it.updatedAt }.sortedBy { c -> manual.indexOf(c.id).let { if (it < 0) Int.MAX_VALUE else it } }
    }

    /** El orden que queda al soltar [id] en el lugar de [onto]. */
    fun moved(shown: List<String>, id: String, onto: String): List<String> {
        val to = shown.indexOf(onto)
        return if (id !in shown || to < 0) shown else (shown - id).toMutableList().apply { add(to, id) }
    }

    /** Una criatura y la campaña donde vive. */
    data class Beast(val campaign: Campaign, val entry: Entry)

    fun beasts(list: List<Campaign>, search: String = ""): List<Beast> = list.flatMap { c -> c.entries.filter { it.category == Category.CREATURE && !it.archived }.map { Beast(c, it) } }
        .filter { b -> search.isBlank() || listOf(b.entry.name, SrdCreatures.effectiveType(b.entry), b.campaign.name).any { foldAccents(search.trim()) in foldAccents(it) } }
        .sortedBy { foldAccents(it.entry.name) }
}
