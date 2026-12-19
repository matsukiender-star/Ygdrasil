package app.odin.core.api

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.notebook.Page
import app.odin.core.notebook.PageMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class CampaignApiTest {
    private val ilse = Entry("npc-1", Category.CHARACTER, "Ilse Montaraz")
    private val c = Campaign(id = "c", name = "C", entries = listOf(ilse))

    private fun ok(r: ApiResult) = assertIs<ApiResult.Ok>(r)

    @Test fun createPageNeedsTitle() {
        assertEquals(ApiResult.Fail("La página necesita un título."), CampaignApi.createPage(c, "  ", "", PageMode.FREE, "", 1))
    }

    @Test fun createPageReportsChange() {
        val r = ok(CampaignApi.createPage(c, "Mapa", "Mundo", PageMode.FREE, "hola", 1))
        val p = r.campaign.pages.single()
        assertTrue(p.id.startsWith("pg-"))
        assertEquals("Mundo/Mapa.md", p.path)
        assertEquals(listOf(Change("page", p.id, "create")), r.changes)
    }

    @Test fun updatePageAddsBlockIds() {
        val p = ok(CampaignApi.createPage(c, "A", "", PageMode.BLOCKS, "", 1)).campaign.pages.single()
        val r = ok(CampaignApi.updatePage(c.copy(pages = listOf(p)), p.copy(body = "> [!leer] Texto"), 2))
        assertTrue(Regex("\\^b-[A-Za-z0-9]+").containsMatchIn(r.campaign.pages.single().body))
        assertEquals(Change("page", p.id, "update"), r.changes.single())
    }

    @Test fun renameKeepsIdAndMoveChangesFolder() {
        val p = ok(CampaignApi.createPage(c, "A", "X", PageMode.FREE, "", 1)).campaign.pages.single()
        val c2 = c.copy(pages = listOf(p))
        val r = ok(CampaignApi.renamePage(c2, p.id, "B", 2)).campaign.pages.single()
        assertEquals(p.id, r.id); assertEquals("B", r.title); assertEquals("X/B.md", r.path)
        assertEquals("Y/A.md", ok(CampaignApi.movePage(c2, p.id, "Y", 2)).campaign.pages.single().path)
        val d = ok(CampaignApi.deletePage(c2, p.id, 2))
        assertTrue(d.campaign.pages.isEmpty()); assertEquals(Change("page", p.id, "delete"), d.changes.single())
    }

    @Test fun cutToEntryLeavesLink() {
        val body = "Antes\nUn viejo posadero llamado Tomas.\nDespués"
        val p = Page("pg-1", "a.md", "A", body = body)
        val start = body.indexOf("Un viejo")
        val r = ok(CampaignApi.cutToEntry(c.copy(pages = listOf(p)), "pg-1", start until body.indexOf("\nDespués"), Category.CHARACTER, "Tomas", 5))
        val e = r.campaign.entries.single { it.name == "Tomas" }
        assertEquals("Un viejo posadero llamado Tomas.", e.body)
        assertEquals("Antes\n@[Tomas](${e.id})\nDespués", r.campaign.pages.single().body)
        assertTrue(r.changes.contains(Change("entry", e.id, "create")) && r.changes.contains(Change("page", "pg-1", "update")))
    }

    @Test fun linkNamesSkipsExistingMentions() {
        val p = Page("pg-1", "a.md", "A", body = "Ilse Montaraz llegó. @[Ilse Montaraz](npc-1) y @Ilse Montaraz ya.")
        val r = ok(CampaignApi.linkNames(c.copy(pages = listOf(p)), "pg-1", null, 3))
        assertEquals("@[Ilse Montaraz](npc-1) llegó. @[Ilse Montaraz](npc-1) y @Ilse Montaraz ya.", r.campaign.pages.single().body)
        val only = ok(CampaignApi.linkNames(c.copy(pages = listOf(p)), "pg-1", listOf("Nadie"), 3))
        assertTrue(only.changes.isEmpty())
    }

    @Test fun noteToPageMovesText() {
        val note = Entry("n1", Category.NOTE, "Idea", body = "Texto largo")
        val r = ok(CampaignApi.noteToPage(c.copy(entries = c.entries + note), "n1", 4))
        val p = r.campaign.pages.single()
        assertEquals("Texto largo", p.body); assertEquals("Idea", p.title)
        assertEquals("@[Idea](${p.id})", r.campaign.entries.single { it.id == "n1" }.body)
    }

    @Test fun entriesAndRelations() {
        val e = Entry("e9", Category.CHARACTER, "Nuevo")
        val r = ok(CampaignApi.upsertEntry(c, e, 1))
        assertEquals(Change("entry", "e9", "create"), r.changes.single())
        assertEquals(Change("entry", "e9", "update"), ok(CampaignApi.upsertEntry(r.campaign, e, 2)).changes.single())
        assertIs<ApiResult.Fail>(CampaignApi.deleteEntry(c, "nope", 1))
        assertEquals(Change("entry", "e9", "delete"), ok(CampaignApi.deleteEntry(r.campaign, "e9", 2)).changes.single())
        val dup = ok(CampaignApi.duplicateEntry(c, "npc-1", 1))
        assertEquals("create", dup.changes.single().op)
        assertIs<ApiResult.Fail>(CampaignApi.upsertRelation(c, app.odin.core.Relation("r", "npc-1", "npc-1", app.odin.core.RelationKind.entries.first()), 1))
    }
}
