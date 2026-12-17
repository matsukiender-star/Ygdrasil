package app.odin

import app.odin.board.SnowflakeLayout
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.Hierarchy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HierarchyTest {
    private fun e(id: String, cat: Category, parentId: String? = null, placeId: String? = null, factionId: String? = null, familyId: String? = null) =
        Entry(id, cat, id, parentId = parentId, placeId = placeId, factionId = factionId, familyId = familyId)

    @Test
    fun onlyDownwardsAndNotesAnywhere() {
        assertTrue(Hierarchy.canHold(null, Category.CHARACTER))
        assertTrue(Hierarchy.canHold(Category.FACTION, Category.PLACE))
        assertTrue(Hierarchy.canHold(Category.PLACE, Category.CHARACTER))
        assertTrue(Hierarchy.canHold(Category.PLACE, Category.PLACE))
        assertTrue(Hierarchy.canHold(Category.CHARACTER, Category.NOTE))
        assertFalse(Hierarchy.canHold(Category.CHARACTER, Category.PLACE))
        assertTrue(Hierarchy.canHold(Category.FAMILY, Category.SHOP))
        assertTrue(Hierarchy.canHold(Category.SHOP, Category.FAMILY))
        assertFalse(Hierarchy.canHold(Category.SHOP, Category.PLACE))
        assertFalse(Hierarchy.canHold(Category.NOTE, Category.NOTE))
        assertEquals(listOf(Category.FAMILY, Category.QUEST, Category.SHOP, Category.PLAYER, Category.CHARACTER, Category.CREATURE, Category.ITEM, Category.NOTE), Hierarchy.childOptions(Category.SHOP))
        assertEquals(Category.FACTION, Hierarchy.childOptions(null).first())
    }

    @Test
    fun parentIsTheClosestAllowedOne() {
        val gremio = e("gremio", Category.FACTION)
        val puerto = e("puerto", Category.PLACE, factionId = "gremio")
        val fam = e("fam", Category.FAMILY, placeId = "puerto")
        val varn = e("varn", Category.CHARACTER, placeId = "puerto", factionId = "gremio", familyId = "fam")
        val raro = e("raro", Category.PLACE, parentId = "varn") // un lugar no puede colgar de un NPC
        val byId = listOf(gremio, puerto, fam, varn, raro).associateBy { it.id }
        assertEquals("gremio", Hierarchy.parentOf(puerto, byId))
        assertEquals("fam", Hierarchy.parentOf(varn, byId))
        assertNull(Hierarchy.parentOf(raro, byId))
        assertNull(Hierarchy.parentOf(gremio, byId))
    }

    @Test
    fun attachSetsTheMeaningfulField() {
        val puerto = e("puerto", Category.PLACE)
        val npc = Hierarchy.attach(e("n", Category.CHARACTER), puerto)
        assertEquals("puerto", npc.parentId); assertEquals("puerto", npc.placeId)
        val fam = Hierarchy.attach(e("n2", Category.CHARACTER), e("f", Category.FAMILY))
        assertEquals("f", fam.familyId)
        val loose = Hierarchy.attach(npc, null)
        assertNull(loose.parentId); assertNull(loose.placeId)
        assertNull(Hierarchy.parentOf(loose, mapOf("puerto" to puerto)))
    }

    @Test
    fun possibleParentsAvoidCycles() {
        val a = e("a", Category.PLACE)
        val b = e("b", Category.PLACE, parentId = "a")
        val c = Campaign("c", "C", entries = listOf(a, b, e("n", Category.CHARACTER, placeId = "b")))
        val forA = Hierarchy.possibleParents(c, a).map { it.id }
        assertFalse("b" in forA, "b es hijo de a: sería un círculo")
        assertFalse("n" in forA)
    }

    @Test
    fun snowflakeFollowsTheHierarchyWithoutFakeBranches() {
        val c = Campaign("c", "C", entries = listOf(
            e("gremio", Category.FACTION), e("puerto", Category.PLACE, factionId = "gremio"),
            e("varn", Category.CHARACTER, placeId = "puerto"), e("kael", Category.PLAYER),
        ))
        val nodes = SnowflakeLayout.layout(c).associateBy { it.entryId }
        assertTrue(nodes.values.none { it.groupLabel != null })
        assertEquals("gremio", nodes["puerto"]!!.parentId)
        assertEquals("puerto", nodes["varn"]!!.parentId)
        assertNull(nodes["kael"]!!.parentId)
        assertEquals(3, nodes["varn"]!!.depth)
    }

    @Test
    fun everyBranchButNotesGetsItsPlusChild() {
        val c = Campaign("c", "C", entries = listOf(e("gremio", Category.FACTION), e("varn", Category.CHARACTER, factionId = "gremio"), e("nota", Category.NOTE, parentId = "varn")))
        val plus = SnowflakeLayout.layout(c, withPlus = true).filter { it.plus }.map { it.parentId }.toSet()
        assertEquals(setOf(null, "gremio", "varn"), plus)
        assertEquals(listOf<String?>(null), SnowflakeLayout.layout(Campaign("v", "V"), withPlus = true).filter { it.plus }.map { it.parentId })
    }
}
