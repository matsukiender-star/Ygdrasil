package app.odin.editor

import app.odin.core.editor.MarkdownCodec
import app.odin.core.editor.Segment
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class MarkdownFuzzTest {
    @Test
    fun fuzzRoundTrip300Documents() {
        val rng = Random(20261220)
        val chunks = listOf(
            "Párrafo con **negrita**, *cursiva*, ~~tachado~~ y `código`.",
            "Texto con acentos: á é í ó ú ñ ü Á É Í Ó Ú.",
            "- Uno\n- Dos\n  - Tres",
            "- [ ] Pendiente\n- [x] Hecho",
            "> Cita simple",
            "> [!leer] Sala\n> Aire frío. ^b-a1b2",
            "> [!cd] 15 Percepción\n> Encuentran una llave. ^b-c3d4",
            "> [!secreto] Pista\n> @[Lord Varn](e_1) lo sabe. ^b-e5f6",
            "| A | B |\n| --- | :---: |\n| 1 | @[Lord Varn](e_1) |",
            "![Mapa](imagenes/mapa.png)",
            "```kotlin\nval x = 1\n```",
            "## Encabezado de prueba",
            "",
        )

        repeat(300) {
            val n = rng.nextInt(1, 10)
            val md = List(n) { chunks[rng.nextInt(chunks.size)] }.joinToString("\n\n")
            val doc = MarkdownCodec.parse(md)
            assertEquals(md, MarkdownCodec.serialize(doc), "Falló ida y vuelta en documento:\n$md")
            val expectedIds = Regex("\\^(b-[A-Za-z0-9]+)").findAll(md).map { it.groupValues[1] }.toList()
            val actualIds = doc.segments.filterIsInstance<Segment.Callout>().mapNotNull { it.blockId }
            assertEquals(expectedIds, actualIds)
        }
    }
}
