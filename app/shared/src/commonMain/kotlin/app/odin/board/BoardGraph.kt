package app.odin.board

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.RelationKind
import app.odin.core.text
import kotlin.math.sqrt

/** Qué se dibuja en el tablero: nodos con color y tamaño, y dos tipos de hilo. */
data class BoardEdge(
    val sourceId: String,
    val targetId: String,
    /** null = hilo de pertenencia (NPC a su facción, lugar o familia). */
    val type: RelationKind?,
    val label: String,
    val secret: Boolean,
    /** true = flecha de una dirección (de [sourceId] a [targetId]); false = mutua o de pertenencia. */
    val directed: Boolean = false,
    /** Intensidad de 1 a 5: el grosor del lazo. */
    val level: Int = 1,
    /** La relación que dibuja (null en los hilos de pertenencia); sirve para abrirla al dar clic en la línea. */
    val relationId: String? = null,
)

/** Lo que se lee en la línea: el tipo (o subtipo) y, si pasa de 1, la intensidad. */
fun BoardEdge.shownLabel(): String = if (level > 1) "$label · $level/5" else label

data class BoardFilter(
    val query: String = "",
    val categories: Set<Category> = Category.entries.toSet(),
    val relationTypes: Set<RelationKind> = RelationKind.entries.toSet(),
    val showMembership: Boolean = true,
    val showSecrets: Boolean = true,
    val showArchived: Boolean = false,
    /** Número de sesión elegido para atenuar las fichas que no aparecen en ella. */
    val sessionNumber: Int? = null,
)

enum class ColorMode(val label: String) { CATEGORY("Por categoría"), FACTION("Por facción") }

object BoardGraph {
    fun visibleEntries(c: Campaign, f: BoardFilter): List<Entry> {
        val q = f.query.trim()
        return c.entries.filter { e ->
            e.category in f.categories &&
                (f.showArchived || !e.archived) &&
                (q.isEmpty() ||
                    e.name.contains(q, true) ||
                    e.nicknames.contains(q, true) ||
                    e.summary.contains(q, true) ||
                    e.tags.any { it.contains(q, true) })
        }
    }

    fun edges(c: Campaign, f: BoardFilter): List<BoardEdge> {
        val visible = visibleEntries(c, f).map { it.id }.toSet()
        val out = mutableListOf<BoardEdge>()
        if (f.showMembership) {
            for (e in c.entries) {
                if (e.id !in visible) continue
                listOfNotNull(e.factionId, e.placeId, e.familyId, e.parentId)
                    .filter { it in visible }
                    .distinct()
                    .forEach { out += BoardEdge(e.id, it, null, "", false) }
            }
        }
        for (r in c.relations) {
            if (r.sourceId !in visible || r.targetId !in visible) continue
            if (r.kind !in f.relationTypes) continue
            if (r.secret && !f.showSecrets) continue
            out += BoardEdge(r.sourceId, r.targetId, r.kind, r.text(), r.secret, directed = !r.mutual, level = r.level, relationId = r.id)
        }
        return out
    }

    /**
     * Acomodo del Copo con las fichas que deja ver el filtro. El hueco mínimo deja lugar a los nombres;
     * todo crece por [ui] (el tamaño de la interfaz) para que la letra grande no se encime.
     */
    fun snowTree(c: Campaign, f: BoardFilter, ui: Float = 1f, withPlus: Boolean = false): List<SnowNode> =
        SnowflakeLayout.layout(c.copy(entries = visibleEntries(c, f)), ringGap = 190f * ui, minGap = 170f * ui, withPlus = withPlus)

    /**
     * Ramas plegadas del Copo: para cada ficha de [collapsed] que tenga algo colgando en [snow], las fichas que oculta
     * (toda su rama). Se quita la rama entera, así ninguna ficha se queda sin padre y salta al centro.
     */
    fun snowHidden(snow: List<SnowNode>, collapsed: Set<String>): Map<String, Set<String>> {
        if (collapsed.isEmpty()) return emptyMap()
        val children = snow.filter { !it.plus && it.entryId != null }.groupBy({ it.parentId }, { it.entryId!! })
        return collapsed.associateWith { root ->
            val out = LinkedHashSet<String>()
            val stack = ArrayDeque(children[root].orEmpty())
            while (stack.isNotEmpty()) {
                val id = stack.removeLast()
                if (out.add(id)) stack.addAll(children[id].orEmpty())
            }
            out
        }.filterValues { it.isNotEmpty() }
    }

    /** Fichas del Copo que tienen algo colgando (las que se pueden plegar). */
    fun snowParents(snow: List<SnowNode>): Set<String> =
        snow.filter { !it.plus && it.entryId != null }.mapNotNullTo(HashSet()) { it.parentId }

    fun degrees(edges: List<BoardEdge>): Map<String, Int> {
        val d = HashMap<String, Int>()
        edges.forEach {
            d[it.sourceId] = (d[it.sourceId] ?: 0) + 1
            d[it.targetId] = (d[it.targetId] ?: 0) + 1
        }
        return d
    }

    /** Radio del punto en modo Constelación: crece con las conexiones, con tope. */
    fun radius(entry: Entry, degree: Int): Float {
        val base = if (entry.category.isHub) 14f else 7f
        return (base + 3.2f * sqrt(degree.toFloat())).coerceAtMost(if (entry.category.isHub) 40f else 22f)
    }

    fun color(c: Campaign, entry: Entry, mode: ColorMode): Long {
        if (mode == ColorMode.FACTION) {
            val factionId = if (entry.category == Category.FACTION) entry.id else entry.factionId
            c.colorGroups.firstOrNull { it.factionId != null && it.factionId == factionId }?.let { return it.color }
            c.colorGroups.firstOrNull { g -> g.tag != null && entry.tags.any { it.equals(g.tag, true) } }?.let { return it.color }
            if (factionId != null) return palette[(factionId.hashCode() and 0x7fffffff) % palette.size]
            return 0xFF8A8A7A
        }
        return categoryColors[entry.category] ?: entry.category.color
    }

    /**
     * Colores por categoría que eligió el DM; el tablero lo pone al dibujar.
     * ponytail: global y no por campaña, porque los ajustes son de la app; pasarlo por parámetro si un día hay dos tableros a la vez.
     */
    var categoryColors: Map<Category, Long> = emptyMap()

    /**
     * Pasa la campaña a la simulación. Con [cards] (piel Corcho) el radio de choque es el de la tarjeta
     * y las distancias son mayores, para que los papeles no se encimen.
     */
    fun toLayout(c: Campaign, f: BoardFilter, layout: ForceLayout, cards: Boolean = false) {
        val entries = visibleEntries(c, f)
        val es = edges(c, f)
        val deg = degrees(es)
        val saved = c.board.associateBy { it.entryId }
        val nodes = entries.map { e ->
            val s = saved[e.id]
            ForceLayout.Node(
                id = e.id,
                x = s?.x ?: 0f,
                y = s?.y ?: 0f,
                // En Constelación se deja espacio para el nombre; en Corcho, para la tarjeta entera.
                radius = if (cards) (if (e.category.isHub) 98f else 88f) else radius(e, deg[e.id] ?: 0) + 18f,
                fixed = s?.pinned == true,
            )
        }
        val membership = if (cards) 210f else 95f
        val relation = if (cards) 290f else 175f
        val links = es.map { ed ->
            if (ed.type == null) {
                ForceLayout.Link(ed.sourceId, ed.targetId, distance = membership, strength = 0.7f)
            } else {
                ForceLayout.Link(ed.sourceId, ed.targetId, distance = relation, strength = 0.3f)
            }
        }
        layout.chargeStrength = if (cards) -1600f else -650f
        layout.setGraph(nodes, links)
    }

    private val palette = listOf(0xFFE8B23A, 0xFFB23A48, 0xFF3FA36B, 0xFF4A86C8, 0xFF8E5BB5, 0xFFD9822B, 0xFF2FA4A4, 0xFFC95C8A)
}
