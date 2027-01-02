package app.odin

import app.odin.core.*
import app.odin.core.table.RandomTable
import app.odin.core.table.TableRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DmButtonsTest {
    private val e = Entry("e1", Category.CHARACTER, "Aria")
    private val c = Campaign("c", "C", entries = listOf(e), tables = listOf(RandomTable("t1", "Clima", listOf(TableRow("Sol")))))

    @Test
    fun aButtonCanRollSeveralThings() {
        assertEquals(listOf("Ogro: Ataque" to "1d20+5", "Ogro: Daño" to "2d6+3"), DmButtons.rolls("Ogro", "Ataque: 1d20+5; Daño: 2d6+3"))
        assertEquals(listOf("Fe" to "2d6"), DmButtons.rolls("Fe", "2d6"))
    }

    @Test
    fun aButtonSaysWhatItIsMissing() {
        assertNull(DmButtons.problem(c, DmButton("b", "x", value = "2d6; 1d4")))
        assertNotNull(DmButtons.problem(c, DmButton("b", "x", value = "2d6; hola")))
        assertNotNull(DmButtons.problem(c, DmButton("b", "x")))
        assertNull(DmButtons.problem(c, DmButton("b", "x", DmButtonKind.TABLE, "t1")))
        assertNotNull(DmButtons.problem(c, DmButton("b", "x", DmButtonKind.ENTRY, "borrada")))
    }

    @Test
    fun pinningTwiceLeavesItAsItWas() {
        val pinned = DmButtons.togglePin(c, e)
        assertTrue(DmButtons.isPinned(pinned, "e1"))
        assertEquals(c, DmButtons.togglePin(pinned, e))
    }

    @Test
    fun theTableNeverSeesTheDmTools() {
        val full = DmButtons.togglePin(c, e).copy(sounds = listOf(app.odin.core.sound.Sound("s", "Emboscada", "sonidos/a.ogg")))
        val seen = TableView.mask(full)
        assertTrue(seen.buttons.isEmpty() && seen.tables.isEmpty() && seen.sounds.isEmpty())
    }
}
