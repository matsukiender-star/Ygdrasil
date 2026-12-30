package app.odin.ui.combat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.odin.core.Campaign
import app.odin.core.DeathSaves
import app.odin.core.Entry
import app.odin.core.StatBlock
import app.odin.core.applyHeal
import app.odin.core.notebook.Block
import app.odin.core.notebook.BlockMark
import app.odin.core.notebook.BlockState
import app.odin.core.notebook.Blocks
import app.odin.core.notebook.Page
import app.odin.core.combat.Combat
import app.odin.core.combat.CombatOps
import app.odin.core.combat.applyHpText
import app.odin.core.combat.CombatStatus
import app.odin.core.combat.Rewards
import app.odin.core.combat.Combatant
import app.odin.core.combat.statsOf
import app.odin.core.effectiveHp
import app.odin.ui.AppState
import app.odin.ui.DAMAGE_LABEL

/** Estado del combate que se juega dentro de un bloque Encuentro. Toda escritura pasa por [CombatOps] y se puede deshacer. */
class CombatUi(private val app: AppState) {
    var openId by mutableStateOf<String?>(null); private set
    /** Marcados para recibir daño o curación juntos. */
    var marked by mutableStateOf<Set<String>>(emptySet()); private set
    /** Se está eligiendo a varios: solo entonces salen las casillas. */
    var selecting by mutableStateOf(false); private set
    fun select(on: Boolean) { selecting = on; marked = emptySet() }
    /** Lo que se acaba de tirar y todavía está a la vista en la bandeja: el daño por repartir y con cuánto pegó. */
    val rolledDamage: Int? get() = app.rolls.lastOrNull { it.label.endsWith(DAMAGE_LABEL) }?.total?.takeIf { it > 0 }
    val rolledAttack: Int? get() = if (rolledDamage == null) null else app.rolls.firstOrNull { it.label.endsWith(": ataque") }?.total
    /** Qué renglón está abierto con sus tiradas; null sigue al que tiene el turno y "" es ninguno. */
    var inspectId by mutableStateOf<String?>(null)
    var adding by mutableStateOf(false)
    /** Segunda ventana con la pelea para los jugadores (solo en computadora). */
    var playersWindow by mutableStateOf(false)

    /** Turnos y PG en una ventana suelta para el DM (solo en computadora). */
    var turnsWindow by mutableStateOf(false)

    fun reset() { openId = null; turnsWindow = false; select(false); inspectId = null; adding = false; playersWindow = false; buildingId = null; rewardingId = null }

    /** El abierto o, si no hay, el que está en curso y luego el más nuevo sin terminar. */
    fun current(c: Campaign): Combat? = c.combats.firstOrNull { it.id == openId }
        ?: c.combats.firstOrNull { it.status == CombatStatus.ACTIVE }
        ?: c.combats.lastOrNull { it.status != CombatStatus.FINISHED }

    fun open(id: String) { openId = id; select(false); inspectId = null }

    /** El que se juega en ese bloque, si no ha terminado. */
    fun ofBlock(c: Campaign, blockId: String?): Combat? =
        blockId?.let { id -> c.combats.lastOrNull { it.blockId == id && it.status != CombatStatus.FINISHED } }

    /** Bloque de la Libreta que se está armando. Vive aquí porque el editor se redibuja cuando el bloque recibe su id. */
    var buildingId by mutableStateOf<String?>(null)

    fun build(page: Page, block: Block.Callout, flush: () -> Unit) { buildingId = saved(page, block, flush)?.id }

    /** Guarda la página y devuelve el bloque ya con su id; uno nuevo se busca por su texto. */
    private fun saved(page: Page, block: Block.Callout, flush: () -> Unit): Block.Callout? {
        flush()
        val body = app.campaign?.pages?.firstOrNull { it.id == page.id }?.body.orEmpty()
        return Blocks.parse(body).filterIsInstance<Block.Callout>()
            .firstOrNull { it.id != null && if (block.id != null) it.id == block.id else it.kind == block.kind && it.title == block.title && it.content.trim() == block.content.trim() }
            .also { if (it == null) app.notify("La página no se pudo guardar; intenta otra vez") }
    }

    /** Desde la Libreta: entra a Mesa en ese bloque y empieza su pelea o retoma la que tenía. */
    fun playFromPage(page: Page, block: Block.Callout, flush: () -> Unit) {
        if (app.tableView) return app.notify("En la vista para la mesa no se puede editar")
        val b = saved(page, block, flush) ?: return
        val id = b.id ?: return
        val c = app.campaign ?: return
        app.sessionUi.startPage(page, id)
        ofBlock(c, id)?.let { return open(it.id) }
        // Pelearlo otra vez: si ya estaba jugado, se le quita la palomita.
        if (id in app.sessionUi.marks(c)) app.sessionUi.setMark(id, null)
        create(b.title, Blocks.encounterCreatures(b, c), id)
    }

    /** Pelea por terminar, con sus PX por repartir. */
    var rewardingId by mutableStateOf<String?>(null)

    /** Si cayó alguien que da PX, primero se pregunta cómo repartirlos. */
    fun askToFinish(c: Campaign, cb: Combat) {
        if (Rewards.earned(cb) > 0 && Rewards.party(c, cb).isNotEmpty()) rewardingId = cb.id else finish(cb)
    }

    /** Termina la pelea, reparte [xp] entre los PJ y deja su bloque como jugado. */
    fun finish(cb: Combat, xp: Int = 0) {
        rewardingId = null
        open(cb.id)
        app.update { c -> CombatOps.update(Rewards.share(c, cb, xp), cb.id, CombatOps::finish) }
        app.sessionUi.setMark(cb.blockId ?: return, BlockMark(BlockState.RESOLVED, "${cb.round} ${if (cb.round == 1) "ronda" else "rondas"}"))
    }

    fun create(name: String = "", creatures: List<Pair<Int, String>> = emptyList(), blockId: String? = null) {
        if (app.tableView) return app.notify("En la vista para la mesa no se puede editar")
        val c = app.campaign ?: return
        val cb = CombatOps.fromEncounter(c, name.ifBlank { "Combate ${c.combats.size + 1}" }, creatures).copy(blockId = blockId)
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

    /** Lo guardado en la ventana de PG. [saves] son las salvaciones de muerte de un PJ, que viven en su ficha. */
    fun changeStats(who: Combatant, saves: DeathSaves? = null, f: (StatBlock) -> StatBlock) {
        val c = app.campaign ?: return
        val id = current(c)?.id ?: return
        val before = c.statsOf(who) ?: return
        val after = f(before)
        val lost = (before.effectiveHp() + before.tempHp) - (after.effectiveHp() + after.tempHp)
        app.update { x ->
            val e = x.entries.firstOrNull { it.id == who.entryId }?.takeIf { who.stats == null && saves != null }
            val saved = if (e == null) x else x.copy(entries = x.entries.map { if (it.id == e.id) it.copy(player = it.player?.copy(deathSaves = saves!!)) else it })
            CombatOps.updateStats(saved, id, who.id, f)
        }
        // En cero ya la perdió: no hay nada que salvar.
        if (lost > 0 && after.effectiveHp() > 0 && who.concentration.isNotEmpty()) notifyChecks(listOf("${who.name} CD ${CombatOps.concentrationDc(lost)}"))
    }

    /** Daño a los marcados; con [half] todos reciben la mitad (salvaron). */
    fun damage(amount: Int, half: Boolean) = hit(marked, amount, half)

    /** Lo escrito en la casilla de PG; false si no se entiende. "-14" va por el daño, que cuenta los golpes a un PJ caído. */
    fun applyText(who: Combatant, text: String): Boolean {
        val stats = app.campaign?.statsOf(who) ?: return false
        if (stats.applyHpText(text) == null) return false
        val lost = text.replace('−', '-').filterNot { it.isWhitespace() }.toIntOrNull()?.takeIf { it < 0 }
        if (lost != null) hit(setOf(who.id), -lost, half = false) else changeStats(who) { it.applyHpText(text) ?: it }
        return true
    }

    private fun hit(who: Set<String>, amount: Int, half: Boolean) {
        val c = app.campaign ?: return
        val id = current(c)?.id ?: return
        val r = CombatOps.damage(c, id, who, amount, if (half) who else emptySet())
        app.update { r.campaign }
        notifyChecks(r.checks.map { "${it.name} CD ${it.dc}" })
    }

    /** El daño que se acaba de tirar, a uno solo. */
    fun applyRolled(who: Combatant, amount: Int) {
        hit(setOf(who.id), amount, half = false)
        if (app.campaign?.statsOf(who)?.effectiveHp() == 0) app.notify("${who.name} cae")
    }

    fun heal(amount: Int) {
        val c = app.campaign ?: return
        val id = current(c)?.id ?: return
        // Una cura en grupo no revive: a un muerto se le regresan los PG a mano.
        val dead = deadIn(c)
        app.update { x -> (marked - dead).fold(x) { acc, who -> CombatOps.updateStats(acc, id, who) { it.applyHeal(amount) } } }
    }

    private fun notifyChecks(who: List<String>) {
        if (who.isNotEmpty()) app.notify("Salvación de concentración: ${who.joinToString(", ")}")
    }

    fun mark(who: Combatant, on: Boolean) { marked = if (on) marked + who.id else marked - who.id }

    fun add(entry: Entry, count: Int, grouped: Boolean) {
        val c = app.campaign ?: return
        change { CombatOps.add(c, it, entry, count, grouped) }
    }

    fun start() {
        val c = app.campaign ?: return
        val id = current(c)?.id ?: return
        app.update { CombatOps.play(it, id) }
        openId = id
    }

    /** Alt+↓ y Alt+↑: solo si el bloque actual de la Mesa es el del combate en curso. */
    fun step(delta: Int): Boolean {
        val c = app.campaign ?: return false
        val cb = ofBlock(c, app.sessionUi.currentBlockId(c))
        if (app.tableView || cb?.status != CombatStatus.ACTIVE) return false
        openId = cb.id
        turn(delta)
        return true
    }

    /** Los botones: mueven la pelea abierta aunque la Mesa vaya en otro bloque. */
    fun turn(delta: Int) {
        inspectId = null
        val dead = app.campaign?.let(::deadIn).orEmpty()
        change { if (delta > 0) CombatOps.nextTurn(it, dead) else CombatOps.previousTurn(it, dead) }
    }

    fun remove(who: Combatant) {
        val dead = app.campaign?.let(::deadIn).orEmpty()
        change { CombatOps.remove(it, who.id, dead) }
    }

    private fun deadIn(c: Campaign): Set<String> = current(c)?.let { CombatOps.deadIn(c, it) }.orEmpty()
}
