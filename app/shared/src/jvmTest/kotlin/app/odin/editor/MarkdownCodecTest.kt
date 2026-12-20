package app.odin.editor

import app.odin.core.editor.MarkdownCodec
import app.odin.core.editor.Segment
import app.odin.core.editor.TableAlign
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MarkdownCodecTest {
    @Test
    fun roundTripDocumentoMaestro() {
        val file = listOf(
            File("pruebas/documento-maestro.md"),
            File("../../pruebas/documento-maestro.md"),
        ).firstOrNull { it.exists() }
        assertTrue(file != null, "No se encontró pruebas/documento-maestro.md")
        val md = file.readText()
        val doc = MarkdownCodec.parse(md)
        assertEquals(md, MarkdownCodec.serialize(doc))
        assertTrue(doc.segments.any { it is Segment.Prose })
        assertTrue(doc.segments.count { it is Segment.Callout } == 3)
        assertTrue(doc.segments.count { it is Segment.Table } == 2)
        assertTrue(doc.segments.count { it is Segment.Image } == 1)
        assertTrue(doc.segments.count { it is Segment.CodeBlock } == 1)
    }

    @Test
    fun roundTripTableWithAccentsAndMentions() {
        val md = """
            | Personaje | Lugar | Nota |
            | :--- | :---: | ---: |
            | @[Lord Varn](e_1) | Torre | pingüino, ñandú, café |
        """.trimIndent()
        val doc = MarkdownCodec.parse(md)
        assertEquals(1, doc.segments.size)
        val table = doc.segments.first() as Segment.Table
        assertEquals(listOf(TableAlign.LEFT, TableAlign.CENTER, TableAlign.RIGHT), table.alignments)
        assertEquals("@[Lord Varn](e_1)", table.rows[0][0])
        assertEquals(md, MarkdownCodec.serialize(doc))
    }

    @Test
    fun roundTripEmptyAndWhitespace() {
        for (sample in listOf("", "\n", "   \n\n  ", "Hola mundo")) {
            val doc = MarkdownCodec.parse(sample)
            assertEquals(sample, MarkdownCodec.serialize(doc))
        }
    }

    @Test
    fun roundTripEdgeCases() {
        val cases = listOf(
            "> [!nota]",
            "> [!leer] Título\n>\n> Segundo párrafo.\n>\n> Tercero. ^b-m1",
            "| Única |\n| --- |\n| valor |",
            "| A | B |\n| --- | --- |\n| a \\| b | c |",
            "![Mapa|320](imagenes/mapa.png)",
            "```kotlin\nval sinCerrar = 1",
        )
        for (md in cases) {
            val doc = MarkdownCodec.parse(md)
            assertEquals(md, MarkdownCodec.serialize(doc), "Falló caso borde:\n$md")
        }
        val img = MarkdownCodec.parse("![Mapa|320](imagenes/mapa.png)").segments.first() as Segment.Image
        assertEquals("Mapa", img.alt)
        assertEquals(320, img.widthPx)
        val unclosed = MarkdownCodec.parse("```kotlin\nval sinCerrar = 1").segments
        assertTrue(unclosed.all { it is Segment.Prose })
    }

    @Test
    fun roundTripAllRepoMarkdownDocs() {
        val root = listOf(File("."), File("../..")).first { File(it, "notas").exists() }
        val files = listOf("notas", "docs")
            .map { File(root, it) }
            .filter { it.exists() }
            .flatMap { it.walkTopDown().filter { f -> f.isFile && f.extension == "md" }.toList() }
        assertTrue(files.isNotEmpty())
        for (f in files) {
            val md = f.readText()
            val doc = MarkdownCodec.parse(md)
            assertEquals(md, MarkdownCodec.serialize(doc), "Falló ida y vuelta en ${f.path}")
        }
    }

    @Test
    fun inlineMarkdownSupportsUnderscoreWithoutBreakingSnakeCase() {
        val spans = app.odin.core.editor.InlineMarkdown.parse("Con __negrita__, _cursiva_ y mi_variable_test")
        assertTrue(spans.any { it.kind == app.odin.core.editor.InlineKind.BOLD })
        assertTrue(spans.any { it.kind == app.odin.core.editor.InlineKind.ITALIC })
        assertTrue(spans.none { it.contentRange.first >= 28 })
    }

    @Test
    fun inlineMarkdownIgnoresSyntaxInsideCode() {
        val spans = app.odin.core.editor.InlineMarkdown.parse("`**negrita** _cursiva_ [link](url)`")
        assertEquals(1, spans.size)
        assertEquals(app.odin.core.editor.InlineKind.CODE, spans.first().kind)
    }
}
