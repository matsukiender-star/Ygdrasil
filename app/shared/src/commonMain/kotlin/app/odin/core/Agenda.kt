package app.odin.core

import app.odin.core.notebook.SessionStatus

/** Lo que sigue en una campaña. [session] es la próxima sin jugar; null si todavía no se crea. [day] es su fecha en días de época. */
data class AgendaItem(val campaign: Campaign, val session: SessionLog?) {
    val ready: Boolean get() = session?.status == SessionStatus.READY
    val day: Long? = parseDay(campaign.nextSessionDate)
}

/** Lo que sigue en cada campaña activa: primero lo que falta preparar y luego lo listo; en cada parte, por fecha y al final lo que no tiene. */
fun agenda(campaigns: List<Campaign>): List<AgendaItem> = campaigns
    .filter { it.status == CampaignStatus.ACTIVE }
    .map { c -> AgendaItem(c, c.sessions.filter { it.status != SessionStatus.PLAYED }.minByOrNull { it.number }) }
    .sortedWith(compareBy({ it.ready }, { it.day ?: Long.MAX_VALUE }, { it.campaign.nextSession.isBlank() }))

private val dayText = Regex("(\\d{1,2})[/-](\\d{1,2})[/-](\\d{4})")

/** "15/01/2027" en días de época; null si está vacía, a medias o no existe (31/02). */
fun parseDay(text: String): Long? = dayText.matchEntire(text.trim())?.destructured?.let { (d, m, y) -> epochDay(y.toInt(), m.toInt(), d.toInt()) }

/** Cuánto falta para [day]: "Hoy", "Mañana", "En 5 días" o "Hace 2 días". */
fun daysAway(day: Long, today: Long): String = when (val n = day - today) {
    0L -> "Hoy"
    1L -> "Mañana"
    -1L -> "Ayer"
    else -> if (n > 0) "En $n días" else "Hace ${-n} días"
}
