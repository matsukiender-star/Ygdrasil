package app.odin.core.api

import app.odin.core.Campaign
import app.odin.core.CampaignOps
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.Mentions
import app.odin.core.Relation
import app.odin.core.RelationOps
import app.odin.core.Search
import app.odin.core.newId
import app.odin.core.notebook.Blocks
import app.odin.core.notebook.Page
import app.odin.core.notebook.PageMode

data class Change(val kind: String /* "entry"|"page"|"session"|"relation"|"library" */, val id: String, val op: String /* "create"|"update"|"delete" */)

sealed interface ApiResult {
    data class Ok(val campaign: Campaign, val changes: List<Change>) : ApiResult
    data class Fail(val message: String) : ApiResult
}

data class SearchHit(val kind: String, val id: String, val title: String, val snippet: String)

/** Operaciones de dominio: pantallas, agente y MCP piden aquí los cambios en vez de tocar [Campaign] directo. */
object CampaignApi {
    private fun ok(c: Campaign, vararg ch: Change) = ApiResult.Ok(c, ch.toList())
    private fun fail(m: String) = ApiResult.Fail(m)
    private fun newKey(prefix: String) = "$prefix-" + newId("").drop(1)
    private val noEntry = fail("No existe esa ficha.")
    private val noPage = fail("No existe esa página.")

    // ---- Fichas y relaciones (envuelven CampaignOps / RelationOps)

    fun upsertEntry(c: Campaign, e: Entry, now: Long): ApiResult {
        if (e.name.isBlank()) return fail("La ficha necesita un nombre.")
        val exists = c.entries.any { it.id == e.id }
        return ok(CampaignOps.upsertEntry(c, e, now), Change("entry", e.id, if (exists) "update" else "create"))
    }

    fun deleteEntry(c: Campaign, id: String, now: Long): ApiResult {
        if (c.entries.none { it.id == id }) return noEntry
        return ok(CampaignOps.deleteEntry(c, id, now), Change("entry", id, "delete"))
    }

    fun duplicateEntry(c: Campaign, id: String, now: Long): ApiResult {
        val (nc, newId) = CampaignOps.duplicate(c, id, now) ?: return noEntry
        return ok(nc, Change("entry", newId, "create"))
    }

    fun upsertRelation(c: Campaign, r: Relation, now: Long): ApiResult {
        val exists = c.relations.any { it.id == r.id }
        val (nc, id) = try {
            RelationOps.save(c, r.sourceId, r.targetId, r.kind, r.label, r.level, r.mutual, r.note, r.secret, now, editId = r.id)
        } catch (e: IllegalArgumentException) {
            return fail(if (r.sourceId == r.targetId) "Una relación necesita dos fichas distintas." else "La relación apunta a una ficha que no existe.")
        }
        return ok(nc, Change("relation", id, if (exists) "update" else "create"))
    }

    fun deleteRelation(c: Campaign, id: String, now: Long): ApiResult {
        if (c.relations.none { it.id == id }) return fail("No existe esa relación.")
        return ok(RelationOps.delete(c, id, now), Change("relation", id, "delete"))
    }

    // ---- Páginas

    private fun pathOf(folder: String, title: String) = folder.trim().trim('/').let { if (it.isEmpty()) "$title.md" else "$it/$title.md" }
    private fun folderOf(path: String) = path.substringBeforeLast('/', "")
    private fun withPage(c: Campaign, p: Page, now: Long) = c.copy(pages = c.pages.map { if (it.id == p.id) p else it }, updatedAt = now)

    fun createPage(c: Campaign, title: String, folder: String, mode: PageMode, body: String, now: Long): ApiResult {
        val t = title.trim()
        if (t.isEmpty()) return fail("La página necesita un título.")
        val p = Page(newKey("pg"), pathOf(folder, t), t, mode, body = Blocks.ensureIds(body) { newKey("b") })
        return ok(c.copy(pages = c.pages + p, updatedAt = now), Change("page", p.id, "create"))
    }

    fun updatePage(c: Campaign, p: Page, now: Long): ApiResult {
        if (c.pages.none { it.id == p.id }) return noPage
        if (p.title.isBlank()) return fail("La página necesita un título.")
        return ok(withPage(c, p.copy(body = Blocks.ensureIds(p.body) { newKey("b") }), now), Change("page", p.id, "update"))
    }

    fun renamePage(c: Campaign, id: String, title: String, now: Long): ApiResult {
        val p = c.pages.firstOrNull { it.id == id } ?: return noPage
        val t = title.trim()
        if (t.isEmpty()) return fail("La página necesita un título.")
        return ok(withPage(c, p.copy(title = t, path = pathOf(folderOf(p.path), t)), now), Change("page", id, "update"))
    }

    fun movePage(c: Campaign, id: String, folder: String, now: Long): ApiResult {
        val p = c.pages.firstOrNull { it.id == id } ?: return noPage
        return ok(withPage(c, p.copy(path = pathOf(folder, p.path.substringAfterLast('/').removeSuffix(".md"))), now), Change("page", id, "update"))
    }

    /**
     * Pone la página [id] en [folder] (con [path] ya único) y acomoda esa carpeta en el orden de [orderedIds].
     * Solo cambian las páginas cuyo lugar o carpeta cambió.
     */
    fun placePage(c: Campaign, id: String, path: String, orderedIds: List<String>, now: Long): ApiResult {
        if (c.pages.none { it.id == id }) return noPage
        val changes = mutableListOf<Change>()
        val pages = c.pages.map { p ->
            val i = orderedIds.indexOf(p.id)
            val np = when {
                p.id == id -> p.copy(path = path, title = path.substringAfterLast('/').removeSuffix(".md"), order = i)
                i >= 0 -> p.copy(order = i)
                else -> p
            }
            if (np != p) changes += Change("page", p.id, "update")
            np
        }
        if (changes.isEmpty()) return ok(c)
        return ApiResult.Ok(c.copy(pages = pages, updatedAt = now), changes)
    }

    fun deletePage(c: Campaign, id: String, now: Long): ApiResult {
        if (c.pages.none { it.id == id }) return noPage
        val nc = c.copy(
            pages = c.pages.filter { it.id != id },
            sessions = c.sessions.map { if (id in it.pageIds) it.copy(pageIds = it.pageIds - id) else it },
            updatedAt = now,
        )
        return ok(nc, Change("page", id, "delete"))
    }

    /** Corta [range] del cuerpo de la página a una ficha nueva y deja `@[Nombre](id)` en su lugar. */
    fun cutToEntry(c: Campaign, pageId: String, range: IntRange, category: Category, name: String, now: Long): ApiResult {
        val p = c.pages.firstOrNull { it.id == pageId } ?: return noPage
        val n = name.trim()
        if (n.isEmpty()) return fail("La ficha necesita un nombre.")
        if (range.isEmpty() || range.first < 0 || range.last >= p.body.length) return fail("El texto elegido ya no está en la página.")
        val e = Entry(newId("e"), category, n, body = p.body.substring(range).trim(), updatedAt = now)
        val body = p.body.replaceRange(range, Mentions.link(n, e.id))
        return ok(
            withPage(CampaignOps.upsertEntry(c, e, now), p.copy(body = body), now),
            Change("entry", e.id, "create"), Change("page", pageId, "update"),
        )
    }

    /** Cambia los nombres de fichas escritos a secas por `@[Nombre](id)`, sin tocar lo que ya es mención. [names] null = todas. */
    fun linkNames(c: Campaign, pageId: String, names: List<String>?, now: Long): ApiResult {
        val p = c.pages.firstOrNull { it.id == pageId } ?: return noPage
        val wanted = c.entries.filter { it.name.isNotBlank() && (names == null || names.any { n -> n.equals(it.name, true) }) }
            .sortedByDescending { it.name.length }
        var body = p.body
        for (e in wanted) {
            val spans = Mentions.resolve(body, c.copy(pages = emptyList())).map { it.start until it.end }
            body = Regex(Regex.escape(e.name), RegexOption.IGNORE_CASE).replace(body) { m ->
                val before = body.getOrNull(m.range.first - 1)
                val after = body.getOrNull(m.range.last + 1)
                val skip = before?.isLetterOrDigit() == true || before == '@' || before == '[' || after?.isLetterOrDigit() == true ||
                    spans.any { m.range.first in it }
                if (skip) m.value else Mentions.link(e.name, e.id)
            }
        }
        if (body == p.body) return ApiResult.Ok(c, emptyList())
        return ok(withPage(c, p.copy(body = body), now), Change("page", pageId, "update"))
    }

    /** "Pasar a la Libreta": una página con el texto de la nota; la ficha queda con el enlace. */
    fun noteToPage(c: Campaign, entryId: String, now: Long): ApiResult {
        val e = c.entries.firstOrNull { it.id == entryId } ?: return noEntry
        val created = createPage(c, e.name, "", PageMode.FREE, e.body, now)
        if (created !is ApiResult.Ok) return created
        val page = created.campaign.pages.last()
        val nc = CampaignOps.upsertEntry(created.campaign, e.copy(body = Mentions.link(page.title, page.id)), now)
        return ApiResult.Ok(nc, created.changes + Change("entry", entryId, "update"))
    }

    // ---- Lectura

    fun view(c: Campaign, audience: Audience): Campaign = if (audience == Audience.DM) c else AudienceFilter.mesa(c)

    fun search(c: Campaign, query: String, audience: Audience, limit: Int = 30): List<SearchHit> {
        val v = view(c, audience)
        val q = query.trim().lowercase()
        val entries = Search.run(v, query, limit).map { SearchHit("entry", it.id, it.name, it.summary.ifBlank { it.body }.take(120)) }
        if (q.isEmpty()) return entries
        val pages = v.pages.filter { q in it.title.lowercase() || q in it.body.lowercase() }
            .sortedBy { if (q in it.title.lowercase()) 0 else 1 }
            .map { SearchHit("page", it.id, it.title, snippet(it.body, q)) }
        return (entries + pages).take(limit)
    }

    private fun snippet(body: String, q: String): String {
        val i = body.lowercase().indexOf(q).coerceAtLeast(0)
        return body.substring((i - 30).coerceAtLeast(0), (i + 90).coerceAtMost(body.length)).replace('\n', ' ')
    }
}
