package app.odin.core

/** Campo de referencia en una [Entry] que apunta a otro id de ficha. */
enum class RefField(val label: String) {
    PARENT("Padre"),
    PLACE("Lugar"),
    FACTION("Facción"),
    FAMILY("Familia"),
}

/** Mención `@[Nombre]` en una ficha cuya ficha destino no existe. */
data class BrokenMention(
    val entryId: String,
    val entryName: String,
    val missingName: String,
)

/** Referencia por id (`parentId`, `placeId`, `factionId` o `familyId`) que apunta a un id inexistente. */
data class BrokenRef(
    val entryId: String,
    val entryName: String,
    val field: RefField,
    val missingId: String,
)

/** Reporte de salud de una campaña. */
data class HealthReport(
    val orphans: List<Entry>,
    val brokenMentions: List<BrokenMention>,
    val brokenRefs: List<BrokenRef>,
) {
    val totalIssues: Int get() = orphans.size + brokenMentions.size + brokenRefs.size
    val isHealthy: Boolean get() = totalIssues == 0
}

/**
 * Revisa la salud de una campaña ignorando las fichas archivadas:
 * - Fichas huérfanas: sin `parentId`, `placeId`, `factionId`, sin relaciones válidas y sin nodo en el tablero.
 * - Menciones `@[Nombre]` sin ficha destino (reusa [Mentions.missing]).
 * - Referencias (`parentId`, `placeId`, `factionId`, `familyId`) a ids que ya no existen.
 */
fun campaignHealth(c: Campaign): HealthReport {
    val allIds = c.entries.mapTo(HashSet()) { it.id }
    val relatedIds = HashSet<String>()
    for (r in c.relations) {
        if (r.sourceId in allIds && r.targetId in allIds) {
            relatedIds += r.sourceId
            relatedIds += r.targetId
        }
    }
    val boardIds = HashSet<String>(c.board.size + c.manualBoard.size)
    for (n in c.board) boardIds += n.entryId
    for (n in c.manualBoard) boardIds += n.entryId

    val pageIds = c.pages.mapTo(HashSet()) { it.id }
    val active = c.entries.filterNot { it.archived }
    val orphans = mutableListOf<Entry>()
    val brokenMentions = mutableListOf<BrokenMention>()
    val brokenRefs = mutableListOf<BrokenRef>()

    for (e in active) {
        if (e.parentId == null && e.placeId == null && e.factionId == null &&
            e.id !in relatedIds && e.id !in boardIds
        ) {
            orphans += e
        }

        val text = buildString {
            if (e.summary.isNotEmpty()) append(e.summary).append('\n')
            append(e.body)
        }
        for (missing in Mentions.missing(text, c.entries, pageIds)) {
            brokenMentions += BrokenMention(entryId = e.id, entryName = e.name, missingName = missing)
        }

        checkRef(e, RefField.PARENT, e.parentId, allIds, brokenRefs)
        checkRef(e, RefField.PLACE, e.placeId, allIds, brokenRefs)
        checkRef(e, RefField.FACTION, e.factionId, allIds, brokenRefs)
        checkRef(e, RefField.FAMILY, e.familyId, allIds, brokenRefs)
    }

    return HealthReport(
        orphans = orphans,
        brokenMentions = brokenMentions,
        brokenRefs = brokenRefs,
    )
}

private fun checkRef(
    entry: Entry,
    field: RefField,
    targetId: String?,
    allIds: Set<String>,
    out: MutableList<BrokenRef>,
) {
    if (targetId != null && targetId !in allIds) {
        out += BrokenRef(
            entryId = entry.id,
            entryName = entry.name,
            field = field,
            missingId = targetId,
        )
    }
}

private val BRACKET_ID = Regex("@\\[([^\\]]{1,80})]\\(([^)\\s]{1,60})\\)")

/**
 * Arregla las menciones `@[Nombre](id)` cuyo id ya no existe, si el nombre coincide con una sola ficha.
 * Devuelve la campaña y cuántas menciones cambió. Las que coinciden con 0 o 2 fichas se dejan como están.
 */
fun repairBrokenMentions(c: Campaign): Pair<Campaign, Int> {
    val ids = c.entries.mapTo(HashSet()) { it.id } + c.pages.map { it.id }
    var fixed = 0
    fun fix(text: String) = BRACKET_ID.replace(text) { m ->
        val name = m.groupValues[1].trim()
        if (m.groupValues[2] in ids) return@replace m.value
        val hit = c.entries.filter { it.name.equals(name, ignoreCase = true) }.singleOrNull() ?: return@replace m.value
        fixed++
        Mentions.link(m.groupValues[1], hit.id)
    }
    val entries = c.entries.map { e -> if (e.archived) e else e.copy(summary = fix(e.summary), body = fix(e.body)) }
    return c.copy(entries = entries) to fixed
}
