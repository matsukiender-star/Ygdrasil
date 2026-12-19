package app.odin

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.notebook.upgradedToV6
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MigrationV6Test {
    private fun e(id: String, name: String, body: String = "", cat: Category = Category.CHARACTER) =
        Entry(id = id, category = cat, name = name, body = body)

    @Test fun convertsUniqueNames() {
        val c = Campaign(
            id = "c", name = "C", version = 5,
            entries = listOf(
                e("a", "Lord Varn"), e("b", "Ilse Montaraz"),
                e("n", "Nota", "Vi a @Lord Varn y a @[Ilse Montaraz]; mail a@b", Category.NOTE),
            ),
        )
        val (u, warns) = c.upgradedToV6()
        assertEquals(6, u.version)
        assertEquals("Vi a @[Lord Varn](a) y a @[Ilse Montaraz](b); mail a@b", u.entries.last().body)
        assertTrue(warns.isEmpty())
        assertEquals(emptyList(), u.pages)
    }

    @Test fun ambiguousNameStaysAndWarns() {
        val c = Campaign(id = "c", name = "C", version = 5,
            entries = listOf(e("a", "Lobo"), e("b", "Lobo"), e("n", "N", "ve a @Lobo")))
        val (u, warns) = c.upgradedToV6()
        assertEquals("ve a @Lobo", u.entries.last().body)
        assertEquals(1, warns.size)
    }

    @Test fun alreadyV6Untouched() {
        val c = Campaign(id = "c", name = "C", version = 6, entries = listOf(e("a", "X", "@X")))
        assertEquals(c, c.upgradedToV6().first)
    }

    @Test fun prefixOfLongerWordIsNotConverted() {
        val c = Campaign(id = "c", name = "C", version = 5,
            entries = listOf(e("a", "Ana"), e("n", "N", "@Anabel y @Ana.")))
        assertEquals("@Anabel y @[Ana](a).", c.upgradedToV6().first.entries.last().body)
    }
}
