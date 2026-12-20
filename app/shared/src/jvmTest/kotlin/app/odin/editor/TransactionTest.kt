package app.odin.editor

import app.odin.core.editor.ChangeSet
import app.odin.core.editor.TextChange
import kotlin.test.Test
import kotlin.test.assertEquals

class TransactionTest {
    @Test
    fun applyAndInvertRestoresOriginal() {
        val original = "Hola mundo de Ygdrasil"
        val cs = ChangeSet.single(original.length, 5, 10, "tierra")
        val updated = cs.apply(original)
        assertEquals("Hola tierra de Ygdrasil", updated)
        val inv = cs.invert(original)
        assertEquals(original, inv.apply(updated))
    }

    @Test
    fun mapPosTracksInsertionsAndDeletions() {
        val original = "abcdef"
        val cs = ChangeSet(listOf(TextChange(2, 2, "XYZ")), original.length)
        assertEquals(0, cs.mapPos(0))
        assertEquals(1, cs.mapPos(1))
        assertEquals(2, cs.mapPos(2, assoc = -1))
        assertEquals(5, cs.mapPos(2, assoc = 1))
        assertEquals(9, cs.mapPos(6))
    }

    @Test
    fun diffComputesMinimalReplacement() {
        val old = "> [!cd] 15 Percepción\n> Texto."
        val next = "> [!cd] 15 Percepción\n> Texto. ^b-1234"
        val diff = ChangeSet.diff(old, next)
        assertEquals(next, diff.apply(old))
        assertEquals(old, diff.invert(old).apply(next))
    }
}
