package app.odin

import androidx.compose.ui.input.key.Key
import app.odin.core.api.CampaignApi
import app.odin.core.notebook.BlockState
import app.odin.core.notebook.PageMode
import app.odin.core.notebook.SessionFlow
import app.odin.ui.AppState
import app.odin.ui.Tab
import app.odin.ui.api
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class MesaTest {
    private val body = """
> [!leer] Al abrir la puerta
> Un aire frío. ^b-aaa1

> [!cd 15 Percepción]
> Marcas de garras. ^b-aaa2

> [!secreto]
> El farero es el cultista. ^b-aaa3
""".trim()

    private fun mesa(): Pair<AppState, String> {
        val st = stateWithSample()
        val sid = st.campaign!!.sessions.first().id
        st.api { c, now -> CampaignApi.createPage(c, "Plan", "", PageMode.BLOCKS, body, now) }
        val pid = st.campaign!!.pages.first { it.title == "Plan" }.id
        st.api { c, now -> SessionFlow.markPage(c, pid, sid, null, now) }
        st.tab = Tab.SESSIONS
        st.sessionUi.selectedId = sid
        assertTrue(st.onKey(Key.E, true, false))
        assertTrue(st.sessionUi.mesaActive)
        return st to sid
    }

    @Test
    fun runBlockReadsRollsAndEscLeaves() {
        val (st, sid) = mesa()
        assertTrue(st.onKey(Key.Enter, true, false))
        assertEquals(BlockState.READ, st.campaign!!.sessions.first { it.id == sid }.blockState["b-aaa1"]?.state)
        assertEquals(1, st.sessionUi.cur)
        assertTrue(st.onKey(Key.Enter, true, false))
        val roll = st.campaign!!.sessions.first { it.id == sid }.blockState["b-aaa2"]
        assertEquals(BlockState.ROLLED, roll?.state)
        assertTrue(roll!!.result.isNotBlank())
        assertEquals(2, st.sessionUi.cur)
        assertTrue(st.onKey(Key.Escape, false, false))
        assertFalse(st.sessionUi.mesaActive)
    }

    @Test
    fun quickNoteWithoutSessionGoesToNotePad() {
        val st = stateWithSample()
        assertTrue(st.onKey(Key.N, true, true))
        assertTrue(st.sessionUi.quickNoteOpen)
        st.sessionUi.addQuickNote("el barquero miente")
        assertTrue(st.campaign!!.notePad.any { it.text == "el barquero miente" })
        assertTrue(st.campaign!!.pages.none { it.title == "Bandeja" })
        assertFalse(st.sessionUi.quickNoteOpen)
        st.sessionUi.closeNotePad()
        assertTrue(st.campaign!!.entries.any { it.category == app.odin.core.Category.NOTE && "el barquero miente" in it.body })
        assertTrue(st.campaign!!.notePad.isEmpty())
        app.odin.ui.openNotesVault(st) // «Bóveda de notas» lleva a Herramientas › Notas
        assertEquals(app.odin.ui.Tab.ENTRIES, st.tab)
        assertEquals(app.odin.core.Category.NOTE, st.entriesCategory)
    }

    @Test
    fun pasteAndRemoveMesaImage() {
        val (st, _) = mesa()
        val fakePng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        assertTrue(st.sessionUi.pasteMesaImage(fakePng))
        val imgs = st.sessionUi.mesaImages(st.campaign!!)
        assertEquals(1, imgs.size)
        assertTrue(imgs[0].startsWith("imagenes/"))
        st.sessionUi.removeMesaImage(imgs[0])
        assertTrue(st.sessionUi.mesaImages(st.campaign!!).isEmpty())
    }
}
