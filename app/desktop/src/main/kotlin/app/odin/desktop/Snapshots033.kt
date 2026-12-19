package app.odin.desktop

import app.odin.core.api.ApiResult
import app.odin.core.api.CampaignApi
import app.odin.core.nowMillis
import app.odin.core.notebook.PageMode
import app.odin.core.notebook.SessionFlow
import app.odin.core.notebook.SessionRole
import app.odin.ui.AppState
import app.odin.ui.Tab
import app.odin.ui.api

/** Escenas de la Libreta (0.3.3). [opened] deja la app en el estado base de las capturas. */
internal fun notebookScenes(state: AppState, opened: () -> Unit, entryId: String): List<Pair<String, () -> Unit>> {
    fun reset() {
        opened()
        state.toast = null
        state.tab = Tab.NOTEBOOK
        state.notebook.openPageId = null
        state.notebook.inspectEntryId = null
    }
    return listOf(
        "30-libreta-vacia" to { reset(); state.update { it.copy(pages = emptyList()) } },
        "31-libreta-arbol" to {
            reset()
            if (state.campaign!!.pages.isEmpty()) {
                val sessionId = state.campaign!!.sessions.first().id
                fun add(title: String, folder: String, body: String): String {
                    var id = ""
                    state.api { c, now -> CampaignApi.createPage(c, title, folder, PageMode.FREE, body, now).also { if (it is ApiResult.Ok) id = it.changes.first().id } }
                    return id
                }
                val varn = state.entry(entryId)!!
                val s2 = add("Sesión 2: El muelle sur", "Campañas", "La niebla cubre el muelle. @[${varn.name}]($entryId) observa desde la grúa rota.\n\nLos estibadores no hablan.")
                add("Rumores en los muelles", "Notas", "Dicen que algo se mueve bajo el agua.")
                add("Cronología de Puerto Gris", "Notas", "Año 1: se funda el puerto.")
                state.api { c, now -> SessionFlow.markPage(c, s2, sessionId, SessionRole.SESSION, now) }
            }
            state.notebook.open(state.campaign!!.pages.first { it.title.startsWith("Sesión 2") }.id)
            state.notebook.openEntry(entryId)
        },
    )
}
