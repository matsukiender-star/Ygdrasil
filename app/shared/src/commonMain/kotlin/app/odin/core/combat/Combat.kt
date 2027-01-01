package app.odin.core.combat

import app.odin.core.Campaign
import app.odin.core.StatBlock
import app.odin.core.applyDamage
import app.odin.core.applyHeal
import app.odin.core.effectiveHp
import kotlinx.serialization.Serializable

@Serializable
enum class CombatStatus(val label: String) {
    PREPARING("En preparación"), ACTIVE("En curso"), PAUSED("En pausa"), FINISHED("Terminado"),
}

/** Uno de los que pelean. Si [stats] es null y hay [entryId], sus PG y estados son los de su ficha (los PJ). */
@Serializable
data class Combatant(
    val id: String,
    val name: String,
    val entryId: String? = null,
    val stats: StatBlock? = null,
    val initiative: Int? = null,
    /** Desempata cuando la iniciativa es igual, y es lo que se suma al d20 si no hay ficha. */
    val bonus: Int = 0,
    /** Los del mismo grupo comparten iniciativa y turno (cinco trasgos en una fila). */
    val group: String? = null,
    /** En qué se concentra; vacío si en nada. */
    val concentration: String = "",
    val reactionUsed: Boolean = false,
    val legendaryMax: Int = 0,
    val legendaryUsed: Int = 0,
    /** Fila de acciones de guarida: iniciativa 20, pierde los empates y no tiene PG. */
    val lair: Boolean = false,
    /** Los jugadores todavía no saben que está ahí. */
    val hidden: Boolean = false,
    val note: String = "",
    /** Rondas que le quedan a cada estado con duración; baja al terminar su turno. */
    val timers: Map<String, Int> = emptyMap(),
) {
    /** A quién le toca: el grupo entero o él solo. */
    val turnKey: String get() = group ?: id
}

/** Un combate. El orden de [combatants] es el orden de turnos. */
@Serializable
data class Combat(
    val id: String,
    val name: String,
    val combatants: List<Combatant> = emptyList(),
    /** 0 mientras se prepara. */
    val round: Int = 0,
    /** [Combatant.turnKey] del que va. */
    val turn: String? = null,
    val status: CombatStatus = CombatStatus.PREPARING,
    /** El bloque Encuentro de la Libreta donde se juega. */
    val blockId: String? = null,
) {
    /** Las filas de la lista, en orden: cada una es un turno. */
    fun turns(): List<List<Combatant>> = combatants.groupBy { it.turnKey }.values.toList()
}

/** Cómo se ve por fuera, sin decir los PG. */
enum class Health(val label: String) { HEALTHY("Sano"), BLOODIED("Malherido"), DOWN("Caído") }

fun StatBlock.health(): Health = when {
    effectiveHp() <= 0 -> Health.DOWN
    effectiveHp() * 2 <= hitPoints -> Health.BLOODIED
    else -> Health.HEALTHY
}

/** Los PG y estados de [who]: su copia o, si es un PJ, los de su ficha. Null en la guarida. */
fun Campaign.statsOf(who: Combatant): StatBlock? =
    who.stats ?: who.entryId?.let { id -> entries.firstOrNull { it.id == id }?.stats }

/** "-14" es daño, "+8" curación y "20" fija los PG actuales. Null si no se entiende. */
fun StatBlock.applyHpText(text: String): StatBlock? {
    val t = text.replace('−', '-').filterNot { it.isWhitespace() }
    if (!Regex("""[+-]?\d{1,4}""").matches(t)) return null
    val n = t.trimStart('+', '-').toInt()
    return when (t.first()) {
        '-' -> applyDamage(n)
        '+' -> applyHeal(n)
        else -> copy(currentHp = n.coerceAtMost(hitPoints.coerceAtLeast(0)))
    }
}
