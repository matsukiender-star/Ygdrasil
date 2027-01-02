package app.odin.core.world

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.SessionLog
import app.odin.core.notebook.SessionStatus
import kotlinx.serialization.Serializable

@Serializable
enum class CoverKind(val label: String) {
    ABOUT("De qué va"), NEXT("Próxima sesión"), LAST("La última vez"), THREADS("Hilos abiertos"), PLAYERS("Personajes"),
    QUESTS("Misiones"), CLOCKS("Relojes"), PINNED("Fichas fijadas"), RECENT("Lo último que tocaron"), NOTE("Texto"),
}

/** Un bloque de la portada de la campaña. [text] es para [CoverKind.NOTE] y [entryIds] para [CoverKind.PINNED]. */
@Serializable
data class CoverBlock(
    val id: String,
    val kind: CoverKind,
    val title: String = "",
    val text: String = "",
    val entryIds: List<String> = emptyList(),
    /** De lado a lado en vez de media portada. */
    val wide: Boolean = false,
    /** Solo para los de texto: lo demás ya sale filtrado. */
    val dmOnly: Boolean = false,
)

object Cover {
    /** Con los que empieza una campaña que nunca ha tocado su portada. */
    val STARTER = listOf(CoverKind.ABOUT, CoverKind.NEXT, CoverKind.LAST, CoverKind.PLAYERS, CoverKind.QUESTS, CoverKind.RECENT)
        .map { CoverBlock("cov_${it.name.lowercase()}", it, wide = it == CoverKind.ABOUT) }

    fun of(c: Campaign): List<CoverBlock> = c.cover ?: STARTER

    fun lastSession(c: Campaign): SessionLog? = c.sessions.filter { it.status == SessionStatus.PLAYED || it.summary.isNotBlank() }.maxByOrNull { it.number }

    fun quests(c: Campaign): List<Entry> = c.entries.filter { it.category == Category.QUEST && !it.archived }

    fun pinned(c: Campaign, b: CoverBlock): List<Entry> = b.entryIds.mapNotNull { id -> c.entries.firstOrNull { it.id == id } }

    fun recent(c: Campaign, max: Int = 6): List<Entry> = c.entries.filter { !it.archived && it.updatedAt > 0 }.sortedByDescending { it.updatedAt }.take(max)

    /** Los bloques en renglones: dos medios juntos, o uno ancho solo. */
    fun rows(blocks: List<CoverBlock>): List<List<CoverBlock>> = blocks.fold(emptyList()) { acc, b ->
        val last = acc.lastOrNull()
        if (!b.wide && last != null && last.size == 1 && !last[0].wide) acc.dropLast(1) + listOf(last + b) else acc + listOf(listOf(b))
    }

    fun move(blocks: List<CoverBlock>, id: String, by: Int): List<CoverBlock> {
        val from = blocks.indexOfFirst { it.id == id }
        val to = from + by
        return if (from < 0 || to !in blocks.indices) blocks else blocks.toMutableList().apply { add(to, removeAt(from)) }
    }
}
