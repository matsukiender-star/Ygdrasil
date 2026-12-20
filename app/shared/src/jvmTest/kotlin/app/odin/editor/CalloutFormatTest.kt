package app.odin.editor

import app.odin.core.editor.MarkdownCodec
import app.odin.core.notebook.CalloutKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CalloutFormatTest {
    @Test
    fun checkCalloutNeverStoresDcInsideBrackets() {
        val out = MarkdownCodec.serializeCallout(
            kind = CalloutKind.CHECK,
            tag = "cd 15 Percepción",
            title = "",
            body = "Encuentran la ranura.",
            blockId = "b-cd01",
        )
        assertTrue(out.startsWith("> [!cd] 15 Percepción\n"), "Formato incorrecto: $out")
        assertFalse(out.contains("[!cd 15 Percepción]"))
        assertTrue(out.endsWith("^b-cd01"))
    }

    @Test
    fun preservesBlockIdWhenTitleAndBodyAlreadyNormalized() {
        val out = MarkdownCodec.serializeCallout(
            kind = CalloutKind.READ,
            tag = "leer",
            title = "Entrada",
            body = "Huele a lluvia.",
            blockId = "b-leer01",
        )
        assertEquals("> [!leer] Entrada\n> Huele a lluvia. ^b-leer01", out)
    }
}
