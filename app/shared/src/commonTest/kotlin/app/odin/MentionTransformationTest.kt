package app.odin

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import app.odin.ui.kit.MentionTransformation
import app.odin.ui.kit.dropBrokenMention
import kotlin.test.Test
import kotlin.test.assertEquals

class MentionTransformationTest {
    private val raw = "Hola @[Ilse](npc-1) y @[Lord Varn](a) fin"

    @Test fun hidesIdsAndMapsBothWays() {
        val t = MentionTransformation.filter(AnnotatedString(raw))
        assertEquals("Hola @Ilse y @Lord Varn fin", t.text.text)
        val m = t.offsetMapping
        for (shown in 0..t.text.text.length) {
            assertEquals(shown, m.originalToTransformed(m.transformedToOriginal(shown)), "ida y vuelta en $shown")
        }
        // el cursor mostrado nunca cae dentro del id escondido
        for (shown in 0..t.text.text.length) {
            val o = m.transformedToOriginal(shown)
            assertEquals(false, o in raw.indexOf("](npc-1") + 1..raw.indexOf("(npc-1") + 5, "cursor en $shown cae en el id")
        }
        assertEquals(raw.indexOf("(npc-1)") + 7, m.transformedToOriginal("Hola @Ilse".length))
        assertEquals(raw.length, m.transformedToOriginal(t.text.text.length))
        assertEquals(t.text.text.length, m.originalToTransformed(raw.length))
    }

    @Test fun plainTextUnchanged() {
        val t = MentionTransformation.filter(AnnotatedString("sin menciones @[Roto] a@b"))
        assertEquals("sin menciones @[Roto] a@b", t.text.text)
        assertEquals(7, t.offsetMapping.transformedToOriginal(7))
    }

    @Test fun backspaceAfterMentionRemovesWholeMention() {
        val old = "Hola @[Ilse](npc-1) y"
        val cut = old.removeRange(old.indexOf(')'), old.indexOf(')') + 1)
        val r = dropBrokenMention(old, TextFieldValue(cut, TextRange(cut.length)))
        assertEquals("Hola  y", r.text)
        assertEquals(5, r.selection.start)
    }

    @Test fun normalDeleteInNameIsKept() {
        val new = TextFieldValue("Hola @[Ils](npc-1) y")
        assertEquals(new, dropBrokenMention("Hola @[Ilse](npc-1) y", new))
    }
}
