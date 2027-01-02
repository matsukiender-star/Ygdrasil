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
import app.odin.ui.Shortcuts
import app.odin.core.combat.BoardOptions
import app.odin.core.combat.jsText
import app.odin.core.combat.BoardAction
import app.odin.core.combat.Combat
import app.odin.core.combat.CombatOps
import app.odin.core.combat.applyHpText
import app.odin.core.combat.CombatStatus
import app.odin.core.combat.Rewards
import app.odin.core.combat.Combatant
import app.odin.core.combat.statsOf
import app.odin.core.effectiveHp
import app.odin.core.standardConditions
import app.odin.core.toggleCondition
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

    /** Imagen o retrato que ven los jugadores, encima de la pelea y del tablero. */
    var shownImage by mutableStateOf<String?>(null); private set
    val playersLook: Boolean get() = playersWindow || boardForPlayers
    /** Sale en la ventana de jugadores que ya esté abierta; si no hay ninguna, se abre la suya. */
    fun showImage(relative: String?) { shownImage = relative; if (relative != null && !playersLook) playersWindow = true }
    /** Al cerrar la última ventana de jugadores ya no se enseña nada: si no, la imagen saldría sola al volver a abrirla. */
    fun closePlayers() { playersWindow = false; if (!boardForPlayers) shownImage = null }
    fun closePlayersBoard() { boardForPlayers = false; if (!playersWindow) shownImage = null }

    /** Turnos y PG en una ventana suelta para el DM (solo en computadora). */
    var turnsWindow by mutableStateOf(false)

    /** La pelea que está en la ventana del tablero (solo en computadora). */
    var boardId by mutableStateOf<String?>(null)
    /** La pantalla de batalla está a la vista; al salir, la pelea sigue puesta para volver. */
    var battleShown by mutableStateOf(false)
    var boardTool by mutableStateOf("mover")
    /** Cómo tiene el mapa sus opciones; lo manda la página cada vez que cambian. */
    var boardOptions by mutableStateOf(BoardOptions()); private set
    val drag = BoardDrag(app)
    /** Compartir hojas con los celulares; lo pone el escritorio. */
    var share: ShareHost? = null
    var shareOpen by mutableStateOf(false)
    val boardCommands = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 64)
    fun pickTool(id: String) { boardTool = id; command("pick('$id')") }
    fun setBoard(id: String, value: String) = command("set('$id', ${jsText(value)})")
    fun setBoard(id: String, value: Boolean) = command("set('$id', $value)")
    fun command(js: String) { boardCommands.tryEmit("window.ygdrasil?.$js") }

    /** Abre la batalla en curso o empieza una vacía. */
    fun openBattle() {
        val c = app.campaign ?: return
        val cb = current(c)?.takeIf { it.status != CombatStatus.FINISHED }
        if (cb != null) open(cb.id) else create("Combate improvisado")
        boardId = app.campaign?.let(::current)?.id; boardTool = "mover"; battleShown = boardId != null
    }
    /** El mismo tablero, como lo ven los jugadores, en otra ventana. */
    var boardForPlayers by mutableStateOf(false)

    /** Lo que el DM hizo en el tablero; pasa por los mismos caminos que los botones del combate. */
    fun onBoard(a: BoardAction) {
        when (a.kind) {
            "options" -> return BoardOptions.parse(a.text)?.let { boardOptions = it; boardTool = it.tool } ?: Unit
            // Con el mapa enfocado las teclas le llegan al navegador; la página regresa los atajos.
            "key" -> { Shortcuts.keyFromWeb(a.text)?.let { app.onKey(it, "ctrl" in a.ids, "shift" in a.ids, "alt" in a.ids) }; return }
        }
        val id = boardId ?: return
        val c = app.campaign ?: return
        val cb = c.combats.firstOrNull { it.id == id && it.status != CombatStatus.FINISHED } ?: return
        if (openId != id) open(id)
        val who = cb.combatants.filter { it.id in a.ids }
        when (a.kind) {
            "hp" -> if (a.amount < 0) hit(who.mapTo(HashSet()) { it.id }, -a.amount, a.half) else who.forEach { w -> changeStats(w) { it.applyHeal(a.amount) } }
            "mark" -> if (a.text in standardConditions) who.forEach { w -> changeStats(w) { it.toggleCondition(a.text) } }
            "hidden" -> who.forEach { w -> changeOne(w) { it.copy(hidden = !it.hidden) } }
            "select" -> inspectId = a.ids.firstOrNull()
            "next" -> if (cb.status == CombatStatus.ACTIVE) turn(1)
        }
    }

    fun reset() { share?.stop(); shareOpen = false; boardId = null; battleShown = false; boardForPlayers = false; openId = null; shownImage = null; turnsWindow = false; select(false); inspectId = null; adding = false; playersWindow = false; drag.cancel(); boardOptions = BoardOptions(); buildingId = null; rewardingId = null }

    /** El abierto o, si no hay, el que está en curso y luego el más nuevo sin terminar. */
    fun current(c: Campaign): Combat? = c.combats.firstOrNull { it.id == openId }
        ?: c.combats.firstOrNull { it.status == CombatStatus.ACTIVE }
        ?: c.combats.lastOrNull { it.status != CombatStatus.FINISHED }

    fun open(id: String) { openId = id; select(false); inspectId = null }

    /** El que se juega en ese bloque, si no ha terminado. */
    fun ofBlock(c: Campaign, blockId: String?): Combat? =
        blockId?.let { id -> c.combats.lastOrNull { it.blockId == id && it.status != CombatStatus.FINISHED } }

    /** La pelea improvisada, sin bloque Encuentro. Se juega arriba de la página en Mesa. */
    fun loose(c: Campaign): Combat? = c.combats.lastOrNull { it.blockId == null && it.status != CombatStatus.FINISHED }

    /** Empieza una pelea sin haberla preparado: entra el grupo y se abre la ventana para meter criaturas. */
    fun improvise() {
        val c = app.campaign ?: return
        loose(c)?.let { open(it.id) } ?: create("Combate improvisado")
        if (!app.tableView) adding = true
    }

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

    /** Quiénes ya recibieron la tirada que está a la vista: así un doble clic no pega dos veces. */
    private var taken by mutableStateOf(0 to emptySet<String>())
    fun tookRoll(who: Combatant) = taken.first == app.rollSeq && who.id in taken.second

    /** El daño que se acaba de tirar, a uno solo. */
    fun applyRolled(who: Combatant, amount: Int) {
        if (tookRoll(who)) return
        taken = app.rollSeq to (if (taken.first == app.rollSeq) taken.second else emptySet()) + who.id
        hit(setOf(who.id), amount, half = false)
        val c = app.campaign ?: return
        // [who] es de antes del golpe: los PG de una criatura van dentro de su combatiente.
        val now = current(c)?.combatants?.firstOrNull { it.id == who.id } ?: return
        if (c.statsOf(now)?.effectiveHp() == 0) app.notify("${who.name} cae")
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
        val cb = loose(c)?.takeIf { app.sessionUi.mesaShown && it.status == CombatStatus.ACTIVE } ?: ofBlock(c, app.sessionUi.currentBlockId(c))
        if (app.tableView || cb?.status != CombatStatus.ACTIVE) return false
        openId = cb.id
        turn(delta)
        return true
    }

    /** Los botones: mueven la pelea abierta aunque la Mesa vaya en otro bloque. */
    fun turn(delta: Int) {
        inspectId = null
        val dead = app.campaign?.let(::deadIn).orEmpty()
        if (delta < 0) return change { CombatOps.previousTurn(it, dead) }
        val c = app.campaign ?: return
        val id = current(c)?.id ?: return
        val (next, over) = CombatOps.endTurn(c, id)
        app.update { CombatOps.update(next, id) { cb -> CombatOps.nextTurn(cb, dead) } }
        if (over.isNotEmpty()) app.notify("Se le acabó a ${over.joinToString(", ")}")
    }

    fun remove(who: Combatant) {
        val dead = app.campaign?.let(::deadIn).orEmpty()
        change { CombatOps.remove(it, who.id, dead) }
    }

    private fun deadIn(c: Campaign): Set<String> = current(c)?.let { CombatOps.deadIn(c, it) }.orEmpty()
}
