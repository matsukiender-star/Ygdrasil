package app.odin.ui.session

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.odin.core.Campaign
import app.odin.core.CampaignOps
import app.odin.core.Entry
import app.odin.core.SessionLog
import app.odin.core.system.checkValue
import app.odin.core.combat.CombatStatus
import app.odin.core.api.ApiResult
import app.odin.core.api.CampaignApi
import app.odin.core.api.Change
import app.odin.core.newId
import app.odin.core.nowMillis
import app.odin.core.notebook.Attachment
import app.odin.core.notebook.AttachmentKind
import app.odin.core.notebook.Block
import app.odin.core.notebook.BlockMark
import app.odin.core.notebook.BlockState
import app.odin.core.notebook.Blocks
import app.odin.core.notebook.CalloutKind
import app.odin.core.notebook.Page
import app.odin.core.notebook.PageMode
import app.odin.core.notebook.SessionFlow
import app.odin.core.notebook.SessionRole
import app.odin.core.notebook.SessionStatus
import app.odin.core.notebook.Templates
import app.odin.core.readClipboardImagePng
import app.odin.ui.AppState
import app.odin.ui.Tab
import app.odin.ui.api
import kotlin.random.Random

/** Un trozo de una página en Mesa. [scene] es el número de escena; solo los bloques con [playable] se "ejecutan". */
data class MesaStep(val pageId: String, val scene: Int, val block: Block, val raw: String) {
    val callout: Block.Callout? get() = block as? Block.Callout
    val playable: Boolean get() = callout?.let { it.id != null && it.kind in PLAYABLE } == true
    val id: String? get() = callout?.id
}

data class MesaScene(val title: String, val pageId: String)

private val PLAYABLE = setOf(CalloutKind.READ, CalloutKind.CHECK, CalloutKind.SECRET, CalloutKind.ENCOUNTER)

/** Páginas de una sesión, en el orden de la sesión y luego las que solo apuntan a ella. */
fun sessionPages(c: Campaign, s: SessionLog): List<Page> =
    (s.pageIds.mapNotNull { id -> c.pages.firstOrNull { it.id == id } } + c.pages.filter { it.sessionId == s.id && it.id !in s.pageIds }).distinctBy { it.id }

/** Estado de las pantallas de sesión: sesión abierta, modo Mesa, nota rápida y cierre. Toda escritura pasa por [SessionFlow]. */
class SessionUi(private val app: AppState) {
    var selectedId by mutableStateOf<String?>(null)
    var closingId by mutableStateOf<String?>(null)
    var newSessionOpen by mutableStateOf(false)

    var mesaActive by mutableStateOf(false); private set
    private var mesaHidden by mutableStateOf(false)
    /** La Mesa está en pantalla. Con [mesaActive] y esto en false, la sesión sigue en curso mientras se ve otra sección. */
    val mesaShown get() = mesaActive && !mesaHidden
    fun hideMesa() { mesaHidden = true }
    fun showMesa() { mesaHidden = false }
    var mesaSessionId by mutableStateOf<String?>(null); private set
    private var mesaPageIds by mutableStateOf<List<String>>(emptyList())
    var cur by mutableStateOf(0)
    var startedAt by mutableStateOf(0L); private set
    var enemies by mutableStateOf<List<Pair<Int, String>>>(emptyList()) // (cantidad, id de ficha)
    /** Marcas de una página que no es de ninguna sesión (se pierden al salir de Mesa). */
    private var localMarks by mutableStateOf<Map<String, BlockMark>>(emptyMap())
    /** Imágenes pegadas en Mesa cuando no hay sesión ligada. */
    private var localImages by mutableStateOf<List<String>>(emptyList())

    var quickNoteOpen by mutableStateOf(false)
    /** En Mesa las notas se escriben en el panel de la derecha; sin él (poco ancho o vista para la mesa) van en la capa. */
    var notesInPanel by mutableStateOf(false)
    var quickText by mutableStateOf("")

    fun reset() {
        selectedId = null; closingId = null; newSessionOpen = false; mesaActive = false; quickNoteOpen = false; quickText = ""; enemies = emptyList(); localImages = emptyList()
    }

    // ---------- Mesa ----------

    fun marks(c: Campaign): Map<String, BlockMark> =
        mesaSessionId?.let { id -> c.sessions.firstOrNull { it.id == id }?.blockState } ?: localMarks

    /** Escenas y bloques de las páginas de la Mesa. Las `pregunta` no salen. */
    fun build(c: Campaign): Pair<List<MesaScene>, List<MesaStep>> {
        val scenes = mutableListOf<MesaScene>()
        val steps = mutableListOf<MesaStep>()
        for (pid in mesaPageIds) {
            val p = c.pages.firstOrNull { it.id == pid } ?: continue
            scenes += MesaScene(p.title, p.id)
            for (b in Blocks.parse(p.body)) {
                val raw = p.body.substring(b.start, b.end)
                if (raw.isBlank() || (b is Block.Callout && b.kind == CalloutKind.QUESTION)) continue
                if (b !is Block.Text) { steps += MesaStep(p.id, scenes.lastIndex, b, raw); continue }
                // Un tramo de texto puede traer varios títulos: cada uno es su escena.
                for (part in Blocks.byHeading(raw)) {
                    Blocks.heading(part)?.let { scenes += MesaScene(it, p.id) }
                    if (part.isNotBlank()) steps += MesaStep(p.id, scenes.lastIndex, b, part)
                }
            }
        }
        return scenes to steps
    }

    /** El bloque en el que va la Mesa; null fuera de ella. */
    fun currentBlockId(c: Campaign): String? = if (mesaShown) playable(c).getOrNull(cur)?.id else null

    fun playable(c: Campaign): List<MesaStep> = build(c).second.filter { it.playable }

    fun startSession(sessionId: String) {
        val c = app.campaign ?: return
        val s = c.sessions.firstOrNull { it.id == sessionId } ?: return
        start(sessionId, sessionPages(c, s).map { it.id })
    }

    /** Dirige una sola página; con [blockId] arranca en ese bloque. */
    fun startPage(page: Page, blockId: String? = null) {
        start(page.sessionId, listOf(page.id))
        val i = if (blockId == null) -1 else app.campaign?.let { c -> playable(c).indexOfFirst { it.id == blockId } } ?: -1
        if (i >= 0) cur = i
    }

    private fun start(sessionId: String?, pageIds: List<String>) {
        mesaSessionId = sessionId; mesaPageIds = pageIds; localMarks = emptyMap(); localImages = emptyList(); enemies = emptyList()
        startedAt = nowMillis(); mesaActive = true; mesaHidden = false
        app.campaign?.let { c -> cur = playable(c).indexOfFirst { it.id !in marks(c) }.coerceAtLeast(0) }
    }

    fun exitMesa(): Boolean = mesaActive.also { mesaActive = false; enemies = emptyList() }

    /** Imágenes pegadas o adjuntas a la Mesa actual (rutas relativas dentro de la campaña). */
    fun mesaImages(c: Campaign): List<String> =
        mesaSessionId?.let { id ->
            c.sessions.firstOrNull { it.id == id }?.attachments
                ?.filter { it.kind == AttachmentKind.IMAGE }
                ?.map { it.refId }
        } ?: localImages

    /** Guarda una imagen del portapapeles en `imagenes/` de la campaña y la muestra en la Mesa. */
    fun pasteMesaImage(pngBytes: ByteArray? = readClipboardImagePng()): Boolean {
        if (!mesaActive) return false
        val c = app.campaign ?: return false
        if (pngBytes == null || pngBytes.isEmpty()) {
            app.notify("No hay ninguna imagen en el portapapeles")
            return true
        }
        val rel = runCatching { app.repo.storeFile(c.id, "imagenes", "mesa-${nowMillis()}.png", pngBytes) }
            .getOrElse {
                app.notify("No se pudo guardar la imagen: ${it.message}")
                return true
            }
        val sid = mesaSessionId
        if (sid != null) app.api { cc, now -> SessionFlow.attach(cc, sid, Attachment(AttachmentKind.IMAGE, rel), now) }
        else localImages = (localImages + rel).distinct()
        app.notify("Imagen pegada en la Mesa")
        return true
    }

    fun removeMesaImage(relative: String) {
        val sid = mesaSessionId
        if (sid != null) app.api { cc, now -> SessionFlow.detach(cc, sid, Attachment(AttachmentKind.IMAGE, relative), now) }
        else localImages = localImages - relative
    }

    /** Ctrl+E: vuelve a la Mesa en curso, sale de ella si ya se ve, o dirige la sesión abierta o la página abierta de la Libreta. */
    fun toggle(): Boolean {
        if (mesaActive && !mesaShown) { showMesa(); return true }
        if (exitMesa()) return true
        when (app.tab) {
            Tab.SESSIONS -> startSession(selectedId ?: return false)
            Tab.NOTEBOOK -> startPage(app.notebook.openPage ?: return false)
            else -> return false
        }
        return true
    }

    fun move(delta: Int): Boolean {
        if (!mesaShown) return false
        val n = app.campaign?.let { playable(it).size } ?: 0
        cur = (cur + delta).coerceIn(0, (n - 1).coerceAtLeast(0))
        return true
    }

    fun setMark(blockId: String, m: BlockMark?) {
        val sid = mesaSessionId
        if (sid != null) app.api { c, now -> SessionFlow.mark(c, sid, blockId, m, now) }
        else localMarks = if (m == null) localMarks - blockId else localMarks + (blockId to m)
    }

    /** Quita la palomita de un bloque marcado sin querer y regresa a él. */
    fun reopen(index: Int, step: MesaStep) { setMark(step.id ?: return, null); cur = index }

    /** Tira la prueba de un bloque `cd` por cada uno de [who], con su bono, y guarda cómo les fue. Sin nadie, tira un d20 solo. */
    fun rollCheck(step: MesaStep, who: List<Entry> = emptyList()) {
        val b = step.callout ?: return
        val check = Blocks.check(b)
        val what = b.title.ifBlank { b.tag }
        if (who.isEmpty()) app.roll(what to "1d20")
        else { val c = app.campaign ?: return; app.rollCheck(*who.map { e -> "${e.name}: $what" to (check?.let { c.checkValue(e, it.skill) } ?: 0) }.toTypedArray()) }
        val rolls = app.rolls
        if (rolls.isEmpty()) return
        fun verdict(r: app.odin.core.DiceRoll) = r.outcome?.let { " ${it.lowercase()}" } ?: check?.let { if (r.total >= it.dc) " éxito" else " fallo" }.orEmpty()
        val result = if (who.isEmpty()) "d20 sin bono: ${rolls.first().total}"
        else who.zip(rolls).joinToString(", ") { (e, r) -> "${e.name} ${r.total}${verdict(r)}" }
        setMark(b.id ?: return, BlockMark(BlockState.ROLLED, result))
    }

    fun showEnemies(step: MesaStep) {
        val c = app.campaign ?: return
        enemies = Blocks.encounterCreatures(step.block, c)
    }

    /** El botón de un bloque: lo hace como si fuera el actual. */
    fun runAt(i: Int) { cur = i; run() }

    /** Ctrl+Enter: hace lo del bloque actual y pasa al siguiente. */
    fun run(): Boolean {
        if (!mesaShown) return false
        val c = app.campaign ?: return true
        if (app.combatUi.loose(c)?.status == CombatStatus.ACTIVE) { app.combatUi.step(1); return true }
        val step = playable(c).getOrNull(cur) ?: return true
        val id = step.id ?: return true
        // Con la pelea en curso, el bloque sigue vivo: se pasa de turno en vez de darlo por jugado.
        if (app.combatUi.ofBlock(c, id) != null) { app.combatUi.step(1); return true }
        when (step.callout?.kind) {
            CalloutKind.READ -> setMark(id, BlockMark(BlockState.READ))
            CalloutKind.CHECK -> rollCheck(step)
            CalloutKind.SECRET -> setMark(id, BlockMark(BlockState.REVEALED))
            CalloutKind.ENCOUNTER -> { showEnemies(step); setMark(id, BlockMark(BlockState.RESOLVED)) }
            else -> {}
        }
        return move(1)
    }

    // ---------- Nota rápida ----------

    /** La sesión en Mesa o la abierta que aún no se juega; si no hay, null (va al bloc de notas de la campaña). */
    /** Plantillas de sesión (de fábrica y de la campaña). */
    fun sessionTemplates() = app.notebook.templates().filter { it.forSession }

    fun activeSessionId(): String? = mesaSessionId.takeIf { mesaActive }
        ?: selectedId?.takeIf { id -> app.campaign?.sessions?.any { it.id == id && it.status != SessionStatus.PLAYED } == true }

    fun addQuickNote(text: String) {
        if (text.isBlank()) return
        val sid = activeSessionId()
        app.api { c, now -> SessionFlow.addQuickNote(c, sid, text, now) }
        quickText = ""; quickNoteOpen = false
        app.notify(if (sid != null) "Nota guardada en la sesión" else "Nota guardada en el bloc de notas")
    }

    /** Guarda el bloc (o las notas de la sesión en juego) como ficha Nota. */
    fun closeNotePad() {
        val sid = activeSessionId()
        app.api { c, now -> SessionFlow.closeNotePad(c, sid, now) }
        app.notify("Notas guardadas como ficha Nota")
    }

    // ---------- Sesiones ----------

    /** Crea una sesión (la siguiente a [fromId] o a la última) con una plantilla de sesión opcional y la abre. */
    fun createSession(fromId: String?, templateId: String?) {
        val before = app.campaign?.sessions?.map { it.id }.orEmpty().toSet()
        app.api { c, now ->
            val tpl = app.notebook.templates().firstOrNull { it.id == templateId }
            val text = tpl?.let { Templates.fill(it, c, Random(now), now) }
            val from = c.sessions.firstOrNull { it.id == fromId } ?: c.sessions.maxByOrNull { it.number }
            if (from != null) return@api SessionFlow.prepareNext(c, from.id, tpl?.id, now, text)
            val n = SessionLog(newId("s"), 1)
            val base = c.copy(sessions = listOf(n), updatedAt = now)
            if (tpl == null) return@api ApiResult.Ok(base, listOf(Change("session", n.id, "create")))
            val created = CampaignApi.createPage(base, "Sesión 1", "", PageMode.BLOCKS, text ?: "# Sesión 1", now) as? ApiResult.Ok ?: return@api ApiResult.Fail("No se pudo crear la página.")
            SessionFlow.markPage(created.campaign, created.campaign.pages.last().id, n.id, SessionRole.SESSION, now)
        }
        app.campaign?.sessions?.firstOrNull { it.id !in before }?.let { selectedId = it.id }
    }

    /** Agrega una página nueva (de plantilla) a la sesión. */
    fun newSessionPage(sessionId: String, templateId: String?) {
        val tpl = app.notebook.templates().firstOrNull { it.id == templateId }
        val number = app.campaign?.sessions?.firstOrNull { it.id == sessionId }?.number ?: return
        val pid = app.notebook.newPage("Sesión $number: página", "Sesiones", tpl) ?: return
        app.api { c, now -> SessionFlow.markPage(c, pid, sessionId, SessionRole.PART, now) }
    }

    fun markPage(pageId: String, sessionId: String?) =
        app.api { c, now -> SessionFlow.markPage(c, pageId, sessionId, if (sessionId == null) null else SessionRole.PART, now) }

    fun editSession(s: SessionLog, key: String = "session:${s.id}", change: (SessionLog) -> SessionLog) =
        app.update(key) { c -> c.sessions.firstOrNull { it.id == s.id }?.let { CampaignOps.upsertSession(c, change(it), nowMillis()) } ?: c }

    fun close(sessionId: String) {
        app.api { c, now -> SessionFlow.close(c, sessionId, now) }
        closingId = null
        app.notify("Sesión cerrada")
    }
}

private fun signed(n: Int) = if (n < 0) "$n" else "+$n"
