package app.odin.ui.kit

import app.odin.core.Campaign
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Cómo se ve una campaña: un tema de fábrica o uno armado por el DM. */
interface ThemeLook {
    val label: String
    val backdrop: Backdrop
    val accent: Accent
    val texture: String?
}

/**
 * Un tema propio. Se arma con fondos y acentos que ya se probaron a 4.5:1, así ninguno puede dejar letras que no se lean.
 * Solo cambia la apariencia, no el acomodo.
 */
@Serializable
data class OwnTheme(val name: String, override val backdrop: Backdrop = Backdrop.NEUTRAL, override val accent: Accent = Accent.CORAL, override val texture: String? = null, val author: String = "") : ThemeLook {
    override val label: String get() = name.ifBlank { "Tema propio" }
}

/** El tema de la campaña, o null si usa el general de la app. */
val Campaign.look: ThemeLook? get() = ownTheme ?: theme

object ThemeFile {
    const val EXTENSION = "ygtema"
    val textures = listOf(null, "cuero", "laton", "madera")
    fun textureLabel(t: String?) = when (t) { "cuero" -> "Cuero"; "laton" -> "Latón"; "madera" -> "Madera"; else -> "Lisa" }

    @Serializable
    private data class Wrapper(val ygdrasilTema: Int, val tema: OwnTheme)

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }

    fun write(t: OwnTheme): String = json.encodeToString(Wrapper.serializer(), Wrapper(1, t))

    fun read(text: String): OwnTheme {
        val w = try { json.decodeFromString(Wrapper.serializer(), text) } catch (e: IllegalArgumentException) { throw IllegalArgumentException("Ese archivo no es un tema de Ygdrasil, o es de una versión más nueva.") }
        require(w.ygdrasilTema == 1) { "Ese tema es de una versión más nueva de la app." }
        return w.tema.copy(name = w.tema.name.take(60), author = w.tema.author.take(60), texture = w.tema.texture.takeIf { it in textures })
    }
}
