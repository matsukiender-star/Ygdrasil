package app.odin

import app.odin.core.SampleCampaign
import app.odin.core.api.ApiResult
import app.odin.core.api.CampaignApi
import app.odin.core.notebook.Page
import app.odin.core.notebook.PageFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PageOrderTest {
    @Test
    fun orderSurvivesTheFileAndOldFilesHaveNone() {
        val p = Page("pg-1", "Notas/A.md", "A", body = "hola", order = 3)
        assertEquals(3, PageFile.parse("Notas/A.md", PageFile.write(p)) { "n" }.order)
        assertNull(PageFile.parse("A.md", "---\nid: pg-2\nmodo: libre\n---\nhola") { "n" }.order)
    }

    @Test
    fun placeMovesToFolderAndRenumbersOnlyThatFolder() {
        val base = SampleCampaign.build("Prueba", 0).let { c ->
            c.copy(pages = listOf(Page("a", "A.md", "A"), Page("b", "B.md", "B"), Page("c", "Lugares/C.md", "C")))
        }
        val r = CampaignApi.placePage(base, "a", "Lugares/A.md", listOf("a", "c"), 1) as ApiResult.Ok
        val byId = r.campaign.pages.associateBy { it.id }
        assertEquals("Lugares/A.md", byId.getValue("a").path)
        assertEquals(0, byId.getValue("a").order)
        assertEquals(1, byId.getValue("c").order)
        assertNull(byId.getValue("b").order)
        assertEquals(setOf("a", "c"), r.changes.map { it.id }.toSet())
    }
}
