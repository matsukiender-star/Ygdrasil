package app.odin.core.world

import app.odin.core.Campaign
import app.odin.core.Era
import app.odin.core.Timeline
import app.odin.core.TimelineItem

/** Un hecho con su columna en la vista de carriles. */
data class LaneItem(val item: TimelineItem, val column: Int, val era: String)

/** Un carril: una línea de tiempo. Si es una rama, sale del carril [parent] en la columna [fork]. */
data class Lane(val timeline: Timeline, val items: List<LaneItem>, val parent: Int? = null, val fork: Int = 0)

/** Acomoda las líneas de tiempo una debajo de otra, con los mismos años en la misma columna. */
object TimelineLanes {
    const val CALENDAR = "calendario"
    private val number = Regex("""-?\d+(?:[., ]\d{3}(?!\d))*""")

    /** El año de un hecho: el último número largo de su fecha, o el único que haya. «a. C.» y similares cuentan hacia atrás. */
    fun year(date: String): Int? {
        val n = number.findAll(date).mapNotNull { it.value.filter { ch -> ch.isDigit() || ch == '-' }.toIntOrNull() }.toList()
        val y = n.lastOrNull { it > 99 || it < -99 } ?: n.lastOrNull() ?: return null
        return if (Regex("""\ba\. ?[a-zA-Z]""").containsMatchIn(date) && y > 0) -y else y
    }

    /** Las líneas de la campaña más un carril con los eventos del calendario. */
    fun of(c: Campaign): List<Lane> {
        val events = c.calendarEvents.sortedWith(compareBy({ it.year }, { it.month }, { it.day })).map {
            TimelineItem(it.id, it.title, "${it.day} de ${c.calendar.months.getOrNull(it.month)?.name ?: "?"}, ${it.year}", it.entryIds.firstOrNull(), it.detail)
        }
        return layout(c.timelines + if (events.isEmpty()) emptyList() else listOf(Timeline(CALENDAR, "Calendario", listOf(Era("", "", events)))))
    }

    fun layout(lines: List<Timeline>): List<Lane> {
        // Cada rama va justo debajo de la línea de la que sale.
        val ordered = mutableListOf<Timeline>()
        fun add(t: Timeline) { if (t !in ordered) { ordered += t; lines.filter { it.branchOf == t.id }.forEach(::add) } }
        lines.filter { t -> t.branchOf == null || lines.none { it.id == t.branchOf } }.forEach(::add)
        lines.forEach(::add) // un círculo de ramas no desaparece

        class Spot(val item: TimelineItem, val era: String, val year: Int, val index: Int)
        val spots = mutableMapOf<String, List<Spot>>()
        for (t in ordered) {
            val start = t.branchOf?.let { spots[it] }?.let { p -> p.firstOrNull { it.item.id == t.branchAt } }
            var last = start?.year ?: Int.MIN_VALUE
            var index = start?.let { it.index + 1 } ?: 0
            spots[t.id] = t.eras.flatMap { e -> e.items.map { it to e.name } }.map { (item, era) ->
                // Sin año, sigue al anterior; con un año menor, se respeta el orden que puso la persona.
                val y = maxOf(last, year(item.date) ?: last)
                if (y != last) index = 0
                last = y
                Spot(item, era, y, index++)
            }
        }
        val all = spots.values.flatten()
        var next = 0
        val first = all.map { it.year }.distinct().sorted().associateWith { y -> next.also { next += all.filter { it.year == y }.maxOf { it.index } + 1 } }
        return ordered.map { t ->
            val parent = ordered.indexOfFirst { it.id == t.branchOf }.takeIf { it >= 0 && it < ordered.indexOf(t) }
            val at = parent?.let { spots.getValue(ordered[it].id) }.orEmpty().let { p -> p.firstOrNull { it.item.id == t.branchAt } ?: p.firstOrNull() }
            Lane(t, spots.getValue(t.id).map { LaneItem(it.item, first.getValue(it.year) + it.index, it.era) }, parent, at?.let { first.getValue(it.year) + it.index } ?: 0)
        }
    }
}
