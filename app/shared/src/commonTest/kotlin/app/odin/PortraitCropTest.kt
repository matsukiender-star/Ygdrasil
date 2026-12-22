package app.odin

import app.odin.core.computeSquareCrop
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PortraitCropTest {
    @Test
    fun squareCropCentersAndClampsWithinImageBounds() {
        val c1 = computeSquareCrop(800, 400, centerX = 0.5f, centerY = 0.5f, zoom = 1f)
        assertEquals(400f, c1.size)
        assertEquals(200f, c1.left)
        assertEquals(0f, c1.top)

        // Zoom 2x recorta a la mitad del lado menor (200×200) y nunca se sale de los bordes.
        val c2 = computeSquareCrop(800, 400, centerX = 0f, centerY = 1f, zoom = 2f)
        assertEquals(200f, c2.size)
        assertTrue(c2.left >= 0f && c2.left + c2.size <= 800f)
        assertTrue(c2.top >= 0f && c2.top + c2.size <= 400f)
        assertEquals(0f, c2.left)
        assertEquals(200f, c2.top)
    }
}

class AspectCropTest {
    @Test
    fun aspectCropIsTwoByThree() {
        val c = app.odin.core.computeAspectCrop(1000, 1000, 0.5f, 0.5f, 1f, 2f / 3f)
        assertEquals(2f / 3f, c.width / c.height, 0.001f)
        assertEquals(1000f, c.height)
        assertTrue(c.left >= 0f && c.left + c.width <= 1000f && c.top >= 0f && c.top + c.height <= 1000f)
        // Pegado a la orilla, nunca se sale.
        val e = app.odin.core.computeAspectCrop(1000, 600, 1f, 0f, 2f, 2f / 3f)
        assertEquals(1000f, e.left + e.width, 0.01f)
        assertEquals(0f, e.top)
        // Imagen muy angosta: el ancho manda.
        val n = app.odin.core.computeAspectCrop(200, 1000, 0.5f, 0.5f, 1f, 2f / 3f)
        assertEquals(200f, n.width)
        assertEquals(300f, n.height)
    }
}

class PortraitZoomOutTest {
    @Test
    fun zoomOutFitsWholeImageAndMovesInside() {
        assertEquals(0.5f, app.odin.core.minSquareZoom(800, 400))
        // Zoom mínimo: el cuadro mide el lado largo (800) y la imagen cabe completa.
        val c = computeSquareCrop(800, 400, 0.5f, 0.5f, 0.1f)
        assertEquals(800f, c.size)
        assertEquals(0f, c.left)
        assertEquals(-200f, c.top)
        // Entre 0.5 y 1, la imagen se puede mover dentro del cuadro sin salirse de él.
        val up = computeSquareCrop(800, 400, 0.5f, 0f, 0.8f)
        val down = computeSquareCrop(800, 400, 0.5f, 1f, 0.8f)
        assertTrue(up.top < down.top) // centerY = 0 sube el cuadro: la imagen queda más abajo
        assertTrue(up.top <= 0f && up.top + up.size >= 400f)
        assertTrue(down.top <= 0f && down.top + down.size >= 400f)
    }
}
