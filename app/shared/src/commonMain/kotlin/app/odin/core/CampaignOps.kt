package app.odin.core

/**
 * Cambios sobre una campaña. Son funciones puras: reciben la campaña y devuelven una nueva,
 * así el guardado y el deshacer son triviales.
 */
object CampaignOps {
    /**
     * Copia de una ficha con id nuevo y "(copia)" en el nombre. Conserva dónde cuelga, su hoja e inventario;
     * las relaciones no se copian (serían de otra persona). Devuelve la campaña y el id de la copia.
     */
    fun duplicate(c: Campaign, id: String, now: Long): Pair<Campaign, String>? {
        val e = c.entries.firstOrNull { it.id == id } ?: return null
        val copy = e.copy(id = newId("e"), name = "${e.name} (copia)", relationOrder = emptyList(), archived = false)
        return upsertEntry(c, copy, now) to copy.id
    }

    /** La última sesión en la que aparece la ficha (por número), o null. */
    fun lastSession(c: Campaign, id: String): SessionLog? = c.sessions.filter { id in it.entryIds }.maxByOrNull { it.number }

    fun upsertEntry(c: Campaign, entry: Entry, now: Long): Campaign {
        val stamped = PartyRest.settled(entry.copy(updatedAt = now))
        val exists = c.entries.any { it.id == entry.id }
        val entries = if (exists) c.entries.map { if (it.id == entry.id) stamped else it } else c.entries + stamped
        return c.copy(entries = entries, updatedAt = now)
    }

    /** Borra la ficha y todo lo que apunta a ella: relaciones, nodo del tablero y enlaces. */
    fun deleteEntry(c: Campaign, id: String, now: Long): Campaign {
        val gone = c.relations.filter { it.sourceId == id || it.targetId == id }.mapTo(HashSet()) { it.id }
        return deleteEntryKeepingRankings(c, id, now).let { x ->
            x.copy(entries = x.entries.map { e -> if (e.relationOrder.any { it in gone }) e.copy(relationOrder = e.relationOrder.filterNot { it in gone }) else e })
        }
    }

    private fun deleteEntryKeepingRankings(c: Campaign, id: String, now: Long): Campaign = app.odin.core.world.Threats.without(c, id).copy(
        entries = c.entries.filter { it.id != id }.map { e ->
            e.copy(
                parentId = e.parentId.takeIf { it != id },
                factionId = e.factionId.takeIf { it != id },
                placeId = e.placeId.takeIf { it != id },
                familyId = e.familyId.takeIf { it != id },
                // Si se borra la ficha de un objeto, los renglones se quedan con su nombre, sin enlace.
                inventory = if (e.inventory.items.none { it.itemEntryId == id }) e.inventory
                else e.inventory.copy(items = e.inventory.items.map { if (it.itemEntryId == id) it.copy(itemEntryId = null) else it }),
                player = e.player?.let { p -> if (id in p.companionIds) p.copy(companionIds = p.companionIds - id) else p },
            )
        },
        relations = c.relations.filter { it.sourceId != id && it.targetId != id },
        board = c.board.filter { it.entryId != id },
        manualBoard = c.manualBoard.filter { it.entryId != id },
        calendarEvents = c.calendarEvents.map { ev -> ev.copy(entryIds = ev.entryIds - id) },
        sessions = c.sessions.map { s -> s.copy(entryIds = s.entryIds - id) },
        library = c.library.map { l -> l.copy(entryIds = l.entryIds - id) },
        combats = app.odin.core.combat.CombatOps.keepStatsOf(c, id),
        timelines = c.timelines.map { t ->
            t.copy(eras = t.eras.map { era -> era.copy(items = era.items.map { if (it.entryId == id) it.copy(entryId = null) else it }) })
        },
        updatedAt = now,
    )

    /** Relaciones de una ficha cuyas dos puntas existen (las que apuntan a fichas faltantes se saltan). */
    fun relationsOf(c: Campaign, entryId: String): List<Relation> {
        val ids = c.entries.mapTo(HashSet()) { it.id }
        return c.relations.filter { (it.sourceId == entryId || it.targetId == entryId) && it.sourceId in ids && it.targetId in ids }
    }

    fun setBoardNode(c: Campaign, node: BoardNode): Campaign {
        val rest = c.board.filter { it.entryId != node.entryId }
        return c.copy(board = rest + node)
    }

    fun setManualBoardNode(c: Campaign, node: BoardNode): Campaign {
        val rest = c.manualBoard.filter { it.entryId != node.entryId }
        return c.copy(manualBoard = rest + node)
    }

    fun removeManualBoardNode(c: Campaign, entryId: String): Campaign =
        c.copy(manualBoard = c.manualBoard.filter { it.entryId != entryId })

    fun upsertEvent(c: Campaign, e: CalendarEvent, now: Long): Campaign {
        val list = if (c.calendarEvents.any { it.id == e.id }) c.calendarEvents.map { if (it.id == e.id) e else it } else c.calendarEvents + e
        return c.copy(calendarEvents = list, updatedAt = now)
    }

    fun upsertSession(c: Campaign, s: SessionLog, now: Long): Campaign {
        val list = if (c.sessions.any { it.id == s.id }) c.sessions.map { if (it.id == s.id) s else it } else c.sessions + s
        return c.copy(sessions = list.sortedBy { it.number }, updatedAt = now)
    }

    fun upsertLibrary(c: Campaign, l: LibraryItem, now: Long): Campaign {
        val list = if (c.library.any { it.id == l.id }) c.library.map { if (it.id == l.id) l else it } else c.library + l
        return c.copy(library = list, updatedAt = now)
    }

    fun upsertTimeline(c: Campaign, t: Timeline, now: Long): Campaign {
        val list = if (c.timelines.any { it.id == t.id }) c.timelines.map { if (it.id == t.id) t else it } else c.timelines + t
        return c.copy(timelines = list, updatedAt = now)
    }

    /** Fichas que mencionan a [entryId] con @Nombre en su texto. */
    fun backlinks(c: Campaign, entryId: String): List<Entry> {
        val target = c.entries.firstOrNull { it.id == entryId } ?: return emptyList()
        return c.entries.filter { it.id != entryId && Mentions.find(it.body + " " + it.summary, c.entries).any { m -> m.id == target.id } }
    }
}

/** Menciones con @: "@Lord Varn" o "@[Lord Varn]" enlazan a la ficha con ese nombre. */
object Mentions {
    private val bracket = Regex("@\\[([^\\]]{1,80})](?:\\(([^)\\s]{1,60})\\))?")

    /**
     * Lo que se escribió después de la última `@` hasta el cursor, si se está escribiendo una mención (para el
     * autocompletado). Null si no hay `@`, si va pegada a una letra (un correo) o si la mención ya se cerró.
     */
    fun activeQuery(text: String, cursor: Int): String? {
        val end = cursor.coerceIn(0, text.length)
        val at = text.lastIndexOf('@', end - 1)
        if (at < 0 || (at > 0 && text[at - 1].isLetterOrDigit())) return null
        val typed = text.substring(at + 1, end)
        if ('\n' in typed || ']' in typed || typed.length > 80) return null
        return typed.removePrefix("[")
    }

    /** Cambia la mención a medio escribir por `@[name] ` y devuelve el texto nuevo y dónde queda el cursor. */
    fun complete(text: String, cursor: Int, name: String, id: String? = null): Pair<String, Int> {
        val end = cursor.coerceIn(0, text.length)
        val at = text.lastIndexOf('@', end - 1)
        if (at < 0) return text to cursor
        val inserted = if (id == null) "@[$name]" else link(name, id)
        val rest = text.substring(end)
        val glue = if (rest.startsWith(" ")) "" else " "
        return text.substring(0, at) + inserted + glue + rest to at + inserted.length + 1
    }

    fun link(name: String, id: String): String = "@[$name]($id)"

    /** Menciones del texto, en orden: `@[Nombre](id)`, `@[Nombre]` (por nombre) y `@Nombre` (nombre más largo). */
    fun resolve(text: String, c: Campaign): List<MentionRef> {
        if ('@' !in text) return emptyList()
        val out = mutableListOf<MentionRef>()
        bracket.findAll(text).forEach { m ->
            val name = m.groupValues[1].trim()
            val id = m.groupValues[2].ifEmpty { null }
                ?: c.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }?.id
                ?: c.pages.firstOrNull { it.title.equals(name, ignoreCase = true) }?.id
            out += MentionRef(m.range.first, m.range.last + 1, id, name)
        }
        val byLength = c.entries.filter { it.name.isNotBlank() }.sortedByDescending { it.name.length }
        var i = text.indexOf('@')
        while (i >= 0) {
            if (!text.startsWith("[", i + 1) && (i == 0 || !text[i - 1].isLetterOrDigit())) {
                byLength.firstOrNull { text.startsWith(it.name, i + 1, ignoreCase = true) && !text.continuesWord(i + 1 + it.name.length) }?.let {
                    out += MentionRef(i, i + 1 + it.name.length, it.id, it.name)
                }
            }
            i = text.indexOf('@', i + 1)
        }
        return out.sortedBy { it.start }
    }

    /** Texto para mostrar: `@[Viejo](id)` pasa a `@NombreActual` (ficha o página); sin destino queda `@Viejo`. */
    fun display(text: String, c: Campaign): String = bracket.replace(text) { m ->
        val id = m.groupValues[2].ifEmpty { null }
        val current = id?.let { i -> c.entries.firstOrNull { it.id == i }?.name ?: c.pages.firstOrNull { it.id == i }?.title }
        "@" + (current ?: m.groupValues[1].trim())
    }

    /** Fichas para la lista del autocompletado: primero las que empiezan con [query], luego las que la contienen. */
    fun suggest(entries: List<Entry>, query: String, limit: Int = 8): List<Entry> {
        val q = query.trim().lowercase()
        return entries.filter { q in it.name.lowercase() }
            .sortedWith(compareBy({ !it.name.lowercase().startsWith(q) }, { it.name.lowercase() }))
            .take(limit)
    }

    fun find(text: String, entries: List<Entry>): List<Entry> {
        if ('@' !in text) return emptyList()
        val found = linkedSetOf<Entry>()
        bracket.findAll(text).forEach { m ->
            val id = m.groupValues[2].ifEmpty { null }
            (entries.firstOrNull { it.id == id } ?: entries.firstOrNull { id == null && it.name.equals(m.groupValues[1].trim(), ignoreCase = true) })?.let(found::add)
        }
        // Sin corchetes gana el nombre más largo que coincida justo después de la @.
        var i = text.indexOf('@')
        val byLength = entries.sortedByDescending { it.name.length }
        while (i >= 0) {
            val rest = text.substring(i + 1)
            byLength.firstOrNull { e -> e.name.isNotBlank() && rest.startsWith(e.name, ignoreCase = true) && !rest.continuesWord(e.name.length) }?.let(found::add)
            i = text.indexOf('@', i + 1)
        }
        return found.toList()
    }

    /** Nombres sin ficha mencionados como @[Nombre], para ofrecer crearlos. */
    fun missing(text: String, entries: List<Entry>, extraIds: Set<String> = emptySet()): List<String> = bracket.findAll(text)
        .filter { m ->
            val id = m.groupValues[2]
            if (id.isNotEmpty()) id !in extraIds && entries.none { it.id == id }
            else entries.none { it.name.equals(m.groupValues[1].trim(), ignoreCase = true) }
        }
        .map { it.groupValues[1].trim() }
        .distinct()
        .toList()
}

private fun String.continuesWord(at: Int) = at < length && this[at].isLetterOrDigit()

data class MentionRef(val start: Int, val end: Int, val id: String?, val name: String)

enum class FoundKind(val label: String) { PAGE("Libreta"), SESSION("Sesión"), LIBRARY("Biblioteca") }

/** Algo que no es ficha y coincide con la búsqueda. [snippet] va vacío si coincide el título. */
data class FoundElsewhere(val kind: FoundKind, val id: String, val title: String, val snippet: String = "")

/** Búsqueda global por nombre, apodos, etiquetas y texto. Los resultados por nombre van primero. */
object Search {
    fun run(c: Campaign, query: String, limit: Int = 30): List<Entry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return c.entries.sortedByDescending { it.updatedAt }.take(limit)
        fun score(e: Entry): Int = when {
            e.name.lowercase() == q -> 0
            e.name.lowercase().startsWith(q) -> 1
            q in e.name.lowercase() -> 2
            q in e.nicknames.lowercase() || e.tags.any { q in it.lowercase() } -> 3
            q in e.summary.lowercase() || q in e.body.lowercase() -> 4
            e.npc?.fields?.values?.any { q in it.lowercase() } == true -> 5
            else -> 99
        }
        return c.entries.map { it to score(it) }.filter { it.second < 99 }.sortedBy { it.second }.map { it.first }.take(limit)
    }

    /** Dónde más está [query]: páginas de la Libreta, sesiones y recursos de la Biblioteca. Hasta [each] de cada uno, primero los que lo traen en el nombre. */
    fun elsewhere(c: Campaign, query: String, each: Int = 10): List<FoundElsewhere> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        fun <T> pick(items: List<T>, kind: FoundKind, id: (T) -> String, title: (T) -> String, texts: (T) -> List<String>) = items.mapNotNull { item ->
            if (title(item).contains(q, ignoreCase = true)) FoundElsewhere(kind, id(item), title(item))
            else texts(item).firstOrNull { it.contains(q, ignoreCase = true) }?.let { FoundElsewhere(kind, id(item), title(item), around(it, q)) }
        }.sortedBy { it.snippet.isNotEmpty() }.take(each)
        return pick(c.pages, FoundKind.PAGE, { it.id }, { it.title }, { listOf(it.body) }) +
            pick(c.sessions.sortedByDescending { it.number }, FoundKind.SESSION, { it.id }, { "Sesión ${it.number}" }, { s -> listOf(s.summary, s.openThreads, s.closedThreads, s.realDate, s.worldDate) + s.quickNotes.map { it.text } }) +
            pick(c.library, FoundKind.LIBRARY, { it.id }, { it.title }, { l -> listOf(l.note, l.location) + l.tags })
    }

    /** El pedazo de [text] donde está [q], en un renglón y con las menciones como se leen. */
    private fun around(text: String, q: String): String {
        val plain = text.replace(Regex("@\\[([^\\]]+)]\\([^)]*\\)"), "$1").replace(Regex("\\s+"), " ").trim()
        val at = plain.indexOf(q, ignoreCase = true).coerceAtLeast(0)
        val from = (at - 30).coerceAtLeast(0)
        val to = (at + 70).coerceAtMost(plain.length)
        return (if (from > 0) "…" else "") + plain.substring(from, to).trim() + if (to < plain.length) "…" else ""
    }
}
