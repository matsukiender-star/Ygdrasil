package app.odin.ui.kit

import kotlinx.serialization.Serializable

/** Los dos fondos aprobados (estilo Nivel 20). */
@Serializable
enum class BaseTheme(val label: String) { DARK("Negro"), LIGHT("Blanco") }

/** Los 4 colores base (fondo, superficie, acento, texto) y los que se derivan de ellos. ARGB `0xFFRRGGBB`. */
data class YgPalette(
    val bg: Long,
    val surface: Long,
    val accent: Long,
    val text: Long,
    val muted: Long,
    val line: Long,
    val onAccent: Long,
    val danger: Long,
    val barStart: Long,
    val barEnd: Long,
    /** "Sí se puede" (azul), para marcar destinos válidos; el "no" es [danger]. */
    val ok: Long = 0xFF7AB0F5,
)

/**
 * Acentos que se pueden elegir. Cada uno trae su tono para fondo negro y para fondo blanco, ya probados a 4.5:1
 * contra el fondo y la superficie (KitTest); por eso no hay selector libre de color.
 */
@Serializable
enum class Accent(val label: String, val dark: Long, val light: Long) {
    CORAL("Coral", 0xFFDA8466, 0xFFC33838),
    BLUE("Azul", 0xFF7AB0F5, 0xFF1F5FB4),
    GREEN("Verde", 0xFF6CC890, 0xFF1E7A46),
    PURPLE("Morado", 0xFFB9A0FF, 0xFF6A3FB5),
    GOLD("Dorado", 0xFFE3B64A, 0xFF8A6100),
    CYAN("Turquesa", 0xFF5CCFD6, 0xFF0B6E75),
    PINK("Rosa", 0xFFF28CB8, 0xFFB0245E),
}

/** Fondos que se pueden elegir: (fondo, superficie) para negro y para blanco. El texto y los grises no cambian. */
@Serializable
enum class Backdrop(val label: String, val darkBg: Long, val darkSurface: Long, val lightBg: Long, val lightSurface: Long) {
    NEUTRAL("Neutro", 0xFF141414, 0xFF232323, 0xFFF5F7FA, 0xFFFFFFFF),
    NIGHT("Azul noche", 0xFF10151F, 0xFF1C2433, 0xFFF1F4F9, 0xFFFFFFFF),
    PARCHMENT("Pergamino", 0xFF17130E, 0xFF27211A, 0xFFF6F1E6, 0xFFFFFCF5),
    FOREST("Bosque", 0xFF0F1612, 0xFF1B261F, 0xFFF0F5F1, 0xFFFFFFFF),
    WINE("Vino", 0xFF1A1012, 0xFF2A1B1E, 0xFFF8F1F2, 0xFFFFFFFF),
}

/** Un tema por campaña (6.13): fondo, acento y una textura opcional. */
@Serializable
enum class CampaignTheme(override val label: String, override val backdrop: Backdrop, override val accent: Accent, override val texture: String?) : ThemeLook {
    MEDIEVAL("Medieval", Backdrop.PARCHMENT, Accent.GOLD, "cuero"),
    STEAMPUNK("Steampunk", Backdrop.WINE, Accent.CORAL, "laton"),
    FOREST("Bosque encantado", Backdrop.FOREST, Accent.GREEN, "madera"),
    CYBERPUNK("Cyberpunk", Backdrop.NIGHT, Accent.PINK, null),
    COSMIC("Cósmico", Backdrop.NIGHT, Accent.PURPLE, null),
}

/** La paleta con el acento y el fondo elegidos. */
fun paletteOf(base: BaseTheme, accent: Accent, backdrop: Backdrop): YgPalette {
    val p = paletteOf(base)
    val dark = base == BaseTheme.DARK
    val bg = if (dark) backdrop.darkBg else backdrop.lightBg
    val acc = if (dark) accent.dark else accent.light
    return p.copy(
        bg = bg,
        surface = if (dark) backdrop.darkSurface else backdrop.lightSurface,
        accent = acc,
        line = blend(p.text, bg, 0.16),
        // La barra de arriba va del color del acento (su tono oscuro, que lleva texto blanco a 4.5:1) a uno más oscuro.
        // El coral se queda con el rojo de Nivel 20 aprobado.
        barStart = if (accent == Accent.CORAL) p.barStart else accent.light,
        barEnd = if (accent == Accent.CORAL) p.barEnd else blend(accent.light, 0xFF000000, 0.72),
    )
}

fun paletteOf(base: BaseTheme): YgPalette = when (base) {
    BaseTheme.DARK -> YgPalette(
        bg = 0xFF141414, surface = 0xFF232323, accent = 0xFFDA8466, text = 0xFFE9E9E9,
        muted = 0xFFA9A9A9, line = blend(0xFFE9E9E9, 0xFF141414, 0.16), onAccent = 0xFF141414,
        danger = 0xFFFF8A80, barStart = 0xFFC33838, barEnd = 0xFF8E2A2A,
    )
    BaseTheme.LIGHT -> YgPalette(
        bg = 0xFFF5F7FA, surface = 0xFFFFFFFF, accent = 0xFFC33838, text = 0xFF212529,
        muted = 0xFF5C636A, line = blend(0xFF212529, 0xFFF5F7FA, 0.16), onAccent = 0xFFFFFFFF,
        danger = 0xFFB3261E, barStart = 0xFFC33838, barEnd = 0xFF8E2A2A, ok = 0xFF1F5FB4,
    )
}

/** Mezcla [top] sobre [bottom] con opacidad [alpha]; el resultado es opaco. */
private fun blend(top: Long, bottom: Long, alpha: Double): Long {
    fun ch(shift: Int): Long {
        val t = (top shr shift) and 0xFF
        val b = (bottom shr shift) and 0xFF
        return (b + (t - b) * alpha).toLong().coerceIn(0, 255) shl shift
    }
    return 0xFF000000 or ch(16) or ch(8) or ch(0)
}
