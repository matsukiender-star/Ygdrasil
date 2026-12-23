package app.odin.ui.combat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.odin.core.Campaign
import app.odin.core.Entry
import app.odin.core.StatBlock
import app.odin.core.applyHeal
import app.odin.core.combat.Combat
import app.odin.core.combat.CombatOps
import app.odin.core.combat.CombatStatus
import app.odin.core.combat.Combatant
import app.odin.core.combat.statsOf
import app.odin.core.effectiveHp
import app.odin.ui.AppState
import app.odin.ui.Tab

/** Estado de la pantalla de combate. Toda escritura pasa por [CombatOps] y se puede deshacer. */
class CombatUi(private val app: AppState) {
    var openId by mutableStateOf<String?>(null); private set
    /** Marcados para recibir daño o curación juntos. */
    var marked by mutableStateOf<Set<String>>(emptySet()); private set
    /** A quién se está viendo a la derecha; null sigue al que tiene el turno. */
    var inspectId by mutableStateOf<String?>(null)
    var adding by mutableStateOf(false)
    /** En modo Mesa, el combate ocupa el lugar del guion. */
    var inMesa by mutableStateOf(false)

    fun reset() { openId = null; marked = emptySet(); inspectId = null; adding = false; inMesa = false }

    /** El abierto o, si no hay, el que está en curso y luego el más nuevo sin terminar. */
    fun current(c: Campaign): Combat? = c.combats.firstOrNull { it.id == openId }
        ?: c.combats.firstOrNull { it.status == CombatStatus.ACTIVE }
        ?: c.combats.lastOrNull { it.status != CombatStatus.FINISHED }

    fun open(id: String) { openId = id; marked = emptySet(); inspectId = null }

    fun create(name: String = "", creatures: List<Pair<Int, String>> = emptyList()) {
        if (app.tableView) return app.notify("En la vista para la mesa no se puede editar")
        val c = app.campaign ?: return
        val cb = CombatOps.fromEncounter(c, name.ifBlank { "Combate ${c.combats.size + 1}" }, creatures)
        app.update { it.copy(combats = it.combats + cb) }
        open(cb.id)
    }

    fun delete(id: String) {
        app.update { c -> c.copy(combats = c.combats.filter { it.id != id }) }
        if (openId == id) reset()
    }

    fun change(key: String? = null, f: (Combat) -> Combat) {
        val id = app.campaign?.let { current(it) }?.id ?: return
        app.update(key) { CombatOps.update(it, id, f) }
    }

    fun changeOne(who: Combatant, key: String? = null, f: (Combatant) -> Combatant) =
        change(key?.let { "combat:${who.id}:$it" }) { cb -> cb.copy(combatants = cb.combatants.map { if (it.id == who.id) f(it) else it }) }

    fun changeStats(who: Combatant, f: (StatBlock) -> StatBlock) {
        val c = app.campaign ?: return
        val id = current(c)?.id ?: return
        val before = c.statsOf(who) ?: return
        val after = f(before)
        val lost = (before.effectiveHp() + before.tempHp) - (after.effectiveHp() + after.tempHp)
        app.update { CombatOps.updateStats(it, id, who.id, f) }
        // En cero ya la perdió: no hay nada que salvar.
        if (lost > 0 && after.effectiveHp() > 0 && who.concentration.isNotEmpty()) notifyChecks(listOf("${who.name} CD ${CombatOps.concentrationDc(lost)}"))
    }

    /** Daño a los marcados; con [half] todos reciben la mitad (salvaron). */
    fun damage(amount: Int, half: Boolean) {
        val c = app.campaign ?: return
        val id = current(c)?.id ?: return
        val r = CombatOps.damage(c, id, marked, amount, if (half) marked else emptySet())
        app.update { r.campaign }
        notifyChecks(r.checks.map { "${it.name} CD ${it.dc}" })
    }

    fun heal(amount: Int) {
        val c = app.campaign ?: return
        val id = current(c)?.id ?: return
        app.update { x -> marked.fold(x) { acc, who -> CombatOps.updateStats(acc, id, who) { it.applyHeal(amount) } } }
    }

    private fun notifyChecks(who: List<String>) {
        if (who.isNotEmpty()) app.notify("Salvación de concentración: ${who.joinToString(", ")}")
    }

    fun mark(who: Combatant, on: Boolean) { marked = if (on) marked + who.id else marked - who.id }
    fun clearMarks() { marked = emptySet() }

    fun add(entry: Entry, count: Int, grouped: Boolean) {
        val c = app.campaign ?: return
        change { CombatOps.add(c, it, entry, count, grouped) }
    }

    fun start() {
        val c = app.campaign ?: return
        val id = current(c)?.id ?: return
        // Solo una pelea corre a la vez; la que estaba en curso queda en pausa donde iba.
        app.update { x ->
            x.copy(combats = x.combats.map {
                when {
                    it.id == id -> CombatOps.start(x, it)
                    it.status == CombatStatus.ACTIVE -> CombatOps.pause(it)
                    else -> it
                }
            })
        }
        openId = id
    }

    /** Alt+↓ y Alt+↑: solo con el combate a la vista y en curso. */
    fun step(delta: Int): Boolean {
        val visible = if (app.sessionUi.mesaActive) inMesa else app.tab == Tab.COMBAT
        val cb = app.campaign?.let { current(it) }
        if (!visible || app.tableView || cb?.status != CombatStatus.ACTIVE) return false
        inspectId = null
        change { if (delta > 0) CombatOps.nextTurn(it) else CombatOps.previousTurn(it) }
        return true
    }
}
