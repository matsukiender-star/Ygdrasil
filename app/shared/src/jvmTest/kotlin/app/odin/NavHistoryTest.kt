package app.odin

import androidx.compose.ui.input.key.Key
import app.odin.ui.Tab
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NavHistoryTest {
    @Test fun backAndForwardWalkThroughScreens() {
        val st = stateWithSample()
        val nav = st.nav
        val step = { nav.onChange(nav.spot()) } // en la app lo hace el snapshotFlow de App
        step()
        assertFalse(nav.back()) // nada atrás todavía
        st.tab = Tab.NPCS; step()
        val id = st.campaign!!.entries.first().id
        st.openEntryId = id; step()
        st.tab = Tab.NOTEBOOK; st.openEntryId = null; step()

        assertTrue(st.onKey(Key.DirectionLeft, ctrl = false, shift = false, alt = true)); step()
        assertEquals(Tab.NPCS, st.tab); assertEquals(id, st.openEntryId)
        assertTrue(nav.back()); step()
        assertEquals(Tab.NPCS, st.tab); assertNull(st.openEntryId)
        assertTrue(nav.back()); step()
        assertEquals(Tab.BOARD, st.tab)
        assertFalse(nav.back())

        assertTrue(st.onKey(Key.DirectionRight, ctrl = false, shift = false, alt = true)); step()
        assertEquals(Tab.NPCS, st.tab)
        st.tab = Tab.PLACES; step() // ir a otro lado borra el Adelante
        assertFalse(nav.forward())
    }
}
