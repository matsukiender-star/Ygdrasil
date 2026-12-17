package app.odin.board

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.Hierarchy
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Nodo posicionado en la vista "Copo" del tablero.
 * [entryId] nulo representa la campaña en el centro; [parentId] nulo indica hijo directo del centro.
 * Si [groupLabel] no es nulo, es una rama fija virtual (Jugadores, Facciones, Tramas o Sin lugar).
 */
data class SnowNode(
    val entryId: String?,
    val parentId: String?,
    val depth: Int,
    val x: Float,
    val y: Float,
    val groupLabel: String? = null,
    /** Bolita (+) de la rama: donde va la siguiente ficha de [parentId] (null = la campaña). [entryId] no es una ficha. */
    val plus: Boolean = false,
)

/**
 * Acomodo radial por niveles ("Copo"): campaña al centro, lugares raíz y ramas fijas en el anillo 1,
 * y descendientes repartidos dentro del sector angular de su padre.
 */
object SnowflakeLayout {
    private val entryOrder = compareBy<Entry>({ it.category.ordinal }, { it.name }, { it.id })

    const val PLUS_PREFIX = "__mas_"

    /**
     * Con [withPlus], cada ficha (menos las notas, que no tienen hijos) y la campaña llevan una bolita (+) como su último
     * hijo, en el lugar donde quedará la siguiente ficha (dibujo de Matsuki, 27-11).
     */
    fun layout(c: Campaign, ringGap: Float = 170f, minGap: Float = 70f, withPlus: Boolean = false): List<SnowNode> {
        val center = SnowNode(entryId = null, parentId = null, depth = 0, x = 0f, y = 0f)
        val active = c.entries.filter { !it.archived }
        if (active.isEmpty()) {
            return if (withPlus) listOf(center, SnowNode(PLUS_PREFIX, null, 1, ringGap * 0.85f, 0f, plus = true)) else listOf(center)
        }

        val sorted = active.sortedWith(entryOrder)
        val byId = HashMap<String, Entry>(sorted.size)
        val rank = HashMap<String, Int>(sorted.size)
        sorted.forEachIndexed { index, entry ->
            byId[entry.id] = entry
            rank[entry.id] = index
        }

        // Padre de cada ficha según la jerarquía del Copo (campaña → facciones/tramas → lugares → familias/misiones/
        // tiendas → personajes), ver [Hierarchy].
        val parentOf = HashMap<String, String?>(sorted.size)
        for (e in sorted) parentOf[e.id] = Hierarchy.parentOf(e, byId)

        // Corta ciclos de forma determinista soltando el nodo de menor orden canónico en el ciclo.
        val visitState = HashMap<String, Int>(sorted.size) // 0=nuevo, 1=en cadena, 2=resuelto
        val chain = ArrayList<String>()
        for (e in sorted) {
            if (visitState[e.id] == 2) continue
            chain.clear()
            var cur: String? = e.id
            while (cur != null && visitState[cur] != 2) {
                if (visitState[cur] == 1) {
                    val cycleStart = chain.indexOf(cur)
                    var cutNode = chain[cycleStart]
                    for (i in cycleStart + 1 until chain.size) {
                        val candidate = chain[i]
                        if (rank.getValue(candidate) < rank.getValue(cutNode)) {
                            cutNode = candidate
                        }
                    }
                    parentOf[cutNode] = null
                    break
                }
                visitState[cur] = 1
                chain.add(cur)
                cur = parentOf[cur]
            }
            for (id in chain) visitState[id] = 2
        }

        // Hijos ya ordenados por categoría y nombre porque iteramos sobre `sorted`.
        val rootChildren = ArrayList<String>()
        val childrenOf = HashMap<String, MutableList<String>>()
        for (e in sorted) {
            val p = parentOf[e.id]
            if (p == null) {
                rootChildren.add(e.id)
            } else {
                childrenOf.getOrPut(p) { ArrayList() }.add(e.id)
            }
        }

        // Orden BFS para calcular profundidad y luego pesos de abajo hacia arriba sin recursión profunda.
        val depthOf = HashMap<String, Int>(sorted.size)
        val order = ArrayList<String>(sorted.size)
        var maxDepth = 0
        for (id in rootChildren) {
            depthOf[id] = 1
            order.add(id)
        }
        var head = 0
        while (head < order.size) {
            val u = order[head++]
            val d = depthOf.getValue(u)
            if (d > maxDepth) maxDepth = d
            val kids = childrenOf[u] ?: continue
            for (v in kids) {
                depthOf[v] = d + 1
                order.add(v)
            }
        }

        val weightOf = HashMap<String, Int>(sorted.size)
        for (i in order.indices.reversed()) {
            val u = order[i]
            var w = 1
            childrenOf[u]?.forEach { v -> w += weightOf.getValue(v) }
            weightOf[u] = w
        }

        // Reparto angular proporcional al tamaño de cada rama.
        val startAngleOf = HashMap<String, Double>(sorted.size)
        val spanOf = HashMap<String, Double>(sorted.size)
        val angleOf = HashMap<String, Double>(sorted.size)
        val fullCircle = 2.0 * PI
        val originAngle = -PI / 2.0

        fun distribute(children: List<String>, start: Double, span: Double) {
            if (children.isEmpty()) return
            var totalWeight = 0L
            for (id in children) totalWeight += weightOf.getValue(id)
            var cursor = start
            for (id in children) {
                val childSpan = span * (weightOf.getValue(id).toDouble() / totalWeight.toDouble())
                startAngleOf[id] = cursor
                spanOf[id] = childSpan
                angleOf[id] = cursor + childSpan / 2.0
                cursor += childSpan
            }
        }

        distribute(rootChildren, originAngle, fullCircle)
        for (u in order) {
            val kids = childrenOf[u] ?: continue
            distribute(kids, startAngleOf.getValue(u), spanOf.getValue(u))
        }

        // Radios por anillo: si un anillo no cumple minGap, crece él y empuja los exteriores.
        val byDepth = Array(maxDepth + 1) { ArrayList<String>() }
        for (u in order) byDepth[depthOf.getValue(u)].add(u)

        val radii = DoubleArray(maxDepth + 1)
        val safeGap = if (minGap > 0f) minGap.toDouble() + maxOf(0.05, minGap.toDouble() * 1e-4) else 0.0
        for (d in 1..maxDepth) {
            var r = radii[d - 1] + ringGap.toDouble()
            val ring = byDepth[d]
            if (ring.size >= 2 && safeGap > 0.0) {
                val angles = DoubleArray(ring.size) { angleOf.getValue(ring[it]) }
                angles.sort()
                var minDelta = fullCircle
                for (i in 0 until angles.size - 1) {
                    val delta = angles[i + 1] - angles[i]
                    if (delta < minDelta) minDelta = delta
                }
                val wrapDelta = (angles[0] + fullCircle) - angles[angles.size - 1]
                if (wrapDelta < minDelta) minDelta = wrapDelta

                if (minDelta > 0.0) {
                    val halfSin = sin(minOf(minDelta, PI) / 2.0)
                    if (halfSin > 0.0) {
                        val needed = safeGap / (2.0 * halfSin)
                        if (needed > r) r = needed
                    }
                }
            }
            radii[d] = r
        }

        val result = ArrayList<SnowNode>(order.size + 1)
        result.add(center)
        for (u in order) {
            val d = depthOf.getValue(u)
            val r = radii[d]
            val a = angleOf.getValue(u)
            result.add(
                SnowNode(
                    entryId = u,
                    parentId = parentOf[u],
                    depth = d,
                    x = (r * cos(a)).toFloat(),
                    y = (r * sin(a)).toFloat(),
                ),
            )
        }
        if (withPlus) {
            // Cada rama lleva su (+) como una rama corta pegada a la ficha, un poco girada para no taparse con sus hijos.
            val dist = ringGap * 0.55f
            val extra = ArrayList<SnowNode>()
            // La campaña es más grande: su (+) va más lejos para que se vea la rama.
            extra += SnowNode(PLUS_PREFIX, null, 1, ringGap * 0.85f, 0f, plus = true)
            for (n in result) {
                val id = n.entryId ?: continue
                if (Hierarchy.childOptions(byId.getValue(id).category).isEmpty()) continue
                // Hacia afuera y girado al lado de abajo: el nombre de la ficha va arriba y así no lo tapa.
                val base = kotlin.math.atan2(n.y, n.x)
                val a = if (sin(base + 0.6f) >= sin(base - 0.6f)) base + 0.6f else base - 0.6f
                extra += SnowNode(PLUS_PREFIX + id, id, n.depth + 1, n.x + dist * cos(a), n.y + dist * sin(a), plus = true)
            }
            result += extra
        }
        return result
    }
}
