package app.odin.core.notebook

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.SessionLog
import app.odin.core.api.ApiResult
import app.odin.core.api.CampaignApi
import app.odin.core.api.Change
import app.odin.core.newId

data class PendingItem(val blockId: String?, val noteId: String?, val pageId: String?, val label: String)

sealed interface NoteAction {
    data class NewEntry(val category: Category, val name: String) : NoteAction
    data class AppendTo(val entryId: String) : NoteAction
    data object ToDiary : NoteAction
    data object Discard : NoteAction
}

/** Páginas, estado de bloques, pendientes y notas rápidas de una sesión. */
object SessionFlow {
    private val noSession = ApiResult.Fail("No existe esa sesión.")
    private val pendingKinds = setOf(CalloutKind.READ, CalloutKind.SECRET, CalloutKind.ENCOUNTER)

    private fun ok(c: Campaign, vararg ch: Change) = ApiResult.Ok(c, ch.toList())
    private fun sessionChange(id: String) = Change("session", id, "update")
    private fun withSession(c: Campaign, s: SessionLog, now: Long) =
        c.copy(sessions = c.sessions.map { if (it.id == s.id) s else it }, updatedAt = now)

    fun markPage(c: Campaign, pageId: String, sessionId: String?, role: SessionRole?, now: Long): ApiResult {
        val p = c.pages.firstOrNull { it.id == pageId } ?: return ApiResult.Fail("No existe esa página.")
        if (sessionId != null && c.sessions.none { it.id == sessionId }) return noSession
        val touched = mutableListOf<String>()
        val sessions = c.sessions.map {
            when {
                it.id == sessionId && pageId !in it.pageIds -> { touched += it.id; it.copy(pageIds = it.pageIds + pageId) }
                it.id != sessionId && pageId in it.pageIds -> { touched += it.id; it.copy(pageIds = it.pageIds - pageId) }
                else -> it
            }
        }
        val np = if (sessionId == null) p.copy(sessionId = null, sessionRole = null) else p.copy(sessionId = sessionId, sessionRole = role ?: SessionRole.SESSION)
        val nc = c.copy(sessions = sessions, pages = c.pages.map { if (it.id == pageId) np else it }, updatedAt = now)
        return ApiResult.Ok(nc, listOf(Change("page", pageId, "update")) + touched.map(::sessionChange))
    }

    fun attach(c: Campaign, sessionId: String, a: Attachment, now: Long): ApiResult {
        val s = c.sessions.firstOrNull { it.id == sessionId } ?: return noSession
        if (s.attachments.any { it.kind == a.kind && it.refId == a.refId }) return ok(c)
        return ok(withSession(c, s.copy(attachments = s.attachments + a), now), sessionChange(sessionId))
    }

    fun detach(c: Campaign, sessionId: String, a: Attachment, now: Long): ApiResult {
        val s = c.sessions.firstOrNull { it.id == sessionId } ?: return noSession
        if (s.attachments.none { it.kind == a.kind && it.refId == a.refId }) return ok(c)
        return ok(withSession(c, s.copy(attachments = s.attachments.filterNot { it.kind == a.kind && it.refId == a.refId }), now), sessionChange(sessionId))
    }

    fun mark(c: Campaign, sessionId: String, blockId: String, m: BlockMark?, now: Long): ApiResult {
        val s = c.sessions.firstOrNull { it.id == sessionId } ?: return noSession
        val st = if (m == null) s.blockState - blockId else s.blockState + (blockId to m)
        return ok(withSession(c, s.copy(blockState = st), now), sessionChange(sessionId))
    }

    private fun callouts(p: Page) = Blocks.parse(p.body).filterIsInstance<Block.Callout>().filter { it.id != null }

    fun pending(c: Campaign, sessionId: String): List<PendingItem> {
        val s = c.sessions.firstOrNull { it.id == sessionId } ?: return emptyList()
        val out = mutableListOf<PendingItem>()
        val seen = mutableSetOf<String>()
        fun add(p: Page, b: Block.Callout) {
            if (b.kind in pendingKinds && b.id !in s.blockState && seen.add(b.id!!)) out += PendingItem(b.id, null, p.id, b.title.trim().ifEmpty { b.tag })
        }
        c.pages.filter { it.sessionId == sessionId || it.id in s.pageIds }.forEach { p -> callouts(p).forEach { add(p, it) } }
        for (id in s.carriedFrom) c.pages.forEach { p -> callouts(p).firstOrNull { it.id == id }?.let { add(p, it) } }
        s.quickNotes.filter { !it.processed }.forEach { out += PendingItem(null, it.id, null, it.text) }
        return out
    }

    fun prepareNext(c: Campaign, fromSessionId: String, templateId: String?, now: Long, templateText: String? = null): ApiResult {
        val from = c.sessions.firstOrNull { it.id == fromSessionId } ?: return noSession
        val n = SessionLog(newId("s"), from.number + 1, carriedFrom = pending(c, fromSessionId).mapNotNull { it.blockId })
        var nc = c.copy(sessions = c.sessions + n, updatedAt = now)
        val changes = mutableListOf(Change("session", n.id, "create"))
        if (templateId != null) {
            val created = CampaignApi.createPage(nc, "Sesión ${n.number}", "", PageMode.BLOCKS, templateText ?: "# Sesión ${n.number}", now)
            if (created !is ApiResult.Ok) return created
            val page = created.campaign.pages.last()
            val marked = markPage(created.campaign, page.id, n.id, SessionRole.SESSION, now)
            if (marked !is ApiResult.Ok) return marked
            nc = marked.campaign.copy(pages = marked.campaign.pages.map { if (it.id == page.id) it.copy(template = templateId) else it })
            changes += created.changes
        }
        return ApiResult.Ok(nc, changes)
    }

    private fun hhmm(ms: Long): String {
        val m = (ms / 60_000 % 1440).toInt()
        return "%02d:%02d".format(m / 60, m % 60)
    }

    fun addQuickNote(c: Campaign, sessionId: String?, text: String, now: Long): ApiResult {
        if (text.isBlank()) return ApiResult.Fail("La nota está vacía.")
        if (sessionId != null) {
            val s = c.sessions.firstOrNull { it.id == sessionId } ?: return noSession
            return ok(withSession(c, s.copy(quickNotes = s.quickNotes + QuickNote(newId("qn"), now, text.trim())), now), sessionChange(sessionId))
        }
        val line = "- [${hhmm(now)}] ${text.trim()}"
        val tray = c.pages.firstOrNull { it.title == "Bandeja" }
            ?: return CampaignApi.createPage(c, "Bandeja", "", PageMode.FREE, line, now)
        return CampaignApi.updatePage(c, tray.copy(body = tray.body.trimEnd() + "\n" + line), now)
    }

    fun processNote(c: Campaign, sessionId: String, noteId: String, action: NoteAction, now: Long): ApiResult {
        val s = c.sessions.firstOrNull { it.id == sessionId } ?: return noSession
        val note = s.quickNotes.firstOrNull { it.id == noteId } ?: return ApiResult.Fail("No existe esa nota.")
        var cur = c
        val changes = mutableListOf<Change>()
        var summary = s.summary
        when (action) {
            is NoteAction.NewEntry -> {
                val e = Entry(newId("e"), action.category, action.name, summary = note.text)
                val r = CampaignApi.upsertEntry(cur, e, now) as? ApiResult.Ok ?: return CampaignApi.upsertEntry(cur, e, now)
                cur = r.campaign; changes += r.changes
            }
            is NoteAction.AppendTo -> {
                val e = cur.entries.firstOrNull { it.id == action.entryId } ?: return ApiResult.Fail("No existe esa ficha.")
                val r = CampaignApi.upsertEntry(cur, e.copy(body = (e.body.trimEnd() + "\n" + note.text).trim()), now) as? ApiResult.Ok
                    ?: return ApiResult.Fail("No se pudo actualizar la ficha.")
                cur = r.campaign; changes += r.changes
            }
            NoteAction.ToDiary -> summary = (summary.trimEnd() + "\n" + note.text).trim()
            NoteAction.Discard -> {}
        }
        val ns = s.copy(summary = summary, quickNotes = s.quickNotes.map { if (it.id == noteId) it.copy(processed = true) else it })
        return ApiResult.Ok(withSession(cur, ns, now), changes + sessionChange(sessionId))
    }

    fun close(c: Campaign, sessionId: String, now: Long): ApiResult {
        val s = c.sessions.firstOrNull { it.id == sessionId } ?: return noSession
        val live = c.pages.filter { it.sessionId == sessionId || it.id in s.pageIds }.flatMap { p -> callouts(p).mapNotNull { it.id } }.toSet()
        val ns = s.copy(status = SessionStatus.PLAYED, blockState = s.blockState.filterKeys { it in live })
        return ok(withSession(c, ns, now), sessionChange(sessionId))
    }
}
