package app.odin.core

import kotlin.test.Test
import kotlin.test.assertEquals

class EntrySelectionTest {
    @Test fun rangeAndToggle() {
        val ids = listOf("a", "b", "c", "d")
        assertEquals(setOf("b", "c", "d"), selectEntryRange(ids, setOf("a"), "d", "b", false, true))
        assertEquals(setOf("a", "c"), selectEntryRange(ids, setOf("a"), null, "c", true, false))
        assertEquals(setOf("a"), selectEntryRange(ids, setOf("a", "c"), null, "c", true, false))
    }
}
