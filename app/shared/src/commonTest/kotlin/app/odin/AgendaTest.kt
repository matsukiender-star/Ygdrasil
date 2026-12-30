package app.odin

import app.odin.core.Campaign
import app.odin.core.CampaignStatus
import app.odin.core.SessionLog
import app.odin.core.agenda
import app.odin.core.daysAway
import app.odin.core.notebook.SessionStatus
import app.odin.core.parseDay
import kotlin.test.Test
import kotlin.test.assertEquals

class AgendaTest {
    @Test fun pendingFirstThenReadyAndOnlyActiveCampaigns() {
        fun s(n: Int, st: SessionStatus) = SessionLog("s$n", n, status = st)
        val items = agenda(
            listOf(
                Campaign("lista", "Lista", nextSession = "Sábado", sessions = listOf(s(2, SessionStatus.READY), s(1, SessionStatus.PLAYED))),
                Campaign("vacia", "Vacía"),
                Campaign("prep", "Por preparar", nextSession = "Viernes", sessions = listOf(s(4, SessionStatus.PREPARING), s(3, SessionStatus.PREPARING))),
                Campaign("pausa", "En pausa", status = CampaignStatus.PAUSED),
                Campaign("fin", "Terminada", status = CampaignStatus.FINISHED),
            ),
        )
        assertEquals(listOf("prep", "vacia", "lista"), items.map { it.campaign.id })
        assertEquals(listOf("s3", null, "s2"), items.map { it.session?.id }) // la que sigue es la de número más chico sin jugar
    }

    @Test fun aRealDateSortsBeforeFreeText() {
        val items = agenda(
            listOf(
                Campaign("texto", "Texto", nextSession = "Viernes"),
                Campaign("feb", "Febrero", nextSessionDate = "01/02/2027"),
                Campaign("ene", "Enero", nextSessionDate = "15/1/2027"),
                Campaign("mal", "Mal escrita", nextSessionDate = "31/02/2027"),
            ),
        )
        assertEquals(listOf("ene", "feb", "texto", "mal"), items.map { it.campaign.id })
    }

    @Test fun daysAwayReadsNaturally() {
        val d = parseDay("01/01/2027")!!
        assertEquals(listOf("Hoy", "Mañana", "Ayer", "En 3 días", "Hace 2 días"), listOf(d, d - 1, d + 1, d - 3, d + 2).map { daysAway(d, it) })
    }
}
