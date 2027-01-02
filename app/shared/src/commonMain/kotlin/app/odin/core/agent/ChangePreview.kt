package app.odin.core.agent

import app.odin.core.Campaign
import app.odin.core.Entry
import app.odin.core.mcp.McpTools
import kotlinx.serialization.json.*

/** Qué cambiaría, campo por campo, para que el DM lo lea antes de aceptar. */
object ChangePreview {
    data class Field(val name: String, val before: String?, val after: String?)
    data class Item(val title: String, val fields: List<Field>)

    private val labels = mapOf(
        "name" to "Nombre", "category" to "Categoría", "nicknames" to "Apodos", "summary" to "Resumen", "body" to "Texto", "tags" to "Etiquetas",
        "isPrivate" to "Secreta", "archived" to "Archivada", "portraitPath" to "Retrato", "npc" to "Personaje", "stats" to "Estadísticas",
        "player" to "Jugador", "inventory" to "Inventario", "item" to "Objeto", "sheet" to "Hoja", "events" to "Hechos", "externalUrl" to "Enlace", "credit" to "Crédito",
        "parentId" to "Dentro de", "factionId" to "Facción", "placeId" to "Lugar", "familyId" to "Familia",
        "true" to "sí", "false" to "no",
    )
    /** Datos internos que no le dicen nada al DM. */
    private val quiet = setOf("id", "updatedAt", "importedAt")

    fun of(a: Campaign, b: Campaign): List<Item> = entries(a, b) + pages(a, b) + relations(a, b)

    private fun entries(a: Campaign, b: Campaign): List<Item> {
        val old = a.entries.associateBy { it.id }; val new = b.entries.associateBy { it.id }
        return (old.keys + new.keys).filter { old[it] != new[it] }.map { id ->
            val o = old[id]; val n = new[id]
            when {
                n == null -> Item("Borra la ficha ${o!!.name}", emptyList())
                else -> Item((if (o == null) "Ficha nueva: " else "Cambia la ficha ") + n.name, diff(o?.let(::flat).orEmpty(), flat(n)))
            }
        }
    }

    private fun pages(a: Campaign, b: Campaign): List<Item> {
        val old = a.pages.associateBy { it.id }; val new = b.pages.associateBy { it.id }
        return (old.keys + new.keys).filter { old[it] != new[it] }.map { id ->
            val o = old[id]; val n = new[id]
            when {
                n == null -> Item("Borra la página ${o!!.title}", emptyList())
                o == null -> Item("Página nueva: ${n.title}", listOf(Field("Texto", null, n.body)))
                else -> Item("Cambia la página ${n.title}", buildList {
                    if (o.title != n.title) add(Field("Título", o.title, n.title))
                    if (o.path != n.path && o.title == n.title) add(Field("Carpeta", folder(o.path), folder(n.path)))
                    if (o.body != n.body) add(Field("Texto", o.body, n.body))
                })
            }
        }
    }

    private fun folder(path: String) = path.substringBeforeLast('/', "").ifBlank { "la raíz" }

    private fun relations(a: Campaign, b: Campaign): List<Item> {
        val names = (a.entries + b.entries).associate { it.id to it.name }
        val old = a.relations.associateBy { it.id }; val new = b.relations.associateBy { it.id }
        // Las que se van porque se borró su ficha ya se entienden con «Borra la ficha».
        return (old.keys + new.keys).filter { old[it] != new[it] }.mapNotNull { id ->
            val r = new[id] ?: old.getValue(id)
            if (new[id] == null && b.entries.none { it.id == r.sourceId }) return@mapNotNull null
            if (new[id] == null && b.entries.none { it.id == r.targetId }) return@mapNotNull null
            val verb = if (new[id] == null) "Borra la relación" else if (old[id] == null) "Relación nueva" else "Cambia la relación"
            Item("$verb: ${names[r.sourceId]} → ${names[r.targetId]}", if (new[id] == null) emptyList() else listOf(Field("Tipo", null, r.label.ifBlank { r.kind.label } + if (r.secret) " (secreta)" else "")) + if (r.note.isBlank()) emptyList() else listOf(Field("Nota", null, r.note)))
        }
    }

    private fun diff(o: Map<String, String>, n: Map<String, String>): List<Field> =
        (n.keys + o.keys).distinct().filter { o[it] != n[it] }.map { Field(label(it), o[it], n[it]) }

    private fun label(path: String): String = path.split('.').joinToString(", ") { labels[it] ?: it }

    private fun flat(e: Entry): Map<String, String> = buildMap {
        fun walk(prefix: String, el: JsonElement) {
            when (el) {
                is JsonObject -> el.forEach { (k, v) -> if (k !in quiet) walk(if (prefix.isEmpty()) k else "$prefix.$k", v) }
                is JsonArray -> if (el.isNotEmpty()) put(prefix, el.joinToString("; ") { short(it) })
                is JsonPrimitive -> el.contentOrNull?.takeIf { it.isNotBlank() }?.let { put(prefix, it) }
            }
        }
        walk("", McpTools.json.encodeToJsonElement(Entry.serializer(), e))
    }

    private fun short(e: JsonElement): String = when (e) {
        is JsonPrimitive -> e.content
        is JsonObject -> (e["name"] ?: e["nombre"] ?: e["text"])?.let(::short) ?: e.entries.filter { it.key !in quiet }.joinToString(" ") { short(it.value) }
        is JsonArray -> e.joinToString(", ") { short(it) }
    }
}
