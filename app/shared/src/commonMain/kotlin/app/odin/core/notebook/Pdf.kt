package app.odin.core.notebook

import androidx.compose.ui.graphics.ImageBitmap

/** Lector de PDF de la plataforma (PC: PDFBox). Las páginas van desde 0. */
interface PdfEngine {
    suspend fun pageCount(path: String): Int
    suspend fun render(path: String, page: Int, widthPx: Int): ImageBitmap
    /** El texto de la página (desde 0), con sus renglones. Vacío si es una imagen escaneada. */
    suspend fun text(path: String, page: Int): String = ""
    suspend fun search(path: String, query: String, limit: Int = 50): List<PdfHit>
    /** Recorta [rect] (fracciones 0..1 de la página) y devuelve un PNG de ancho [widthPx]. */
    suspend fun crop(path: String, page: Int, rect: PdfRect, widthPx: Int): ByteArray
}

data class PdfHit(val page: Int, val snippet: String)
