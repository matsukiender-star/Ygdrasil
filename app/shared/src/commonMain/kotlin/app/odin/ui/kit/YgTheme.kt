package app.odin.ui.kit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import app.odin.core.AppSettings
import app.odin.core.Category
import app.odin.core.contrastRatio
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import app.odin.resources.textura_cuero
import app.odin.resources.textura_laton
import app.odin.resources.textura_madera
import org.jetbrains.compose.resources.imageResource
import app.odin.core.UiScale
import app.odin.resources.Res
import app.odin.resources.montserrat_bold
import app.odin.resources.montserrat_semibold
import app.odin.resources.opensans_regular
import app.odin.resources.opensans_semibold
import org.jetbrains.compose.resources.Font

/** Los colores del tema ya convertidos a [Color]. Las pantallas solo usan estos. */
@Immutable
data class YgColors(
    val bg: Color,
    val surface: Color,
    val accent: Color,
    val text: Color,
    val muted: Color,
    val line: Color,
    val onAccent: Color,
    val danger: Color,
    val barStart: Color,
    val barEnd: Color,
    val isDark: Boolean,
    val ok: Color = Color(0xFF7AB0F5),
)

@Immutable
data class YgType(
    /** Títulos grandes; se escriben en mayúsculas. */
    val title: TextStyle,
    /** Encabezados de sección; en mayúsculas. */
    val heading: TextStyle,
    val body: TextStyle,
    /** Etiquetas de campos y botones. */
    val label: TextStyle,
    val small: TextStyle,
)

private fun colorsOf(p: YgPalette, dark: Boolean) = YgColors(
    bg = Color(p.bg), surface = Color(p.surface), accent = Color(p.accent), text = Color(p.text),
    muted = Color(p.muted), line = Color(p.line), onAccent = Color(p.onAccent), danger = Color(p.danger),
    barStart = Color(p.barStart), barEnd = Color(p.barEnd), isDark = dark, ok = Color(p.ok),
)

private fun typeOf(title: FontFamily, text: FontFamily) = YgType(
    title = TextStyle(fontFamily = title, fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = 0.8.sp),
    heading = TextStyle(fontFamily = title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 0.6.sp),
    body = TextStyle(fontFamily = text, fontSize = 14.sp),
    label = TextStyle(fontFamily = text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
    small = TextStyle(fontFamily = text, fontSize = 12.sp),
)

/** Montserrat para títulos y Open Sans para el texto (OFL, en composeResources/font). */
@Composable
private fun rememberYgType(): YgType {
    val montserrat = FontFamily(Font(Res.font.montserrat_semibold, FontWeight.SemiBold), Font(Res.font.montserrat_bold, FontWeight.Bold))
    val openSans = FontFamily(Font(Res.font.opensans_regular, FontWeight.Normal), Font(Res.font.opensans_semibold, FontWeight.SemiBold))
    return remember(montserrat, openSans) { typeOf(montserrat, openSans) }
}

private val LocalYgColors = staticCompositionLocalOf { colorsOf(paletteOf(BaseTheme.DARK), true) }

/** Sin [YgTheme] (por ejemplo en pruebas) se usa la letra del sistema. */
private val LocalYgType = staticCompositionLocalOf { typeOf(FontFamily.SansSerif, FontFamily.SansSerif) }

/** Acceso al tema desde cualquier pantalla: `Yg.c.text`, `Yg.type.body`. */
object Yg {
    val c: YgColors @Composable get() = LocalYgColors.current
    val type: YgType @Composable get() = LocalYgType.current

    /** Elige entre los colores de texto y fondo del tema el que mejor contrasta sobre [color]. */
    @Composable
    fun inkOn(color: Color): Color {
        val colors = c
        val background = color.toArgb().toLong() and 0xFFFFFFFFL
        fun ratio(candidate: Color) = contrastRatio(candidate.toArgb().toLong() and 0xFFFFFFFFL, background)
        return if (ratio(colors.text) >= ratio(colors.bg)) colors.text else colors.bg
    }
}

/**
 * Agranda toda la interfaz por [scale]. Solo multiplica `density`: como sp → px = sp × fontScale × density,
 * multiplicar también `fontScale` escalaría el texto al cuadrado (×2.25 en Muy grande).
 */
fun scaledDensity(base: Density, scale: UiScale): Density = Density(base.density * scale.factor, base.fontScale)

/**
 * Tema de la app. Con [theme] (el de la campaña abierta) mandan su fondo, su acento y su textura; si no, los de
 * los ajustes. Los colores por categoría salen de [AppSettings.categoryColors].
 */
@Composable
fun YgTheme(settings: AppSettings, theme: ThemeLook? = null, content: @Composable () -> Unit) {
    val accent = theme?.accent ?: settings.accent
    val backdrop = theme?.backdrop ?: settings.backdrop
    val colors = remember(settings.base, accent, backdrop) { colorsOf(paletteOf(settings.base, accent, backdrop), settings.base == BaseTheme.DARK) }
    val density = scaledDensity(LocalDensity.current, settings.scale)
    val texture = when (theme?.texture) {
        "cuero" -> imageResource(Res.drawable.textura_cuero)
        "laton" -> imageResource(Res.drawable.textura_laton)
        "madera" -> imageResource(Res.drawable.textura_madera)
        else -> null
    }
    CompositionLocalProvider(
        LocalYgColors provides colors,
        LocalYgType provides rememberYgType(),
        LocalDensity provides density,
        LocalCategoryColors provides settings.categoryColors,
        LocalTexture provides texture,
        LocalTextureName provides theme?.texture,
        LocalReduceMotion provides settings.reduceMotion,
        content = content,
    )
}

/** La persona pidió menos movimiento: nada de giros, pulsos ni cosas que vuelan. */
val LocalReduceMotion = staticCompositionLocalOf { false }

private val LocalCategoryColors = staticCompositionLocalOf { emptyMap<Category, Long>() }
private val LocalTexture = staticCompositionLocalOf<ImageBitmap?> { null }

/** Nombre de la textura del tema (`cuero`, `laton`, `madera`), para que el editor Libre pinte el mismo fondo. */
val LocalTextureName = staticCompositionLocalOf<String?> { null }

/** Qué tan fuerte se ve la textura sobre el color de fondo. */
fun textureAlpha(dark: Boolean) = if (dark) 0.10f else 0.07f

/** Color de una categoría, con el que eligió el DM si lo cambió. */
@Composable
fun Yg.cat(category: Category): Color = Color(LocalCategoryColors.current[category] ?: category.color)

/** Fondo de pantalla: el color y, si el tema trae textura, la textura repetida muy tenue encima. */
@Composable
fun Modifier.ygBackground(color: Color): Modifier {
    val tex = LocalTexture.current ?: return background(color)
    val alpha = textureAlpha(Yg.c.isDark)
    val brush = remember(tex) { ShaderBrush(ImageShader(tex, TileMode.Repeated, TileMode.Repeated)) }
    return background(color).drawBehind { drawRect(brush, alpha = alpha) }
}
