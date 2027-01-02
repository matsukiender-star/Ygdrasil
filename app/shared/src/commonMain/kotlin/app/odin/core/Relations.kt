package app.odin.core

import kotlinx.serialization.Serializable

/** Tipos de relación: la escalera de cariño (buena y mala) y los que no son de cariño. */
@Serializable
enum class RelationKind(val label: String, val color: Long, val hostile: Boolean, val ladder: Boolean) {
    ACQUAINTANCE("Conocido", 0xFF7FB3D5, false, true),
    FRIEND("Amigo", 0xFF3498DB, false, true),
    ROMANCE("Romance", 0xFFE91E63, false, true),
    DISLIKE("Le cae mal", 0xFFE67E22, true, true),
    ENEMY("Enemigo", 0xFFE74C3C, true, true),
    NEMESIS("Enemigo mortal", 0xFFB03A2E, true, true),
    FAMILY("Familia", 0xFF2ECC71, false, false),
    ALLY("Aliado", 0xFFF39C12, false, false),
    DEBT("Deuda", 0xFFB0703A, false, false),
    OTHER("Otra", 0xFF9B59B6, false, false),
}

/**
 * Una relación al estilo StoryCamp: **mutua** (los dos sienten lo mismo; línea sólida sin flecha) o **de una
 * dirección** (lo que [sourceId] siente por [targetId]; punteada con flecha). Entre dos fichas caben a lo más
 * tres: una mutua y una en cada dirección (ver [RelationOps.save]). [label] es el subtipo opcional y [level],
 * de 1 a 5, la intensidad (los rombos; en el tablero, el grosor del lazo).
 * [kind] no tiene valor por defecto a propósito: una relación vieja sin migrar falla al leerse en vez de quedar vacía.
 */
@Serializable
data class Relation(
    val id: String,
    val sourceId: String,
    val targetId: String,
    val kind: RelationKind,
    val label: String = "",
    val level: Int = 1,
    val mutual: Boolean = false,
    val note: String = "",
    val secret: Boolean = false,
)

/** El subtipo, o el nombre del tipo. */
fun Relation.text(): String = label.trim().ifBlank { kind.label }

/** Subtipos sugeridos por tipo (sirven igual para mutuas y de una dirección). */
val relationSuggestions: Map<RelationKind, List<String>> = mapOf(
    RelationKind.ACQUAINTANCE to listOf("Vecinos", "Clientes", "Se vieron una vez"),
    RelationKind.FRIEND to listOf("Mejores amigos", "Compañeros", "Cómplices", "Mentor", "Admiración"),
    RelationKind.ROMANCE to listOf("Pareja", "Esposos", "Amantes", "Expareja", "Amor no correspondido"),
    RelationKind.DISLIKE to listOf("Desconfianza", "Envidia", "Celos"),
    RelationKind.ENEMY to listOf("Rivales", "Traición", "Odio", "Venganza"),
    RelationKind.NEMESIS to listOf("Némesis", "Juró matarlo"),
    RelationKind.FAMILY to listOf("Padre o madre de", "Hermanos", "Padre e hijo", "Madre e hija", "Tío y sobrino", "Primos", "Familia adoptiva"),
    RelationKind.ALLY to listOf("Socios", "Pacto de sangre", "Lealtad jurada", "Contrato", "Jefe", "Protector"),
    RelationKind.DEBT to listOf("Le debe dinero", "Le debe un favor", "Le debe la vida"),
)

/** Cómo se ve una relación desde una ficha: mutua, mía hacia el otro o del otro hacia mí. */
enum class RelationDirection { MUTUAL, OUTGOING, INCOMING }

data class RankedRelation(val relation: Relation, val other: Entry, val direction: RelationDirection)

object RelationOps {
    /** La relación que ocupa ese lugar entre [fromId] y [toId]: la mutua (en cualquier orden) o la que va de [fromId] a [toId]. */
    fun find(c: Campaign, fromId: String, toId: String, mutual: Boolean): Relation? = c.relations.firstOrNull { r ->
        if (mutual) r.mutual && setOf(r.sourceId, r.targetId) == setOf(fromId, toId)
        else !r.mutual && r.sourceId == fromId && r.targetId == toId
    }

    /**
     * Crea o edita ([editId]) una relación. Si su lugar (la mutua o esa dirección) ya lo ocupa otra, la otra se
     * reemplaza: así nunca hay más de tres entre la misma pareja. Devuelve la campaña y el id de la relación.
     */
    fun save(
        c: Campaign,
        fromId: String,
        toId: String,
        kind: RelationKind,
        label: String,
        level: Int,
        mutual: Boolean,
        note: String,
        secret: Boolean,
        now: Long,
        editId: String? = null,
    ): Pair<Campaign, String> {
        require(fromId != toId) { "Una relación necesita dos fichas distintas" }
        val ids = c.entries.mapTo(HashSet()) { it.id }
        require(fromId in ids && toId in ids) { "La relación apunta a una ficha que no existe" }
        val occupant = find(c, fromId, toId, mutual)
        val id = editId?.takeIf { e -> c.relations.any { it.id == e } } ?: occupant?.id ?: newId("r")
        val base = if (occupant != null && occupant.id != id) delete(c, occupant.id, now) else c
        val r = Relation(id, fromId, toId, kind, label.trim(), level.coerceIn(1, 5), mutual, note, secret)
        val relations = if (base.relations.any { it.id == id }) base.relations.map { if (it.id == id) r else it } else base.relations + r
        return base.copy(relations = relations, updatedAt = now) to id
    }

    fun delete(c: Campaign, relationId: String, now: Long): Campaign = c.copy(
        relations = c.relations.filter { it.id != relationId },
        entries = c.entries.map { e -> if (relationId in e.relationOrder) e.copy(relationOrder = e.relationOrder - relationId) else e },
        updatedAt = now,
    )

    /** Relaciones de [entryId] en su orden de ranking; salta las que apuntan a fichas que no existen. */
    fun ranked(c: Campaign, entryId: String): List<RankedRelation> {
        val byId = c.entries.associateBy { it.id }
        val order = byId[entryId]?.relationOrder.orEmpty()
        val mine = c.relations.filter { it.sourceId == entryId || it.targetId == entryId }
            .sortedBy { r -> order.indexOf(r.id).let { if (it < 0) Int.MAX_VALUE else it } }
        return mine.mapNotNull { r ->
            val isSource = r.sourceId == entryId
            val other = byId[if (isSource) r.targetId else r.sourceId] ?: return@mapNotNull null
            val dir = when {
                r.mutual -> RelationDirection.MUTUAL
                isSource -> RelationDirection.OUTGOING
                else -> RelationDirection.INCOMING
            }
            RankedRelation(r, other, dir)
        }
    }

    /** Mueve [relationId] al lugar [toIndex] del ranking de [entryId] (guarda la lista completa ya ordenada). */
    fun move(c: Campaign, entryId: String, relationId: String, toIndex: Int, now: Long): Campaign {
        val ids = ranked(c, entryId).map { it.relation.id }.toMutableList()
        if (!ids.remove(relationId)) return c
        ids.add(toIndex.coerceIn(0, ids.size), relationId)
        val e = c.entries.firstOrNull { it.id == entryId } ?: return c
        return CampaignOps.upsertEntry(c, e.copy(relationOrder = ids), now)
    }

    /**
     * Junta las que chocan en el mismo lugar (solo pasa al convertir relaciones viejas, donde podía haber varias
     * iguales entre la misma pareja): se queda la primera y las demás pasan a su nota, para no perder nada.
     */
    fun mergeSlots(list: List<Relation>): List<Relation> {
        val out = LinkedHashMap<String, Relation>()
        for (r in list) {
            val key = if (r.mutual) "m:" + listOf(r.sourceId, r.targetId).sorted() else "d:${r.sourceId}>${r.targetId}"
            val first = out[key]
            out[key] = if (first == null) r else first.copy(secret = first.secret || r.secret, note = listOf(first.note, "También: ${r.kind.label}${r.label.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()} ${r.note}".trim()).filter { it.isNotBlank() }.joinToString("\n"))
        }
        return out.values.toList()
    }
}
