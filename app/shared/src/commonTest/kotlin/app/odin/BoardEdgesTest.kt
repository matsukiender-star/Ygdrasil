package app.odin

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import app.odin.board.BoardEdge
import app.odin.board.BoardFilter
import app.odin.board.BoardGraph
import app.odin.board.SnowflakeLayout
import app.odin.core.BoardNode
import app.odin.core.Campaign
import app.odin.core.CampaignOps
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.RelationKind
import app.odin.ui.DrawNode
import app.odin.ui.freeSpot
import app.odin.ui.hitTestRelationEdge
import app.odin.ui.hitTestSnowPlus
import app.odin.ui.manualGridPositions
import app.odin.ui.relationCurve
import app.odin.ui.relationStrokeWidth
import app.odin.ui.snowPlusButtons
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BoardEdgesTest {
    private fun node(id: String, pos: Offset) = DrawNode(
        entry = Entry(id = id, category = Category.CHARACTER, name = id),
        pos = pos,
        radius = 12f,
        color = Color.White,
        pinned = false,
        image = null,
    )

    @Test
    fun directedCurvesBendOppositeSidesAndMutualStaysStraight() {
        val a = Offset(0f, 0f)
        val b = Offset(200f, 0f)
        val mutual = relationCurve(a, b, directed = false, scale = 1f)
        val ab = relationCurve(a, b, directed = true, scale = 1f)
        val ba = relationCurve(b, a, directed = true, scale = 1f)

        assertNull(mutual.ctrl)
        assertEquals(Offset(100f, 0f), mutual.midpoint())
        assertNotNull(ab.ctrl)
        assertNotNull(ba.ctrl)
        // A→B se dobla hacia la derecha (+Y en pantalla); B→A hacia el lado opuesto (-Y).
        assertTrue(ab.midpoint().y > 10f, "A→B debe curvarse a +Y: ${ab.midpoint()}")
        assertTrue(ba.midpoint().y < -10f, "B→A debe curvarse a -Y: ${ba.midpoint()}")
        assertTrue(abs(ab.midpoint().y + ba.midpoint().y) < 0.01f)
    }

    @Test
    fun strokeWidthGrowsWithLevel() {
        val w1 = relationStrokeWidth(level = 1, scale = 1f)
        val w3 = relationStrokeWidth(level = 3, scale = 1f)
        val w5 = relationStrokeWidth(level = 5, scale = 1f)
        assertTrue(abs(w1 - 1.5f) < 0.01f)
        assertTrue(abs(w3 - 3.3f) < 0.01f)
        assertTrue(abs(w5 - 5.1f) < 0.01f)
    }

    @Test
    fun hitTestPicksCurveAndLabelAndIgnoresMembership() {
        val nodes = mapOf("a" to node("a", Offset(0f, 0f)), "b" to node("b", Offset(200f, 0f)))
        val membership = BoardEdge("a", "b", type = null, label = "", secret = false, directed = false, level = 1, relationId = null)
        val ab = BoardEdge("a", "b", type = RelationKind.FRIEND, label = "Amigo", secret = false, directed = true, level = 2, relationId = "r_ab")
        val ba = BoardEdge("b", "a", type = RelationKind.ENEMY, label = "Rival", secret = false, directed = true, level = 4, relationId = "r_ba")
        val id = { o: Offset -> o }

        // Solo pertenencia: clic sobre la recta no devuelve nada.
        assertNull(hitTestRelationEdge(Offset(100f, 0f), listOf(membership), nodes, id, 1f, 14f, emptyList()))

        // Clic sobre la curva A→B (+Y) vs B→A (-Y).
        val abMid = relationCurve(Offset(0f, 0f), Offset(200f, 0f), directed = true, scale = 1f).midpoint()
        val baMid = relationCurve(Offset(200f, 0f), Offset(0f, 0f), directed = true, scale = 1f).midpoint()
        assertEquals("r_ab", hitTestRelationEdge(abMid, listOf(membership, ab, ba), nodes, id, 1f, 14f, emptyList())?.relationId)
        assertEquals("r_ba", hitTestRelationEdge(baMid, listOf(membership, ab, ba), nodes, id, 1f, 14f, emptyList())?.relationId)

        // Clic fuera de tolerancia devuelve null.
        assertNull(hitTestRelationEdge(Offset(100f, 120f), listOf(ab, ba), nodes, id, 1f, 14f, emptyList()))

        // Clic dentro del rectángulo de una etiqueta gana incluso si está desplazado.
        val labelRect = Rect(Offset(80f, 90f), Size(60f, 24f))
        assertEquals("r_ba", hitTestRelationEdge(Offset(100f, 100f), listOf(ab, ba), nodes, id, 1f, 14f, listOf(ba to labelRect))?.relationId)
    }

    @Test
    fun stackedLabelsMoveApart() {
        val e = BoardEdge("a", "b", RelationKind.FRIEND, "x", false)
        val size = Size(100f, 20f)
        val placed = mutableListOf<Pair<BoardEdge, Rect>>()
        repeat(3) { placed += e to Rect(freeSpot(Offset(0f, 0f), size, placed), size) }
        for (i in placed.indices) for (j in i + 1 until placed.size) assertTrue(!placed[i].second.overlaps(placed[j].second))
    }

    @Test
    fun snowPlusButtonsComeFromThePlusNodes() {
        val snow = listOf(
            app.odin.board.SnowNode(null, null, 0, 0f, 0f),
            app.odin.board.SnowNode("a", null, 1, 150f, 0f),
            app.odin.board.SnowNode("__mas_a", "a", 2, 300f, 0f, plus = true),
        )
        val buttons = snowPlusButtons(snow, ui = 1f)
        assertEquals(listOf<String?>("a"), buttons.map { it.parentId })
        assertEquals("a", hitTestSnowPlus(buttons, Offset(300f, 0f))?.parentId)
    }

    @Test
    fun manualBoardStoresPositionsSeparatelyAndBuildsGrid() {
        val c0 = Campaign(id = "c1", name = "Prueba", entries = listOf(Entry("e1", Category.CHARACTER, "A"), Entry("e2", Category.CHARACTER, "B")))
        val c1 = CampaignOps.setManualBoardNode(c0, BoardNode("e1", 40f, -20f, pinned = true))
        assertEquals(1, c1.manualBoard.size)
        assertTrue(c1.board.isEmpty())
        val c2 = CampaignOps.removeManualBoardNode(c1, "e1")
        assertTrue(c2.manualBoard.isEmpty())

        val grid = manualGridPositions(listOf("e1", "e2", "e3", "e4"), ui = 1f)
        assertEquals(4, grid.size)
        assertEquals(4, grid.map { it.x to it.y }.toSet().size)
    }

    @Test
    fun boardFilterSearchesText() {
        val c = Campaign(
            id = "c1",
            name = "Prueba",
            entries = listOf(
                Entry("p1", Category.PLACE, "Puerto Gris"),
                Entry("t1", Category.THEME, "El eclipse", tags = listOf("principal")),
            ),
        )
        val filtered = BoardGraph.visibleEntries(c, BoardFilter(query = "principal"))
        assertEquals(listOf("t1"), filtered.map { it.id })
    }
}
