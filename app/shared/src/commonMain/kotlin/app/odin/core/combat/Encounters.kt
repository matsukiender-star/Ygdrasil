package app.odin.core.combat

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.SrdCreatures
import app.odin.core.playerLevel

/** PX por valor de desafío (SRD 5.1 y 5.2.1, CC-BY-4.0: es la misma tabla). */
val xpByCr: Map<String, Int> = mapOf(
    "0" to 10, "1/8" to 25, "1/4" to 50, "1/2" to 100, "1" to 200, "2" to 450, "3" to 700, "4" to 1100, "5" to 1800,
    "6" to 2300, "7" to 2900, "8" to 3900, "9" to 5000, "10" to 5900, "11" to 7200, "12" to 8400, "13" to 10000,
    "14" to 11500, "15" to 13000, "16" to 15000, "17" to 18000, "18" to 20000, "19" to 22000, "20" to 25000,
    "21" to 33000, "22" to 41000, "23" to 50000, "24" to 62000, "25" to 75000, "26" to 90000, "27" to 105000,
    "28" to 120000, "29" to 135000, "30" to 155000,
)

enum class Difficulty(val label: String) { LOW("Baja"), MODERATE("Moderada"), HIGH("Alta"), BEYOND("Más que alta") }

/** Qué tan duro es un encuentro para el grupo. Los topes son los del grupo entero. */
data class EncounterRating(
    val xp: Int, val low: Int, val moderate: Int, val high: Int,
    /** Null si ninguna criatura tiene VD o si ningún PJ tiene nivel. */
    val difficulty: Difficulty?,
    /** Criaturas sin VD: no se pueden contar. */
    val unrated: List<String>,
    /** PJ sin nivel: no aportan al presupuesto. */
    val withoutLevel: List<String>,
    val warnings: List<String>,
)

/** Presupuesto de PX por encuentro del SRD 5.2.1 (CC-BY-4.0). */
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

    /** [creatures] son cantidad y ficha, como los da un bloque Encuentro. Cuentan los PJ que no están archivados. */
    fun rate(c: Campaign, creatures: List<Pair<Int, String>>): EncounterRating {
        val party = c.entries.filter { it.category == Category.PLAYER && !it.archived }
        val levels = party.associateWith { it.playerLevel() }
        val budgets = levels.values.filter { it > 0 }.map { budget[(it - 1).coerceAtMost(19)] }
        val foes = creatures.mapNotNull { (n, id) -> c.entries.firstOrNull { it.id == id }?.let { n to it } }.filter { it.first > 0 }
        val rated = foes.mapNotNull { (n, e) -> xpByCr[SrdCreatures.effectiveCr(e)]?.let { Triple(n, e, it) } }
        val xp = rated.sumOf { it.first * it.third }
        val (low, moderate, high) = Triple(budgets.sumOf { it.first }, budgets.sumOf { it.second }, budgets.sumOf { it.third })
        val top = levels.values.maxOrNull() ?: 0
        val warnings = buildList {
            if (budgets.isEmpty() || rated.isEmpty()) return@buildList
            rated.map { it.second }.distinctBy { it.id }.filter { SrdCreatures.crToNumeric(SrdCreatures.effectiveCr(it)) > top }
                .forEach { add("${it.name} tiene más VD que el nivel del grupo: un golpe suyo puede tirar a alguien.") }
            if (foes.sumOf { it.first } > budgets.size * 2) add("Son más de dos por personaje: pon algunas que caigan rápido.")
        }
        return EncounterRating(
            xp, low, moderate, high,
            difficulty = when {
                budgets.isEmpty() || rated.isEmpty() -> null
                xp <= low -> Difficulty.LOW
                xp <= moderate -> Difficulty.MODERATE
                xp <= high -> Difficulty.HIGH
                else -> Difficulty.BEYOND
            },
            unrated = foes.map { it.second }.filter { e -> rated.none { it.second.id == e.id } }.map { it.name }.distinct(),
            withoutLevel = levels.filterValues { it == 0 }.keys.map { it.name },
            warnings = warnings,
        )
    }
}
