package app.odin

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.campaignHealth
import app.odin.core.repairBrokenMentions
import kotlin.test.Test
import kotlin.test.assertEquals

class RepairMentionsTest {
    private fun e(id: String, name: String, body: String = "") = Entry(id, Category.CHARACTER, name, body = body)

    @Test fun fixesOnlyMentionsWithASingleNameMatch() {
        val c = Campaign(id = "c", name = "x", entries = listOf(
            e("e1", "Varn"), e("e2", "Ana"), e("e3", "Ana"),
            e("e4", "Nota", "Vio a @[Varn](viejo) y a @[Ana](viejo2) y a @[Nadie](viejo3) y a @[Varn](e1)."),
        ))
        assertEquals(3, campaignHealth(c).brokenMentions.size)
        val (fixed, n) = repairBrokenMentions(c)
        assertEquals(1, n)
        assertEquals("Vio a @[Varn](e1) y a @[Ana](viejo2) y a @[Nadie](viejo3) y a @[Varn](e1).", fixed.entries.last().body)
    }
}
