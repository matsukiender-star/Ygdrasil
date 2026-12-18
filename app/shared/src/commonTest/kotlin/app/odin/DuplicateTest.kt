package app.odin

import app.odin.core.CampaignOps
import app.odin.core.SampleCampaign
import app.odin.core.SessionLog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DuplicateTest {
    @Test
    fun duplicateKeepsTheEntryButNotItsRelations() {
        val c = SampleCampaign.build("Copias", 1L)
        val src = c.entries.first { e -> c.relations.any { it.sourceId == e.id || it.targetId == e.id } }
        val (out, id) = CampaignOps.duplicate(c, src.id, 2L)!!
        val copy = out.entries.first { it.id == id }
        assertNotEquals(src.id, copy.id)
        assertEquals("${src.name} (copia)", copy.name)
        assertEquals(src.placeId, copy.placeId)
        assertEquals(c.entries.size + 1, out.entries.size)
        assertTrue(out.relations.none { it.sourceId == id || it.targetId == id })
        assertNull(CampaignOps.duplicate(c, "no-existe", 2L))
    }

    @Test
    fun lastSessionIsTheHighestNumberWhereItAppears() {
        val base = SampleCampaign.build("Sesiones", 1L)
        val id = base.entries.first().id
        val c = base.copy(sessions = listOf(SessionLog("a", 1, entryIds = listOf(id)), SessionLog("b", 3, entryIds = listOf(id)), SessionLog("c", 4)))
        assertEquals(3, CampaignOps.lastSession(c, id)?.number)
        assertNull(CampaignOps.lastSession(c, "otra"))
    }
}
