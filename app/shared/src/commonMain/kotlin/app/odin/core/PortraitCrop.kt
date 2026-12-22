package app.odin.core

/** Cuadro de recorte en píxeles de la imagen original. */
data class CropRect(val left: Float, val top: Float, val size: Float)

/** Zoom con el que la imagen completa cabe en el cuadro (menos de 1 si no es cuadrada). */
fun minSquareZoom(imgW: Int, imgH: Int): Float =
    if (imgW <= 0 || imgH <= 0) 1f else minOf(imgW, imgH).toFloat() / maxOf(imgW, imgH)

/**
 * Calcula un recorte cuadrado de una imagen de [imgW]×[imgH], centrado en ([centerX], [centerY]) normalizados (0..1)
 * con factor de [zoom] (de [minSquareZoom] a 5). Con zoom 1 el cuadro es el lado corto. Con zoom menor el cuadro es más
 * grande que la imagen en algún sentido: puede salirse de ella (eso queda transparente) y la imagen se mueve dentro.
 */
fun computeSquareCrop(imgW: Int, imgH: Int, centerX: Float, centerY: Float, zoom: Float): CropRect {
    if (imgW <= 0 || imgH <= 0) return CropRect(0f, 0f, 0f)
    val z = zoom.coerceIn(minSquareZoom(imgW, imgH), 5f)
    val side = minOf(imgW, imgH).toFloat() / z
    val half = side / 2f
    fun clamp(c: Float, dim: Int): Float {
        val a = half; val b = dim - half // si el cuadro es más grande que la imagen, a > b: se invierte
        return (c.coerceIn(0f, 1f) * dim).coerceIn(minOf(a, b), maxOf(a, b))
    }
    return CropRect(clamp(centerX, imgW) - half, clamp(centerY, imgH) - half, side)
}

/** Recorte con proporción: [left], [top], [width] y [height] en píxeles de la imagen original. */
data class CropRectWH(val left: Float, val top: Float, val width: Float, val height: Float)

/**
 * Como [computeSquareCrop], pero con proporción ancho/alto [ratio] (2/3 para las carátulas).
 * Con zoom 1 es el cuadro más grande de esa proporción que cabe en la imagen.
 */
fun computeAspectCrop(imgW: Int, imgH: Int, centerX: Float, centerY: Float, zoom: Float, ratio: Float): CropRectWH {
    if (imgW <= 0 || imgH <= 0 || ratio <= 0f) return CropRectWH(0f, 0f, 0f, 0f)
    val z = zoom.coerceIn(1f, 5f)
    val fitW = minOf(imgW.toFloat(), imgH * ratio)
    val w = fitW / z
    val h = w / ratio
    val cx = (centerX.coerceIn(0f, 1f) * imgW).coerceIn(w / 2f, imgW - w / 2f)
    val cy = (centerY.coerceIn(0f, 1f) * imgH).coerceIn(h / 2f, imgH - h / 2f)
    return CropRectWH(cx - w / 2f, cy - h / 2f, w, h)
}
