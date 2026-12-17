package app.odin.core

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlin.math.abs

/**
 * Convierte relaciones de formatos anteriores al de StoryCamp (mutua o de una dirección). Acepta:
 * - **v0.2.0 y antes** (`type`, `role`, `reciprocalRole`, `attitude`): el nivel sale de la actitud
 *   (`1 + |actitud| / 25`, de 1 a 5) y un Enemigo con actitud de −70 o menos pasa a Enemigo mortal.
 * - **Dos lados** (`source`/`target` con `kind`, `level`, `label`), el borrador de la etapa 2 que la app alcanzó a
 *   escribir en algunas campañas.
 * Si los dos lados dicen lo mismo (o uno está vacío) sale una mutua; si dicen cosas distintas, dos flechas, una de cada
 * lado; si solo un lado está definido, una flecha. Las que ya vienen en el formato nuevo se dejan igual.
 */
object RelationMigration {
    /** true si [o] ya está en el formato nuevo. */
    fun isCurrent(o: JsonObject): Boolean = "kind" in o && "source" !in o

    fun upgrade(old: JsonObject): List<JsonObject> {
        if (isCurrent(old)) return listOf(old)
        fun str(o: JsonObject?, k: String) = (o?.get(k) as? JsonPrimitive)?.contentOrNull.orEmpty()
        val id = str(old, "id")
        val note = str(old, "note")
        val secretFlag = (old["secret"] as? JsonPrimitive)?.booleanOrNull == true
        val a: Side?
        val b: Side?
        var secret = secretFlag
        if ("source" in old) {
            fun side(k: String): Side? {
                val o = old[k] as? JsonObject ?: return null
                val kind = str(o, "kind").takeIf { it.isNotBlank() }?.let { n -> RelationKind.entries.firstOrNull { it.name == n } } ?: return null
                return Side(kind, (o["level"] as? JsonPrimitive)?.intOrNull ?: 1, str(o, "label"))
            }
            a = side("source")
            b = side("target")
        } else {
            val attitude = (old["attitude"] as? JsonPrimitive)?.intOrNull ?: 0
            val type = str(old, "type")
            val kind = when (type) {
                "ALLY" -> RelationKind.ALLY
                "ENEMY" -> if (attitude <= -70) RelationKind.NEMESIS else RelationKind.ENEMY
                "FAMILY" -> RelationKind.FAMILY
                "ROMANCE" -> RelationKind.ROMANCE
                "FRIEND" -> RelationKind.FRIEND
                "DEBT" -> RelationKind.DEBT
                else -> RelationKind.OTHER
            }
            secret = secret || type == "SECRET"
            val level = (1 + abs(attitude) / 25).coerceIn(1, 5)
            a = Side(kind, level, str(old, "role"))
            b = Side(kind, level, str(old, "reciprocalRole"))
        }
        val s = str(old, "sourceId")
        val t = str(old, "targetId")
        require(id.isNotBlank() && s.isNotBlank() && t.isNotBlank()) { "Relación incompleta" }
        fun out(rid: String, from: String, to: String, side: Side, mutual: Boolean) = buildJsonObject {
            put("id", rid)
            put("sourceId", from)
            put("targetId", to)
            put("kind", side.kind.name)
            put("label", side.label.trim())
            put("level", side.level.coerceIn(1, 5))
            put("mutual", mutual)
            put("note", note)
            put("secret", secret)
        }
        return when {
            a == null && b == null -> listOf(out(id, s, t, Side(RelationKind.OTHER, 1, ""), mutual = true))
            a == null -> listOf(out(id, t, s, b!!, mutual = false))
            b == null -> listOf(out(id, s, t, a, mutual = false))
            a.kind == b.kind && (a.label.isBlank() || b.label.isBlank() || a.label.trim() == b.label.trim()) ->
                listOf(out(id, s, t, a.copy(level = maxOf(a.level, b.level), label = a.label.ifBlank { b.label }), mutual = true))
            else -> listOf(out(id, s, t, a, mutual = false), out(id + "_b", t, s, b, mutual = false))
        }
    }

    private data class Side(val kind: RelationKind, val level: Int, val label: String)
}
