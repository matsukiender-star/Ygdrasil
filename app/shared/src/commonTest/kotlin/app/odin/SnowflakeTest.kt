package app.odin

import app.odin.board.SnowNode
import app.odin.board.SnowflakeLayout
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.SampleCampaign
import app.odin.core.SeededRandom
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SnowflakeTest {

    private fun distanceFromCenter(n: SnowNode): Float = hypot(n.x, n.y)

    @Test
    fun centerAtOriginAndEachActiveEntryAppearsOnce() {
        val sample = SampleCampaign.build("Prueba", 1L)
        val archived = Entry(id = "arch_1", category = Category.CHARACTER, name = "Fantasma", archived = true)
        val c = sample.copy(entries = sample.entries + archived)

        val nodes = SnowflakeLayout.layout(c)
        val center = nodes.singleOrNull { it.entryId == null }
        assertNotNull(center, "Debe existir un nodo central para la campaña")
        assertNull(center.parentId)
        assertEquals(0, center.depth)
        assertEquals(0f, center.x)
        assertEquals(0f, center.y)

        val entryNodes = nodes.filter { it.entryId != null }
        val expectedIds = c.entries.filter { !it.archived }.map { it.id }
        assertEquals(expectedIds.size, entryNodes.size)
        assertEquals(expectedIds.toSet(), entryNodes.map { it.entryId }.toSet())
        assertTrue(entryNodes.none { it.entryId == archived.id }, "Las fichas archivadas no deben aparecer")
    }

    @Test
    fun sampleVarekHangsFromPuertoGris() {
        val c = SampleCampaign.build("Prueba", 1L)
        val puerto = c.entries.first { it.name == "Puerto Gris" }
        val varek = c.entries.first { it.name == "Varek" }

        val nodes = SnowflakeLayout.layout(c)
        val byId = nodes.associateBy { it.entryId }

        val puertoNode = assertNotNull(byId[puerto.id])
        val varekNode = assertNotNull(byId[varek.id])

        // Campaña → Gremio (facción) → Puerto Gris (lugar) → Varek (NPC).
        assertEquals(c.entries.first { it.name == "Gremio de la Ceniza" }.id, puertoNode.parentId)
        assertEquals(2, puertoNode.depth)
        assertEquals(puerto.id, varekNode.parentId)
        assertEquals(3, varekNode.depth)
    }

    @Test
    fun everyChildIsFartherFromCenterThanItsParent() {
        val entries = listOf(
            Entry("p1", Category.PLACE, "Reino"),
            Entry("p2", Category.PLACE, "Puerto", parentId = "p1"),
            Entry("p3", Category.PLACE, "Taberna", parentId = "p2"),
            Entry("npc1", Category.CHARACTER, "Tabernero", parentId = "p3", placeId = "p2"),
            Entry("npc2", Category.CHARACTER, "Guardia", placeId = "p2"),
            Entry("f1", Category.FACTION, "Gremio"),
        )
        val c = Campaign(id = "c1", name = "Jerarquía", entries = entries)

        val nodes = SnowflakeLayout.layout(c)
        val byId = nodes.associateBy { it.entryId }

        // parentId manda sobre placeId cuando ambos existen
        assertEquals("p3", byId["npc1"]?.parentId)

        for (n in nodes) {
            if (n.entryId == null) continue
            val parent = assertNotNull(byId[n.parentId], "El padre ${n.parentId} de ${n.entryId} debe existir")
            assertEquals(parent.depth + 1, n.depth)
            assertTrue(
                distanceFromCenter(n) > distanceFromCenter(parent),
                "El hijo ${n.entryId} debe quedar más lejos del centro que su padre ${parent.entryId}",
            )
            assertFalse(n.x.isNaN() || n.y.isNaN())
        }
    }

    @Test
    fun parentCycleTerminatesAndIncludesBothOnce() {
        val entries = listOf(
            Entry("a", Category.PLACE, "Torre Norte", parentId = "b"),
            Entry("b", Category.PLACE, "Torre Sur", parentId = "a"),
        )
        val c = Campaign(id = "c_cycle", name = "Ciclo", entries = entries)

        val nodes = SnowflakeLayout.layout(c)
        assertEquals(3, nodes.size)
        assertEquals(setOf(null, "a", "b"), nodes.map { it.entryId }.toSet())

        val byId = nodes.associateBy { it.entryId }
        for (n in nodes) {
            if (n.entryId == null) continue
            val parent = assertNotNull(byId[n.parentId])
            assertTrue(distanceFromCenter(n) > distanceFromCenter(parent))
        }
    }

    @Test
    fun twoHundredRandomEntriesRespectMinGapPerRing() {
        val rng = SeededRandom(12345)
        val categories = Category.entries
        val entries = mutableListOf<Entry>()
        val placeIds = mutableListOf<String>()

        for (i in 0 until 200) {
            val id = "e_$i"
            val cat = if (i < 25) Category.PLACE else categories[rng.int(0, categories.size - 1)]
            val parentId = when {
                cat == Category.PLACE && placeIds.isNotEmpty() && rng.int(0, 99) < 40 ->
                    placeIds[rng.int(0, placeIds.size - 1)]
                else -> null
            }
            val placeId = when {
                cat != Category.PLACE && placeIds.isNotEmpty() && rng.int(0, 99) < 75 ->
                    placeIds[rng.int(0, placeIds.size - 1)]
                else -> null
            }
            if (cat == Category.PLACE) placeIds += id
            entries += Entry(
                id = id,
                category = cat,
                name = "Ficha $i",
                parentId = parentId,
                placeId = placeId,
            )
        }

        val c = Campaign(id = "c_200", name = "Grande", entries = entries)
        val minGap = 70f
        val nodes = SnowflakeLayout.layout(c, ringGap = 170f, minGap = minGap)

        assertEquals(201, nodes.size)
        val rings = nodes.filter { it.depth > 0 }.groupBy { it.depth }
        for ((depth, ring) in rings) {
            for (i in ring.indices) {
                for (j in i + 1 until ring.size) {
                    val a = ring[i]
                    val b = ring[j]
                    val dist = hypot(a.x - b.x, a.y - b.y)
                    assertTrue(
                        dist >= minGap,
                        "En el anillo $depth, ${a.entryId} y ${b.entryId} quedaron a $dist (< $minGap)",
                    )
                }
            }
        }
    }

    @Test
    fun layoutIsDeterministic() {
        val c = SampleCampaign.build("Prueba", 1L)
        val first = SnowflakeLayout.layout(c)
        val second = SnowflakeLayout.layout(c)
        assertEquals(first, second)
    }
}
