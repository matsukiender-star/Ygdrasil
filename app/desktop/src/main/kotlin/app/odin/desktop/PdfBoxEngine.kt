package app.odin.desktop

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import app.odin.core.notebook.PdfEngine
import app.odin.core.notebook.PdfHit
import app.odin.core.notebook.PdfRect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.rendering.PDFRenderer
import org.apache.pdfbox.text.PDFTextStripper
import org.jetbrains.skia.Image
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO

/** PDFBox (Apache 2.0). Un documento abierto a la vez; caché de 3 imágenes (página actual ±1) por ancho. */
class PdfBoxEngine : PdfEngine {
    private val lock = Mutex()
    private var path: String? = null
    private var doc: PDDocument? = null
    private val cache = LinkedHashMap<Triple<String, Int, Int>, ImageBitmap>()

    private fun open(p: String): PDDocument {
        if (p != path) {
            doc?.close()
            cache.clear()
            doc = null; path = null
            doc = Loader.loadPDF(File(p)); path = p
        }
        return doc!!
    }

    override suspend fun pageCount(path: String): Int = io { open(path).numberOfPages }

    override suspend fun render(path: String, page: Int, widthPx: Int): ImageBitmap = io {
        val d = open(path)
        val key = Triple(path, page, widthPx)
        cache[key] ?: renderImage(d, page, widthPx).toBitmap().also {
            cache[key] = it
            // La actual ±1: lo que quede a más de 1 página de la pedida se va; luego el más viejo.
            cache.keys.filter { k -> kotlin.math.abs(k.second - page) > 1 }.forEach(cache::remove)
            while (cache.size > 3) cache.remove(cache.keys.first())
        }
    }

    override suspend fun text(path: String, page: Int): String = io { PDFTextStripper().apply { startPage = page + 1; endPage = page + 1 }.getText(open(path)) }

    override suspend fun search(path: String, query: String, limit: Int): List<PdfHit> = io {
        val d = open(path)
        val q = query.trim().lowercase()
        val out = mutableListOf<PdfHit>()
        if (q.isEmpty()) return@io out
        for (p in 1..d.numberOfPages) {
            val text = PDFTextStripper().apply { startPage = p; endPage = p }.getText(d).replace(Regex("\\s+"), " ")
            val i = text.lowercase().indexOf(q)
            if (i >= 0) {
                out += PdfHit(p - 1, text.substring(maxOf(0, i - 40), minOf(text.length, i + q.length + 40)).trim())
                if (out.size >= limit) break
            }
        }
        out
    }

    override suspend fun crop(path: String, page: Int, rect: PdfRect, widthPx: Int): ByteArray = io {
        val d = open(path)
        // Se renderiza a un ancho tal que el recorte salga de widthPx.
        val full = renderImage(d, page, (widthPx / rect.w.coerceAtLeast(0.01f)).toInt().coerceIn(1, 8000))
        val x = (rect.x.coerceIn(0f, 1f) * full.width).toInt().coerceAtMost(full.width - 1)
        val y = (rect.y.coerceIn(0f, 1f) * full.height).toInt().coerceAtMost(full.height - 1)
        val w = (rect.w * full.width).toInt().coerceIn(1, full.width - x)
        val h = (rect.h * full.height).toInt().coerceIn(1, full.height - y)
        val out = ByteArrayOutputStream()
        ImageIO.write(full.getSubimage(x, y, w, h), "png", out)
        out.toByteArray()
    }

    private fun renderImage(d: PDDocument, page: Int, widthPx: Int): BufferedImage {
        val pageWidth = d.getPage(page).mediaBox.width
        return PDFRenderer(d).renderImage(page, widthPx / pageWidth)
    }

    private fun BufferedImage.toBitmap(): ImageBitmap {
        val out = ByteArrayOutputStream()
        ImageIO.write(this, "png", out)
        return Image.makeFromEncoded(out.toByteArray()).toComposeImageBitmap()
    }

    private suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.IO) { lock.withLock { block() } }
}
