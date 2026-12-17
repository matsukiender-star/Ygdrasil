package app.odin

import app.odin.board.BoardFilter
import app.odin.board.BoardGraph
import app.odin.core.Campaign
import app.odin.core.CampaignOps
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.Relation
import app.odin.core.RelationDirection
import app.odin.core.RelationKind
import app.odin.core.RelationOps
import app.odin.core.relationSuggestions
import app.odin.core.text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RelationsTest {
    private val base = Campaign("c", "C", entries = listOf(Entry("a", Category.CHARACTER, "Ana"), Entry("b", Category.CHARACTER, "Beto"), Entry("d", Category.CHARACTER, "Dina")))

    private fun save(c: Campaign, s: String, t: String, k: RelationKind, mutual: Boolean = false, label: String = "", level: Int = 1, editId: String? = null) =
        RelationOps.save(c, s, t, k, label, level, mutual, "", false, 1, editId)

    @Test
    fun aPairHoldsOneMutualAndOneArrowEachWay() {
        var c = base
        c = save(c, "a", "b", RelationKind.ALLY, mutual = true, label = "Socios").first
        c = save(c, "a", "b", RelationKind.ROMANCE, label = "Amor no correspondido").first
        c = save(c, "b", "a", RelationKind.NEMESIS).first
        assertEquals(3, c.relations.size)
        // Una cuarta en un lugar ocupado reemplaza a la que estaba: nunca hay más de tres.
        c = save(c, "b", "a", RelationKind.ALLY, mutual = true, label = "Hermanos de armas").first
        c = save(c, "a", "b", RelationKind.FRIEND).first
        assertEquals(3, c.relations.size)
        assertEquals("Hermanos de armas", RelationOps.find(c, "a", "b", mutual = true)!!.label)
        assertEquals(RelationKind.FRIEND, RelationOps.find(c, "a", "b", mutual = false)!!.kind)
        assertEquals(RelationKind.NEMESIS, RelationOps.find(c, "b", "a", mutual = false)!!.kind)
    }

    @Test
    fun rankedTellsTheDirectionFromEachEntry() {
        var c = save(base, "a", "b", RelationKind.ROMANCE).first
        c = save(c, "a", "b", RelationKind.ALLY, mutual = true).first
        val fromA = RelationOps.ranked(c, "a").associate { it.relation.kind to it.direction }
        val fromB = RelationOps.ranked(c, "b").associate { it.relation.kind to it.direction }
        assertEquals(RelationDirection.OUTGOING, fromA[RelationKind.ROMANCE])
        assertEquals(RelationDirection.INCOMING, fromB[RelationKind.ROMANCE])
        assertEquals(RelationDirection.MUTUAL, fromB[RelationKind.ALLY])
        assertEquals("Ana", RelationOps.ranked(c, "b").first().other.name)
    }

    @Test
    fun editingKeepsTheIdAndMovingToAnOccupiedSlotReplacesTheOther() {
        val (c1, arrow) = save(base, "a", "b", RelationKind.FRIEND)
        val (c2, mutualId) = save(c1, "a", "b", RelationKind.ALLY, mutual = true)
        val c3 = RelationOps.move(c2, "a", arrow, 0, 2)
        // La flecha se edita y pasa a mutua: ocupa el lugar de la mutua, conserva su id y su lugar en el ranking.
        val (c4, id) = save(c3, "a", "b", RelationKind.FAMILY, mutual = true, editId = arrow)
        assertEquals(arrow, id)
        assertEquals(listOf(arrow), c4.relations.map { it.id })
        assertTrue(c4.relations.none { it.id == mutualId })
        assertEquals(listOf(arrow), c4.entries.single { it.id == "a" }.relationOrder)
    }

    @Test
    fun levelIsClampedAndTextFallsBackToTheKind() {
        assertEquals(1, save(base, "a", "b", RelationKind.FRIEND, level = 0).first.relations.single().level)
        assertEquals(5, save(base, "a", "b", RelationKind.FRIEND, level = 9).first.relations.single().level)
        assertEquals("Amigo", save(base, "a", "b", RelationKind.FRIEND, label = "  ").first.relations.single().text())
    }

    @Test
    fun rankingFollowsTheOrderThenCreation() {
        var c = base
        val ids = listOf("b" to false, "d" to false, "b" to true).map { (t, m) -> save(c, "a", t, RelationKind.FRIEND, mutual = m).also { c = it.first }.second }
        c = RelationOps.move(c, "a", ids[2], 0, 3)
        assertEquals(listOf(ids[2], ids[0], ids[1]), RelationOps.ranked(c, "a").map { it.relation.id })
        assertEquals(listOf(ids[0], ids[2]), RelationOps.ranked(c, "b").map { it.relation.id })
    }

    @Test
    fun deletingAnEntryCleansRelationsAndRankings() {
        val (c1, id) = save(base, "a", "b", RelationKind.FRIEND)
        val c2 = RelationOps.move(c1, "a", id, 0, 2)
        val c3 = CampaignOps.deleteEntry(c2, "b", 3)
        assertTrue(c3.relations.isEmpty())
        assertTrue(c3.entries.single { it.id == "a" }.relationOrder.isEmpty())
        val c4 = RelationOps.delete(c2, id, 4)
        assertTrue(c4.entries.single { it.id == "a" }.relationOrder.isEmpty())
    }

    @Test
    fun selfRelationIsRejected() {
        assertFailsWith<IllegalArgumentException> { save(base, "a", "a", RelationKind.FRIEND) }
        assertFailsWith<IllegalArgumentException> { save(base, "a", "zz", RelationKind.FRIEND) }
    }

    @Test
    fun mergeSlotsKeepsTheFirstAndMovesTheRestToItsNote() {
        val list = listOf(
            Relation("1", "a", "b", RelationKind.ALLY, "Socios", mutual = true),
            Relation("2", "b", "a", RelationKind.DEBT, "Le debe dinero", mutual = true, note = "100 po"),
            Relation("3", "a", "b", RelationKind.FRIEND),
        )
        val merged = RelationOps.mergeSlots(list)
        assertEquals(listOf("1", "3"), merged.map { it.id })
        assertEquals("También: Deuda (Le debe dinero) 100 po", merged.first().note)
    }

    @Test
    fun boardEdgesCarryDirectionLevelAndId() {
        val (c, id) = save(base, "a", "b", RelationKind.ROMANCE, level = 4)
        val e = BoardGraph.edges(c, BoardFilter()).single()
        assertTrue(e.directed); assertEquals(4, e.level); assertEquals(id, e.relationId)
        assertFalse(BoardGraph.edges(save(base, "a", "b", RelationKind.ALLY, mutual = true).first, BoardFilter()).single().directed)
    }

    @Test
    fun everyKindButOtherHasSuggestions() {
        assertTrue("Amor no correspondido" in relationSuggestions.getValue(RelationKind.ROMANCE))
        assertTrue(RelationKind.entries.all { relationSuggestions.containsKey(it) || it == RelationKind.OTHER })
    }
}
