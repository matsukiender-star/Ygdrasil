package app.odin.core.editor

import app.odin.core.notebook.CalloutKind

/** Alineación de una columna en una tabla GFM. */
enum class TableAlign { NONE, LEFT, CENTER, RIGHT }

/**
 * Documento del editor nativo.
 * [markdown] es la única fuente de verdad; [segments] particiona el texto completo
 * en rangos contiguos `[range.first, range.last]` (o `start..endExclusive`).
 */
data class EditorDocument(
    val markdown: String,
    val segments: List<Segment>,
) {
    /** Índice del segmento que contiene [offset], o el último si está al final. */
    fun segmentIndexAt(offset: Int): Int {
        if (segments.isEmpty()) return -1
        val clamped = offset.coerceIn(0, markdown.length)
        val idx = segments.indexOfFirst { clamped < it.endExclusive || (it.endExclusive == markdown.length && clamped == it.endExclusive) }
        return if (idx >= 0) idx else segments.lastIndex
    }

    /** Texto plano aproximado (sin sintaxis de bloques vacía) para contar palabras. */
    /** Palabras que se leen: sin ids `^b-…`, rutas de imágenes y enlaces, ni el tipo de las cajas (`[!leer]`). */
    fun wordCount(): Int = WORD_REGEX.findAll(readableText(markdown)).count()

    companion object {
        private val WORD_REGEX = Regex("[\\p{L}\\p{N}]+")
        private val NOISE = listOf(
            Regex("\\s\\^b-[A-Za-z0-9-]+") to "",          // id de bloque
            Regex("!\\[([^\\]]*)]\\([^)]*\\)") to "",      // imagen: ni alt ni ruta
            Regex("@?\\[([^\\]]*)]\\([^)]*\\)") to "$1",   // mención o enlace: solo el texto
            Regex("\\[![A-Za-z-]+][+-]?") to "",          // tipo de caja
        )

        internal fun readableText(md: String): String = NOISE.fold(md) { acc, (re, rep) -> re.replace(acc, rep) }
    }
}

/**
 * Pieza del documento. [start] es inclusivo y [endExclusive] es exclusivo,
 * relativos a `EditorDocument.markdown`.
 */
sealed interface Segment {
    val start: Int
    val endExclusive: Int
    val raw: String

    val range: IntRange get() = start until endExclusive
    val length: Int get() = endExclusive - start

    data class Prose(
        override val start: Int,
        override val endExclusive: Int,
        override val raw: String,
    ) : Segment

    data class Table(
        override val start: Int,
        override val endExclusive: Int,
        val headers: List<String>,
        val alignments: List<TableAlign>,
        val rows: List<List<String>>,
        override val raw: String,
    ) : Segment

    data class Callout(
        override val start: Int,
        override val endExclusive: Int,
        val kind: CalloutKind,
        val tag: String,
        val title: String,
        val body: String,
        val blockId: String?,
        override val raw: String,
        val fold: String = "",
    ) : Segment

    data class Image(
        override val start: Int,
        override val endExclusive: Int,
        val alt: String,
        val path: String,
        val widthPx: Int?,
        override val raw: String,
    ) : Segment

    data class CodeBlock(
        override val start: Int,
        override val endExclusive: Int,
        val fence: String,
        val lang: String,
        val code: String,
        override val raw: String,
    ) : Segment
}
