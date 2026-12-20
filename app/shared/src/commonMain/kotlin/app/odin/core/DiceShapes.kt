package app.odin.core

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Vector 3D mínimo para los dados. */
data class V3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: V3) = V3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: V3) = V3(x - o.x, y - o.y, z - o.z)
    operator fun times(k: Float) = V3(x * k, y * k, z * k)
    infix fun dot(o: V3) = x * o.x + y * o.y + z * o.z
    infix fun cross(o: V3) = V3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun len() = sqrt(this dot this)
    fun norm() = len().let { if (it < 1e-6f) this else this * (1f / it) }
}

/** Matriz de rotación 3×3 (por renglones). */
class M3(val m: FloatArray) {
    operator fun times(v: V3) = V3(
        m[0] * v.x + m[1] * v.y + m[2] * v.z,
        m[3] * v.x + m[4] * v.y + m[5] * v.z,
        m[6] * v.x + m[7] * v.y + m[8] * v.z,
    )

    operator fun times(o: M3) = M3(FloatArray(9) { i -> val r = i / 3; val c = i % 3; (0..2).sumOf { k -> (m[r * 3 + k] * o.m[k * 3 + c]).toDouble() }.toFloat() })

    /** Transpuesta (inversa exacta para matrices de rotación). */
    fun transpose(): M3 = M3(floatArrayOf(m[0], m[3], m[6], m[1], m[4], m[7], m[2], m[5], m[8]))

    /** Interpola suavemente esta rotación hacia [target] con [alpha] en 0f..1f. */
    fun slerpTo(target: M3, alpha: Float): M3 {
        val a = alpha.coerceIn(0f, 1f)
        if (a <= 0f) return this
        if (a >= 1f) return target
        val rel = target * transpose()
        val cosA = ((rel.m[0] + rel.m[4] + rel.m[8] - 1f) * 0.5f).coerceIn(-1f, 1f)
        val angle = kotlin.math.acos(cosA)
        if (angle < 1e-4f) return this
        val rawAxis = if (angle > PI.toFloat() - 1e-3f) {
            val diag = listOf(rel.m[0], rel.m[4], rel.m[8])
            val maxI = diag.indices.maxBy { diag[it] }
            when (maxI) {
                0 -> V3(1f, rel.m[1], rel.m[2])
                1 -> V3(rel.m[3], 1f, rel.m[5])
                else -> V3(rel.m[6], rel.m[7], 1f)
            }
        } else {
            V3(rel.m[7] - rel.m[5], rel.m[2] - rel.m[6], rel.m[3] - rel.m[1])
        }
        return if (rawAxis.len() < 1e-5f) this else axis(rawAxis, angle * a) * this
    }

    companion object {
        val I = M3(floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f))

        /** Rotación de [angle] radianes alrededor del eje [axis] (Rodrigues). */
        fun axis(axis: V3, angle: Float): M3 {
            val a = axis.norm()
            val c = cos(angle)
            val s = sin(angle)
            val t = 1 - c
            return M3(floatArrayOf(
                t * a.x * a.x + c, t * a.x * a.y - s * a.z, t * a.x * a.z + s * a.y,
                t * a.x * a.y + s * a.z, t * a.y * a.y + c, t * a.y * a.z - s * a.x,
                t * a.x * a.z - s * a.y, t * a.y * a.z + s * a.x, t * a.z * a.z + c,
            ))
        }

        /** La rotación que lleva la dirección [from] a [to]. */
        fun align(from: V3, to: V3): M3 {
            val f = from.norm()
            val t = to.norm()
            val axis = f cross t
            val d = (f dot t).coerceIn(-1f, 1f)
            if (axis.len() < 1e-5f) return if (d > 0) I else axis(if (kotlin.math.abs(f.x) < 0.9f) V3(1f, 0f, 0f) cross f else V3(0f, 1f, 0f) cross f, PI.toFloat())
            return axis(axis, kotlin.math.acos(d))
        }
    }
}

/**
 * Formas de los dados: cada cara es un polígono ordenado (contra reloj visto desde fuera) de radio ~1.
 * La cara `i` lleva el número `i + 1`; para caer en un resultado se gira esa cara hacia la cámara.
 */
object DiceShapes {
    private val cache = HashMap<Int, List<List<V3>>>()

    fun faces(sides: Int): List<List<V3>> = cache.getOrPut(sides) {
        when (sides) {
            4 -> fromTriangles(listOf(V3(1f, 1f, 1f), V3(1f, -1f, -1f), V3(-1f, 1f, -1f), V3(-1f, -1f, 1f)))
            6 -> cube()
            8 -> fromTriangles(listOf(V3(1f, 0f, 0f), V3(-1f, 0f, 0f), V3(0f, 1f, 0f), V3(0f, -1f, 0f), V3(0f, 0f, 1f), V3(0f, 0f, -1f)))
            12 -> dodecahedron()
            20 -> fromTriangles(icosaVertices())
            else -> trapezohedron() // d10 y d100
        }.map { f -> f.map { it.norm() * 1f } }.map(::orient)
    }

    fun normal(face: List<V3>): V3 = ((face[1] - face[0]) cross (face[2] - face[0])).norm()

    fun center(face: List<V3>): V3 = face.reduce { a, b -> a + b } * (1f / face.size)

    private fun cube(): List<List<V3>> {
        val v = listOf(-1f, 1f)
        return listOf(0, 1, 2).flatMap { axis ->
            v.map { sign ->
                val pts = listOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to 1f).map { (a, b) ->
                    when (axis) { 0 -> V3(sign, a, b); 1 -> V3(a, sign, b); else -> V3(a, b, sign) }
                }
                pts
            }
        }
    }

    private fun icosaVertices(): List<V3> {
        val p = (1f + sqrt(5f)) / 2f
        return listOf(-1f, 1f).flatMap { a -> listOf(-p, p).flatMap { b -> listOf(V3(0f, a, b), V3(a, b, 0f), V3(b, 0f, a)) } }
    }

    /** Todas las ternas de vértices a la distancia mínima entre sí: las caras de un sólido de triángulos. */
    private fun fromTriangles(vs: List<V3>): List<List<V3>> {
        val edge = vs.indices.flatMap { i -> (i + 1 until vs.size).map { j -> (vs[i] - vs[j]).len() } }.min() * 1.01f
        val out = mutableListOf<List<V3>>()
        for (i in vs.indices) for (j in i + 1 until vs.size) for (k in j + 1 until vs.size) {
            if ((vs[i] - vs[j]).len() <= edge && (vs[j] - vs[k]).len() <= edge && (vs[i] - vs[k]).len() <= edge) out += listOf(vs[i], vs[j], vs[k])
        }
        return out
    }

    /** Dual del icosaedro: un pentágono por vértice, con los centros de sus 5 caras. */
    private fun dodecahedron(): List<List<V3>> {
        val tris = fromTriangles(icosaVertices())
        return icosaVertices().map { v -> tris.filter { t -> t.any { (it - v).len() < 1e-4f } }.map(::center) }
    }

    private fun trapezohedron(): List<List<V3>> {
        val h = 0.105f
        val top = V3(0f, 0f, 1f)
        val bottom = V3(0f, 0f, -1f)
        val ring = (0 until 10).map { k -> val a = (k * 36f) * PI.toFloat() / 180f; V3(cos(a), sin(a), if (k % 2 == 0) h else -h) }
        return (0 until 5).flatMap { i ->
            listOf(
                listOf(top, ring[2 * i], ring[(2 * i + 1) % 10], ring[(2 * i + 2) % 10]),
                listOf(bottom, ring[(2 * i + 1) % 10], ring[(2 * i + 2) % 10], ring[(2 * i + 3) % 10]),
            )
        }
    }

    /** Ordena los vértices alrededor del centro y los voltea si la normal no apunta hacia fuera. */
    private fun orient(face: List<V3>): List<V3> {
        val c = center(face)
        val n0 = c.norm()
        val u = (face[0] - c).norm()
        val w = n0 cross u
        val sorted = face.sortedBy { p -> val d = p - c; atan2(d dot w, d dot u) }
        return if (normal(sorted) dot c < 0) sorted.reversed() else sorted
    }
}
