package app.odin.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.use
import app.odin.core.CampaignStatus
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.GameSystem
import app.odin.core.UiScale
import app.odin.data.FolderCampaignStore
import app.odin.ui.NavigationSection
import app.odin.ui.App
import app.odin.ui.AppState
import app.odin.ui.CampaignForm
import app.odin.ui.GiveDraft
import app.odin.ui.RelationDraft
import app.odin.ui.Skin
import app.odin.ui.Tab
import app.odin.ui.createCampaign
import app.odin.ui.updateOpenCampaignDetails
import app.odin.ui.kit.BaseTheme
import app.odin.ui.kit.YgTheme
import app.odin.ui.shelf.CampaignFormDialog
import app.odin.ui.shelf.TrashDialog
import app.odin.ui.trashCampaign
import app.odin.ui.updateCampaignDetails
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import java.io.File
import java.nio.file.Files

/**
 * Renderiza las pantallas principales a PNG sin abrir ventana, con la campaña de ejemplo.
 * Sirve para revisar la interfaz: `gradle :app:desktop:snapshots` deja las imágenes en `build/snapshots`.
 */
fun main(args: Array<String>) {
    val out = File(args.firstOrNull() ?: "build/snapshots").apply { mkdirs() }
    renderKitGallery(out)
    val store = FolderCampaignStore(Files.createTempDirectory("odin-snap").toFile())
    val state = AppState(store, DesktopPlatform(), CoroutineScope(Dispatchers.Unconfined))
    state.createCampaign("Bruma sobre Puerto Gris", withSample = true)
    val campaign = state.campaign!!
    val varnId = campaign.entries.first { it.name == "Lord Varn" }.id
    val varekId = campaign.entries.first { it.name == "Varek" }.id
    val kaelId = campaign.entries.first { it.name == "Kael Rocanegra" }.id
    val llaveId = campaign.entries.first { it.name == "Llave de la marea" }.id

    // Enriquecemos la campaña principal y llenamos la repisa con varias campañas y 2 en papelera.
    state.closeCampaign()
    state.updateCampaignDetails(
        campaign.id,
        CampaignForm.of(campaign).copy(
            nextSession = "Sábado 20:00",
            summary = "Intriga en Puerto Gris mientras las mareas oscuras despiertan.",
            description = """
                ## La costa de las brumas
                En **Puerto Gris**, las casas mercantes ocultan un pacto antiguo con *las profundidades*.
                - Investigar las desapariciones en el muelle sur.
                - Decidir si confiar en Lord Varn o en la cofradía.
                - Recuperar la Llave de la marea antes del solsticio.
            """.trimIndent(),
            privateNotes = "El verdadero traidor está en el consejo del puerto. **Nyra** sabe más de lo que dice.",
            newCover = sampleCoverPng(0xFF1F3B5C.toInt(), 0xFF0E1B2B.toInt(), 0xFFE3B64A.toInt()),
        ),
    )

    val shelfExtras = listOf(
        CampaignForm(
            name = "Sombras de Valen",
            system = GameSystem.DND5E_2024,
            status = CampaignStatus.ACTIVE,
            newCover = sampleCoverPng(0xFF4A1E2C.toInt(), 0xFF1E0D14.toInt(), 0xFFDA8466.toInt()),
        ),
        CampaignForm(
            name = "La corona de ceniza",
            system = GameSystem.PF2,
            status = CampaignStatus.PAUSED,
            newCover = sampleCoverPng(0xFF284232.toInt(), 0xFF101C15.toInt(), 0xFF6CC890.toInt()),
        ),
        CampaignForm(
            name = "Crónicas interminables de la ciudad sumergida bajo la luna de ceniza y hierro",
            system = GameSystem.DND5E_2014,
            status = CampaignStatus.ACTIVE,
        ),
        CampaignForm(
            name = "Ecos del desierto",
            system = GameSystem.OTHER,
            status = CampaignStatus.FINISHED,
            newCover = sampleCoverPng(0xFF6B4226.toInt(), 0xFF2E1A0E.toInt(), 0xFFE8B23A.toInt()),
        ),
        CampaignForm(
            name = "Bastión del norte",
            system = GameSystem.DND5E_2014,
            newCover = sampleCoverPng(0xFF2C3E50.toInt(), 0xFF121B24.toInt(), 0xFF7AB0F5.toInt()),
        ),
        CampaignForm(
            name = "El pacto de los cuervos",
            system = GameSystem.DND5E_2024,
            newCover = sampleCoverPng(0xFF3A2449.toInt(), 0xFF170E1F.toInt(), 0xFFB9A0FF.toInt()),
        ),
        CampaignForm(name = "Mares de obsidiana", system = GameSystem.PF2),
        CampaignForm(
            name = "Torre de cristal",
            system = GameSystem.DND5E_2014,
            newCover = sampleCoverPng(0xFF174E52.toInt(), 0xFF0A2326.toInt(), 0xFF5CCFD6.toInt()),
        ),
        CampaignForm(
            name = "Frontera roja",
            system = GameSystem.DND5E_2024,
            status = CampaignStatus.PAUSED,
            newCover = sampleCoverPng(0xFF6E2626.toInt(), 0xFF2B0E0E.toInt(), 0xFFF28CB8.toInt()),
        ),
        CampaignForm(
            name = "Caminos de hierro",
            system = GameSystem.OTHER,
            newCover = sampleCoverPng(0xFF3E3B32.toInt(), 0xFF1A1814.toInt(), 0xFFD9822B.toInt()),
        ),
        CampaignForm(
            name = "La última vigilia",
            system = GameSystem.DND5E_2014,
            newCover = sampleCoverPng(0xFF1E3246.toInt(), 0xFF0B141E.toInt(), 0xFFE3B64A.toInt()),
        ),
        CampaignForm(
            name = "Jardín de espinas",
            system = GameSystem.PF2,
            newCover = sampleCoverPng(0xFF234229.toInt(), 0xFF0D1C10.toInt(), 0xFF6CC890.toInt()),
        ),
        CampaignForm(
            name = "Senda del eclipse",
            system = GameSystem.DND5E_2024,
            newCover = sampleCoverPng(0xFF47253B.toInt(), 0xFF1A0D16.toInt(), 0xFFDA8466.toInt()),
        ),
        CampaignForm(
            name = "Islas de la bruma",
            system = GameSystem.DND5E_2014,
            newCover = sampleCoverPng(0xFF1F4052.toInt(), 0xFF0C1A24.toInt(), 0xFF7AB0F5.toInt()),
        ),
    )
    shelfExtras.forEach { state.createCampaign(it) }

    // 2 campañas en la papelera para verificar el contador y la ventana de papelera.
    listOf("One-shot de Halloween", "Prueba de tablero viejo").forEach { name ->
        state.createCampaign(CampaignForm(name = name))
        state.campaigns.firstOrNull { it.name == name }?.let { state.trashCampaign(it.id) }
    }
    state.shelfSelectedId = campaign.id
    state.toast = null

    var showNewDialog by mutableStateOf(false)
    var showTrashDialog by mutableStateOf(false)

    fun opened() {
        if (state.campaign == null) state.openCampaign(state.campaigns.first { it.id == campaign.id })
        state.searchOpen = false
        state.combatUi.battleShown = false
        state.combatUi.shareOpen = false
        state.relationDraft = null
        state.giveDraft = null
        state.fullPlayerSheetId = null
        state.openEntryId = null
        state.tab = Tab.BOARD
        state.boardSkin = Skin.CORK
        state.rolls = emptyList()
        state.diceRollerOpen = false
        state.settingsOpen = false
        state.settingsStart = null
        state.portraitCropDraft = null
        state.updates.release = null
        state.notebook.historyOpen = false
        state.pendingChanges = null
        state.tableView = false
        state.campaignInfoOpen = false
        state.navigationSection = NavigationSection.CAMPAIGN
        state.catalogAll = false
        if (state.campaign?.theme != null) state.update { it.copy(theme = null) }
        showNewDialog = false
        showTrashDialog = false
    }

    // Cada escena deja la app en un estado; se captura en negro y blanco, en normal y Muy grande.
    val scenes: List<Pair<String, () -> Unit>> = listOf(
        "01-repisa" to { opened(); state.closeCampaign(); state.shelfSelectedId = campaign.id; state.toast = null },
        "02-tablero-copo" to { opened(); state.boardSkin = Skin.SNOW },
        "02b-ficha-campana" to {
            opened()
            state.boardSkin = Skin.SNOW
            if (state.campaign?.coverPath == null) {
                val form = CampaignForm.of(state.campaign!!).copy(
                    description = "**Puerto Gris** esconde un pacto con *las profundidades*.\n\n- Desapariciones en el muelle sur\n- Un eclipse que se acerca",
                    privateNotes = "El traidor está en el consejo del puerto.",
                    nextSession = "Sábado 20:00",
                    newCover = sampleCoverPng(0xFF1F3B5C.toInt(), 0xFF0E1B2B.toInt(), 0xFFE3B64A.toInt()),
                )
                state.updateOpenCampaignDetails(form)
            }
            state.campaignInfoOpen = true
        },
        "03-tablero-corcho" to { opened(); state.boardSkin = Skin.CORK },
        "03b-tablero-manual" to {
            opened(); state.boardSkin = Skin.MANUAL
            if (state.campaign!!.manualBoard.isEmpty()) {
                val ids = state.campaign!!.entries.take(6).map { it.id }
                state.updateQuiet { it.copy(manualBoard = app.odin.ui.manualGridPositions(ids, 1f)) }
            }
        },
        "04-ficha-npc" to { opened(); state.openEntryId = varnId },
        "05-npc" to { opened(); state.tab = Tab.NPCS },
        "06-fichas-facciones" to { opened(); state.tab = Tab.ENTRIES; state.entriesCategory = Category.FACTION },
        "07-calendario" to { opened(); state.tab = Tab.TIME },
        "07b-linea-tiempo" to { opened(); state.tab = Tab.TIMELINE },
        "07c-sesiones" to { opened(); state.tab = Tab.SESSIONS },
        "50-combate" to { opened(); combatScene(state) },
        "51-combate-agregar" to { opened(); combatScene(state); state.combatUi.adding = true },
        "52-combate-por-iniciar" to { opened(); combatScene(state); state.combatUi.delete(state.combatUi.current(state.campaign!!)!!.id) },
        "53-combate-jugadores" to { opened(); combatScene(state); state.toggleTableView() },
        "57-batalla-mapa" to { opened(); battleScene(state, "mapa") },
        "58-batalla-niebla" to { opened(); battleScene(state, "niebla") },
        "59-batalla-zona" to { opened(); battleScene(state, "zona") },
        "60-celulares" to {
            opened(); battleScene(state, "mover")
            val real = PlayerShareServer(state)
            // Sin abrir nada en la red: solo para dibujar la ventana, siempre con la misma dirección.
            state.combatUi.share = object : app.odin.ui.combat.ShareHost {
                override val running = true
                override fun start(): String? = null
                override fun stop() {}
                override val addresses = listOf("192.168.1.10", "10.0.0.4")
                override fun link(entryId: String, address: String) = "http://$address:40123/muestra-de-una-llave-aqui/"
                override fun qr(text: String) = real.qr(text)
            }
            state.combatUi.shareOpen = true
        },
        "54-encuentro-libreta" to { opened(); combatScene(state); state.sessionUi.exitMesa(); state.tab = Tab.NOTEBOOK; state.notebook.open("pg-puente") },
        "56-armar-encuentro" to { opened(); combatScene(state); state.sessionUi.exitMesa(); state.tab = Tab.NOTEBOOK; state.notebook.open("pg-puente"); state.combatUi.buildingId = "b-puente" },
        "55-grupo-caido" to {
            opened(); combatScene(state)
            state.update { c -> c.copy(entries = c.entries.map { if (it.id == kaelId) it.copy(stats = it.stats?.copy(currentHp = 0)) else it }) }
        },
        "08-biblioteca" to { opened(); state.tab = Tab.LIBRARY },
        "10-buscar" to { opened(); state.searchOpen = true },
        "11-relacion" to { opened(); state.relationDraft = RelationDraft(varnId, varekId, campaign.relations.first().id) },
        "13-copo-ficha-nueva" to {
            opened(); state.boardSkin = Skin.SNOW
            val puerto = state.campaign!!.entries.first { it.name == "Puerto Gris" }.id
            if (state.entry("e_nuevo") == null) state.update { it.copy(entries = it.entries + Entry(id = "e_nuevo", category = Category.CHARACTER, name = "Recién llegado", placeId = puerto)) }
        },
        "14-personajes" to { opened(); state.tab = Tab.PLAYERS },
        "15-ficha-pj" to { opened(); state.tab = Tab.PLAYERS; state.openEntryId = kaelId },
        "16-dar-objeto" to {
            opened(); state.tab = Tab.PLAYERS; state.openEntryId = kaelId
            state.giveDraft = GiveDraft(kaelId, state.entry(kaelId)!!.inventory.items.first().id, null)
        },
        "17-ficha-objeto" to { opened(); state.tab = Tab.ENTRIES; state.entriesCategory = Category.ITEM; state.openEntryId = llaveId },
        "18-hoja-pj" to { opened(); state.openPlayerSheet(kaelId) },
        "19-bestiario" to {
            opened(); state.tab = Tab.BESTIARY
            val lobo = state.campaign!!.entries.firstOrNull { it.name == "Lobo terrible" }
                ?: app.odin.core.SrdCreatures.search("Lobo terrible").first().toEntry(1L).also { e -> state.update { it.copy(entries = it.entries + e) } }
            state.openEntryId = lobo.id
        },
        "20-dados" to { opened(); state.openEntryId = varnId; state.roll("Bola de fuego" to "8d6", "Ataque" to "1d20+5", "Mezcla" to "1d4+1d8+1d10+1d12") },
        "21-generadores" to { opened(); state.tab = Tab.GENERATORS },
        "22-configuracion" to { opened(); state.settingsOpen = true },
        "22c-recorte-retrato" to {
            opened(); state.tab = Tab.NPCS; state.openEntryId = varnId
            // Imagen ancha (800×400) con franjas, para ver que se puede alejar y mover.
            val surf = org.jetbrains.skia.Surface.makeRasterN32Premul(800, 400)
            listOf(0xFF7A2E2E.toInt(), 0xFF3FA36B.toInt(), 0xFF4A86C8.toInt(), 0xFFE8B23A.toInt()).forEachIndexed { i, col ->
                surf.canvas.drawRect(org.jetbrains.skia.Rect.makeXYWH(i * 200f, 0f, 200f, 400f), org.jetbrains.skia.Paint().apply { color = col })
            }
            val png = surf.makeImageSnapshot().encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes
            state.portraitCropDraft = app.odin.ui.PortraitCropDraft(varnId, "ancha.png", png, org.jetbrains.skia.Image.makeFromEncoded(png).toComposeImageBitmap())
        },
        "22b-conexion-ia" to {
            opened(); state.settingsStart = "MCP"; state.settingsOpen = true
            state.changeAppSettings(state.settings.copy(mcp = app.odin.core.McpSettings(enabled = true, token = "token-de-ejemplo")))
            state.mcp.status = "Escuchando en 127.0.0.1:47213"
        },
        "23-mesa" to {
            opened()
            state.update { camp -> camp.copy(entries = camp.entries.map { if (it.name == "Nyra") it.copy(isPrivate = true) else it }) }
            state.toggleTableView()
        },
        "24-tema-medieval" to { opened(); state.update { it.copy(theme = app.odin.ui.kit.CampaignTheme.MEDIEVAL) }; state.tab = Tab.NPCS; state.openEntryId = varnId },
        "25-cambios-del-jugador" to {
            opened(); state.tab = Tab.PLAYERS
            val k = state.entry(kaelId)!!
            val after = k.copy(stats = k.stats?.copy(hitPoints = (k.stats?.hitPoints ?: 0) + 7), inventory = k.inventory.copy(items = k.inventory.items.drop(1)))
            state.pendingChanges = app.odin.ui.PendingChanges("Cambios de ${k.name} (del jugador)", k.id, after, app.odin.core.PlayerDiff.diff(k, after))
        },
        *notebookScenes(state, ::opened, varnId).toTypedArray(),
        *sessionScenes(state, ::opened, varnId).toTypedArray(),
        *toolScenes(state, ::opened, varnId).toTypedArray(),
        "12-nueva-campana" to { opened(); state.closeCampaign(); state.shelfSelectedId = campaign.id; state.toast = null; showNewDialog = true },
        "12b-papelera" to { opened(); state.closeCampaign(); state.shelfSelectedId = campaign.id; state.toast = null; showTrashDialog = true },
    )

    ImageComposeScene(1500, 920).use { scene ->
        scene.setContent {
            App(state)
            if (showNewDialog) {
                YgTheme(state.settings) {
                    CampaignFormDialog(state = state, onDismiss = { showNewDialog = false }, onSave = { showNewDialog = false })
                }
            }
            if (showTrashDialog) {
                YgTheme(state.settings) {
                    TrashDialog(state = state, onDismiss = { showTrashDialog = false })
                }
            }
        }
        var time = 0L
        fun shot(name: String, frames: Int) {
            // El PDF se dibuja en otro hilo: se le da tiempo antes de la captura.
            if ("pdf" in name) repeat(8) { Thread.sleep(150); time += 16_000_000L; scene.render(time) }
            repeat(frames) {
                time += 16_000_000L
                scene.render(time)
            }
            val data = scene.render(time).encodeToData(EncodedImageFormat.PNG) ?: error("No se pudo codificar $name")
            File(out, "$name.png").writeBytes(data.bytes)
            println("Imagen: ${File(out, "$name.png").absolutePath}")
        }
        for (base in BaseTheme.entries) {
            for (scale in listOf(UiScale.NORMAL, UiScale.XLARGE)) {
                state.setBase(base)
                state.setScale(scale)
                val suffix = "${if (base == BaseTheme.DARK) "negro" else "blanco"}-${if (scale == UiScale.NORMAL) "normal" else "muygrande"}"
                for ((name, setup) in scenes.filter { (n, _) -> System.getenv("SNAP_ONLY")?.let { it in n } ?: true }) {
                    setup()
                    // Cartas necesita varios fotogramas para que la física se acomode y se centre.
                    val frames = if ("corcho" in name) 400 else if ("dados" in name) 140 else 30
                    shot("$name-$suffix", frames)
                }
            }
            // Repisa también en tamaño Grande (el que usa Odin).
            state.setBase(base)
            state.setScale(UiScale.LARGE)
            opened(); state.closeCampaign(); state.shelfSelectedId = campaign.id; state.toast = null
            shot("01-repisa-${if (base == BaseTheme.DARK) "negro" else "blanco"}-grande", 30)
        }
        state.setBase(BaseTheme.DARK)
        state.setScale(UiScale.NORMAL)
        opened()
        state.newEntry(Category.CHARACTER, random = true)
        shot("09-npc-al-azar-negro-normal", 60)
    }
    kotlin.system.exitProcess(0)
}

/** Genera una carátula 2:3 (300×450 PNG) estilizada para las capturas de la repisa. */
private fun sampleCoverPng(topColor: Int, bottomColor: Int, accentColor: Int): ByteArray {
    val w = 300
    val h = 450
    val surface = Surface.makeRasterN32Premul(w, h)
    val canvas = surface.canvas
    canvas.drawRect(Rect.makeWH(w.toFloat(), h.toFloat()), Paint().apply { color = topColor })
    canvas.drawRect(Rect.makeLTRB(0f, h * 0.52f, w.toFloat(), h.toFloat()), Paint().apply { color = bottomColor })
    val framePaint = Paint().apply {
        color = accentColor
        setStroke(true)
        strokeWidth = 4f
    }
    canvas.drawRect(Rect.makeLTRB(22f, 22f, w - 22f, h - 22f), framePaint)
    canvas.drawCircle(w / 2f, h * 0.42f, 58f, framePaint)
    val linePaint = Paint().apply { color = accentColor }
    canvas.drawRect(Rect.makeLTRB(70f, h * 0.72f, w - 70f, h * 0.72f + 6f), linePaint)
    canvas.drawRect(Rect.makeLTRB(105f, h * 0.78f, w - 105f, h * 0.78f + 4f), linePaint)
    val data = surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG) ?: error("No se pudo generar carátula")
    return data.bytes
}

/** Un combate a media ronda: daño, estados, un empate y un grupo de esbirros. */
/** La pantalla de batalla con las opciones de [tool]. El mapa es Chromium y aquí no se dibuja. */
private fun battleScene(state: AppState, tool: String) {
    combatScene(state)
    state.combatUi.openBattle()
    state.combatUi.onBoard(app.odin.core.combat.BoardAction("options", text = """{"tool":"$tool","map":true,"width":24.5,"sight":12,"zonename":""}"""))
}

private fun combatScene(state: AppState) {
    val ui = state.combatUi
    ui.adding = false
    val body = "La niebla baja hasta el agua. El puente cruje bajo sus pies.\n\n> [!encuentro] Emboscada en el puente\n> Los lobos bloquean la salida. ^b-puente\n\n> [!leer] Al terminar\n> El río se lleva el último aullido. ^b-despues"
    if (state.campaign!!.pages.none { it.id == "pg-puente" }) state.update { it.copy(pages = it.pages + app.odin.core.notebook.Page("pg-puente", "Puente.md", "El puente viejo", body = body)) }
    state.sessionUi.startPage(state.campaign!!.pages.first { it.id == "pg-puente" })
    if (state.campaign!!.combats.isEmpty()) {
        ui.create("Emboscada en el puente", blockId = "b-puente")
        val foes = app.odin.core.SrdCreatures.all.map { it.toEntry(0) }
        ui.add(foes.first { it.name.startsWith("Lobo") }, 2, grouped = false)
        ui.add(foes.first { it.name.startsWith("Trasgo") || it.name.startsWith("Goblin") }, 3, grouped = true)
        fun who(i: Int) = ui.current(state.campaign!!)!!.combatants.let { it[i.coerceAtMost(it.lastIndex)] }
        val turns = ui.current(state.campaign!!)!!.turns()
        turns.forEachIndexed { i, t -> ui.change { app.odin.core.combat.CombatOps.setInitiative(it, t.first().id, listOf(18, 15, 15, 9, 7)[i % 5]) } }
        ui.start()
        ui.changeOne(who(0)) { it.copy(concentration = "Bendición") }
        ui.changeStats(who(1)) { it.copy(currentHp = it.hitPoints / 3, conditions = setOf("Derribado")) }
        ui.changeStats(who(2)) { it.copy(currentHp = 0) }
        ui.mark(who(1), true)
        ui.mark(who(3), true)
    }
    state.toast = null
}
