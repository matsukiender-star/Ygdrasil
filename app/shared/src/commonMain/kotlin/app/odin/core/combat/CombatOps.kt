package app.odin.core.combat

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.PartyRest
import app.odin.core.StatBlock
import app.odin.core.applyDamage
import app.odin.core.effectiveHp
import app.odin.core.newId
import app.odin.core.system.SystemRegistry
import app.odin.core.system.computeFor
import app.odin.core.system.rules
import kotlin.random.Random

/** Salvación de Constitución que hay que tirar para no perder la concentración. */
data class ConcentrationCheck(val combatantId: String, val name: String, val dc: Int)

data class DamageResult(val campaign: Campaign, val checks: List<ConcentrationCheck>)

/** Reglas del rastreador de combate. Todo devuelve copias; nada toca la pantalla ni el disco. */
object CombatOps {
    const val LAIR_INITIATIVE = 20

    // ---------- Armar ----------

    /** Un combate con los PJ que no están archivados y las [creatures] de un bloque Encuentro (cantidad y ficha). */
    fun fromEncounter(c: Campaign, name: String, creatures: List<Pair<Int, String>> = emptyList()): Combat {
        val party = c.entries.filter { it.category == Category.PLAYER && !it.archived }
        val withParty = party.fold(Combat(newId("cb"), name.ifBlank { "Combate" })) { cb, e -> add(c, cb, e) }
        return creatures.fold(withParty) { cb, (n, id) -> c.entries.firstOrNull { it.id == id }?.let { add(c, cb, it, n) } ?: cb }
    }

    /** Mete [count] de [entry]. Un PJ entra una sola vez; los demás van numerados (Lobo 1, Lobo 2) y con PG llenos. */
    fun add(c: Campaign, combat: Combat, entry: Entry, count: Int = 1, grouped: Boolean = false): Combat {
        val bonus = c.rules.computeFor(entry)["iniciativa"]?.toInt() ?: 0
        val base = Combatant(newId("ct"), entry.name, entry.id, bonus = bonus, hidden = entry.isPrivate)
        if (entry.category == Category.PLAYER) {
            return if (combat.combatants.any { it.entryId == entry.id }) combat else combat.copy(combatants = combat.combatants + base)
        }
        val fresh = (entry.stats ?: StatBlock()).copy(currentHp = null, tempHp = 0, conditions = emptySet())
        val same = combat.combatants.filter { it.entryId == entry.id }
        val number = Regex(Regex.escape(entry.name) + """ (\d+)""")
        // El que iba solo como "Lobo" pasa a ser "Lobo 1" cuando llega otro.
        val alone = same.singleOrNull { it.name == entry.name }
        val before = if (alone == null) combat.combatants else combat.combatants.map { if (it.id == alone.id) it.copy(name = "${entry.name} 1") else it }
        val last = same.maxOfOrNull { number.matchEntire(it.name)?.groupValues?.get(1)?.toIntOrNull() ?: 1 } ?: 0
        val total = count.coerceIn(1, MAX_COPIES)
        val group = if (grouped && total > 1) newId("gr") else null
        val new = (1..total).map { i ->
            base.copy(id = newId("ct"), name = if (total == 1 && same.isEmpty()) entry.name else "${entry.name} ${last + i}", stats = fresh, group = group)
        }
        return combat.copy(combatants = before + new)
    }

    /** Alguien sin ficha, hecho al momento. */
    fun addQuick(combat: Combat, name: String, hitPoints: Int, armorClass: Int = 10, bonus: Int = 0): Combat = combat.copy(
        combatants = combat.combatants + Combatant(
            newId("ct"), name.ifBlank { "Sin nombre" }, bonus = bonus,
            stats = StatBlock(armorClass = armorClass, hitPoints = hitPoints.coerceAtLeast(1)),
        ),
    )

    fun addLair(combat: Combat): Combat =
        if (combat.combatants.any { it.lair }) combat
        else place(combat, listOf(Combatant(newId("ct"), "Guarida", initiative = LAIR_INITIATIVE, lair = true)))

    /** Saca a uno. Si era su turno y no queda nadie de su grupo, le toca al que sigue. */
    fun remove(combat: Combat, id: String, dead: Set<String> = emptySet()): Combat {
        val who = combat.combatants.firstOrNull { it.id == id } ?: return combat
        val rest = combat.combatants.filter { it.id != id }
        val lastOfTurn = combat.turn == who.turnKey && rest.none { it.turnKey == who.turnKey }
        val moved = if (lastOfTurn) nextTurnExcluding(combat, who.turnKey, dead) else combat
        return moved.copy(combatants = moved.combatants.filter { it.id != id })
    }

    // ---------- Iniciativa y orden ----------

    /** Pone la iniciativa de [id] (y de su grupo) y lo acomoda. No mueve a los demás, así se respetan los empates hechos a mano. */
    fun setInitiative(combat: Combat, id: String, value: Int): Combat {
        val key = combat.combatants.firstOrNull { it.id == id }?.turnKey ?: return combat
        return place(combat, combat.combatants.filter { it.turnKey == key }.map { it.copy(initiative = value) })
    }

    /** Tira por los que todavía no tienen. [skipPlayers] deja a los PJ para que digan su propia tirada. */
    fun rollMissing(c: Campaign, combat: Combat, skipPlayers: Boolean = false, rnd: Random = Random.Default): Combat =
        combat.turns().filter { it.first().initiative == null && !(skipPlayers && it.first().isPlayer(c)) }
            .fold(combat) { cb, turn -> setInitiative(cb, turn.first().id, rollFor(c, turn.first(), rnd)) }

    private fun Combatant.isPlayer(c: Campaign) = c.entries.any { it.id == entryId && it.category == Category.PLAYER }

    private fun rollFor(c: Campaign, who: Combatant, rnd: Random): Int {
        val entry = c.entries.firstOrNull { it.id == who.entryId }
        val formula = c.rules.combate.iniciativa
        return if (entry == null || formula.isBlank()) rnd.nextInt(1, 21) + who.bonus
        else SystemRegistry.eval(c.rules, formula, c.rules.computeFor(entry), rnd).toInt()
    }

    /** Sube o baja una fila entre las que empatan con ella. Fuera del empate no hace nada: para eso se cambia la iniciativa. */
    fun moveTie(combat: Combat, id: String, up: Boolean): Combat {
        val turns = combat.turns().toMutableList()
        val i = turns.indexOfFirst { t -> t.any { it.id == id } }
        val j = if (up) i - 1 else i + 1
        if (i < 0 || j !in turns.indices || turns[i].first().initiative != turns[j].first().initiative) return combat
        turns[i] = turns[j].also { turns[j] = turns[i] }
        return combat.copy(combatants = turns.flatten())
    }

    /** Mete la fila [turn] antes de la primera que va después de ella. Sin iniciativa se queda al final. */
    private fun place(combat: Combat, turn: List<Combatant>): Combat {
        val me = turn.first()
        val others = combat.combatants.filter { it.turnKey != me.turnKey }
        val at = others.indexOfFirst { ORDER.compare(me, it) < 0 }.let { if (it < 0) others.size else it }
        return combat.copy(combatants = others.take(at) + turn + others.drop(at))
    }

    private val ORDER = compareByDescending<Combatant> { it.initiative ?: Int.MIN_VALUE }.thenBy { it.lair }.thenByDescending { it.bonus }

    // ---------- Turnos ----------

    /** Tira lo que falte y empieza la ronda 1; en una pelea en pausa, la retoma donde iba. */
    fun start(c: Campaign, combat: Combat, rnd: Random = Random.Default): Combat {
        if (combat.combatants.isEmpty()) return combat
        if (combat.round > 0) return combat.copy(status = CombatStatus.ACTIVE)
        val ready = rollMissing(c, combat, rnd = rnd)
        val dead = deadIn(c, combat)
        val first = (ready.turns().firstOrNull { canAct(it, dead) } ?: ready.turns().first()).first()
        return beginTurn(ready.copy(round = 1, status = CombatStatus.ACTIVE), first.turnKey)
    }

    /** Empieza o retoma [id]. Solo una pelea corre a la vez: la que estaba en curso queda en pausa donde iba. */
    fun play(c: Campaign, id: String, rnd: Random = Random.Default): Campaign {
        val cb = c.combats.firstOrNull { it.id == id } ?: return c
        val others = c.combats.filter { it.id != id }.map { if (it.status == CombatStatus.ACTIVE) pause(it) else it }
        // Va al final de la lista: con varias en pausa, a los jugadores se les enseña la última que se jugó.
        return c.copy(combats = others + start(c, cb, rnd))
    }

    fun pause(combat: Combat): Combat = combat.copy(status = CombatStatus.PAUSED)

    fun finish(combat: Combat): Combat = combat.copy(status = CombatStatus.FINISHED, turn = null)

    /** Los PJ que ya murieron (tres salvaciones falladas), por id de combatiente. */
    fun deadIn(c: Campaign, combat: Combat): Set<String> {
        val dead = c.entries.filter { it.player?.deathSaves?.isDead == true }.mapTo(HashSet()) { it.id }
        return combat.combatants.filter { it.stats == null && it.entryId in dead }.mapTo(HashSet()) { it.id }
    }

    /** Pasa al siguiente. Se salta a las criaturas caídas y a los [dead], pero no a un PJ a 0 PG: tira su salvación de muerte. */
    fun nextTurn(combat: Combat, dead: Set<String> = emptySet()): Combat = nextTurnExcluding(combat, null, dead)

    /** Regresa un turno, por si se picó de más. No deshace lo que pasó en él. */
    fun previousTurn(combat: Combat, dead: Set<String> = emptySet()): Combat {
        val turns = combat.turns()
        val now = turns.indexOfFirst { it.first().turnKey == combat.turn }
        if (now < 0) return combat
        for (step in 1..turns.size) {
            val i = now - step
            if (i < 0 && combat.round <= 1) return combat
            val t = turns[i.mod(turns.size)]
            if (canAct(t, dead)) return combat.copy(turn = t.first().turnKey, round = if (i < 0) combat.round - 1 else combat.round)
        }
        return combat
    }

    private fun nextTurnExcluding(combat: Combat, gone: String?, dead: Set<String>): Combat {
        val turns = combat.turns()
        val now = turns.indexOfFirst { it.first().turnKey == combat.turn }
        if (now < 0) return combat
        for (step in 1..turns.size) {
            val i = now + step
            val t = turns[i % turns.size]
            if (t.first().turnKey == gone || !canAct(t, dead)) continue
            return beginTurn(if (i >= turns.size) combat.copy(round = combat.round + 1) else combat, t.first().turnKey)
        }
        return if (gone == null) combat else combat.copy(turn = null)
    }

    private fun canAct(turn: List<Combatant>, dead: Set<String>) = turn.any { it.id !in dead && (it.stats == null || it.stats.effectiveHp() > 0) }

    /** Al empezar su turno recupera la reacción y las acciones legendarias. */
    private fun beginTurn(combat: Combat, key: String): Combat = combat.copy(
        turn = key,
        combatants = combat.combatants.map { if (it.turnKey == key) it.copy(reactionUsed = false, legendaryUsed = 0) else it },
    )

    /** Al que acaba su turno le baja una ronda a sus estados con duración. Regresa también los que se le quitaron ("Kael: Aturdido"). */
    fun endTurn(c: Campaign, combatId: String): Pair<Campaign, List<String>> {
        val cb = c.combats.firstOrNull { it.id == combatId && it.status == CombatStatus.ACTIVE } ?: return c to emptyList()
        val over = mutableListOf<String>()
        val out = cb.combatants.filter { it.turnKey == cb.turn && it.timers.isNotEmpty() }.fold(c) { acc, who ->
            val gone = who.timers.filterValues { it <= 1 }.keys
            over += gone.map { "${who.name}: $it" }
            val ticked = updateOne(acc, combatId, who.id) { it.copy(timers = who.timers.filterValues { n -> n > 1 }.mapValues { (_, n) -> n - 1 }) }
            if (gone.isEmpty()) ticked else updateStats(ticked, combatId, who.id) { it.copy(conditions = it.conditions - gone) }
        }
        return out to over
    }

    // ---------- PG y estados (en la campaña, porque los de un PJ viven en su ficha) ----------

    fun update(c: Campaign, combatId: String, change: (Combat) -> Combat): Campaign =
        c.copy(combats = c.combats.map { if (it.id == combatId) change(it) else it })

    fun updateOne(c: Campaign, combatId: String, id: String, change: (Combatant) -> Combatant): Campaign =
        update(c, combatId) { cb -> cb.copy(combatants = cb.combatants.map { if (it.id == id) change(it) else it }) }

    /** Cambia PG o estados de uno, esté donde esté guardado. Al llegar a 0 PG pierde la concentración. */
    fun updateStats(c: Campaign, combatId: String, id: String, change: (StatBlock) -> StatBlock): Campaign {
        val who = c.combats.firstOrNull { it.id == combatId }?.combatants?.firstOrNull { it.id == id } ?: return c
        val next = change(c.statsOf(who) ?: return c)
        val saved = if (who.stats != null) updateOne(c, combatId, id) { it.copy(stats = next) }
        else c.copy(entries = c.entries.map { if (it.id == who.entryId) PartyRest.settled(it.copy(stats = next)) else it })
        return updateOne(saved, combatId, id) {
            it.copy(concentration = if (next.effectiveHp() > 0) it.concentration else "", timers = it.timers.filterKeys { s -> s in next.conditions })
        }
    }

    fun concentrationDc(damage: Int): Int = maxOf(10, damage / 2)

    /** Daño a varios de un golpe; los de [half] salvaron y reciben la mitad (hacia abajo). */
    fun damage(c: Campaign, combatId: String, ids: Collection<String>, amount: Int, half: Set<String> = emptySet()): DamageResult {
        var out = c
        val checks = mutableListOf<ConcentrationCheck>()
        for (id in ids.distinct()) {
            val dealt = if (id in half) amount / 2 else amount
            if (dealt <= 0) continue
            val pj = out.combats.firstOrNull { it.id == combatId }?.combatants?.firstOrNull { it.id == id && it.stats == null }?.entryId
            // Al PJ se le pega en su ficha, donde un golpe a 0 PG cuenta como salvación fallada; luego se revisa su concentración.
            if (pj != null) out = out.copy(entries = out.entries.map { if (it.id == pj) PartyRest.hurt(it, dealt) else it })
            out = updateStats(out, combatId, id) { if (pj != null) it else it.applyDamage(dealt) }
            val who = out.combats.firstOrNull { it.id == combatId }?.combatants?.firstOrNull { it.id == id } ?: continue
            if (who.concentration.isNotEmpty()) checks += ConcentrationCheck(id, who.name, concentrationDc(dealt))
        }
        return DamageResult(out, checks)
    }

    /** Al borrar la ficha de un PJ que está peleando, el combate se queda con una copia de sus PG. */
    fun keepStatsOf(c: Campaign, entryId: String): List<Combat> {
        val stats = c.entries.firstOrNull { it.id == entryId }?.stats ?: StatBlock()
        return c.combats.map { cb ->
            cb.copy(combatants = cb.combatants.map { if (it.entryId == entryId) it.copy(entryId = null, stats = it.stats ?: stats) else it })
        }
    }

    private const val MAX_COPIES = 50
}
