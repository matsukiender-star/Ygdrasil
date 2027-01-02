package app.odin.core.world

import app.odin.core.Campaign
import app.odin.core.Entry
import app.odin.core.Relation
import app.odin.core.RelationKind

/** Parentescos que entiende el árbol. Se guardan como relaciones normales, con su nombre en la etiqueta. */
enum class Kin(val label: String, val kind: RelationKind, val mutual: Boolean) {
    PARENT("Padre o madre de", RelationKind.FAMILY, false),
    GRANDPARENT("Abuelo o abuela de", RelationKind.FAMILY, false),
    UNCLE("Tío o tía de", RelationKind.FAMILY, false),
    SIBLING("Hermanos", RelationKind.FAMILY, true),
    COUSIN("Primos", RelationKind.FAMILY, true),
    COUPLE("Esposos", RelationKind.ROMANCE, true),
}

/** Las personas de una familia por generaciones, de la más vieja a la más nueva. */
data class FamilyTree(val generations: List<List<Entry>>, val parents: List<Pair<String, String>>, val couples: List<Pair<String, String>>, val others: List<Pair<String, String>>) {
    companion object {
        /** (quién va arriba, quién abajo, cuántas generaciones, parentesco); null si la relación no dice parentesco. */
        internal fun read(r: Relation): Link? {
            val t = r.label.trim().lowercase()
            fun down(steps: Int, kin: Kin) = Link(r.sourceId, r.targetId, steps, kin)
            fun up(steps: Int, kin: Kin) = Link(r.targetId, r.sourceId, steps, kin)
            return when (r.kind) {
                RelationKind.ROMANCE -> if (listOf("pareja", "espos", "amante", "prometid", "expareja", "matrimonio").any { it in t }) down(0, Kin.COUPLE) else null
                RelationKind.FAMILY -> when {
                    t.startsWith("abuel") -> down(2, Kin.GRANDPARENT)
                    t.startsWith("niet") -> up(2, Kin.GRANDPARENT)
                    t.startsWith("padre") || t.startsWith("madre") || t.startsWith("progenitor") -> down(1, Kin.PARENT)
                    t.startsWith("hij") -> up(1, Kin.PARENT)
                    t.startsWith("tío") || t.startsWith("tía") -> down(1, Kin.UNCLE)
                    t.startsWith("sobrin") -> up(1, Kin.UNCLE)
                    t.startsWith("espos") || t.startsWith("matrimonio") -> down(0, Kin.COUPLE)
                    t.startsWith("herman") -> down(0, Kin.SIBLING)
                    t.startsWith("prim") -> down(0, Kin.COUSIN)
                    else -> null
                }
                else -> null
            }
        }

        internal data class Link(val top: String, val bottom: String, val steps: Int, val kin: Kin)

        /** Los de la familia [familyId] y los parientes directos que estén en otra. */
        fun of(c: Campaign, familyId: String): FamilyTree {
            val byId = c.entries.associateBy { it.id }
            val members = c.entries.filter { it.familyId == familyId }.mapTo(LinkedHashSet()) { it.id }
            val near = c.relations.mapNotNull(::read).filter { (it.top in members || it.bottom in members) && it.top in byId && it.bottom in byId }
            near.forEach { members += it.top; members += it.bottom }
            // Entre los que entraron por parentesco también se dibujan sus lazos.
            val links = c.relations.mapNotNull(::read).filter { it.top in members && it.bottom in members }.sortedBy { it.kin }
            val gen = mutableMapOf<String, Int>()
            for (start in members) {
                if (start in gen) continue
                // Cada grupo sin lazos con los demás empieza en la generación 0.
                val group = mutableMapOf(start to 0)
                val queue = ArrayDeque(listOf(start))
                while (queue.isNotEmpty()) {
                    val x = queue.removeFirst()
                    for (l in links) {
                        val (other, g) = when (x) { l.top -> l.bottom to group.getValue(x) + l.steps; l.bottom -> l.top to group.getValue(x) - l.steps; else -> continue }
                        if (other !in group) { group[other] = g; queue += other }
                    }
                }
                val top = group.values.min()
                group.forEach { (id, g) -> gen[id] = g - top }
            }
            val parents = links.filter { it.kin == Kin.PARENT }.map { it.top to it.bottom }.distinct()
            val couples = links.filter { it.kin == Kin.COUPLE }.map { it.top to it.bottom }.distinct()
            val rows = mutableListOf<List<String>>()
            for (g in 0..(gen.values.maxOrNull() ?: -1)) {
                val above = rows.lastOrNull().orEmpty()
                val row = members.filter { gen[it] == g }.sortedBy { id ->
                    parents.filter { it.second == id }.map { above.indexOf(it.first) }.filter { it >= 0 }.let { if (it.isEmpty()) Double.MAX_VALUE else it.average() }
                }
                // Las parejas quedan juntas.
                val out = mutableListOf<String>()
                for (id in row) {
                    if (id in out) continue
                    out += id
                    couples.forEach { (a, b) -> val o = when (id) { a -> b; b -> a; else -> null }; if (o != null && o in row && o !in out) out += o }
                }
                rows += out
            }
            return FamilyTree(rows.map { r -> r.map(byId::getValue) }, parents, couples, links.filter { it.kin != Kin.PARENT && it.kin != Kin.COUPLE }.map { it.top to it.bottom }.distinct())
        }
    }
}
