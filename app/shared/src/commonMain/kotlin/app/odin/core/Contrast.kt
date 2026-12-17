package app.odin.core

import kotlin.math.pow

/** Contraste WCAG 2.x entre dos colores ARGB (`0xFFRRGGBB`). Va de 1 a 21; el texto necesita 4.5 o más. */
fun contrastRatio(fg: Long, bg: Long): Double {
    val a = luminance(fg)
    val b = luminance(bg)
    return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
}

private fun luminance(argb: Long): Double {
    fun channel(shift: Int): Double {
        val c = ((argb shr shift) and 0xFF) / 255.0
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
}
