package app.odin.editor

import app.odin.core.editor.MarkdownCodec
import kotlin.test.Test
import kotlin.test.assertEquals

class WordCountTest {
    private fun count(md: String) = MarkdownCodec.parse(md).wordCount()

    @Test fun plainWords() = assertEquals(3, count("Hola mundo cruel"))
    @Test fun ignoresBlockIds() = assertEquals(4, count("> [!leer] Entrada norte\n> La puerta ^b-qvv3qd27rb"))
    @Test fun mentionCountsOnlyName() = assertEquals(4, count("Habla con @[Kael](e_6whm9qayij) hoy"))
    @Test fun imagesDoNotCount() = assertEquals(1, count("![retrato](imagenes/kael-2026.png) Kael"))
    @Test fun linkCountsText() = assertEquals(3, count("[la wiki](https://example.com/a/b) aquí"))
}
