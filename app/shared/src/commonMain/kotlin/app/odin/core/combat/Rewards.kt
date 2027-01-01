package app.odin.core.combat

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.SrdCreatures
import app.odin.core.effectiveHp
import app.odin.core.playerLevel

/** PX totales para llegar a cada nivel, del 2 al 20 (SRD 5.1, CC-BY-4.0). */
private val xpForLevel = listOf(
    300, 900, 2700, 6500, 14000, 23000, 34000, 48000, 64000, 85000, 100000, 120000, 140000, 165000, 195000, 225000, 265000, 305000, 355000,
)

/** Experiencia de una pelea. */
object Rewards {
    fun levelFor(xp: Int): Int = 1 + xpForLevel.count { xp >= it }

    /** Las criaturas y NPC que quedaron a 0 PG. No se sabe de qué lado peleaban: el DM ajusta el total. */
    fun fallen(cb: Combat): List<Combatant> = cb.combatants.filter { (it.stats ?: return@filter false).effectiveHp() <= 0 }

    /** PX de los que cayeron. Los que no tienen valor de desafío no suman. */
    fun earned(cb: Combat): Int = fallen(cb)
        .sumOf { xpByCr[SrdCreatures.effectiveCr(Entry(it.id, Category.CREATURE, it.name, stats = it.stats))] ?: 0 }

    /** Los PJ que pelearon. Los muertos también cuentan: el DM decide si les toca. */
    fun party(c: Campaign, cb: Combat): List<Entry> =
        cb.combatants.mapNotNull { who -> c.entries.firstOrNull { it.id == who.entryId && who.stats == null && it.player != null } }

    /** Reparte [total] en partes iguales, hacia abajo, entre los PJ que pelearon. */
    fun share(c: Campaign, cb: Combat, total: Int): Campaign {
        val ids = party(c, cb).mapTo(HashSet()) { it.id }
        val each = if (ids.isEmpty()) 0 else total / ids.size
        if (each <= 0) return c
        return c.copy(entries = c.entries.map { e -> if (e.id in ids) e.copy(player = e.player!!.let { it.copy(xp = it.xp + each) }) else e })
    }

    /** Los que con [each] PX más ya alcanzan un nivel mayor al que tienen, y cuál. */
    fun levelUps(party: List<Entry>, each: Int): List<Pair<String, Int>> =
        party.map { Triple(it.name, it.playerLevel(), levelFor(it.player!!.xp + each)) }.filter { (_, now, next) -> now in 1 until next }.map { it.first to it.third }
}
