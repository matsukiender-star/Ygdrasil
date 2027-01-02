package app.odin.core.world

import app.odin.core.CalendarDef
import app.odin.core.SeededRandom
import kotlinx.serialization.Serializable

/** Clima general del lugar de la campaña; con él y la estación sale el tiempo de cada día. */
@Serializable
enum class Climate(val label: String, internal val warmth: Int, internal val wet: Int) {
    NONE("Sin clima", 0, 0), TEMPERATE("Templado", 0, 30), COLD("Frío", -1, 35), HOT("Cálido", 1, 20), DESERT("Desierto", 2, 4), COAST("Costa", 0, 45), JUNGLE("Selva", 2, 60)
}

enum class MoonPhase(val label: String) {
    NEW("Luna nueva"), CRESCENT("Creciente"), FIRST("Cuarto creciente"), GIBBOUS("Casi llena"), FULL("Luna llena"), WANING("Menguante"), LAST("Cuarto menguante"), OLD("Casi nueva")
}

/** Una luna de [CalendarDef.moons], que se escribe «Nombre» o «Nombre: días de su ciclo». */
data class Moon(val name: String, val cycle: Int)

object Sky {
    const val CYCLE = 30

    fun moons(cal: CalendarDef): List<Moon> = cal.moons.map { t ->
        val days = t.substringAfterLast(':', "").trim().toIntOrNull()
        if (days == null) Moon(t.trim(), CYCLE) else Moon(t.substringBeforeLast(':').trim(), days.coerceAtLeast(2))
    }

    /** Días desde el año 0: con esto cuadran entre meses las semanas, las lunas y los relojes. */
    fun dayNumber(cal: CalendarDef, year: Int, month: Int, day: Int): Long =
        year.toLong() * cal.months.sumOf { it.days }.coerceAtLeast(1) + cal.months.take(month).sumOf { it.days } + day - 1

    fun today(cal: CalendarDef): Long = dayNumber(cal, cal.currentYear, cal.currentMonth, cal.currentDay)

    fun phase(moon: Moon, day: Long): MoonPhase {
        val at = (day % moon.cycle + moon.cycle) % moon.cycle
        return MoonPhase.entries[(((at * 8 + moon.cycle / 2) / moon.cycle) % 8).toInt()]
    }

    /** Luna nueva o llena: lo que se marca en el mes. Solo el primer día de la fase, para no llenar la semana. */
    fun turn(moon: Moon, day: Long): MoonPhase? = phase(moon, day).takeIf { (it == MoonPhase.FULL || it == MoonPhase.NEW) && phase(moon, day - 1) != it }

    fun season(cal: CalendarDef, month: Int): String? =
        if (cal.seasons.isEmpty() || cal.months.isEmpty()) null else cal.seasons[(month * cal.seasons.size / cal.months.size).coerceIn(0, cal.seasons.lastIndex)]

    /** El tiempo de un día; siempre sale igual para la misma campaña y fecha, así que no hace falta guardarlo. null = sin clima. */
    fun weather(cal: CalendarDef, campaignId: String, month: Int, day: Long): String? {
        val k = cal.climate
        if (k == Climate.NONE) return null
        // El tiempo dura: un día de cada dos se parece al anterior.
        var from = day
        while (day - from < 4 && random(campaignId, from, 1).int(1, 2) == 1) from--
        val r = random(campaignId, from, 2)
        val s = season(cal, month).orEmpty().lowercase()
        val base = when {
            "inv" in s || "fr" in s || "nie" in s || "hielo" in s -> 0
            "ver" in s && "prima" !in s || "sec" in s || "calor" in s -> 2
            else -> 1
        }
        val warmth = (base + k.warmth + (if (r.int(1, 6) == 1) 1 else 0) - (if (r.int(1, 6) == 1) 1 else 0)).coerceIn(-1, 4)
        val temp = when (warmth) { -1 -> "helado"; 0 -> "frío"; 1 -> "fresco"; 2 -> "templado"; 3 -> "caluroso"; else -> "calor sofocante" }
        val snow = warmth <= 0
        val sky = if (r.int(1, 100) <= k.wet) when (r.int(1, 6)) {
            1, 2 -> if (snow) "aguanieve" else "llovizna"
            3, 4 -> if (snow) "nieve" else "lluvia"
            5 -> if (snow) "nevada fuerte" else "tormenta"
            else -> "niebla"
        } else when (r.int(1, 6)) { 1, 2, 3 -> "despejado"; 4 -> "nublado"; 5 -> "algunas nubes"; else -> "viento fuerte" }
        return "$sky, $temp".replaceFirstChar { it.uppercase() }
    }

    private fun random(id: String, day: Long, salt: Int) = SeededRandom((id.hashCode() * 31 + day.hashCode()) * 31 + salt)
}
