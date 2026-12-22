package app.odin.desktop

import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Color
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** El recorte real del retrato: al alejar, la imagen entera cabe y lo que sobra queda transparente. */
class PortraitCropPngTest {
    private fun wideRedPng(): ByteArray {
        val s = Surface.makeRasterN32Premul(800, 400)
        s.canvas.drawRect(Rect.makeWH(800f, 400f), Paint().apply { color = Color.RED })
        return s.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)!!.bytes
    }

    private fun alphaAt(png: ByteArray, x: Int, y: Int): Int {
        val bmp = Bitmap.makeFromImage(Image.makeFromEncoded(png))
        return Color.getA(bmp.getColor(x, y))
    }

    @Test fun zoomedOutKeepsWholeImageWithTransparentBands() {
        val out = DesktopPlatform().cropPortraitPng(wideRedPng(), 0.5f, 0.5f, 0.5f, 512)
        assertEquals(0, alphaAt(out, 256, 10), "arriba debe quedar transparente")
        assertEquals(0, alphaAt(out, 256, 500), "abajo debe quedar transparente")
        assertEquals(255, alphaAt(out, 256, 256), "el centro es la imagen")
        assertEquals(255, alphaAt(out, 2, 256), "a lo ancho la imagen llega a la orilla")
    }

    @Test fun zoomOneFillsTheSquare() {
        val out = DesktopPlatform().cropPortraitPng(wideRedPng(), 0.5f, 0.5f, 1f, 512)
        assertTrue(listOf(2 to 2, 509 to 509, 256 to 256).all { (x, y) -> alphaAt(out, x, y) == 255 })
    }
}
