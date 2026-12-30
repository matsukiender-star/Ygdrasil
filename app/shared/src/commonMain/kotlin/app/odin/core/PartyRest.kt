package app.odin.core

import app.odin.core.system.Formula
import app.odin.core.system.FormulaEnv
import app.odin.core.system.FormulaFunction
import app.odin.core.system.Recurso
import app.odin.core.system.SystemTemplate
import app.odin.core.system.computeFor
import app.odin.core.system.rules
import kotlin.math.floor

/**
 * Descansos, dados de golpe, salvaciones de muerte, inspiración y recursos de los PJ.
 * Son funciones puras: reciben la campaña y devuelven una nueva, leyendo `descansos` y `recursos`
 * desde la plantilla del sistema (`c.rules`), sin reglas de 5e fijas en el código.
 */
object PartyRest {

    // ---- consulta de recursos ----

    const val HIT_DICE = "dados_golpe"
    const val INSPIRATION = "inspiracion"

    /** Lo que se cuenta con usos en la mesa: los recursos de la plantilla con máximo y los propios del PJ. Dados de golpe e inspiración van aparte. */
    fun counters(rules: SystemTemplate, entry: Entry): List<Recurso> =
        (rules.recursos + entry.player?.resources.orEmpty())
            .filter { it.id != HIT_DICE && it.id != INSPIRATION && it.maximo.isNotBlank() && it.nombre.isNotBlank() }

    /** Máximo del recurso [resourceId] según la plantilla o `entry.sheet["<id>.max"]`, o null si no tiene tope. */
    fun resourceMax(rules: SystemTemplate, entry: Entry, resourceId: String): Int? {
        entry.player?.resources?.firstOrNull { it.id == resourceId }?.let { own ->
            // El máximo lo escribe la persona: si no se entiende, vale 0 en lugar de tirar la pantalla.
            return runCatching { floor(evalFormula(rules, entry, own.maximo)).toInt() }.getOrDefault(0).coerceAtLeast(0)
        }
        val def = rules.recursos.firstOrNull { it.id == resourceId }
        if (def != null && def.maximo.isNotBlank()) {
            return floor(evalFormula(rules, entry, def.maximo)).toInt().coerceAtLeast(0)
        }
        return entry.sheet["$resourceId.max"]?.toIntOrNull()?.coerceAtLeast(0)
    }

    /** Unidades gastadas actualmente del recurso [resourceId]. */
    fun resourceUsed(entry: Entry, resourceId: String): Int =
        entry.player?.resourcesUsed?.get(resourceId)?.coerceAtLeast(0) ?: 0

    /** Unidades disponibles del recurso [resourceId], o null si no tiene máximo definido. */
    fun resourceRemaining(rules: SystemTemplate, entry: Entry, resourceId: String): Int? =
        resourceMax(rules, entry, resourceId)?.let { (it - resourceUsed(entry, resourceId)).coerceAtLeast(0) }

    // ---- gastar y recuperar recursos ----

    fun spendResource(
        c: Campaign,
        entryId: String,
        resourceId: String,
        amount: Int = 1,
        now: Long,
        rules: SystemTemplate = c.rules,
    ): Campaign {
        require(amount > 0) { "La cantidad debe ser mayor que cero" }
        val (e, p) = requirePlayer(c, entryId)
        val max = resourceMax(rules, e, resourceId)
        val used = resourceUsed(e, resourceId)
        if (max != null) {
            require(used + amount <= max) { "No quedan suficientes usos de $resourceId" }
        }
        val next = p.copy(resourcesUsed = p.resourcesUsed + (resourceId to (used + amount)))
        return CampaignOps.upsertEntry(c, e.copy(player = next), now)
    }

    fun restoreResource(
        c: Campaign,
        entryId: String,
        resourceId: String,
        amount: Int = 1,
        now: Long,
        rules: SystemTemplate = c.rules,
    ): Campaign {
        require(amount > 0) { "La cantidad debe ser mayor que cero" }
        val (e, p) = requirePlayer(c, entryId)
        val max = resourceMax(rules, e, resourceId)
        val used = resourceUsed(e, resourceId).let { u -> if (max != null) minOf(u, max) else u }
        val nextUsed = (used - amount).coerceAtLeast(0)
        val nextMap = if (nextUsed == 0) p.resourcesUsed - resourceId else p.resourcesUsed + (resourceId to nextUsed)
        return CampaignOps.upsertEntry(c, e.copy(player = p.copy(resourcesUsed = nextMap)), now)
    }

    // ---- curación, daño y salvaciones de muerte ----

    /** Cura [amount] PG (sin pasar del máximo) y borra las salvaciones de muerte. */
    fun heal(c: Campaign, entryId: String, amount: Int, now: Long): Campaign {
        val (e, p) = requirePlayer(c, entryId)
        if (amount <= 0) return c
        val nextStats = (e.stats ?: StatBlock()).applyHeal(amount)
        val nextPlayer = p.copy(deathSaves = DeathSaves())
        return CampaignOps.upsertEntry(c, e.copy(stats = nextStats, player = nextPlayer), now)
    }

    /** Aplica [amount] de daño; si el PJ ya estaba a 0 PG y no lo absorbieron los PG temporales, suma 1 fallo. */
    fun damage(c: Campaign, entryId: String, amount: Int, now: Long): Campaign =
        CampaignOps.upsertEntry(c, hurt(requirePlayer(c, entryId).first, amount), now)

    /**
     * Lo mismo, sobre la ficha suelta. Quien no es PJ solo pierde PG.
     * Daño masivo: si lo que sobra al llegar a 0 PG iguala o pasa su máximo, muere al instante.
     */
    fun hurt(e: Entry, amount: Int): Entry {
        val stats = e.stats ?: StatBlock()
        if (amount <= 0) return e
        val next = e.copy(stats = stats.applyDamage(amount))
        val p = e.player ?: return next
        val left = amount - stats.tempHp.coerceAtLeast(0) - stats.effectiveHp()
        val fails = when {
            left <= 0 -> 0
            left >= stats.hitPoints && stats.hitPoints > 0 -> 3
            stats.effectiveHp() > 0 -> 0
            else -> 1
        }
        if (fails == 0) return next
        val ds = if (p.deathSaves.isStable) DeathSaves() else p.deathSaves
        return next.copy(player = p.copy(deathSaves = ds.copy(failures = (ds.failures + fails).coerceAtMost(3))))
    }

    /** [e] con los PG y las salvaciones que salen de la ventana de PG. */
    fun withHp(e: Entry, stats: StatBlock, saves: DeathSaves?): Entry =
        e.copy(stats = stats, player = if (saves == null) e.player else e.player?.copy(deathSaves = saves))

    /** Con PG no hay salvaciones de muerte pendientes: se borran por cualquier camino que lo cure. */
    fun settled(e: Entry): Entry {
        val p = e.player ?: return e
        return if (p.deathSaves == DeathSaves() || (e.stats ?: return e).effectiveHp() <= 0) e else e.copy(player = p.copy(deathSaves = DeathSaves()))
    }

    /**
     * Registra una tirada de salvación de muerte con el resultado del d20:
     * 20 vuelve con 1 PG y borra salvaciones; 1 suma 2 fallos; 10..19 suma 1 éxito; 2..9 suma 1 fallo.
     */
    fun deathSave(c: Campaign, entryId: String, d20: Int, now: Long): Campaign {
        require(d20 in 1..20) { "La tirada debe estar entre 1 y 20" }
        val (e, p) = requirePlayer(c, entryId)
        val stats = e.stats ?: StatBlock()
        require(stats.effectiveHp() == 0) { "${e.name} no está a 0 PG" }
        val ds = p.deathSaves
        if (ds.isDead || ds.isStable) return c

        val updated = when {
            d20 == 20 -> e.copy(
                stats = stats.copy(currentHp = 1.coerceAtMost(stats.hitPoints.coerceAtLeast(1))),
                player = p.copy(deathSaves = DeathSaves()),
            )
            d20 == 1 -> e.copy(player = p.copy(deathSaves = ds.copy(failures = (ds.failures + 2).coerceAtMost(3))))
            d20 >= 10 -> e.copy(player = p.copy(deathSaves = ds.copy(successes = (ds.successes + 1).coerceAtMost(3))))
            else -> e.copy(player = p.copy(deathSaves = ds.copy(failures = (ds.failures + 1).coerceAtMost(3))))
        }
        return CampaignOps.upsertEntry(c, updated, now)
    }

    fun resetDeathSaves(c: Campaign, entryId: String, now: Long): Campaign {
        val (e, p) = requirePlayer(c, entryId)
        return CampaignOps.upsertEntry(c, e.copy(player = p.copy(deathSaves = DeathSaves())), now)
    }

    // ---- dados de golpe ----

    /**
     * Gasta un dado de golpe del recurso [resourceId] y, si [rollResult] > 0, cura esos PG.
     * Si [rollResult] <= 0, se gasta el dado pero no se cura ni se borran salvaciones de muerte.
     */
    fun spendHitDie(
        c: Campaign,
        entryId: String,
        rollResult: Int,
        now: Long,
        resourceId: String = HIT_DICE,
        rules: SystemTemplate = c.rules,
    ): Campaign {
        val afterSpend = spendResource(c, entryId, resourceId, 1, now, rules)
        return if (rollResult > 0) heal(afterSpend, entryId, rollResult, now) else afterSpend
    }

    // ---- descansos ----

    /** Aplica el descanso [restId] a un PJ leyendo `descansos` y `recursos` de [rules]. */
    fun rest(
        c: Campaign,
        entryId: String,
        restId: String,
        now: Long,
        rules: SystemTemplate = c.rules,
    ): Campaign {
        val descanso = rules.descansos.firstOrNull { it.id == restId }
            ?: throw IllegalArgumentException("No existe el descanso \"$restId\" en ${rules.nombre}")
        val (initialEntry, player) = requirePlayer(c, entryId)
        // Un muerto no despierta por dormir.
        if (player.deathSaves.isDead) return c

        // Combinar recargas declaradas en recursos con las devoluciones explícitas del descanso (las del descanso ganan).
        val recoveries = LinkedHashMap<String, String>()
        for (r in rules.recursos + player.resources) {
            if (restId in r.recarga) recoveries[r.id] = "todo"
        }
        for (rec in descanso.devuelve) {
            recoveries[rec.que] = rec.cuanto.ifBlank { "todo" }
        }

        var acc = c
        val slotRecoveries = LinkedHashMap<Int, String>()

        for ((que, cuanto) in recoveries) {
            val slotLevel = que.removePrefix("ranura_").takeIf { it != que }?.toIntOrNull()
            when {
                que == "hp" -> {
                    val (e, p) = requirePlayer(acc, entryId)
                    val stats = e.stats ?: StatBlock()
                    when (cuanto) {
                        "todo" -> {
                            val nextStats = stats.copy(currentHp = stats.hitPoints.coerceAtLeast(0), tempHp = 0)
                            acc = CampaignOps.upsertEntry(
                                acc,
                                e.copy(stats = nextStats, player = p.copy(deathSaves = DeathSaves())),
                                now,
                            )
                        }
                        "mitad" -> {
                            val amount = if (stats.hitPoints > 0) maxOf(1, stats.hitPoints / 2) else 0
                            if (amount > 0) acc = heal(acc, entryId, amount, now)
                        }
                        else -> {
                            val amount = floor(evalFormula(rules, e, cuanto)).toInt().coerceAtLeast(0)
                            if (amount > 0) acc = heal(acc, entryId, amount, now)
                        }
                    }
                }
                slotLevel != null && slotLevel > 0 -> {
                    slotRecoveries[slotLevel] = cuanto
                }
                else -> {
                    val (e, _) = requirePlayer(acc, entryId)
                    val used = resourceUsed(e, que)
                    if (used > 0) {
                        val amount = when (cuanto) {
                            "todo" -> used
                            "mitad" -> {
                                val max = resourceMax(rules, e, que)
                                if (max != null) (if (max > 0) maxOf(1, max / 2) else 0)
                                else maxOf(1, used / 2)
                            }
                            else -> floor(evalFormula(rules, e, cuanto)).toInt().coerceAtLeast(0)
                        }
                        if (amount > 0) {
                            acc = restoreResource(acc, entryId, que, amount, now, rules)
                        }
                    }
                }
            }
        }

        if (slotRecoveries.isNotEmpty()) {
            val spellcasting = initialEntry.player?.spellcasting
            if (spellcasting != null) {
                val allUsedRecoveredFully = spellcasting.used.keys.all { lvl -> slotRecoveries[lvl] == "todo" }
                if (allUsedRecoveredFully && (spellcasting.used.isNotEmpty() || slotRecoveries.values.any { it == "todo" })) {
                    acc = PlayerOps.longRest(acc, entryId, now)
                } else {
                    for ((lvl, cuanto) in slotRecoveries) {
                        val used = spellcasting.used[lvl] ?: 0
                        if (used <= 0) continue
                        val maxSlots = spellcasting.slots[lvl] ?: 0
                        val amount = when (cuanto) {
                            "todo" -> used
                            "mitad" -> if (maxSlots > 0) maxOf(1, maxSlots / 2) else maxOf(1, used / 2)
                            else -> floor(evalFormula(rules, initialEntry, cuanto)).toInt().coerceAtLeast(0)
                        }
                        repeat(minOf(amount, used)) {
                            acc = PlayerOps.restoreSlot(acc, entryId, lvl, now)
                        }
                    }
                }
            }
        }

        return acc
    }

    /** Aplica el descanso [restId] a todos los PJ activos (no archivados) de la campaña. */
    fun restParty(
        c: Campaign,
        restId: String,
        now: Long,
        rules: SystemTemplate = c.rules,
    ): Campaign {
        rules.descansos.firstOrNull { it.id == restId }
            ?: throw IllegalArgumentException("No existe el descanso \"$restId\" en ${rules.nombre}")
        return c.entries
            .filter { it.category == Category.PLAYER && !it.archived && it.player != null }
            .fold(c) { acc, e -> rest(acc, e.id, restId, now, rules) }
    }

    // ---- interno ----

    private fun requirePlayer(c: Campaign, entryId: String): Pair<Entry, PlayerProfile> {
        val e = c.entries.firstOrNull { it.id == entryId }
            ?: throw IllegalArgumentException("La ficha ya no existe")
        val p = e.player ?: throw IllegalArgumentException("${e.name} no es un PJ")
        return e to p
    }

    private fun evalFormula(rules: SystemTemplate, entry: Entry, source: String): Double {
        val values = rules.computeFor(entry)
        val fns = rules.funciones.associate { it.nombre to FormulaFunction(it.parametros, Formula.parse(it.formula)) }
        return Formula.parse(source).average(FormulaEnv(values, fns))
    }
}
