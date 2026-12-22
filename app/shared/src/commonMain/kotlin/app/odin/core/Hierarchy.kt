package app.odin.core

/**
 * La jerarquía del Copo. La campaña es el núcleo y los niveles sugeridos son:
 * 1) facciones y tramas, 2) lugares, 3) familias, misiones y tiendas, 4) PJ, NPC, criaturas y objetos, 5) notas.
 * Desde el 22-12 (pedido de Matsuki: los niveles limitaban) cualquier ficha puede colgar de cualquier otra a mano; los
 * niveles ([canHold]) solo deciden de dónde cuelga una ficha sin padre puesto, por su lugar, facción o familia.
 */
object Hierarchy {
    fun tier(c: Category): Int = when (c) {
        Category.FACTION, Category.THEME -> 1
        Category.PLACE -> 2
        Category.FAMILY, Category.QUEST, Category.SHOP -> 3
        Category.PLAYER, Category.CHARACTER, Category.CREATURE, Category.ITEM -> 4
        Category.NOTE -> 5
    }

    /** ¿Cuelga [child] de [parent] por sí sola (sin que nadie la ponga ahí)? `parent` null es la campaña. */
    fun canHold(parent: Category?, child: Category): Boolean = when {
        parent == null -> true
        parent == Category.NOTE -> false
        child == Category.NOTE -> true
        parent == Category.PLACE && child == Category.PLACE -> true
        tier(parent) == 3 && tier(child) == 3 -> true
        else -> tier(child) > tier(parent)
    }

    /** Lo que ofrece el (+) de un nodo: todo, del nivel más alto al más bajo. */
    fun childOptions(): List<Category> = Category.entries.sortedBy { tier(it) }

    /**
     * De quién cuelga [e] en el Copo: su padre puesto a mano, sea cual sea, y si no, su familia, su lugar o su facción
     * (en ese orden, el más cercano primero) cuando los niveles lo sugieren. null = de la campaña.
     */
    fun parentOf(e: Entry, byId: Map<String, Entry>): String? =
        e.parentId?.takeIf { it != e.id && it in byId }
            ?: listOfNotNull(e.familyId, e.placeId, e.factionId)
                .firstOrNull { id -> id != e.id && byId[id]?.let { canHold(it.category, e.category) } == true }

    /** Cuelga [child] de [parent] (null = campaña): pone el padre y el dato que le da sentido (lugar, facción o familia). */
    fun attach(child: Entry, parent: Entry?): Entry = when (parent?.category) {
        // Directo de la campaña: se sueltan el lugar, la facción y la familia, porque si no seguiría colgando de ellos.
        null -> child.copy(parentId = null, placeId = null, factionId = null, familyId = null)
        Category.PLACE -> if (child.category == Category.PLACE) child.copy(parentId = parent.id) else child.copy(parentId = parent.id, placeId = parent.id)
        Category.FACTION -> child.copy(parentId = parent.id, factionId = parent.id)
        Category.FAMILY -> child.copy(parentId = parent.id, familyId = parent.id)
        else -> child.copy(parentId = parent.id)
    }

    /** Fichas de las que [e] puede colgar sin hacer un círculo (ni ella misma ni sus descendientes). */
    fun possibleParents(c: Campaign, e: Entry): List<Entry> {
        val byId = c.entries.associateBy { it.id }
        fun descendsFromE(x: Entry): Boolean {
            var cur: String? = x.id
            var guard = 0
            while (cur != null && guard++ < 500) {
                if (cur == e.id) return true
                cur = byId[cur]?.let { parentOf(it, byId) }
            }
            return false
        }
        return c.entries.filter { !it.archived && it.id != e.id && !descendsFromE(it) }
            .sortedWith(compareBy({ tier(it.category) }, { it.name.lowercase() }))
    }
}
