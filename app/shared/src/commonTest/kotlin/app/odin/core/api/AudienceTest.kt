package app.odin.core.api

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.NpcProfile
import app.odin.core.Relation
import app.odin.core.RelationKind
import app.odin.core.notebook.Page
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AudienceTest {
    private val body = "Intro pública.\n> [!secreto] Trampa ^b-s1\n> FRASE_BLOQUE_SECRETO\n\nFinal pública."
    private val c = Campaign(
        id = "c", name = "C", privateNotes = "FRASE_NOTAS_PRIVADAS",
        entries = listOf(
            Entry("e1", Category.CHARACTER, "Ilse", npc = NpcProfile(fields = mapOf("secret" to "FRASE_SECRETO_NPC", "bio" to "FRASE_BIO_PUBLICA"))),
            Entry("e2", Category.CHARACTER, "Villano", summary = "FRASE_FICHA_PRIVADA", isPrivate = true),
        ),
        relations = listOf(Relation("r1", "e1", "e2", RelationKind.entries.first())),
        pages = listOf(
            Page("pg-1", "a.md", "Pública", body = body),
            Page("pg-2", "b.md", "Oculta", private = true, body = "FRASE_PAGINA_PRIVADA"),
        ),
    )
    private val secrets = listOf("FRASE_BLOQUE_SECRETO", "FRASE_PAGINA_PRIVADA", "FRASE_FICHA_PRIVADA", "FRASE_SECRETO_NPC", "FRASE_NOTAS_PRIVADAS")

    @Test fun mesaViewHidesSecretEventsAndQuickNotes() {
        val c2 = c.copy(
            calendarEvents = listOf(app.odin.core.CalendarEvent(id = "ev1", title = "FRASE_EVENTO_SECRETO", year = 1, month = 1, day = 1, secret = true)),
            sessions = listOf(app.odin.core.SessionLog("s1", 1, quickNotes = listOf(app.odin.core.notebook.QuickNote("n1", 0, "FRASE_NOTA_RAPIDA")))),
        )
        val all = Json.encodeToString(Campaign.serializer(), CampaignApi.view(c2, Audience.MESA))
        assertFalse("FRASE_EVENTO_SECRETO" in all)
        assertFalse("FRASE_NOTA_RAPIDA" in all)
        val table = Json.encodeToString(Campaign.serializer(), app.odin.core.TableView.mask(c2))
        assertFalse("FRASE_NOTA_RAPIDA" in table)
        assertFalse("FRASE_NOTAS_PRIVADAS" in table)
    }

    @Test fun mesaViewHidesEverySecret() {
        val v = CampaignApi.view(c, Audience.MESA)
        val all = Json.encodeToString(Campaign.serializer(), v) + v.pages.joinToString { it.body + it.title }
        secrets.forEach { assertFalse(it in all, it) }
        assertTrue("FRASE_BIO_PUBLICA" in all)
        assertTrue("Intro pública." in all && "Final pública." in all)
        assertEquals(listOf("pg-1"), v.pages.map { it.id })
        assertEquals(listOf("e1"), v.entries.map { it.id })
        assertTrue(v.relations.isEmpty())
    }

    @Test fun dmViewIsUntouched() = assertEquals(c, CampaignApi.view(c, Audience.DM))

    @Test fun searchRespectsAudience() {
        secrets.filter { it != "FRASE_NOTAS_PRIVADAS" }.forEach {
            assertTrue(CampaignApi.search(c, it, Audience.MESA).isEmpty(), it)
        }
        assertTrue(CampaignApi.search(c, "FRASE_BLOQUE_SECRETO", Audience.DM).any { it.id == "pg-1" })
        assertTrue(CampaignApi.search(c, "FRASE_PAGINA_PRIVADA", Audience.DM).any { it.id == "pg-2" })
        assertTrue(CampaignApi.search(c, "FRASE_FICHA_PRIVADA", Audience.DM).any { it.id == "e2" })
        assertTrue(CampaignApi.search(c, "Pública", Audience.MESA).any { it.kind == "page" })
    }

    @Test fun logKeepsLast200() {
        repeat(250) { ApiLog.record(Source.APP, listOf(Change("page", "p$it", "create")), it.toLong()) }
        assertEquals(200, ApiLog.recent.size)
        assertEquals("p249", ApiLog.recent.last().changes.single().id)
    }
}
