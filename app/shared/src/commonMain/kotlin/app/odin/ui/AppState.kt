package app.odin.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.Key
import app.odin.core.AppSettings
import app.odin.core.BoardLayout
import app.odin.core.BackupInfo
import app.odin.core.STALE_BACKUP_DAYS
import app.odin.core.backupLabel
import app.odin.core.isBackupStale
import app.odin.core.UiScale
import app.odin.ui.kit.BaseTheme
import app.odin.ui.kit.EscapeStack
import app.odin.core.Campaign
import app.odin.core.Relation
import app.odin.core.api.CampaignApi
import app.odin.ui.notebook.NotebookState
import app.odin.core.CampaignOps
import app.odin.core.CampaignRepository
import app.odin.core.Category
import app.odin.core.Dice
import app.odin.core.DiceFormula
import app.odin.core.DiceRoll
import app.odin.core.Entry
import app.odin.core.InventoryOps
import app.odin.core.LibraryItem
import app.odin.core.LibraryKind
import app.odin.core.NpcGenerator
import app.odin.core.Platform
import app.odin.core.GeneratorKind
import app.odin.core.RelationKind
import app.odin.core.RelationOps
import app.odin.core.SampleCampaign
import app.odin.core.SessionLog
import app.odin.core.TRASH_DAYS
import app.odin.core.TrashedCampaign
import app.odin.core.label
import app.odin.core.newId
import app.odin.core.nowMillis
import app.odin.core.withCategory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Pestañas de la campaña. Bestiario llega en la etapa 5; las tramas viven en Fichas. */
enum class Tab(val label: String) {
    BOARD("Tablero"),
    PLAYERS("Personajes"),
    NPCS("NPC"),
    PLACES("Lugares"),
    BESTIARY("Bestiario"),
    ENTRIES("Catálogo"),
    GENERATORS("Generadores"),
    TIME("Calendario"),
    TIMELINE("Línea de tiempo"),
    SESSIONS("Sesiones"),
    LIBRARY("Biblioteca"),
    NOTEBOOK("Libreta"),
}

/** Estado de la app: campaña abierta, pestaña, ficha abierta, avisos y guardado automático. */
class AppState(
    val repo: CampaignRepository,
    val platform: Platform,
    internal val scope: CoroutineScope,
    initialSettings: AppSettings = AppSettings(),
    private val saveSettings: (AppSettings) -> Unit = {},
) {
    /** Negro o blanco y tamaño de la interfaz. Se guardan al momento. */
    var settings by mutableStateOf(initialSettings)
        private set

    init { repo.setBackupFolder(initialSettings.backupFolder) }

    /** Elige la carpeta de los respaldos (null = la de fábrica). */
    fun setBackupFolder(path: String?) {
        repo.setBackupFolder(path)
        changeSettings(settings.copy(backupFolder = path))
    }

    /** Buscar y bajar actualizaciones. */
    val updates = app.odin.ui.settings.UpdateUi(this)

    /** Conexión con IA (MCP): el servidor lo pone el escritorio; ver McpBridge.kt. */
    val mcp = McpUi()

    /** Avisos de "la página cambió fuera de la app" del último guardado de la Libreta. */
    var conflicts by mutableStateOf<List<String>>(emptyList())
        private set

    /** Guarda y vuelve a leer la campaña del disco (para ver las dos versiones de una página en conflicto). */
    fun reloadFromDisk() {
        val c = campaign ?: return
        if (!flush()) return
        repo.load(c.id)?.let { campaign = it; undo.clear(); redo.clear() }
        conflicts = emptyList()
    }

    fun setBase(b: BaseTheme) = changeSettings(settings.copy(base = b))

    fun setScale(s: UiScale) = changeSettings(settings.copy(scale = s))

    private fun changeSettings(s: AppSettings) {
        settings = s
        runCatching { saveSettings(s) }.onFailure { notify("No se pudieron guardar los ajustes: ${it.message}") }
    }

    /** Lo que se cierra con Esc antes que la ficha (menús y ventanas abiertas). */
    val escape = EscapeStack()

    var campaigns by mutableStateOf<List<Campaign>>(emptyList())
        private set

    /** Campaña elegida en la repisa (la que muestra el panel de detalle). */
    var shelfSelectedId by mutableStateOf<String?>(null)

    /** Lo que hay en la papelera; se lee en [refresh]. */
    var trashed by mutableStateOf<List<TrashedCampaign>>(emptyList())

    private var trashPurged = false

    /** Carátulas ya leídas, por ruta absoluta (las imágenes no cambian: una carátula nueva es otro archivo). */
    internal val coverCache = HashMap<String, ImageBitmap?>()

    var campaign by mutableStateOf<Campaign?>(null)
        private set
    var tab by mutableStateOf(Tab.BOARD)
    val notebook = NotebookState(this)
    val nav = NavHistory(this)
    private var _openEntryId by mutableStateOf<String?>(null)
    /** Ficha de la campaña (clic en el núcleo del Copo); se cierra al abrir una ficha. */
    var campaignInfoOpen by mutableStateOf(false)
    var navigationSection by mutableStateOf(NavigationSection.CAMPAIGN)
    var catalogAll by mutableStateOf(false)
    var requestedGeneratorKind by mutableStateOf<GeneratorKind?>(null)
    val sessionUi = app.odin.ui.session.SessionUi(this)

    var openEntryId: String?
        get() = _openEntryId
        set(value) {
            _openEntryId = value
            if (value != null) campaignInfoOpen = false
            if (value != null) boardFiltersOpen = false
        }
    var fullPlayerSheetId by mutableStateOf<String?>(null)
    var entriesCategory by mutableStateOf(Category.FACTION)
    var searchOpen by mutableStateOf(false)
    var boardSkin by mutableStateOf(initialSettings.boardLayout.toSkin())
    /** Fichas del Copo con su rama plegada (dura mientras la app esté abierta). */
    var snowCollapsed by mutableStateOf(emptySet<String>())
    var boardFiltersOpen by mutableStateOf(false)
    var relationDraft by mutableStateOf<RelationDraft?>(null)
    var giveDraft by mutableStateOf<GiveDraft?>(null)
    var portraitCropDraft by mutableStateOf<PortraitCropDraft?>(null)
    val itemDrag = ItemDragState()
    var toast by mutableStateOf<String?>(null)
    var saving by mutableStateOf(false)
        private set
    var lastError by mutableStateOf<String?>(null)

    private val undo = mutableStateListOf<Campaign>()
    private val redo = mutableStateListOf<Campaign>()
    private var saveJob: Job? = null
    private var toastJob: Job? = null

    fun refresh() {
        if (!trashPurged) {
            trashPurged = true
            runCatching { repo.purgeTrash(nowMillis()) }
                .onSuccess { n -> if (n > 0) notify(if (n == 1) "Se borró 1 campaña de la papelera (más de $TRASH_DAYS días)" else "Se borraron $n campañas de la papelera (más de $TRASH_DAYS días)") }
                .onFailure { notify("No se pudo limpiar la papelera: ${it.message}") }
        }
        trashed = runCatching { repo.listTrash() }.getOrDefault(emptyList())
        campaigns = try {
            repo.list().also { list -> repo.lastWarnings.firstOrNull()?.let { notify(it) } }
        } catch (e: Exception) {
            lastError = "No pude leer las campañas: ${e.message}"
            emptyList()
        }
    }

    fun openCampaign(c: Campaign) {
        campaign = c
        campaignInfoOpen = false
        // Un respaldo al abrir: si algo sale mal en la sesión, está la campaña como estaba (se guardan los 10 más nuevos).
        if (playerFilePath == null) {
            val failed = runCatching { repo.backup(c.id) }.onFailure { notify("No se pudo hacer el respaldo: ${it.message}") }.isFailure
            // Si no se pudo (carpeta elegida que ya no está, disco lleno), el aviso de que el último respaldo es viejo.
            if (!failed && repo.backupFolder != null && isBackupStale(repo.listBackups(c.id).firstOrNull()?.millis, nowMillis()))
                notify("Esta campaña no tiene un respaldo de los últimos $STALE_BACKUP_DAYS días. En Configuración, \"Respaldar ahora\".")
        }
        tableView = false
        tab = Tab.BOARD
        navigationSection = NavigationSection.CAMPAIGN
        catalogAll = false
        requestedGeneratorKind = null
        sessionUi.reset()
        openEntryId = null
        fullPlayerSheetId = null
        boardFiltersOpen = false
        giveDraft = null
        itemDrag.clear()
        undo.clear()
        redo.clear()
    }

    /** Abre la hoja completa del PJ en la pestaña Personajes y cierra el panel lateral. */
    fun openPlayerSheet(id: String) {
        tab = Tab.PLAYERS
        fullPlayerSheetId = id
        openEntryId = null
        boardFiltersOpen = false
    }

    /** Cierra la campaña. Si no se pudo guardar, no la cierra: pregunta antes de perder cambios ([unsavedPrompt]). */
    fun closeCampaign() {
        // El bloc de notas suelto se guarda como ficha Nota antes de cerrar.
        if (campaign?.notePad?.isNotEmpty() == true) api { c, now -> app.odin.core.notebook.SessionFlow.closeNotePad(c, null, now) }
        if (!flush()) {
            unsavedPrompt = { forceClose() }
            return
        }
        forceClose()
    }

    private fun forceClose() {
        campaign = null
        playerFilePath = null
        requestedGeneratorKind = null
        sessionUi.reset()
        openEntryId = null
        fullPlayerSheetId = null
        boardFiltersOpen = false
        giveDraft = null
        itemDrag.clear()
        refresh()
    }

    /**
     * Lo que se iba a hacer (cerrar la campaña o salir de la app) cuando el guardado falló. Mientras no sea null,
     * la app enseña la ventana "No se pudo guardar" con Reintentar, Salir sin guardar y Cancelar.
     */
    var unsavedPrompt by mutableStateOf<(() -> Unit)?>(null)
        private set

    /** Salir de la app: si no se puede guardar, primero pregunta. */
    fun requestExit(exit: () -> Unit) {
        if (flush()) exit() else unsavedPrompt = exit
    }

    fun retryUnsaved() {
        if (!flush()) return notify(lastError ?: "Sigue sin poder guardarse")
        val action = unsavedPrompt
        unsavedPrompt = null
        action?.invoke()
    }

    fun leaveWithoutSaving() {
        val action = unsavedPrompt
        unsavedPrompt = null
        action?.invoke()
    }

    fun cancelUnsaved() {
        unsavedPrompt = null
    }

    fun createCampaign(name: String, withSample: Boolean) {
        val now = nowMillis()
        val c = if (withSample) {
            SampleCampaign.build(name, now)
        } else {
            Campaign(id = newId("camp"), name = name.ifBlank { "Campaña nueva" }, createdAt = now, updatedAt = now)
        }
        repo.save(c)
        refresh()
        openCampaign(c)
    }

    private var lastKey: String? = null
    private var lastKeyTime = 0L

    /**
     * Aplica un cambio a la campaña abierta, lo guarda en el historial y programa el guardado.
     * Cambios seguidos con la misma [key] (por ejemplo, escribir en una ficha) cuentan como uno solo para deshacer.
     */
    fun update(key: String? = null, change: (Campaign) -> Campaign) {
        val current = campaign ?: return
        // En la vista para la mesa se ve la campaña enmascarada: nada se guarda (si no, se pisarían secretos).
        if (tableView) return notify("En la vista para la mesa no se puede editar")
        val next = try {
            change(current)
        } catch (e: IllegalArgumentException) {
            notify(e.message ?: "No se pudo hacer el cambio")
            return
        }
        if (next == current) return
        val now = nowMillis()
        val coalesce = key != null && key == lastKey && now - lastKeyTime < 2000
        if (!coalesce) {
            undo.add(current)
            if (undo.size > 60) undo.removeAt(0)
        }
        redo.clear()
        lastKey = key
        lastKeyTime = now
        campaign = next
        scheduleSave()
    }

    /** Cambio que no entra al historial de deshacer (por ejemplo, las posiciones del tablero). */
    fun updateQuiet(change: (Campaign) -> Campaign) {
        val current = campaign ?: return
        if (tableView) return
        val next = change(current)
        if (next == current) return
        campaign = next
        scheduleSave()
    }

    fun undoLast() {
        if (tableView) return
        val prev = undo.removeLastOrNull() ?: return notify("Nada que deshacer")
        campaign?.let { redo.add(it) }
        campaign = prev
        if (openEntryId != null && prev.entries.none { it.id == openEntryId }) openEntryId = null
        if (fullPlayerSheetId != null && prev.entries.none { it.id == fullPlayerSheetId }) fullPlayerSheetId = null
        scheduleSave()
        notify("Cambio deshecho")
    }

    fun canUndo() = undo.isNotEmpty()

    fun redoLast() {
        if (tableView) return
        val next = redo.removeLastOrNull() ?: return notify("Nada que rehacer")
        campaign?.let { undo.add(it) }
        campaign = next
        if (openEntryId != null && next.entries.none { it.id == openEntryId }) openEntryId = null
        if (fullPlayerSheetId != null && next.entries.none { it.id == fullPlayerSheetId }) fullPlayerSheetId = null
        lastKey = null
        scheduleSave()
        notify("Cambio rehecho")
    }

    fun canRedo() = redo.isNotEmpty()

    /** Imagen de la campaña por ruta relativa (recortes de PDF, Mesa), con caché. */
    fun pageImage(relative: String): ImageBitmap? {
        val path = filePath(relative)
        return coverCache.getOrPut(path) { runCatching { platform.loadImage(path) }.getOrNull() }
    }

    fun filePath(location: String): String {
        val c = campaign ?: return location
        val external = location.startsWith("http://") || location.startsWith("https://") || location.startsWith("content://") ||
            location.startsWith("/") || location.startsWith("\\") || Regex("^[A-Za-z]:[\\\\/]").containsMatchIn(location)
        return if (external) location else runCatching { repo.absolutePath(c.id, location) }.getOrDefault(location)
    }

    /** Elige una imagen; si se puede previsualizar, abre el recorte con zoom antes de guardarla en `imagenes/`. */
    fun choosePortrait(entryId: String) {
        val c = campaign ?: return
        platform.pickOpenFile("Elegir retrato", listOf("png", "jpg", "jpeg", "webp")) { path ->
            if (path == null) return@pickOpenFile
            val name = platform.displayName(path)
            val bytes = runCatching { platform.readBytes(path) }.getOrElse {
                notify("No se pudo leer el retrato: ${it.message}")
                return@pickOpenFile
            }
            val img = runCatching { platform.loadImage(path) }.getOrNull()
            if (img != null) {
                portraitCropDraft = PortraitCropDraft(entryId, name, bytes, img)
            } else {
                runCatching { repo.storeFile(c.id, "imagenes", name, bytes) }
                    .onSuccess { rel -> entry(entryId)?.let { saveEntry(it.copy(portraitPath = rel)) } }
                    .onFailure { notify("No se pudo copiar el retrato: ${it.message}") }
            }
        }
    }

    /** Recorta y guarda el retrato elegido en `imagenes/` como PNG cuadrado. */
    fun saveCroppedPortrait(draft: PortraitCropDraft, centerX: Float, centerY: Float, zoom: Float) {
        val c = campaign ?: return
        val cropped = runCatching { platform.cropPortraitPng(draft.bytes, centerX, centerY, zoom) }.getOrDefault(draft.bytes)
        val pngName = draft.fileName.substringBeforeLast('.').ifBlank { "retrato" } + ".png"
        runCatching { repo.storeFile(c.id, "imagenes", pngName, cropped) }
            .onSuccess { rel ->
                entry(draft.entryId)?.let { saveEntry(it.copy(portraitPath = rel)) }
                portraitCropDraft = null
            }
            .onFailure { notify("No se pudo guardar el retrato: ${it.message}") }
    }

    /** Elige un archivo, lo copia a `biblioteca/` de la campaña y lo agrega a la Biblioteca (PDF o archivo). */
    fun addLibraryFile() {
        val c = campaign ?: return
        platform.pickOpenFile("Agregar a la biblioteca", emptyList()) { path ->
            if (path == null) return@pickOpenFile
            val name = platform.displayName(path)
            val kind = if (name.endsWith(".pdf", ignoreCase = true)) LibraryKind.PDF else LibraryKind.FILE
            runCatching { repo.storeFile(c.id, "biblioteca", name, platform.readBytes(path)) }
                .onSuccess { rel -> update { CampaignOps.upsertLibrary(it, LibraryItem(newId("lib"), kind, name.substringBeforeLast('.'), rel), nowMillis()) } }
                .onFailure { notify("No se pudo copiar el archivo: ${it.message}") }
        }
    }

    /** Teclas de la ventana. Devuelve true si se usó la tecla. */
    /** Acción cuyo atajo se está cambiando: la siguiente tecla (que no sea solo Ctrl o Mayús) queda como su atajo. */
    var capturingShortcut by mutableStateOf<ShortcutAction?>(null)

    /** Vista para la mesa: la app proyectada para los jugadores; esconde lo secreto y no deja editar. */
    var tableView by mutableStateOf(false)

    var settingsOpen by mutableStateOf(false)
    /** Sección con la que se abren los Ajustes (nombre de la categoría); null = Apariencia. */
    var settingsStart by mutableStateOf<String?>(null)
    var shortcutsOpen by mutableStateOf(false)

    fun changeAppSettings(s: AppSettings) = changeSettings(s)

    fun toggleTableView() {
        tableView = !tableView
        if (tableView) { openEntryId = null; fullPlayerSheetId = null }
        // Que se está en la vista para la mesa lo dice la insignia "MODO MESA" de la barra de arriba.
        if (!tableView) notify("Vista del DM")
    }

    fun onKey(key: Key, ctrl: Boolean, shift: Boolean, alt: Boolean = false): Boolean {
        capturingShortcut?.let { action ->
            if (key == Key.CtrlLeft || key == Key.CtrlRight || key == Key.ShiftLeft || key == Key.ShiftRight) return true
            capturingShortcut = null
            if (key == Key.Escape && !ctrl && !shift && action != ShortcutAction.CLOSE) return true
            val fKey = key.keyCode in Key.F1.keyCode..Key.F12.keyCode
            if (!ctrl && !fKey && !(action == ShortcutAction.CLOSE && key == Key.Escape)) {
                notify("Usa Ctrl con una tecla (o F1 a F12): una letra sola se escribiría en los campos")
                return true
            }
            val combo = KeyCombo(key, ctrl, shift)
            Shortcuts.bindings(settings.shortcuts).entries.firstOrNull { it.value == combo && it.key != action }?.let {
                notify("${Shortcuts.describe(combo)} ya es \"${it.key.label}\"")
                return true
            }
            changeSettings(settings.copy(shortcuts = settings.shortcuts + (action.name to app.odin.core.StoredKey(key.keyCode, ctrl, shift))))
            notify("${action.label}: ${Shortcuts.describe(KeyCombo(key, ctrl, shift))}")
            return true
        }
        if (runShortcut(key, ctrl, shift, alt)) return true
        // Enter en la repisa lo maneja el libro que tiene el foco (ShelfBooks): así Enter en un botón hace lo de ese botón.
        return false
    }

    private fun runShortcut(key: Key, ctrl: Boolean, shift: Boolean, alt: Boolean): Boolean = when (val action = Shortcuts.find(Shortcuts.bindings(settings.shortcuts), key, ctrl, shift, alt)) {
        ShortcutAction.CLOSE -> closeTop()
        ShortcutAction.SEARCH -> (campaign != null).also { if (it) searchOpen = true }
        ShortcutAction.UNDO -> true.also { undoLast() }
        ShortcutAction.REDO -> true.also { redoLast() }
        ShortcutAction.SAVE -> true.also { notify(if (flush()) "Guardado" else lastError ?: "No se pudo guardar") }
        ShortcutAction.ROLL -> (campaign != null).also { if (it) diceRollerOpen = true }
        ShortcutAction.TABLE -> (campaign != null).also { if (it) toggleTableView() }
        ShortcutAction.HELP -> (campaign != null).also { if (it) shortcutsOpen = true }
        ShortcutAction.PREV_BLOCK -> sessionUi.move(-1) || (tab == Tab.NOTEBOOK && notebook.moveBlock(-1))
        ShortcutAction.NEXT_BLOCK -> sessionUi.move(1) || (tab == Tab.NOTEBOOK && notebook.moveBlock(1))
        ShortcutAction.QUICK_NOTE -> (campaign != null).also { if (it) sessionUi.quickNoteOpen = true }
        ShortcutAction.TOGGLE_MESA -> campaign != null && sessionUi.toggle()
        ShortcutAction.RUN_BLOCK -> sessionUi.run()
        ShortcutAction.BOLD, ShortcutAction.ITALIC, ShortcutAction.STRIKETHROUGH -> tab == Tab.NOTEBOOK && notebook.format(action)
        ShortcutAction.BACK -> campaign != null && nav.back()
        ShortcutAction.FORWARD -> campaign != null && nav.forward()
        ShortcutAction.PASTE_IMAGE -> sessionUi.mesaActive && !sessionUi.quickNoteOpen && !diceRollerOpen && !searchOpen && !settingsOpen && openEntryId == null && sessionUi.pasteMesaImage()
        null -> false
    }

    /** Esc: primero el menú o ventana de hasta arriba, luego búsqueda, borradores, hoja completa y ficha lateral. */
    private fun closeTop(): Boolean = when {
        escape.closeTop() -> true
        settingsOpen -> true.also { settingsOpen = false; capturingShortcut = null }
        searchOpen -> true.also { searchOpen = false }
        relationDraft != null -> true.also { relationDraft = null }
        giveDraft != null -> true.also { giveDraft = null }
        portraitCropDraft != null -> true.also { portraitCropDraft = null }
        fullPlayerSheetId != null && tab == Tab.PLAYERS -> true.also { fullPlayerSheetId = null }
        tab == Tab.NOTEBOOK && notebook.closeInspect() -> true
        openEntryId != null -> true.also { openEntryId = null }
        sessionUi.mesaActive -> sessionUi.exitMesa()
        campaignInfoOpen -> true.also { campaignInfoOpen = false }
        else -> false
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(700)
            flush()
        }
    }

    /** Guarda ya. Se llama al cerrar la ventana o la campaña. */
    /** Guarda ya. Devuelve false si no se pudo (el motivo queda en [lastError]). */
    fun flush(): Boolean {
        val c = campaign ?: return true
        saving = true
        return try {
            val path = playerFilePath
            if (path == null) {
                repo.save(c)
                val clash = repo.lastWarnings.filter { "(conflicto" in it }
                if (clash.isNotEmpty()) { conflicts = (conflicts + clash).distinct(); notify(clash.first()) }
            }
            else c.entries.firstOrNull()?.let { platform.writeText(path, app.odin.core.PlayerExchange.export(it, c.name, nowMillis(), keepNotes = true)) }
            lastError = null
            true
        } catch (e: Exception) {
            lastError = "No se pudo guardar: ${e.message}"
            false
        } finally {
            saving = false
        }
    }

    /** Modo jugador (6.10): la app abre un archivo de personaje y guarda en él, no en una campaña. */
    var playerFilePath by mutableStateOf<String?>(null)

    /** Cambios que se van a guardar en un PJ (de Nivel 20 o del jugador); la ventana los enseña antes. */
    var pendingChanges by mutableStateOf<PendingChanges?>(null)

    /** Lo último que se tiró (lo enseña la bandeja de dados) y el historial de la sesión, lo más nuevo primero. */
    var rolls by mutableStateOf<List<DiceRoll>>(emptyList())
    var diceRollerOpen by mutableStateOf(false)
    var rollSeq by mutableStateOf(0)
        private set
    val rollLog = mutableStateListOf<DiceRoll>()

    /** Tira una o varias fórmulas a la vez, p. ej. ("Cimitarra: ataque", "+4") y ("Cimitarra: daño", "1d6+2"). */
    fun roll(vararg items: Pair<String, String>) {
        val rs = items.mapNotNull { (label, f) -> DiceFormula.find(f)?.let { Dice.roll(label, it) } }
        if (rs.isEmpty()) return notify("\"${items.firstOrNull()?.second.orEmpty()}\" no es una tirada (prueba con 1d20+2 o 2d6)")
        rolls = rs
        rollSeq++
        rollLog.addAll(0, rs)
        while (rollLog.size > 100) rollLog.removeAt(rollLog.lastIndex)
    }

    fun notify(text: String) {
        toast = text
        toastJob?.cancel()
        toastJob = scope.launch {
            delay(3200)
            toast = null
        }
    }

    fun entry(id: String?): Entry? = id?.let { i -> campaign?.entries?.firstOrNull { it.id == i } }

    fun newEntry(category: Category, random: Boolean = false, name: String = ""): Entry {
        val now = nowMillis()
        var e = Entry(
            id = newId("e"),
            category = category,
            name = name.ifBlank { "${category.displaySingular()} sin nombre" },
        ).withCategory(category)
        val npc = e.npc
        if (random && npc != null) {
            val r = NpcGenerator.fill("", npc, overwrite = true)
            e = e.copy(name = r.name, npc = r.profile)
        }
        upsert(e)
        if (category == Category.PLAYER) openPlayerSheet(e.id) else openEntryId = e.id
        return e
    }

    fun saveEntry(e: Entry) = upsert(e, "entry:${e.id}")

    fun deleteEntry(id: String) {
        val name = entry(id)?.name ?: return
        api { c, now -> CampaignApi.deleteEntry(c, id, now) }
        if (openEntryId == id) openEntryId = null
        if (fullPlayerSheetId == id) fullPlayerSheetId = null
        notify("\"$name\" eliminado. ${undoKey()} para deshacer.")
    }

    /** Al soltar un objeto sobre una tarjeta: si es 1 pasa directo; si son más pregunta cuántos; si no vale, avisa. */
    fun dropItem(fromId: String, itemId: String, toId: String) {
        val from = entry(fromId)
        val to = entry(toId)
        val row = from?.inventory?.items?.firstOrNull { it.id == itemId }
        if (fromId == toId || to == null || !to.category.hasInventory || row == null || row.quantity <= 1) {
            giveItem(fromId, itemId, toId, 1)
        } else {
            giveDraft = GiveDraft(fromId, itemId, toId)
        }
    }

    /** Pasa [quantity] unidades de un renglón de [fromId] a [toId] en un solo paso de deshacer. */
    fun giveItem(fromId: String, itemId: String, toId: String, quantity: Int) {
        val before = campaign ?: return
        val row = before.entries.firstOrNull { it.id == fromId }?.inventory?.items?.firstOrNull { it.id == itemId }
        val toName = before.entries.firstOrNull { it.id == toId }?.name.orEmpty()
        update { InventoryOps.give(it, fromId, itemId, toId, quantity, nowMillis()) }
        if (campaign !== before && row != null) {
            val n = quantity.coerceIn(1, row.quantity.coerceAtLeast(1))
            val label = row.label(before).ifBlank { "Objeto" }
            val text = if (n > 1) "$label ×$n pasó a $toName" else "$label pasó a $toName"
            notify(text)
        }
    }

    /** Al soltar el asa "Unir" sobre otra tarjeta: abre la ventana de relación en el paso de tipo. */
    fun dropRelation(fromId: String, toId: String) {
        if (fromId == toId) return notify("Una relación necesita dos fichas distintas")
        if (entry(fromId) == null || entry(toId) == null) return notify("La ficha ya no existe")
        relationDraft = RelationDraft(fromId, toId)
    }

    /** Crea o actualiza una relación (mutua o de una dirección) en un solo paso de deshacer. */
    fun saveRelationDraft(
        sourceId: String,
        targetId: String,
        kind: RelationKind,
        label: String,
        level: Int,
        mutual: Boolean,
        note: String,
        secret: Boolean,
        editId: String? = null,
    ) {
        api { c, now -> CampaignApi.upsertRelation(c, Relation(editId.orEmpty(), sourceId, targetId, kind, label, level, mutual, note, secret), now) }
    }

    fun exportCampaign() {
        val c = campaign ?: return
        // Si no se pudo guardar, el .ygd saldría con la versión vieja del disco.
        if (!flush()) return notify(lastError ?: "No se pudo guardar")
        platform.pickSaveFile("Exportar campaña", c.name.replace(Regex("[^\\p{L}\\p{N} _-]"), "") + ".ygd") { path ->
            if (path == null) return@pickSaveFile
            runCatching { platform.writeBytes(path, repo.exportYgd(c.id)) }
                .onSuccess { notify("Campaña exportada") }
                .onFailure { notify("No se pudo exportar: ${it.message}") }
        }
    }

    /**
     * Restaura un respaldo. Como el [CampaignRepository.importYgd] no pisa una campaña con el mismo id, queda una copia
     * llamada "<campaña> (restaurada <fecha>)"; la campaña actual no se toca.
     */
    fun restoreBackup(b: BackupInfo) {
        val current = campaign ?: return
        try {
            val restored = repo.importYgd(platform.readBytes(b.path))
            repo.save(restored.copy(name = "${current.name} (restaurada ${backupLabel(b.name)})", updatedAt = nowMillis()))
            refresh()
            notify("Copia restaurada en la repisa; la campaña actual sigue igual")
        } catch (e: Exception) {
            notify(e.message ?: "No se pudo restaurar")
        }
    }

    fun importCampaign() {
        platform.pickOpenFile("Importar campaña", listOf("ygd", "json")) { path -> if (path != null) importFrom(path) }
    }

    private fun importFrom(path: String) {
        try {
            // El repositorio le da id nuevo si ya existe y la guarda como carpeta.
            val c = if (platform.displayName(path).endsWith(".json", ignoreCase = true)) {
                repo.importLegacyJson(platform.readText(path))
            } else {
                repo.importYgd(platform.readBytes(path))
            }
            refresh()
            notify("Campaña \"${c.name}\" importada")
        } catch (e: Exception) {
            notify(e.message ?: "No se pudo importar")
        }
    }
}

internal fun BoardLayout.toSkin(): Skin = when (this) {
    BoardLayout.SNOW -> Skin.SNOW
    BoardLayout.CORK -> Skin.CORK
    BoardLayout.MANUAL -> Skin.MANUAL
}

internal fun Skin.toBoardLayout(): BoardLayout = when (this) {
    Skin.SNOW -> BoardLayout.SNOW
    Skin.CORK -> BoardLayout.CORK
    Skin.MANUAL -> BoardLayout.MANUAL
}

data class PendingChanges(val title: String, val entryId: String, val after: Entry, val changes: List<app.odin.core.Change>)

data class RelationDraft(
    val sourceId: String?,
    val targetId: String?,
    val editId: String? = null,
)

data class GiveDraft(val fromId: String, val itemId: String, val toId: String?)

data class PortraitCropDraft(val entryId: String, val fileName: String, val bytes: ByteArray, val image: ImageBitmap)
