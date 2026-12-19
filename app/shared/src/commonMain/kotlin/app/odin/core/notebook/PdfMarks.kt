package app.odin.core.notebook

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Rectángulo en fracciones 0..1 de la página. */
@Serializable data class PdfRect(val x: Float, val y: Float, val w: Float, val h: Float)

@Serializable data class PdfClip(val id: String, val page: Int, val rect: PdfRect, val image: String, val label: String = "")

/** Páginas marcadas y recortes de un PDF. El PDF nunca se modifica. */
@Serializable data class PdfMarks(val pages: List<Int> = emptyList(), val clips: List<PdfClip> = emptyList())

/** `biblioteca/<id>.marcas.json` */
object PdfMarksFile {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    fun parse(text: String): PdfMarks = runCatching { json.decodeFromString<PdfMarks>(text) }.getOrDefault(PdfMarks())
    fun write(m: PdfMarks): String = json.encodeToString(PdfMarks.serializer(), m)
}
