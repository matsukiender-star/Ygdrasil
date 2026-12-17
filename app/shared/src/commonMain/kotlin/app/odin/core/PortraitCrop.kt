package app.odin.core

/** Cuadro de recorte en píxeles de la imagen original. */
data class CropRect(val left: Float, val top: Float, val size: Float)

/**
 * Calcula un recorte cuadrado válido dentro de una imagen de [imgW]×[imgH], centrado en
 * ([centerX], [centerY]) normalizados (0..1) con factor de [zoom] (1..5).
 */
fun computeSquareCrop(imgW: Int, imgH: Int, centerX: Float, centerY: Float, zoom: Float): CropRect {
    if (imgW <= 0 || imgH <= 0) return CropRect(0f, 0f, 0f)
    val z = zoom.coerceIn(1f, 5f)
    val side = minOf(imgW, imgH).toFloat() / z
    val half = side / 2f
    val cx = (centerX.coerceIn(0f, 1f) * imgW).coerceIn(half, imgW - half)
    val cy = (centerY.coerceIn(0f, 1f) * imgH).coerceIn(half, imgH - half)
    return CropRect(cx - half, cy - half, side)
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
