package app.odin

import app.odin.core.CalendarDef
import app.odin.core.Month
import app.odin.core.nextDay
import app.odin.ui.formatWorldDate
import app.odin.core.previousDay
import kotlin.test.Test
import kotlin.test.assertEquals

class TimeHelpersTest {
    @Test
    fun advanceAndRetreatWrapMonthsAndYears() {
        val cal = CalendarDef(
            name = "Prueba",
            months = listOf(Month("Uno", 2), Month("Dos", 3)),
            weekdays = listOf("A", "B"),
            suffix = "DA",
            currentYear = 100,
            currentMonth = 0,
            currentDay = 1,
        )
        assertEquals("1 de Uno, 100 DA", formatWorldDate(cal))

        // Retroceder desde el primer día del año vuelve al último día del año anterior.
        val prev = previousDay(cal)
        assertEquals(99, prev.currentYear)
        assertEquals(1, prev.currentMonth)
        assertEquals(3, prev.currentDay)

        // Avanzar desde ahí regresa al día original.
        val back = nextDay(prev)
        assertEquals(100, back.currentYear)
        assertEquals(0, back.currentMonth)
        assertEquals(1, back.currentDay)
    }
}
