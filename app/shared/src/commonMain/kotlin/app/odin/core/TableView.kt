package app.odin.core

import app.odin.core.api.withoutDmTools

/**
 * Vista para la mesa (etapa 7): la campaña como la pueden ver los jugadores en la pantalla proyectada.
 * Las fichas secretas quedan como "???" sin resumen, notas ni retrato; las relaciones secretas y los campos de NPC
 * marcados con candado desaparecen. Solo se usa para mostrar: nunca se guarda.
 */
object TableView {
    const val UNKNOWN = "???"

    fun mask(c: Campaign): Campaign {
        val hidden = c.entries.filter { it.isPrivate }.mapTo(HashSet()) { it.id }
        return c.copy(
            entries = c.entries.map { e ->
                if (e.isPrivate) {
                    Entry(e.id, e.category, UNKNOWN, isPrivate = true, parentId = e.parentId, placeId = e.placeId, factionId = e.factionId.takeIf { it !in hidden }, familyId = e.familyId)
                } else {
                    e.copy(npc = e.npc?.let { p -> p.copy(fields = p.fields.filterKeys { it !in p.privateFields }) })
                }
            },
            relations = c.relations.filter { !it.secret },
            calendarEvents = c.calendarEvents.filter { !it.secret },
            // Lo de la Libreta y las sesiones sale del filtro único de la API.
            pages = app.odin.core.api.AudienceFilter.mesa(c).pages,
            sessions = c.sessions.map { it.copy(quickNotes = emptyList()) },
            notePad = emptyList(),
            combats = emptyList(),
            privateNotes = "",
        ).withoutDmTools()
    }
}
