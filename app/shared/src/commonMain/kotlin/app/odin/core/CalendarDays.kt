package app.odin.core

/** El calendario, un día después. */
internal fun nextDay(cal: CalendarDef): CalendarDef {
    val days = cal.months.getOrNull(cal.currentMonth)?.days ?: 30
    return when {
        cal.currentDay < days -> cal.copy(currentDay = cal.currentDay + 1)
        cal.currentMonth < cal.months.lastIndex -> cal.copy(currentDay = 1, currentMonth = cal.currentMonth + 1)
        else -> cal.copy(currentDay = 1, currentMonth = 0, currentYear = cal.currentYear + 1)
    }
}

/** El calendario, un día antes. */
internal fun previousDay(cal: CalendarDef): CalendarDef {
    if (cal.months.isEmpty()) return cal
    return when {
        cal.currentDay > 1 -> cal.copy(currentDay = cal.currentDay - 1)
        cal.currentMonth > 0 -> {
            val prevMonth = cal.currentMonth - 1
            cal.copy(currentDay = cal.months[prevMonth].days, currentMonth = prevMonth)
        }
        else -> cal.copy(currentDay = cal.months.last().days, currentMonth = cal.months.lastIndex, currentYear = cal.currentYear - 1)
    }
}
