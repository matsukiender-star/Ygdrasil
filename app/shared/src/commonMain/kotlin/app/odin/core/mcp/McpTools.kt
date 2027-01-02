package app.odin.core.mcp

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.Relation
import app.odin.core.RelationKind
import app.odin.core.api.ApiResult
import app.odin.core.api.Audience
import app.odin.core.api.CampaignApi
import app.odin.core.newId
import app.odin.core.notebook.PageMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/** Lo que devuelve una herramienta: texto (JSON) para la IA, un error en español, o un cambio para aplicar en la app. */
sealed interface McpOut {
    data class Text(val text: String) : McpOut
    data class Fail(val message: String) : McpOut
    /** La app aplica [op] con su historial de deshacer y anota la fuente MCP. [summary] sale en el aviso. */
    data class Write(val summary: String, val op: (Campaign, Long) -> ApiResult) : McpOut
    /** Imagen PNG en base64 (la captura de la ventana). */
    data class Image(val pngBase64: String) : McpOut
}

/** Un argumento de la herramienta: nombre, tipo JSON Schema ("string", "integer", "object"…) y descripción. */
data class McpArg(val name: String, val type: String, val description: String, val required: Boolean = false)

/**
 * Una herramienta del MCP. [run] recibe la campaña ya filtrada por la audiencia ([view]) y la completa ([full]);
 * las de lectura solo miran [view] para no filtrar secretos por error.
 */
class McpTool(
    val name: String,
    val description: String,
    val args: List<McpArg>,
    val writes: Boolean,
    /** Esquema ya hecho (herramientas de otro servidor); null = sale de [args]. */
    val schema: JsonObject? = null,
    val run: (view: Campaign, full: Campaign, args: JsonObject) -> McpOut,
)

/** Las herramientas que solo necesitan la campaña abierta. Las de la repisa, retratos y captura viven en el escritorio. */
object McpTools {
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = false; explicitNulls = false }

    fun all(): List<McpTool> = reads + writes
    fun available(canWrite: Boolean): List<McpTool> = if (canWrite) all() else reads

    /** Ejecuta [name] con la campaña [full] vista por [audience]. Escribir sin permiso es un error, aunque la llamen. */
    fun call(name: String, args: JsonObject, full: Campaign, audience: Audience, canWrite: Boolean): McpOut {
        val tool = all().firstOrNull { it.name == name } ?: return McpOut.Fail("No existe la herramienta «$name».")
        if (tool.writes && !canWrite) return McpOut.Fail("Ygdrasil tiene el MCP en «Solo leer». El DM puede cambiarlo en Ajustes.")
        return runCatching { tool.run(CampaignApi.view(full, audience), full, args) }
            .getOrElse { McpOut.Fail("Argumentos inválidos: ${it.message}") }
    }

    // ---- Ayudas

    private fun JsonObject.str(k: String): String? = (this[k] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.need(k: String): String = str(k)?.takeIf { it.isNotBlank() } ?: error("falta «$k»")
    private fun JsonObject.int(k: String): Int? = (this[k] as? JsonPrimitive)?.intOrNull
    private fun text(e: JsonElement) = McpOut.Text(e.toString())
    private fun entryBrief(e: Entry) = buildJsonObject {
        put("id", e.id); put("name", e.name); put("category", e.category.name)
        if (e.summary.isNotBlank()) put("summary", e.summary.take(160))
    }
    private fun <T : Enum<T>> enumArg(values: Array<T>, raw: String?, what: String): T? =
        raw?.let { r -> values.firstOrNull { it.name.equals(r, ignoreCase = true) } ?: error("$what desconocido: «$r»") }

    /** Mezcla [patch] sobre [base]: los objetos se mezclan por clave, lo demás se reemplaza. */
    internal fun merge(base: JsonObject, patch: JsonObject): JsonObject = JsonObject(
        base + patch.mapValues { (k, v) ->
            val old = base[k]
            if (old is JsonObject && v is JsonObject) merge(old, v) else v
        },
    )

    private fun visible(view: Campaign, entryId: String) = view.entries.any { it.id == entryId }

    // ---- Leer

    private val categories = Category.entries.joinToString { it.name }

    private val reads = listOf(
        McpTool("campaign_overview", "Resumen de la campaña abierta: nombre, sistema, fichas por categoría, carpetas de la Libreta y sesiones.", emptyList(), false) { v, _, _ ->
            text(buildJsonObject {
                put("id", v.id); put("name", v.name); put("system", v.systemId); put("summary", v.summary)
                put("entries", buildJsonObject { v.entries.groupingBy { it.category.name }.eachCount().forEach { (k, n) -> put(k, n) } })
                put("pages", v.pages.size)
                put("folders", buildJsonArray { v.pages.map { it.path.substringBeforeLast('/', "") }.filter { it.isNotEmpty() }.distinct().sorted().forEach { add(JsonPrimitive(it)) } })
                put("sessions", v.sessions.size); put("nextSession", v.nextSession)
            })
        },
        McpTool("search", "Busca fichas y páginas por texto.", listOf(McpArg("query", "string", "Texto a buscar", true), McpArg("limit", "integer", "Máximo de resultados (30)")), false) { v, _, a ->
            text(buildJsonArray {
                CampaignApi.search(v, a.need("query"), Audience.DM, a.int("limit") ?: 30).forEach { h ->
                    add(buildJsonObject { put("kind", h.kind); put("id", h.id); put("title", h.title); put("snippet", h.snippet) })
                }
            })
        },
        McpTool("list_entries", "Lista fichas (id, nombre, categoría). Categorías: $categories.", listOf(McpArg("category", "string", "Filtra por categoría"), McpArg("limit", "integer", "Máximo (100)"), McpArg("offset", "integer", "Desde cuál (0)")), false) { v, _, a ->
            val cat = enumArg(Category.entries.toTypedArray(), a.str("category"), "Categoría")
            val list = v.entries.filter { !it.archived && (cat == null || it.category == cat) }.sortedBy { it.name.lowercase() }
            text(buildJsonArray { list.drop(a.int("offset") ?: 0).take(a.int("limit") ?: 100).forEach { add(entryBrief(it)) } })
        },
        McpTool("get_entry", "Ficha completa en JSON (el mismo formato que usa upsert_entry).", listOf(McpArg("id", "string", "Id de la ficha", true)), false) { v, _, a ->
            v.entries.firstOrNull { it.id == a.need("id") }?.let { McpOut.Text(json.encodeToString(Entry.serializer(), it)) } ?: McpOut.Fail("No existe esa ficha.")
        },
        McpTool("list_pages", "Páginas de la Libreta (id, título, carpeta, modo).", listOf(McpArg("folder", "string", "Solo esta carpeta")), false) { v, _, a ->
            val f = a.str("folder")?.trim('/')
            text(buildJsonArray {
                v.pages.filter { f == null || it.path.substringBeforeLast('/', "") == f }.forEach { p ->
                    add(buildJsonObject { put("id", p.id); put("title", p.title); put("folder", p.path.substringBeforeLast('/', "")); put("mode", p.mode.name) })
                }
            })
        },
        McpTool("get_page", "Markdown completo de una página de la Libreta.", listOf(McpArg("id", "string", "Id de la página", true)), false) { v, _, a ->
            v.pages.firstOrNull { it.id == a.need("id") }?.let { p ->
                text(buildJsonObject { put("id", p.id); put("title", p.title); put("folder", p.path.substringBeforeLast('/', "")); put("mode", p.mode.name); put("body", p.body) })
            } ?: McpOut.Fail("No existe esa página.")
        },
        McpTool("list_relations", "Relaciones entre fichas; con entryId, solo las de esa ficha.", listOf(McpArg("entryId", "string", "Id de la ficha")), false) { v, _, a ->
            val id = a.str("entryId")
            text(buildJsonArray {
                v.relations.filter { id == null || it.sourceId == id || it.targetId == id }.forEach { add(json.encodeToJsonElement(Relation.serializer(), it)) }
            })
        },
    )

    // ---- Escribir

    private val writes = listOf(
        McpTool(
            "upsert_entry",
            "Crea o actualiza una ficha. Sin id (o con uno nuevo) la crea: necesita name y category ($categories). Con id existente solo cambia los campos que mandes; los objetos (npc, stats, inventory…) se mezclan por clave.",
            listOf(McpArg("entry", "object", "Campos de la ficha, como los devuelve get_entry", true)),
            true,
        ) { v, full, a ->
            val patch = a["entry"]?.jsonObject ?: error("falta «entry»")
            val id = (patch["id"] as? JsonPrimitive)?.contentOrNull
            val current = id?.let { i -> full.entries.firstOrNull { it.id == i } }
            if (current != null && !visible(v, current.id)) return@McpTool McpOut.Fail("No existe esa ficha.")
            val base = current?.let { json.encodeToJsonElement(Entry.serializer(), it).jsonObject }
                ?: buildJsonObject { put("id", id ?: newId("e")) }
            val entry = json.decodeFromJsonElement(Entry.serializer(), merge(base, patch))
            McpOut.Write((if (current == null) "creó " else "cambió ") + entry.name) { c, now -> CampaignApi.upsertEntry(c, entry, now) }
        },
        McpTool("delete_entry", "Borra una ficha (como el botón Borrar de la app; se puede deshacer).", listOf(McpArg("id", "string", "Id de la ficha", true)), true) { v, full, a ->
            val e = full.entries.firstOrNull { it.id == a.need("id") }?.takeIf { visible(v, it.id) } ?: return@McpTool McpOut.Fail("No existe esa ficha.")
            McpOut.Write("borró ${e.name}") { c, now -> CampaignApi.deleteEntry(c, e.id, now) }
        },
        McpTool(
            "create_page", "Crea una página de la Libreta en Markdown.",
            listOf(McpArg("title", "string", "Título", true), McpArg("body", "string", "Markdown"), McpArg("folder", "string", "Carpeta (vacía = raíz)"), McpArg("mode", "string", "FREE o BLOCKS (FREE)")),
            true,
        ) { _, _, a ->
            val title = a.need("title")
            val mode = enumArg(PageMode.entries.toTypedArray(), a.str("mode"), "Modo") ?: PageMode.FREE
            McpOut.Write("creó la página $title") { c, now -> CampaignApi.createPage(c, title, a.str("folder").orEmpty(), mode, a.str("body").orEmpty(), now) }
        },
        McpTool("update_page", "Reemplaza el Markdown de una página.", listOf(McpArg("id", "string", "Id de la página", true), McpArg("body", "string", "Markdown nuevo completo", true)), true) { v, full, a ->
            val id = a.need("id")
            if (v.pages.none { it.id == id }) return@McpTool McpOut.Fail("No existe esa página.")
            val p = full.pages.first { it.id == id }.copy(body = a.str("body") ?: error("falta «body»"))
            McpOut.Write("cambió la página ${p.title}") { c, now -> CampaignApi.updatePage(c, p, now) }
        },
        McpTool("rename_page", "Cambia el título de una página.", listOf(McpArg("id", "string", "Id", true), McpArg("title", "string", "Título nuevo", true)), true) { v, _, a ->
            val id = a.need("id"); val t = a.need("title")
            if (v.pages.none { it.id == id }) McpOut.Fail("No existe esa página.") else McpOut.Write("renombró una página a $t") { c, now -> CampaignApi.renamePage(c, id, t, now) }
        },
        McpTool("move_page", "Mueve una página a otra carpeta.", listOf(McpArg("id", "string", "Id", true), McpArg("folder", "string", "Carpeta destino (vacía = raíz)", true)), true) { v, _, a ->
            val id = a.need("id"); val f = a.str("folder").orEmpty()
            if (v.pages.none { it.id == id }) McpOut.Fail("No existe esa página.") else McpOut.Write("movió una página a ${f.ifBlank { "la raíz" }}") { c, now -> CampaignApi.movePage(c, id, f, now) }
        },
        McpTool("delete_page", "Borra una página de la Libreta.", listOf(McpArg("id", "string", "Id", true)), true) { v, _, a ->
            val p = v.pages.firstOrNull { it.id == a.need("id") } ?: return@McpTool McpOut.Fail("No existe esa página.")
            McpOut.Write("borró la página ${p.title}") { c, now -> CampaignApi.deletePage(c, p.id, now) }
        },
        McpTool(
            "upsert_relation",
            "Crea o cambia una relación entre dos fichas. Tipos: ${RelationKind.entries.joinToString { it.name }}.",
            listOf(
                McpArg("id", "string", "Id de una relación existente (para cambiarla)"),
                McpArg("sourceId", "string", "Ficha de origen", true), McpArg("targetId", "string", "Ficha de destino", true),
                McpArg("kind", "string", "Tipo de relación", true), McpArg("label", "string", "Subtipo o texto"),
                McpArg("level", "integer", "Intensidad 1-5"), McpArg("mutual", "boolean", "Va en los dos sentidos"),
                McpArg("note", "string", "Nota"), McpArg("secret", "boolean", "Solo la ve el DM"),
            ),
            true,
        ) { v, _, a ->
            val s = a.need("sourceId"); val t = a.need("targetId")
            if (!visible(v, s) || !visible(v, t)) return@McpTool McpOut.Fail("La relación apunta a una ficha que no existe.")
            val r = Relation(
                id = a.str("id") ?: "", sourceId = s, targetId = t,
                kind = enumArg(RelationKind.entries.toTypedArray(), a.need("kind"), "Tipo")!!,
                label = a.str("label").orEmpty(), level = (a.int("level") ?: 1).coerceIn(1, 5),
                mutual = a.str("mutual") == "true", note = a.str("note").orEmpty(), secret = a.str("secret") == "true",
            )
            McpOut.Write("guardó una relación") { c, now -> CampaignApi.upsertRelation(c, r, now) }
        },
        McpTool("delete_relation", "Borra una relación.", listOf(McpArg("id", "string", "Id de la relación", true)), true) { v, _, a ->
            val id = a.need("id")
            if (v.relations.none { it.id == id }) McpOut.Fail("No existe esa relación.") else McpOut.Write("borró una relación") { c, now -> CampaignApi.deleteRelation(c, id, now) }
        },
    )

    /** Esquema JSON de los argumentos, para `tools/list`. */
    fun schema(t: McpTool): JsonObject = buildJsonObject {
        put("type", "object")
        put("properties", buildJsonObject { t.args.forEach { a -> put(a.name, buildJsonObject { put("type", a.type); put("description", a.description) }) } })
        put("required", JsonArray(t.args.filter { it.required }.map { JsonPrimitive(it.name) }))
    }
}
