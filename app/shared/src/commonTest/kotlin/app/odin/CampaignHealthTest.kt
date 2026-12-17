package app.odin

import app.odin.core.BoardNode
import app.odin.core.BrokenMention
import app.odin.core.BrokenRef
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.RefField
import app.odin.core.Relation
import app.odin.core.RelationKind
import app.odin.core.campaignHealth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CampaignHealthTest {
    @Test
    fun detectsOrphansBrokenMentionsAndBrokenRefsAndIgnoresArchived() {
        val city = Entry(id = "p1", category = Category.PLACE, name = "Puerto Gris")
        val orphan = Entry(id = "n1", category = Category.CHARACTER, name = "Viajero Solitario")
        val withBrokenMention = Entry(
            id = "n2",
            category = Category.CHARACTER,
            name = "Cronista",
            placeId = "p1",
            summary = "Busca a @[Fantasma del Norte]",
            body = "Visitó @[Puerto Gris] y preguntó por @[Torre Perdida].",
        )
        val withBrokenRefs = Entry(
            id = "n3",
            category = Category.CHARACTER,
            name = "Exiliado",
            parentId = "no-parent",
            placeId = "no-place",
            factionId = "no-faction",
            familyId = "no-family",
        )
        val archivedBroken = Entry(
            id = "a1",
            category = Category.CHARACTER,
            name = "Borrador Viejo",
            archived = true,
            body = "Habla con @[Nadie Existe]",
            parentId = "id-muerto",
        )

        val campaign = Campaign(
            id = "c1",
            name = "Campaña con fallas",
            entries = listOf(city, orphan, withBrokenMention, withBrokenRefs, archivedBroken),
            board = listOf(BoardNode(entryId = "p1", x = 0f, y = 0f)),
        )

        val report = campaignHealth(campaign)

        assertFalse(report.isHealthy)
        assertEquals(listOf("n1"), report.orphans.map { it.id })
        assertEquals(
            listOf(
                BrokenMention("n2", "Cronista", "Fantasma del Norte"),
                BrokenMention("n2", "Cronista", "Torre Perdida"),
            ),
            report.brokenMentions,
        )
        assertEquals(
            listOf(
                BrokenRef("n3", "Exiliado", RefField.PARENT, "no-parent"),
                BrokenRef("n3", "Exiliado", RefField.PLACE, "no-place"),
                BrokenRef("n3", "Exiliado", RefField.FACTION, "no-faction"),
                BrokenRef("n3", "Exiliado", RefField.FAMILY, "no-family"),
            ),
            report.brokenRefs,
        )
        assertEquals(7, report.totalIssues)
    }

    @Test
    fun healthyCampaignReportsNoIssues() {
        val place = Entry(id = "p1", category = Category.PLACE, name = "Valverde")
        val faction = Entry(id = "f1", category = Category.FACTION, name = "Guardia del Alba")
        val family = Entry(id = "fam1", category = Category.FAMILY, name = "Casa Solis", parentId = "p1")
        val npcByPlace = Entry(
            id = "n1",
            category = Category.CHARACTER,
            name = "Elara",
            placeId = "p1",
            familyId = "fam1",
            body = "Trabaja con @[Guardia del Alba] en @[Valverde].",
        )
        val npcByRelation = Entry(id = "n2", category = Category.CHARACTER, name = "Varn")
        val npcByManualBoard = Entry(id = "n3", category = Category.CHARACTER, name = "Nyra")

        val campaign = Campaign(
            id = "c2",
            name = "Campaña sana",
            entries = listOf(place, faction, family, npcByPlace, npcByRelation, npcByManualBoard),
            relations = listOf(Relation(id = "r1", sourceId = "n1", targetId = "n2", kind = RelationKind.ALLY)),
            board = listOf(
                BoardNode(entryId = "p1", x = 0f, y = 0f),
                BoardNode(entryId = "f1", x = 100f, y = 0f),
            ),
            manualBoard = listOf(BoardNode(entryId = "n3", x = 50f, y = 50f)),
        )

        val report = campaignHealth(campaign)

        assertTrue(report.isHealthy)
        assertEquals(0, report.totalIssues)
        assertTrue(report.orphans.isEmpty())
        assertTrue(report.brokenMentions.isEmpty())
        assertTrue(report.brokenRefs.isEmpty())
    }
}
