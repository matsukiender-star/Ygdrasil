package app.odin.core.world

import app.odin.core.Campaign
import kotlinx.serialization.Serializable

/** Reloj de progreso: un plan o un peligro que avanza por segmentos. Con [everyDays] también avanza al pasar los días. */
@Serializable
data class Clock(
    val id: String,
    val name: String,
    val segments: Int = 6,
    val filled: Int = 0,
    val entryId: String? = null,
    /** Qué pasa cuando se llena. */
    val outcome: String = "",
    val everyDays: Int = 0,
    /** Se ve en la vista para la mesa. Lo que pasa al llenarse no se enseña. */
    val public: Boolean = false,
) {
    val done: Boolean get() = filled >= segments
    fun moved(by: Int) = copy(filled = (filled + by).coerceIn(0, segments))
}

/** Algo que los jugadores tienen que descubrir, con las pistas que llevan ahí. */
@Serializable
data class Mystery(val id: String, val truth: String, val clues: List<Clue> = emptyList(), val solved: Boolean = false) {
    /** Con menos de tres pistas, una que se les escape puede atorar la historia. */
    val missing: Int get() = if (solved) 0 else (3 - clues.size).coerceAtLeast(0)
}

@Serializable
data class Clue(val id: String, val text: String, val entryId: String? = null, val found: Boolean = false)

object Threats {
    /** Pasan (o se regresan) [days] días: se mueve la fecha y los relojes que van con el calendario. Devuelve también los que se llenaron. */
    fun passDays(c: Campaign, days: Int): Pair<Campaign, List<Clock>> {
        val before = Sky.today(c.calendar)
        var cal = c.calendar
        repeat(kotlin.math.abs(days)) { cal = if (days > 0) app.odin.core.nextDay(cal) else app.odin.core.previousDay(cal) }
        val after = Sky.today(cal)
        val clocks = c.clocks.map { k -> if (k.everyDays <= 0) k else k.moved((after.floorDiv(k.everyDays.toLong()) - before.floorDiv(k.everyDays.toLong())).toInt()) }
        return c.copy(calendar = cal, clocks = clocks) to clocks.filterIndexed { i, k -> k.done && !c.clocks[i].done }
    }

    /** Suelta lo que apuntaba a una ficha borrada. */
    fun without(c: Campaign, entryId: String): Campaign = c.copy(
        maps = c.maps.map { m -> m.copy(pins = m.pins.map { if (it.entryId == entryId) it.copy(entryId = null) else it }) },
        clocks = c.clocks.map { if (it.entryId == entryId) it.copy(entryId = null) else it },
        mysteries = c.mysteries.map { m -> m.copy(clues = m.clues.map { if (it.entryId == entryId) it.copy(entryId = null) else it }) },
    )
}
