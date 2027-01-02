package app.odin.core.combat

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.SrdCreatures
import app.odin.core.playerLevel
import kotlinx.serialization.Serializable
import kotlin.random.Random

/** PX por valor de desafío (SRD 5.1 y 5.2.1, CC-BY-4.0: es la misma tabla). */
val xpByCr: Map<String, Int> = mapOf(
    "0" to 10, "1/8" to 25, "1/4" to 50, "1/2" to 100, "1" to 200, "2" to 450, "3" to 700, "4" to 1100, "5" to 1800,
    "6" to 2300, "7" to 2900, "8" to 3900, "9" to 5000, "10" to 5900, "11" to 7200, "12" to 8400, "13" to 10000,
    "14" to 11500, "15" to 13000, "16" to 15000, "17" to 18000, "18" to 20000, "19" to 22000, "20" to 25000,
    "21" to 33000, "22" to 41000, "23" to 50000, "24" to 62000, "25" to 75000, "26" to 90000, "27" to 105000,
    "28" to 120000, "29" to 135000, "30" to 155000,
)

/** Las dos maneras de medir un encuentro de 5e. */
@Serializable
enum class EncounterRules(val label: String, val credit: String) {
    /** VD total contra la suma de niveles. Las tablas de PX de 2014 no están en ningún SRD; esta medida es libre y está hecha para esas reglas. */
    CR_2014("5e 2014 · VD contra niveles", "Medida del A5ESRD de EN Publishing (CC-BY-4.0), compatible con 5e de 2014."),
    XP_2024("5e 2024 · presupuesto de PX", "Presupuesto de PX del SRD 5.2.1 (CC-BY-4.0)."),
}

/** [danger] pinta la dificultad de peligro. Las cuatro primeras son de 2024 y las demás de 2014. */
enum class Difficulty(val label: String, val danger: Boolean = false) {
    LOW("Baja"), MODERATE("Moderada"), HIGH("Alta", true), BEYOND("Más que alta", true),
    EASY("Fácil"), MEDIUM("Media"), HARD("Difícil", true), DEADLY("Mortal", true), IMPOSSIBLE("Imposible", true),
}

/** Qué tan duro es un encuentro para el grupo. Los topes son los del grupo entero. */
data class EncounterRating(
    val rules: EncounterRules,
    /** Suma de niveles del grupo y VD total de las criaturas (medida de 2014). */
    val levels: Int, val totalCr: Double,
    val xp: Int, val low: Int, val moderate: Int, val high: Int,
    /** Null si ninguna criatura tiene VD o si ningún PJ tiene nivel. */
    val difficulty: Difficulty?,
    /** Criaturas sin VD: no se pueden contar. */
    val unrated: List<String>,
    /** PJ sin nivel: no aportan al presupuesto. */
    val withoutLevel: List<String>,
    val warnings: List<String>,
)

/** Dificultad de un encuentro: presupuesto de PX del SRD 5.2.1 o VD contra niveles del A5ESRD (ambos CC-BY-4.0). */
object Encounters {
    // Nivel 1 a 20: baja, moderada y alta, por personaje.
    private val budget = listOf(
        Triple(50, 75, 100), Triple(100, 150, 200), Triple(150, 225, 400), Triple(250, 375, 500), Triple(500, 750, 1100),
        Triple(600, 1000, 1400), Triple(750, 1300, 1700), Triple(1000, 1700, 2100), Triple(1300, 2000, 2600), Triple(1600, 2300, 3100),
        Triple(1900, 2900, 4100), Triple(2200, 3700, 4700), Triple(2600, 4200, 5400), Triple(2900, 4900, 6200), Triple(3300, 5400, 7800),
        Triple(3800, 6100, 9800), Triple(4500, 7200, 11700), Triple(5000, 8700, 14200), Triple(5500, 10700, 17200), Triple(6400, 13200, 22000),
    )

    /** Solo D&D 5e mide así sus encuentros. */
    fun applies(c: Campaign): Boolean = c.systemId.startsWith("dnd5e")

    fun rulesOf(c: Campaign): EncounterRules =
        c.encounterRules ?: if (c.systemId == "dnd5e-2024") EncounterRules.XP_2024 else EncounterRules.CR_2014

    /** A niveles bajos, lo que vale menos de VD 1 cuenta como el siguiente: muchos bichos chicos tumban a un grupo nuevo. */
    private fun effectiveCr(cr: Double, average: Double): Double = when {
        average > LOW_LEVEL || cr >= 1 -> cr
        cr == 0.0 -> 0.125
        else -> cr * 2
    }

    private fun byLevels(cr: Double, levels: Int): Difficulty = when {
        cr >= levels -> Difficulty.IMPOSSIBLE
        cr * 2 > levels -> Difficulty.DEADLY
        cr * 3 > levels -> Difficulty.HARD
        cr * 6 > levels -> Difficulty.MEDIUM
        else -> Difficulty.EASY
    }

    private fun byBudget(xp: Int, low: Int, moderate: Int, high: Int): Difficulty = when {
        xp <= low -> Difficulty.LOW
        xp <= moderate -> Difficulty.MODERATE
        xp <= high -> Difficulty.HIGH
        else -> Difficulty.BEYOND
    }

    private const val LOW_LEVEL = 4

    /** Las dificultades que se pueden pedir al azar, de menos a más. */
    fun targets(c: Campaign): List<Difficulty> =
        if (rulesOf(c) == EncounterRules.XP_2024) listOf(Difficulty.LOW, Difficulty.MODERATE, Difficulty.HIGH) else listOf(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD, Difficulty.DEADLY)

    /**
     * Un encuentro al azar de dificultad [target] con una o dos clases de criatura de [pool] (ids de fichas de [c]), sin pasar
     * de dos por personaje. null si con esas criaturas no sale ninguno.
     */
    fun suggest(c: Campaign, target: Difficulty, pool: List<String>, random: Random = Random.Default): List<Pair<Int, String>>? {
        val ids = pool.toSet()
        // Solo el grupo y las criaturas que cuentan: se mide muchas veces.
        val small = c.copy(entries = c.entries.filter { it.category == Category.PLAYER || (it.id in ids && xpByCr[SrdCreatures.effectiveCr(it)] != null) })
        val party = small.entries.count { it.category == Category.PLAYER && !it.archived }
        val foes = small.entries.filter { it.id in ids && it.category != Category.PLAYER }.map { it.id }
        if (party == 0 || foes.isEmpty()) return null
        val most = (party * 2).coerceAtLeast(4)
        fun fits(crew: List<Pair<Int, String>>): Boolean {
            val r = rate(small, crew)
            // Lo más fácil no tiene tope de abajo: que al menos sea la mitad de lo que aguanta.
            return r.difficulty == target && when (target) {
                Difficulty.LOW -> r.xp * 2 >= r.low
                Difficulty.EASY -> r.totalCr * 12 >= r.levels
                else -> true
            }
        }
        repeat(TRIES) {
            val lead = foes.random(random)
            val crew = if (foes.size > 1 && random.nextBoolean()) {
                val other = foes.random(random).takeIf { it != lead } ?: return@repeat
                val n = random.nextInt(1, most)
                (1..most - n).map { listOf(n to lead, it to other) }
            } else (1..most).map { listOf(it to lead) }
            crew.filter(::fits).randomOrNull(random)?.let { return it }
        }
        return null
    }

    private const val TRIES = 200

    /** [creatures] son cantidad y ficha, como los da un bloque Encuentro. Cuentan los PJ que no están archivados. */
    fun rate(c: Campaign, creatures: List<Pair<Int, String>>): EncounterRating {
        val party = c.entries.filter { it.category == Category.PLAYER && !it.archived }
        val rules = rulesOf(c)
        val levels = party.associateWith { it.playerLevel() }
        val known = levels.values.filter { it > 0 }
        val average = if (known.isEmpty()) 0.0 else known.average()
        val budgets = known.map { budget[(it - 1).coerceAtMost(19)] }
        val foes = creatures.mapNotNull { (n, id) -> c.entries.firstOrNull { it.id == id }?.let { n to it } }.filter { it.first > 0 }
        val rated = foes.mapNotNull { (n, e) -> xpByCr[SrdCreatures.effectiveCr(e)]?.let { Triple(n, e, it) } }
        val xp = rated.sumOf { it.first * it.third }
        val (low, moderate, high) = Triple(budgets.sumOf { it.first }, budgets.sumOf { it.second }, budgets.sumOf { it.third })
        val totalCr = rated.sumOf { (n, e, _) -> n * effectiveCr(SrdCreatures.crToNumeric(SrdCreatures.effectiveCr(e)), average) }
        // 2014: nadie por encima de 1.5 veces el nivel promedio. 2024: nadie por encima del nivel del grupo.
        val top = if (rules == EncounterRules.CR_2014) average * 1.5 else (known.maxOrNull() ?: 0).toDouble()
        val tooStrong = rated.map { it.second }.distinctBy { it.id }.filter { SrdCreatures.crToNumeric(SrdCreatures.effectiveCr(it)) > top }
        val difficulty = when {
            known.isEmpty() || rated.isEmpty() -> null
            rules == EncounterRules.XP_2024 -> byBudget(xp, low, moderate, high)
            tooStrong.isNotEmpty() -> Difficulty.IMPOSSIBLE
            else -> byLevels(totalCr, known.sum())
        }
        val warnings = buildList {
            if (difficulty == null) return@buildList
            tooStrong.forEach { add("${it.name} tiene más VD que el nivel del grupo: un golpe suyo puede tirar a alguien.") }
            if (rules == EncounterRules.CR_2014) {
                if (average <= LOW_LEVEL && difficulty == Difficulty.HARD) add("Con personajes de nivel 1 a 4, una pelea difícil puede volverse mortal.")
            } else if (foes.sumOf { it.first } > budgets.size * 2) add("Son más de dos por personaje: pon algunas que caigan rápido.")
        }
        return EncounterRating(
            rules, known.sum(), totalCr, xp, low, moderate, high,
            difficulty = difficulty,
            unrated = foes.map { it.second }.filter { e -> rated.none { it.second.id == e.id } }.map { it.name }.distinct(),
            withoutLevel = levels.filterValues { it == 0 }.keys.map { it.name },
            warnings = warnings,
        )
    }
}
