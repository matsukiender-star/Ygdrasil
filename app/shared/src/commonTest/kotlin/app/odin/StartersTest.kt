package app.odin

import app.odin.core.*
import app.odin.core.combat.Combat
import app.odin.core.world.Clock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StartersTest {
    @Test fun everyStarterIsConsistent() {
        for (s in Starters.all) {
            val c = Starters.build(s.id, "Mía", 5)
            assertEquals("Mía", c.name)
            val ids = c.entries.map { it.id }.toSet(); assertEquals(c.entries.size, ids.size)
            assertTrue(c.relations.all { it.sourceId in ids && it.targetId in ids })
            assertTrue(c.entries.all { (it.placeId == null || it.placeId in ids) && (it.factionId == null || it.factionId in ids) })
            assertTrue(c.pages.map { it.path.lowercase() }.let { it.size == it.toSet().size })
            assertTrue(c.pages.flatMap { Mentions.resolve(it.body, c) }.all { it.id in ids })
            assertTrue(c.mysteries.all { it.missing == 0 })
            if (s.id != Starters.EMPTY) assertTrue(c.entries.size >= 4)
        }
    }

    @Test fun anotherCampaignAsAMoldLosesWhatWasPlayed() {
        val c = SampleCampaign.build("Vieja", 1).copy(clocks = listOf(Clock("k", "Reloj", 4, 3)), combats = listOf(Combat("x", "Pelea")))
        val n = Starters.asTemplate(c, "Nueva", players = false, now = 9)
        assertTrue(n.entries.none { it.category == Category.PLAYER } && n.entries.isNotEmpty())
        assertTrue(n.sessions.isEmpty() && n.combats.isEmpty()); assertEquals(0, n.clocks[0].filled)
        val ids = n.entries.map { it.id }.toSet(); assertTrue(n.relations.all { it.sourceId in ids && it.targetId in ids })
        assertEquals(c.entries.size, Starters.asTemplate(c, "Nueva", true, 9).entries.size)
    }

    @Test fun linksAreReadStrictly() {
        val l = AppLink("camp_1", AppLink.Kind.ENTRY, "e-2")
        assertEquals("ygdrasil://campana/camp_1/ficha/e-2", l.toString()); assertEquals(l, AppLink.parse(" $l "))
        assertEquals(AppLink("camp_1"), AppLink.parse("ygdrasil://campana/camp_1"))
        for (bad in listOf("https://campana/a", "ygdrasil://campana/../x", "ygdrasil://campana/a/otra/b", "ygdrasil://campana/a/ficha/", "x ygdrasil://campana/a")) assertNull(AppLink.parse(bad), bad)
    }
}
