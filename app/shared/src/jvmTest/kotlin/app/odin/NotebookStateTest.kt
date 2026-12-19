package app.odin

import androidx.compose.ui.input.key.Key
import app.odin.core.Mentions
import app.odin.core.api.ApiLog
import app.odin.core.api.Source
import app.odin.core.notebook.Templates
import app.odin.ui.Tab
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NotebookStateTest {
    @Test
    fun openPageOpenEntryFromMentionAndEscClosesIt() {
        val st = stateWithSample()
        val ns = st.notebook
        st.tab = Tab.NOTEBOOK
        val ilse = st.campaign!!.entries.first { it.name == "Ilse Montaraz" }
        val id = ns.newPage("Llegada", "Aventura", null)!!
        ns.save(id, "Llegada", "Hola ${Mentions.link(ilse.name, ilse.id)}")
        assertEquals(id, ns.openPageId)
        assertEquals("Aventura/Llegada.md", st.campaign!!.pages.first { it.id == id }.path)
        val m = ns.mentioned(st.campaign!!, ns.openPage!!.body)
        assertEquals(listOf(ilse.id), m.map { it.id })
        ns.openMention(m.first().id)
        assertEquals(ilse.id, ns.inspectEntryId)
        assertTrue(st.onKey(Key.Escape, false, false))
        assertNull(ns.inspectEntryId)
    }

    @Test
    fun pageOperationsUseUniqueTitlesAndTemplates() {
        val st = stateWithSample()
        val ns = st.notebook
        val a = ns.newPage("Nota", "", null)!!
        val b = ns.newPage("Nota", "", null)!!
        assertEquals(setOf("Nota.md", "Nota 2.md"), st.campaign!!.pages.map { it.path }.toSet())
        val t = Templates.builtIn.first { it.forSession }
        val c = ns.newPage("", "Sesiones", t)!!
        assertEquals(t.title, st.campaign!!.pages.first { it.id == c }.title)
        assertTrue(st.campaign!!.pages.first { it.id == c }.body.isNotBlank())
        ns.deletePage(b)
        assertNull(st.campaign!!.pages.firstOrNull { it.id == b })
        assertNotNull(st.campaign!!.pages.firstOrNull { it.id == a })
        assertEquals(listOf("Sesiones"), ns.folders())
    }

    @Test
    fun savingAnEntryLeavesAnApiLogLine() {
        val st = stateWithSample()
        val e = st.campaign!!.entries.first()
        st.saveEntry(e.copy(summary = "cambio"))
        val last = ApiLog.recent.last()
        assertEquals(Source.APP, last.source)
        assertTrue(last.changes.any { it.kind == "entry" && it.id == e.id && it.op == "update" })
        assertEquals("cambio", st.entry(e.id)!!.summary)
    }
}
