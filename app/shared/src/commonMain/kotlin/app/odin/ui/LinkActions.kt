package app.odin.ui

import app.odin.core.AppLink
import app.odin.core.Category

/** El enlace a algo de la campaña abierta. */
fun AppState.linkTo(kind: AppLink.Kind, id: String): String = AppLink(campaign?.id.orEmpty(), kind, id).toString()

/** Va a donde dice [text]; si es de otra campaña, guarda la abierta y cambia. Devuelve false si no es un enlace de Ygdrasil. */
fun AppState.openLink(text: String): Boolean {
    val link = AppLink.parse(text) ?: return false
    if (campaign?.id != link.campaignId) {
        val target = runCatching { repo.load(link.campaignId) }.getOrNull() ?: return true.also { notify("Ese enlace es de una campaña que no está en esta computadora") }
        if (campaign != null && !flush()) return true.also { notify(lastError ?: "No se pudo guardar la campaña abierta") }
        openCampaign(target)
    }
    val c = campaign ?: return true
    val found = when (link.kind) {
        null -> true
        AppLink.Kind.ENTRY -> c.entries.firstOrNull { it.id == link.id }?.let { e -> if (e.category == Category.PLAYER) openPlayerSheet(e.id) else openEntryId = e.id } != null
        AppLink.Kind.PAGE -> c.pages.any { it.id == link.id }.also { if (it) { navigateToTab(this, Tab.NOTEBOOK); notebook.open(link.id) } }
        AppLink.Kind.SESSION -> c.sessions.any { it.id == link.id }.also { if (it) { navigateToTab(this, Tab.SESSIONS); sessionUi.selectedId = link.id } }
        AppLink.Kind.MAP -> c.maps.any { it.id == link.id }.also { if (it) { navigateToTab(this, Tab.MAPS); mapId = link.id } }
    }
    if (!found) notify("Lo que buscaba ese enlace ya no existe")
    return true
}
