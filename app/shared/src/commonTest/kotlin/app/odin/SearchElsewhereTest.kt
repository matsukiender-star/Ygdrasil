package app.odin

import app.odin.core.Campaign
import app.odin.core.FoundKind
import app.odin.core.LibraryItem
import app.odin.core.LibraryKind
import app.odin.core.Search
import app.odin.core.SessionLog
import app.odin.core.notebook.Page
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SearchElsewhereTest {
    private val c = Campaign(
        id = "c", name = "C",
        pages = listOf(Page("p1", "Uno.md", "Uno", body = "Aquí @[Vela](e1) cuida\nel faro viejo."), Page("p2", "Faro.md", "El Faro")),
        sessions = listOf(SessionLog("s1", 1, summary = "Llegaron al faro"), SessionLog("s2", 2, openThreads = "¿Quién apagó el FARO?")),
        library = listOf(LibraryItem("l1", LibraryKind.PDF, "Mapas", "biblioteca/mapas.pdf", tags = listOf("faros")), LibraryItem("l2", LibraryKind.LINK, "Otro", "https://example.com")),
    )

    @Test fun findsPagesSessionsAndLibrary() {
        val found = Search.elsewhere(c, " faro ")
        assertEquals(listOf("p2", "p1", "s2", "s1", "l1"), found.map { it.id })
        assertEquals("", found.first().snippet)
        assertEquals("Aquí Vela cuida el faro viejo.", found[1].snippet)
        assertEquals(listOf(FoundKind.PAGE, FoundKind.PAGE, FoundKind.SESSION, FoundKind.SESSION, FoundKind.LIBRARY), found.map { it.kind })
    }

    @Test fun sessionByNumberAndLimits() {
        assertEquals(listOf("s2"), Search.elsewhere(c, "sesión 2").map { it.id })
        assertTrue(Search.elsewhere(c, "  ").isEmpty())
        assertEquals(1, Search.elsewhere(c.copy(library = emptyList(), sessions = emptyList()), "faro", each = 1).size)
    }
}
