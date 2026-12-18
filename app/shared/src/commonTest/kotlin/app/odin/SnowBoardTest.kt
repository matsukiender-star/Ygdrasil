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

    /** Plegar una rama quita todo lo que cuelga de ella (nietos incluidos) y deja la ficha. */
    @Test
    fun foldingABranchHidesItsWholeSubtree() {
        val c = SampleCampaign.build("Copo", 1L)
        val full = BoardGraph.snowTree(c, BoardFilter())
        val parents = BoardGraph.snowParents(full)
        val root = parents.first { p -> full.any { it.parentId == p && it.entryId in parents } }
        val hidden = BoardGraph.snowHidden(full, setOf(root)).getValue(root)
        val child = full.first { it.parentId == root && it.entryId in parents }.entryId!!
        assertTrue(child in hidden)
        assertTrue(full.filter { it.parentId == child && !it.plus }.all { it.entryId in hidden })
        assertTrue(root !in hidden)
        val folded = BoardGraph.snowTree(c.copy(entries = c.entries.filter { it.id !in hidden }), BoardFilter())
        assertTrue(folded.none { it.entryId in hidden })
        assertTrue(folded.any { it.entryId == root })
    }
}
