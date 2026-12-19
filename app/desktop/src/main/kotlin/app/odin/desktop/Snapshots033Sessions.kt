package app.odin.desktop

import app.odin.core.api.ApiResult
import app.odin.core.api.CampaignApi
import app.odin.core.Category
import app.odin.core.notebook.Attachment
import app.odin.core.notebook.AttachmentKind
import app.odin.core.notebook.BlockMark
import app.odin.core.notebook.BlockState
import app.odin.core.notebook.PageMode
import app.odin.core.notebook.SessionFlow
import app.odin.core.notebook.SessionRole
import app.odin.ui.AppState
import app.odin.ui.Tab
import app.odin.ui.api

/** Escenas de sesiones, Mesa y nota rápida (0.3.3, Tarea 11). */
internal fun sessionScenes(state: AppState, opened: () -> Unit, entryId: String): List<Pair<String, () -> Unit>> {
    val ui = state.sessionUi
    /** Deja la sesión 1 con la página de ejemplo y la 2 preparada con pendientes y adjuntos. Devuelve (id sesión 1, id sesión 2). */
    fun setup(): Pair<String, String> {
        opened()
        ui.reset()
        state.toast = null
        // Siempre desde cero: otras escenas vacían las páginas.
        state.update { it.copy(pages = emptyList(), sessions = it.sessions.take(1).map { s -> s.copy(pageIds = emptyList(), blockState = emptyMap(), quickNotes = emptyList(), attachments = emptyList()) }) }
        val s1 = state.campaign!!.sessions.first().id
        run {
            val name = state.entry(entryId)!!.name
            state.api { c, now -> CampaignApi.createPage(c, "Sesión 1: La cripta bajo el faro", "Sesiones", PageMode.BLOCKS, SAMPLE_PAGE.replace("@[V]", "@[$name]($entryId)"), now) }
            val pid = state.campaign!!.pages.first { it.title.startsWith("Sesión 1: La cripta") }.id
            state.api { c, now -> SessionFlow.markPage(c, pid, s1, SessionRole.SESSION, now) }
            val leer = app.odin.core.notebook.Blocks.parse(state.campaign!!.pages.first { it.id == pid }.body).filterIsInstance<app.odin.core.notebook.Block.Callout>().first { it.id != null }.id!!
            state.api { c, now -> SessionFlow.mark(c, s1, leer, BlockMark(BlockState.READ), now) }
            state.api { c, now -> SessionFlow.prepareNext(c, s1, null, now) }
            val s2 = state.campaign!!.sessions.last().id
            state.api { c, now -> CampaignApi.createPage(c, "Sesión 2: El muelle sur", "Sesiones", PageMode.BLOCKS, "## El muelle\n\nLa niebla cubre todo.\n\n> [!leer] Llegada ^b-mue1\n> Los estibadores callan.", now) }
            val p2 = state.campaign!!.pages.first { it.title.startsWith("Sesión 2") }.id
            state.api { c, now -> SessionFlow.markPage(c, p2, s2, SessionRole.SESSION, now) }
            val creature = state.campaign!!.entries.firstOrNull { it.category == Category.CREATURE }?.id ?: entryId
            state.api { c, now -> SessionFlow.attach(c, s2, Attachment(AttachmentKind.CREATURE, creature), now) }
            state.campaign!!.library.firstOrNull()?.let { l -> state.api { c, now -> SessionFlow.attach(c, s2, Attachment(AttachmentKind.LIBRARY, l.id), now) } }
            state.api { c, now -> SessionFlow.attach(c, s2, Attachment(AttachmentKind.PAGE, pid), now) }
            state.api { c, now -> SessionFlow.addQuickNote(c, s2, "Preguntar por el barquero", now) }
        }
        return s1 to state.campaign!!.sessions.last().id
    }
    return listOf(
        "35-sesiones" to {
            val (_, s2) = setup()
            state.tab = Tab.SESSIONS
            ui.selectedId = s2
        },
        "37-mesa" to {
            val (s1, _) = setup()
            state.tab = Tab.SESSIONS
            ui.selectedId = s1
            ui.startSession(s1)
            ui.showEnemies(ui.playable(state.campaign!!).last())
        },
        "38-nota-rapida" to {
            val (_, s2) = setup()
            state.tab = Tab.SESSIONS
            ui.selectedId = s2
            ui.quickText = "El barquero tenía el sello del farero"
            ui.quickNoteOpen = true
        },
    )
}
