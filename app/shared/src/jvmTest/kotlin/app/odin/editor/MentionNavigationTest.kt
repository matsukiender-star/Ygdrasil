package app.odin.editor

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.ui.editor.filterMentionCandidates
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MentionNavigationTest {
    private fun sampleCampaign(): Campaign {
        val dragons = (1..12).map { i ->
            Entry(id = "d_$i", name = "Dragón $i", category = Category.CREATURE, summary = "Escamas #$i")
        }
        val other = Entry(id = "p_1", name = "Kael Rocanegra", category = Category.PLAYER, summary = "Guerrero")
        val archived = Entry(id = "a_1", name = "Dragón archivado", category = Category.CREATURE, archived = true)
        return Campaign(id = "c_1", name = "Test", entries = dragons + other + archived)
    }

    @Test
    fun categoryFilterShowsAllMatchingResultsWithoutLimit() {
        val c = sampleCampaign()
        val found = filterMentionCandidates(c, "criatura dragon")
        assertEquals(12, found.size)
        assertTrue(found.none { it.archived })
    }

    @Test
    fun exactMentionRangeReplacementPreservesSurroundingText() {
        val body = "Vieron a @Dra cerca de la torre."
        val s = body.indexOf("@Dra")
        val e = s + 4
        val replaced = body.replaceRange(s, e, "@[Dragón 3](d_3) ")
        assertEquals("Vieron a @[Dragón 3](d_3)  cerca de la torre.", replaced)
    }
}
