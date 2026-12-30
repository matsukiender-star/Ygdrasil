package app.odin.core

import app.odin.core.notebook.SessionStatus

/** Lo que sigue en una campaña. [session] es la próxima sin jugar; null si todavía no se crea. */
data class AgendaItem(val campaign: Campaign, val session: SessionLog?) {
    val ready: Boolean get() = session?.status == SessionStatus.READY
}

/**
 * Lo que sigue en cada campaña activa: primero lo que falta preparar y luego lo que ya está listo.
 * En cada parte van antes las que tienen fecha anotada; no se ordenan por día porque [Campaign.nextSession] es texto libre.
 */
fun agenda(campaigns: List<Campaign>): List<AgendaItem> = campaigns
    .filter { it.status == CampaignStatus.ACTIVE }
    .map { c -> AgendaItem(c, c.sessions.filter { it.status != SessionStatus.PLAYED }.minByOrNull { it.number }) }
    .sortedWith(compareBy({ it.ready }, { it.campaign.nextSession.isBlank() }))
