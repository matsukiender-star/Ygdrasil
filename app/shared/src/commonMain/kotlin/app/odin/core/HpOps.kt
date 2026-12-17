package app.odin.core

/** Estados estándar de 5e (SRD 5.1) en español. */
val standardConditions: List<String> = listOf(
    "Agarrado", "Asustado", "Aturdido", "Cegado", "Derribado",
    "Envenenado", "Hechizado", "Incapacitado", "Inconsciente", "Invisible",
    "Paralizado", "Petrificado", "Restringido", "Sordo", "Agotamiento",
)

/** PG actuales efectivos: si [StatBlock.currentHp] es null (ficha vieja), usa el máximo [StatBlock.hitPoints]. */
fun StatBlock.effectiveHp(): Int = (currentHp ?: hitPoints).coerceIn(0, hitPoints.coerceAtLeast(0))

/** Aplica [amount] de daño: primero consume [StatBlock.tempHp] y el resto baja de los PG actuales hasta 0. */
fun StatBlock.applyDamage(amount: Int): StatBlock {
    if (amount <= 0) return this
    val absorbed = minOf(tempHp.coerceAtLeast(0), amount)
    val rest = amount - absorbed
    val nextHp = (effectiveHp() - rest).coerceAtLeast(0)
    return copy(currentHp = nextHp, tempHp = (tempHp - absorbed).coerceAtLeast(0))
}

/** Aplica [amount] de curación sin pasar del máximo [StatBlock.hitPoints]. */
fun StatBlock.applyHeal(amount: Int): StatBlock {
    if (amount <= 0) return this
    val nextHp = (effectiveHp() + amount).coerceAtMost(hitPoints.coerceAtLeast(0))
    return copy(currentHp = nextHp)
}

/** Fija los PG temporales (nunca negativos). */
fun StatBlock.withTempHp(amount: Int): StatBlock = copy(tempHp = amount.coerceAtLeast(0))

/** Alterna un estado activo en la ficha. */
fun StatBlock.toggleCondition(condition: String): StatBlock =
    copy(conditions = if (condition in conditions) conditions - condition else conditions + condition)
