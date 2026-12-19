package app.odin.core.notebook

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.Mentions
import app.odin.core.campaignHealth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MentionsIdTest {
    private val ilse = Entry(id = "npc-1", category = Category.CHARACTER, name = "Ilse Montaraz")
    private val c = Campaign(id = "c", name = "C", entries = listOf(ilse))

    @Test fun linkWritesNameAndId() = assertEquals("@[Ilse](npc-1)", Mentions.link("Ilse", "npc-1"))

    @Test fun resolveByIdKeepsOrder() {
        val refs = Mentions.resolve("Hola @[Ilse](npc-1) y @[Nadie](zzz)", c)
        assertEquals(listOf("npc-1", "zzz"), refs.map { it.id })
        assertEquals(listOf("Ilse", "Nadie"), refs.map { it.name })
        assertTrue(refs[0].start < refs[1].start)
    }

    @Test fun resolveWithoutIdUsesName() {
        assertEquals("npc-1", Mentions.resolve("@[Ilse Montaraz]", c).single().id)
        assertNull(Mentions.resolve("@[Fulano]", c).single().id)
    }

    @Test fun displayShowsCurrentNameAfterRename() {
        val renamed = c.copy(entries = listOf(ilse.copy(name = "Ilse Montaraz")))
        assertEquals("Hola @Ilse Montaraz.", Mentions.display("Hola @[Viejo](npc-1).", renamed))
        assertEquals("@Viejo", Mentions.display("@[Viejo](no-existe)", c))
    }

    @Test fun completeWritesId() {
        val (t, cur) = Mentions.complete("Hola @Il", 8, "Ilse", "npc-1")
        assertEquals("Hola @[Ilse](npc-1) ", t)
        assertEquals(t.length, cur)
    }

    @Test fun brokenIdShowsInHealth() {
        val e = ilse.copy(body = "Ve a @[X](no-existe) y a @[Ilse](npc-1)")
        val r = campaignHealth(c.copy(entries = listOf(e)))
        assertEquals(listOf("X"), r.brokenMentions.map { it.missingName })
    }

    @Test fun findUsesId() {
        assertEquals(listOf("npc-1"), Mentions.find("@[Viejo](npc-1)", c.entries).map { it.id })
    }

    @Test fun plainNameNeedsWordBoundary() {
        val ana = c.copy(entries = listOf(Entry(id = "a", category = Category.CHARACTER, name = "Ana")))
        assertTrue(Mentions.resolve("@Anabel", ana).isEmpty())
        assertTrue(Mentions.find("@Anabel", ana.entries).isEmpty())
        assertEquals(listOf("a"), Mentions.resolve("hola @Ana.", ana).map { it.id })
        assertEquals(listOf("a"), Mentions.find("hola @Ana.", ana.entries).map { it.id })
    }
}
