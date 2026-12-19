package app.odin.core.notebook

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.SessionLog
import app.odin.core.api.ApiResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionFlowTest {
    private val body = "> [!leer] Intro\n> texto ^b-aaa\n\n> [!pregunta] ¿Quién? ^b-bbb\n\n> [!secreto] Truco ^b-ccc\n"
    private val s1 = SessionLog("s1", 1, pageIds = listOf("p1"))
    private val s2 = SessionLog("s2", 2)
    private val p1 = Page("p1", "A.md", "A", PageMode.BLOCKS, "s1", SessionRole.SESSION, body = body)
    private val c = Campaign(id = "c", name = "C", sessions = listOf(s1, s2), pages = listOf(p1))

    private fun ok(r: ApiResult) = assertIs<ApiResult.Ok>(r)

    @Test fun markPageMovesBetweenSessions() {
        val r = ok(SessionFlow.markPage(c, "p1", "s2", SessionRole.PART, 5))
        val p = r.campaign.pages.single()
        assertEquals("s2", p.sessionId); assertEquals(SessionRole.PART, p.sessionRole)
        assertEquals(emptyList(), r.campaign.sessions.first { it.id == "s1" }.pageIds)
        assertEquals(listOf("p1"), r.campaign.sessions.first { it.id == "s2" }.pageIds)
        val off = ok(SessionFlow.markPage(r.campaign, "p1", null, null, 6))
        assertNull(off.campaign.pages.single().sessionId)
    }

    @Test fun pendingSkipsQuestionsAndMarked() {
        assertEquals(listOf("b-aaa", "b-ccc"), SessionFlow.pending(c, "s1").map { it.blockId })
        val m = ok(SessionFlow.mark(c, "s1", "b-aaa", BlockMark(BlockState.READ), 1)).campaign
        assertEquals(listOf("b-ccc"), SessionFlow.pending(m, "s1").map { it.blockId })
        val back = ok(SessionFlow.mark(m, "s1", "b-aaa", null, 2)).campaign
        assertEquals(2, SessionFlow.pending(back, "s1").size)
    }

    @Test fun prepareNextCarriesPending() {
        val r = ok(SessionFlow.prepareNext(c, "s1", "lazy-dm", 9, "# Plantilla"))
        val n = r.campaign.sessions.first { it.number == 2 && it.id != "s2" }
        assertEquals(listOf("b-aaa", "b-ccc"), n.carriedFrom)
        val page = r.campaign.pages.first { it.sessionId == n.id }
        assertEquals("# Plantilla", page.body.trim().substringBefore('\n'))
        assertTrue(page.id in n.pageIds)
        assertEquals(listOf("b-aaa", "b-ccc"), SessionFlow.pending(r.campaign, n.id).map { it.blockId })
    }

    @Test fun quickNoteWithoutSessionUsesBandeja() {
        val a = ok(SessionFlow.addQuickNote(c, null, "uno", 3_600_000L * 5 + 60_000 * 7)).campaign
        val b = ok(SessionFlow.addQuickNote(a, null, "dos", 0)).campaign
        val band = b.pages.single { it.title == "Bandeja" }
        assertTrue(band.body.contains("- [05:07] uno") && band.body.contains("dos"))
        assertEquals(2, b.pages.count { true })
    }

    @Test fun noteFlow() {
        val a = ok(SessionFlow.addQuickNote(c, "s1", "Ilse es espía", 1)).campaign
        val note = a.sessions.first().quickNotes.single()
        assertTrue(SessionFlow.pending(a, "s1").any { it.noteId == note.id })
        val r = ok(SessionFlow.processNote(a, "s1", note.id, NoteAction.NewEntry(Category.CHARACTER, "Ilse"), 2)).campaign
        assertEquals("Ilse es espía", r.entries.single { it.name == "Ilse" }.summary)
        assertTrue(r.sessions.first().quickNotes.single().processed)
        assertFalse(SessionFlow.pending(r, "s1").any { it.noteId != null })
        val d = ok(SessionFlow.processNote(a, "s1", note.id, NoteAction.ToDiary, 2)).campaign
        assertTrue(d.sessions.first().summary.contains("Ilse es espía"))
    }

    @Test fun closeDropsStaleStates() {
        val m = c.copy(sessions = listOf(s1.copy(blockState = mapOf("b-aaa" to BlockMark(BlockState.READ), "b-zzz" to BlockMark(BlockState.READ))), s2))
        val r = ok(SessionFlow.close(m, "s1", 1)).campaign.sessions.first()
        assertEquals(SessionStatus.PLAYED, r.status)
        assertEquals(setOf("b-aaa"), r.blockState.keys)
    }
}
