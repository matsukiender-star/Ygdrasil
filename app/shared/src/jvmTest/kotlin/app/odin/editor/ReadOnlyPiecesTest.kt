package app.odin.editor

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.editor.MarkdownCodec
import app.odin.core.editor.Segment
import app.odin.core.notebook.Blocks
import app.odin.core.notebook.CalloutKind
import app.odin.ui.editor.calloutToBlock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ReadOnlyPiecesTest {
    @Test
    fun calloutToBlockMatchesLegacyParserForEveryKind() {
        val campaign = Campaign(
            id = "c1",
            name = "Test",
            entries = listOf(Entry(id = "e_lobo", name = "Lobo", category = Category.CREATURE)),
        )
        val md = """
            > [!leer] Sala
            > Aire frío. ^b-r1

            > [!cd] 15 Percepción
            > Notan una ranura. ^b-c1

            > [!secreto] Traición
            > Nadie lo sabe. ^b-s1

            > [!encuentro] Emboscada
            > 2 × @[Lobo](e_lobo)
            > 1 × Criatura fantasma
            > Atacan de noche. ^b-e1

            > [!pregunta]
            > ¿Qué hacen? ^b-q1
        """.trimIndent()
        val callouts = MarkdownCodec.parse(md).segments.filterIsInstance<Segment.Callout>()
        assertEquals(5, callouts.size)

        val check = Blocks.check(calloutToBlock(callouts.first { it.kind == CalloutKind.CHECK }))
        assertNotNull(check)
        assertEquals(15, check.dc)
        assertEquals("Percepción", check.skill)

        val encBlock = calloutToBlock(callouts.first { it.kind == CalloutKind.ENCOUNTER })
        assertEquals(listOf(2 to "e_lobo"), Blocks.encounterCreatures(encBlock, campaign))
        val notes = Blocks.encounterNotes(encBlock, campaign)
        assertTrue(notes.contains("1 × Criatura fantasma"))
        assertTrue(notes.contains("Atacan de noche."))
    }
}
