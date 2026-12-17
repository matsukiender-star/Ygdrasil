package app.odin

import app.odin.board.BoardFilter
import app.odin.board.BoardGraph
import app.odin.core.Category
import app.odin.core.SampleCampaign
import kotlin.test.Test
import kotlin.test.assertTrue

class SnowBoardTest {
    @Test
    fun snowTreeHidesFilteredCategoriesAndKeepsParentsVisible() {
        val c = SampleCampaign.build("Prueba", 1L)
        val f = BoardFilter(categories = Category.entries.toSet() - Category.FACTION)
        val nodes = BoardGraph.snowTree(c, f)
        val ids = nodes.mapNotNull { it.entryId }.toSet()
        val byId = c.entries.associateBy { it.id }
        assertTrue(ids.isNotEmpty())
        assertTrue(nodes.filter { !it.plus && it.entryId != null }.none { byId.getValue(it.entryId!!).category == Category.FACTION })
        assertTrue(nodes.all { it.parentId == null || it.parentId in ids })
    }
}
