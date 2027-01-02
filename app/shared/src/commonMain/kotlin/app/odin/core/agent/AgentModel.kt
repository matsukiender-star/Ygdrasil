package app.odin.core.agent

import kotlinx.serialization.Serializable

/** Cómo se habla con el servicio. Con estos dos se cubren casi todos: los demás imitan el segundo. */
@Serializable
enum class Wire(val label: String) { ANTHROPIC("Anthropic"), OPENAI("Compatible con OpenAI") }

/**
 * Un servicio de IA que puso el DM. La llave **no** vive aquí ni en la campaña: está en el [SecretStore] con el [id].
 * [model] vacío = falta elegirlo; no hay modelos escritos en la app porque cambian seguido.
 */
@Serializable
data class AiProvider(val id: String, val name: String, val wire: Wire, val url: String, val model: String = "") {
    val base: String get() = url.trim().trimEnd('/')
}

/** Qué puede hacer el agente en una campaña. */
@Serializable
enum class AgentAccess(val label: String, val help: String) {
    OFF("No usarlo", "El agente no lee nada de esta campaña."),
    READ("Solo consultar", "Lee y contesta, pero no cambia nada."),
    ASK("Preguntar antes de cada cambio", "Propone y ustedes aceptan o rechazan."),
    ALLOW("Dejarlo hacer cambios", "Cambia sin preguntar. Todo se deshace con Ctrl+Z."),
}

@Serializable
data class AgentPermission(val access: AgentAccess = AgentAccess.ASK, /** Ve la campaña como la mesa, sin secretos. */ val noSecrets: Boolean = false)

@Serializable
data class AgentSettings(
    val providers: List<AiProvider> = emptyList(),
    val current: String? = null,
    /** Por id de campaña; la que falte usa [AgentPermission] de fábrica (preguntar). */
    val campaigns: Map<String, AgentPermission> = emptyMap(),
    /** Servidores MCP de fuera, cada uno con su permiso. */
    val connectors: List<AgentConnector> = emptyList(),
) {
    val provider: AiProvider? get() = providers.firstOrNull { it.id == current } ?: providers.firstOrNull()
    fun permission(campaignId: String?): AgentPermission = campaigns[campaignId] ?: AgentPermission()
}

/** Puntos de partida al agregar un servicio. [local] = corre en esta computadora y no pide llave. */
data class AiPreset(val name: String, val wire: Wire, val url: String, val local: Boolean = false)

object AiPresets {
    val all = listOf(
        AiPreset("Anthropic", Wire.ANTHROPIC, "https://api.anthropic.com/v1"),
        AiPreset("OpenAI", Wire.OPENAI, "https://api.openai.com/v1"),
        AiPreset("Google Gemini", Wire.OPENAI, "https://generativelanguage.googleapis.com/v1beta/openai"),
        AiPreset("OpenRouter", Wire.OPENAI, "https://openrouter.ai/api/v1"),
        AiPreset("Ollama (en esta computadora)", Wire.OPENAI, "http://localhost:11434/v1", local = true),
        AiPreset("LM Studio (en esta computadora)", Wire.OPENAI, "http://localhost:1234/v1", local = true),
        AiPreset("Otro servicio", Wire.OPENAI, "https://"),
    )
}

object AiUrl {
    private val private4 = Regex("""(10\.\d+|192\.168|127\.\d+|172\.(1[6-9]|2\d|3[01]))\.\d+\.\d+""")

    fun host(url: String): String =
        url.trim().substringAfter("://", "").takeWhile { it !in "/?#\\" }.substringAfterLast('@').let { if (it.startsWith("[")) it.substringBefore(']').drop(1) else it.substringBefore(':') }

    /** La computadora misma o la red de la casa: ahí `http` sin cifrar es lo normal. */
    fun isLocal(url: String): Boolean = host(url).let { it == "localhost" || it == "::1" || private4.matches(it) || it.endsWith(".local") }

    /** Por qué esa dirección no sirve, o null. Una llave nunca sale sin cifrar a internet. */
    fun problem(url: String): String? = when {
        !url.trim().startsWith("https://") && !url.trim().startsWith("http://") -> "La dirección empieza con https:// (o http:// si es de esta computadora)."
        host(url).isBlank() -> "Falta la dirección del servicio."
        url.trim().startsWith("http://") && !isLocal(url) -> "Con http:// la llave y la campaña viajarían sin cifrar. Usen https://."
        else -> null
    }
}

/** Dónde se guardan las llaves: fuera de la campaña, de los ajustes y de los respaldos. */
interface SecretStore {
    fun get(id: String): String?
    /** null borra. Devuelve dónde quedó, en español, o lanza si no se pudo. */
    fun set(id: String, value: String?): String
}

data class HttpReply(val status: Int, val body: String, /** Con los nombres en minúsculas. */ val headers: Map<String, String> = emptyMap())
