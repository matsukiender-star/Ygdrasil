package app.odin.board

import kotlin.math.sqrt

/**
 * Simulación de resortes al estilo d3-force (código propio):
 * resorte en cada enlace, repulsión entre nodos, atracción suave al centro y choque.
 * "alpha" baja con cada paso; cuando llega a [alphaMin] la simulación se detiene sola.
 */
class ForceLayout {
    class Node(
        val id: String,
        var x: Float,
        var y: Float,
        var radius: Float,
        var fixed: Boolean = false,
    ) {
        var vx = 0f
        var vy = 0f
    }

    class Link(val source: String, val target: String, val distance: Float, val strength: Float)

    val nodes = LinkedHashMap<String, Node>()
    private var links: List<Link> = emptyList()

    var alpha = 1f
        private set
    var alphaMin = 0.005f
    var alphaDecay = 0.0228f
    var velocityDecay = 0.4f
    var chargeStrength = -320f
    var centerStrength = 0.02f

    val isRunning: Boolean get() = alpha > alphaMin

    /** Reemplaza nodos y enlaces conservando la posición de los nodos que ya existían. */
    fun setGraph(newNodes: List<Node>, newLinks: List<Link>) {
        val old = HashMap(nodes)
        nodes.clear()
        newNodes.forEachIndexed { i, n ->
            val prev = old[n.id]
            if (prev != null && !n.fixed) {
                n.x = prev.x
                n.y = prev.y
                n.vx = prev.vx
                n.vy = prev.vy
            } else if (n.x == 0f && n.y == 0f && !n.fixed) {
                // Espiral inicial, como d3, para que no empiecen todos encimados.
                val radius = 10f * sqrt(0.5f + i)
                val angle = i * 2.3999631f
                n.x = radius * kotlin.math.cos(angle)
                n.y = radius * kotlin.math.sin(angle)
            }
            nodes[n.id] = n
        }
        links = newLinks.filter { it.source in nodes && it.target in nodes && it.source != it.target }
        reheat()
    }

    fun reheat(value: Float = 1f) {
        alpha = maxOf(alpha, value)
    }

    fun tick(steps: Int = 1) {
        repeat(steps) { step() }
    }

    private fun step() {
        if (!isRunning) return
        alpha += (0f - alpha) * alphaDecay
        val list = nodes.values.toList()
        applyLinks()
        applyCharge(list)
        applyCenter(list)
        applyCollide(list)
        for (n in list) {
            if (n.fixed) {
                n.vx = 0f
                n.vy = 0f
                continue
            }
            n.vx *= (1 - velocityDecay)
            n.vy *= (1 - velocityDecay)
            n.x += n.vx
            n.y += n.vy
        }
    }

    private fun applyLinks() {
        val degree = HashMap<String, Int>()
        links.forEach {
            degree[it.source] = (degree[it.source] ?: 0) + 1
            degree[it.target] = (degree[it.target] ?: 0) + 1
        }
        for (l in links) {
            val s = nodes[l.source] ?: continue
            val t = nodes[l.target] ?: continue
            var dx = (t.x + t.vx) - (s.x + s.vx)
            var dy = (t.y + t.vy) - (s.y + s.vy)
            if (dx == 0f && dy == 0f) dx = 0.01f
            val dist = sqrt(dx * dx + dy * dy)
            val k = (dist - l.distance) / dist * alpha * l.strength
            dx *= k
            dy *= k
            val ds = degree[l.source] ?: 1
            val dt = degree[l.target] ?: 1
            val bias = ds.toFloat() / (ds + dt)
            if (!t.fixed) {
                t.vx -= dx * bias
                t.vy -= dy * bias
            }
            if (!s.fixed) {
                s.vx += dx * (1 - bias)
                s.vy += dy * (1 - bias)
            }
        }
    }

    /** Repulsión n² con distancia máxima; suficiente hasta unos cientos de nodos. */
    private fun applyCharge(list: List<Node>) {
        val maxDist2 = 900f * 900f
        for (i in list.indices) {
            val a = list[i]
            for (j in i + 1 until list.size) {
                val b = list[j]
                var dx = b.x - a.x
                var dy = b.y - a.y
                var d2 = dx * dx + dy * dy
                if (d2 > maxDist2) continue
                if (d2 < 1f) {
                    dx = 0.5f + (i % 3)
                    dy = 0.5f + (j % 3)
                    d2 = dx * dx + dy * dy
                }
                val f = chargeStrength * alpha / d2
                if (!a.fixed) {
                    a.vx += dx * f
                    a.vy += dy * f
                }
                if (!b.fixed) {
                    b.vx -= dx * f
                    b.vy -= dy * f
                }
            }
        }
    }

    private fun applyCenter(list: List<Node>) {
        for (n in list) {
            if (n.fixed) continue
            n.vx -= n.x * centerStrength * alpha
            n.vy -= n.y * centerStrength * alpha
        }
    }

    private fun applyCollide(list: List<Node>) {
        for (i in list.indices) {
            val a = list[i]
            for (j in i + 1 until list.size) {
                val b = list[j]
                val min = a.radius + b.radius + 4f
                val dx = b.x - a.x
                val dy = b.y - a.y
                val d2 = dx * dx + dy * dy
                if (d2 >= min * min || d2 == 0f) continue
                val d = sqrt(d2)
                val push = (min - d) / d * 0.5f
                if (!a.fixed) {
                    a.x -= dx * push
                    a.y -= dy * push
                }
                if (!b.fixed) {
                    b.x += dx * push
                    b.y += dy * push
                }
            }
        }
    }
}
