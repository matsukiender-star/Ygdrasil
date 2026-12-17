package app.odin

import app.odin.core.*
import kotlin.test.Test
import kotlin.test.assertEquals

class EntryListOpsTest {
    private val entries = listOf(
        Entry("a", Category.CHARACTER, "Zorra", nicknames = "Z", factionId = "f", placeId = "p", npc = NpcProfile(role = StoryRole.ALLY, life = LifeState.ALIVE), updatedAt = 4),
        Entry("b", Category.CHARACTER, "Alba", factionId = "f", placeId = "q", npc = NpcProfile(role = StoryRole.RIVAL, life = LifeState.DEAD), updatedAt = 9),
        Entry("c", Category.CHARACTER, "Bruma", npc = NpcProfile(role = StoryRole.ALLY, life = LifeState.ALIVE), updatedAt = 2),
    )

    @Test fun combinaTextoPapelFaccionLugarYVida() {
        assertEquals(listOf("a"), filterAndSortEntries(entries, "z", StoryRole.ALLY, "f", "p", LifeState.ALIVE).map { it.id })
        assertEquals(listOf("b"), filterAndSortEntries(entries, factionId = "f", life = LifeState.DEAD).map { it.id })
        assertEquals(emptyList(), filterAndSortEntries(entries, "no existe").map { it.id })
    }

    @Test fun ordenaPorNombreActualizacionYPapel() {
        assertEquals(listOf("b", "c", "a"), filterAndSortEntries(entries).map { it.id })
        assertEquals(listOf("b", "a", "c"), filterAndSortEntries(entries, sort = EntryListSort.UPDATED).map { it.id })
        assertEquals(listOf("c", "a", "b"), filterAndSortEntries(entries, sort = EntryListSort.ROLE).map { it.id })
    }
}
