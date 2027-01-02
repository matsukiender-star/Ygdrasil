package app.odin.core.api

import app.odin.core.Campaign
import app.odin.core.notebook.Block
import app.odin.core.notebook.Blocks
import app.odin.core.notebook.CalloutKind
import app.odin.core.world.Maps

enum class Audience { DM, MESA }

/** Sin las herramientas del DM: sus nombres ya cuentan de más. */
internal fun Campaign.withoutDmTools(): Campaign = copy(
    tables = emptyList(), sounds = emptyList(), buttons = emptyList(), mysteries = emptyList(), infiniteDie = false,
    clocks = clocks.filter { it.public }.map { it.copy(outcome = "") }, timelines = timelines.filter { !it.secret },
    cover = cover?.filter { !it.dmOnly && it.kind != app.odin.core.world.CoverKind.THREADS },
    maps = Maps.public(maps, entries.filter { !it.isPrivate }.mapTo(HashSet()) { it.id }),
)

/** El único filtro de secretos: lo que la mesa no debe ver se quita aquí, no en las pantallas. */
internal object AudienceFilter {
    fun mesa(c: Campaign): Campaign {
        val hidden = c.entries.filter { it.isPrivate }.mapTo(HashSet()) { it.id }
        return c.copy(
            privateNotes = "",
            entries = c.entries.filter { it.id !in hidden }.map { e ->
                e.copy(npc = e.npc?.let { p -> p.copy(fields = p.fields.filterKeys { it !in p.privateFields }) })
            },
            relations = c.relations.filter { !it.secret && it.sourceId !in hidden && it.targetId !in hidden },
            pages = c.pages.filter { !it.private }.map { it.copy(body = stripSecrets(it.body)) },
            calendarEvents = c.calendarEvents.filter { !it.secret },
            sessions = c.sessions.map { it.copy(quickNotes = emptyList()) },
            notePad = emptyList(),
            combats = emptyList(),
        ).withoutDmTools()
    }

    /** Quita los bloques `secreto` completos (y su salto de línea). */
    fun stripSecrets(body: String): String {
        var out = body
        Blocks.parse(body).filterIsInstance<Block.Callout>().filter { it.kind == CalloutKind.SECRET }.asReversed().forEach { b ->
            val end = if (b.end < out.length && out[b.end] == '\n') b.end + 1 else b.end
            out = out.removeRange(b.start, end)
        }
        return out
    }
}
