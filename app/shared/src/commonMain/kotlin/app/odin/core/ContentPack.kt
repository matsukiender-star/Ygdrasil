package app.odin.core

import app.odin.core.api.AudienceFilter
import app.odin.core.system.SystemTemplate
import app.odin.core.system.rules
import app.odin.core.table.RandomTable
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

expect fun deflate(bytes: ByteArray): ByteArray

/** Lanza IllegalArgumentException si no se puede leer o si al abrirse pasa de [max] bytes. */
expect fun inflate(bytes: ByteArray, max: Int): ByteArray

/** Contenido para pasar de una campaña a otra: fichas con sus relaciones, tablas al azar y, si es propio, el sistema. */
@Serializable
data class ContentPack(
    val formato: String = FORMAT,
    val version: Int = 1,
    val nombre: String,
    val autor: String = "",
    val licencia: String = "",
    val fuente: String = "",
    val fichas: List<Entry> = emptyList(),
    val relaciones: List<Relation> = emptyList(),
    val tablas: List<RandomTable> = emptyList(),
    val sistema: SystemTemplate? = null,
) {
    val credit: String get() = listOf(fuente, autor, licencia).filter { it.isNotBlank() }.joinToString(" · ")

    companion object {
        const val FORMAT = "ygdrasil-paquete"
        const val EXTENSION = "ygpack"
    }
}

object ContentPacks {
    private val json = Json { ignoreUnknownKeys = true }
    private val pretty = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val mention = Regex("""@\[([^\]]*)]\(([^)]*)\)""")
    private const val CODE = "YGD1-"
    private const val MAX_BYTES = 32 * 1024 * 1024

    /**
     * Arma un paquete con lo elegido. Las imágenes no viajan. Lo que apunta a fichas que no van se suelta: las menciones quedan
     * como texto. Sin [secrets] no salen fichas secretas, campos secretos ni bloques de secreto.
     */
    fun make(c: Campaign, name: String, entryIds: Set<String>, tableIds: Set<String>, system: Boolean, secrets: Boolean, author: String = "", license: String = "", source: String = ""): ContentPack {
        val seen = if (secrets) c else AudienceFilter.mesa(c).let { m -> m.copy(entries = m.entries.map { it.copy(body = AudienceFilter.stripSecrets(it.body)) }) }
        val ids = entryIds intersect seen.entries.mapTo(HashSet()) { it.id }
        fun String?.kept() = takeIf { it in ids }
        val relations = seen.relations.filter { it.sourceId in ids && it.targetId in ids }
        val kept = relations.mapTo(HashSet()) { it.id }
        val entries = seen.entries.filter { it.id in ids }.map { e ->
            e.copy(
                parentId = e.parentId.kept(), factionId = e.factionId.kept(), placeId = e.placeId.kept(), familyId = e.familyId.kept(),
                portraitPath = null, relationOrder = e.relationOrder.filter { it in kept }, archived = false,
                inventory = e.inventory.copy(items = e.inventory.items.map { it.copy(itemEntryId = it.itemEntryId.kept()) }),
                player = e.player?.let { p -> p.copy(companionIds = p.companionIds.filter { it in ids }) },
            )
        }
        val pack = ContentPack(
            nombre = name.trim().ifBlank { c.name }, autor = author.trim(), licencia = license.trim(), fuente = source.trim(),
            fichas = entries, relaciones = relations, tablas = c.tables.filter { it.id in tableIds }, sistema = if (system) c.rules else null,
        )
        return edited(ContentPack.serializer(), pack) { t -> mention.replace(t) { m -> if (m.groupValues[2] in ids) m.value else m.groupValues[1] } }
    }

    fun write(p: ContentPack): String = pretty.encodeToString(ContentPack.serializer(), p)

    /** El paquete como un código que cabe en un mensaje y, si es chico, en un QR. */
    @OptIn(ExperimentalEncodingApi::class)
    fun code(p: ContentPack): String =
        CODE + Base64.UrlSafe.encode(deflate(json.encodeToString(ContentPack.serializer(), p).encodeToByteArray())).trimEnd('=')

    /** Lee un archivo o un código. Los errores salen como IllegalArgumentException, listos para enseñarse. */
    @OptIn(ExperimentalEncodingApi::class)
    fun read(text: String): ContentPack {
        val t = text.trim()
        val body = if (!t.startsWith(CODE)) t else try {
            val b64 = t.removePrefix(CODE).filterNot { it.isWhitespace() }
            inflate(Base64.UrlSafe.decode(b64.padEnd((b64.length + 3) / 4 * 4, '=')), MAX_BYTES).decodeToString()
        } catch (e: Exception) {
            throw IllegalArgumentException("El código está incompleto o no es de Ygdrasil")
        }
        val p = runCatching { json.decodeFromString(ContentPack.serializer(), body) }.getOrNull()
        require(p != null && p.formato == ContentPack.FORMAT) { "No es un paquete de Ygdrasil" }
        require(p.version <= 1) { "El paquete es de una versión más nueva de Ygdrasil; actualiza la app" }
        p.sistema?.let { s -> runCatching { app.odin.core.system.SystemRegistry.checked(s) }.getOrElse { throw IllegalArgumentException("El sistema del paquete tiene un error: ${it.message}") } }
        return p
    }

    /** Agrega el paquete con ids nuevos, para que traerlo dos veces o a la campaña de origen no pise nada. [system]: usar también sus reglas. */
    fun import(c: Campaign, pack: ContentPack, now: Long, system: Boolean = false): Campaign {
        val fresh = pack.fichas.associate { it.id to newId("ent") } + pack.relaciones.associate { it.id to newId("rel") } + pack.tablas.associate { it.id to newId("tab") }
        fun <T> renamed(s: KSerializer<T>, value: T): T = edited(s, value) { t ->
            fresh[t] ?: mention.replace(t) { m -> fresh[m.groupValues[2]]?.let { "@[${m.groupValues[1]}]($it)" } ?: m.value }
        }
        val credit = pack.credit
        val entries = pack.fichas.map { e -> renamed(Entry.serializer(), e.copy(portraitPath = null)).let { it.copy(updatedAt = now, credit = it.credit.ifBlank { credit }) } }
        val tables = pack.tablas.map { t -> t.copy(id = fresh.getValue(t.id), fuente = t.fuente.ifBlank { pack.fuente }, licencia = t.licencia.ifBlank { pack.licencia }, autor = t.autor.ifBlank { pack.autor }) }
        return c.copy(
            entries = c.entries + entries, relations = c.relations + pack.relaciones.map { renamed(Relation.serializer(), it) }, tables = c.tables + tables, updatedAt = now,
        ).let { x -> if (system && pack.sistema != null) x.copy(systemId = pack.sistema.id, ownSystem = pack.sistema) else x }
    }

    /** [value] con [f] aplicada a cada texto, esté en el campo que esté: así un campo nuevo no se queda fuera. */
    private fun <T> edited(s: KSerializer<T>, value: T, f: (String) -> String): T {
        fun walk(e: JsonElement): JsonElement = when (e) {
            is JsonObject -> JsonObject(e.mapValues { walk(it.value) })
            is JsonArray -> JsonArray(e.map(::walk))
            is JsonPrimitive -> if (e.isString) JsonPrimitive(f(e.content)) else e
        }
        return json.decodeFromJsonElement(s, walk(json.encodeToJsonElement(s, value)))
    }
}
