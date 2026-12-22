package app.odin.editor

import app.odin.ui.editor.paragraphRanges
import kotlin.test.Test
import kotlin.test.assertEquals

class ParagraphRangesTest {
    private fun parts(raw: String) = paragraphRanges(raw).map { raw.substring(it) }

    @Test fun separatesParagraphs() = assertEquals(listOf("Uno", "Dos"), parts("Uno\n\nDos"))
    @Test fun keepsSingleBreakInside() = assertEquals(listOf("Uno\ndos"), parts("Uno\ndos"))
    @Test fun singleTrailingBreakIsFileEnd() = assertEquals(listOf("Uno"), parts("Uno\n"))
    @Test fun tripleTrailingRunGivesOneToParagraph() = assertEquals(listOf("Uno\n"), parts("Uno\n\n\n"))
    @Test fun oddRunGivesFirstBreakToParagraph() = assertEquals(listOf("Uno\n", "Dos"), parts("Uno\n\n\nDos"))
    @Test fun evenTrailingRunIsSeparator() = assertEquals(listOf("Uno"), parts("Uno\n\n"))
    @Test fun leadingBreaksAreSkipped() = assertEquals(listOf("Uno"), parts("\n\nUno"))
}
