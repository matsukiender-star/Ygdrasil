package app.odin.desktop

import app.odin.core.api.ApiResult
import app.odin.core.api.CampaignApi
import app.odin.core.nowMillis
import app.odin.core.notebook.PageMode
import app.odin.core.notebook.SessionFlow
import app.odin.core.notebook.SessionRole
import app.odin.ui.AppState
import app.odin.ui.Tab
import app.odin.ui.notebook.PageView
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
    /** La página de ejemplo de la Tarea 10, en el modo y la vista dados; [cursorLine] es el renglón del cursor en el editor Libre. */
    fun pageScene(mode: PageMode, view: PageView, cursorLine: Int?) {
        reset()
        val name = state.entry(entryId)!!.name
        val title = "Sesión 3: La cripta bajo el faro"
        val ns = state.notebook
        if (state.campaign!!.pages.none { it.title == title }) {
            val body = SAMPLE_PAGE.replace("@[V]", "@[$name]($entryId)")
            state.api { c, now -> CampaignApi.createPage(c, title, "Campañas", PageMode.BLOCKS, body, now) }
        }
        val page = state.campaign!!.pages.first { it.title == title }
        ns.setMode(page.id, mode)
        ns.setView(page.id, view)
        ns.freeCursor = cursorLine?.let { n -> page.body.lines().take(n).sumOf { it.length + 1 } + 12 }
        ns.open(page.id)
        ns.openEntry(entryId)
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
        "32-libreta-bloques" to { pageScene(PageMode.BLOCKS, PageView.EDIT, null) },
        "33-libreta-libre" to { pageScene(PageMode.FREE, PageView.EDIT, 2) },
        "34-libreta-libro" to { pageScene(PageMode.BLOCKS, PageView.BOOK, null) },
    )
}

internal val SAMPLE_PAGE = """## La cripta bajo el faro

El grupo llega al faro al caer la noche. @[V] los espera con una **lámpara apagada** y una *mala noticia*.

- Revisar la puerta sellada
- Hablar con el farero

> [!leer] Al abrir la puerta
> Un aire frío huele a sal y a cera vieja. Al fondo, algo arrastra una cadena.

> [!cd 15 Percepción]
> Quien busque entre las sombras nota marcas de garras en la piedra.

> [!secreto]
> El farero es el cultista que invocó la niebla.

> [!encuentro] Guardianes de la cripta
> 2 × @[V]

> [!pregunta]
> ¿Qué hace el grupo con el diario del farero?

| Hora | Evento |
| --- | --- |
| Medianoche | Se apaga el faro |
"""
