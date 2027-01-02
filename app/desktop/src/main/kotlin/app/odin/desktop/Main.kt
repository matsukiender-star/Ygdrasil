package app.odin.desktop

import app.odin.ui.kit.look
import app.odin.ui.combat.setPanel
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.decodeToImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberDialogState
import androidx.compose.ui.window.rememberWindowState
import app.odin.data.FolderCampaignStore
import app.odin.data.SettingsStore
import app.odin.ui.App
import app.odin.ui.AppState
import app.odin.ui.openLink
import java.io.File

/** Clase de la ventana en Linux (WM_CLASS): con ella la barra del escritorio encuentra el ícono en el `.desktop`. */
private fun setLinuxWindowClass() {
    if (!System.getProperty("os.name").orEmpty().startsWith("Linux")) return
    runCatching {
        val tk = java.awt.Toolkit.getDefaultToolkit()
        tk.javaClass.getDeclaredField("awtAppClassName").apply { isAccessible = true }.set(tk, "Ygdrasil")
    }
}

private val linkFile get() = File(FolderCampaignStore.defaultRoot().parentFile, "enlace")

fun main(args: Array<String>) {
    val link = args.firstOrNull { app.odin.core.AppLink.parse(it) != null }
    if (link != null && LinkOpener.send(linkFile, link)) return // ya hay una abierta: que lo abra ella
    setLinuxWindowClass()
    app(link)
}

private fun app(link: String?) = application {
    val scope = rememberCoroutineScope()
    val platform = remember { DesktopPlatform() }
    val state = remember {
        val store = FolderCampaignStore()
        val settings = SettingsStore(File(FolderCampaignStore.defaultRoot().parentFile, "ajustes.json"))
        AppState(store, platform, scope, settings.load(), settings::save)
    }
    val board = remember { BoardServer(state) }
    remember { PlayerShareServer(state).also { state.combatUi.share = it } }
    remember {
        platform.boardHost = object : app.odin.ui.combat.BoardHost {
            @androidx.compose.runtime.Composable
            override fun Map(combatId: String, covered: Boolean, commands: kotlinx.coroutines.flow.Flow<String>, modifier: androidx.compose.ui.Modifier) {
                board.Theme()
                val url = remember(combatId) { runCatching { board.open(combatId) + "&panel" } }
                url.getOrNull()?.let { platform.editorHost.Page(it, modifier, covered, commands) } ?: app.odin.ui.kit.YText("No se pudo abrir el mapa: ${url.exceptionOrNull()?.message}")
            }
        }
    }
    val mcpWindow = remember { arrayOfNulls<java.awt.Window>(1) }
    val mcp = remember {
        DesktopMcpServer(state) { mcpWindow[0] }.also { state.mcp.host = it; it.apply(state.settings.mcp) }
    }
    Window(
        onCloseRequest = { state.requestExit { mcp.stop(); board.stop(); state.combatUi.share?.stop(); platform.editorHost.dispose(); exitApplication() } },
        title = "Ygdrasil: organizador de campañas",
        state = rememberWindowState(width = 1500.dp, height = 920.dp),
        icon = remember { Thread.currentThread().contextClassLoader.getResourceAsStream("ygdrasil.png")?.use { BitmapPainter(it.readAllBytes().decodeToImageBitmap()) } },
        onPreviewKeyEvent = { ev ->
            ev.type == KeyEventType.KeyDown && state.onKey(ev.key, ev.isCtrlPressed, ev.isShiftPressed, ev.isAltPressed)
        },
    ) {
        mcpWindow[0] = window
        DisposableEffect(Unit) {
            val links = runCatching {
                LinkOpener(linkFile) { l -> java.awt.EventQueue.invokeLater { state.openLink(l); window.isMinimized = false; window.toFront(); window.requestFocus() } }
            }.getOrNull()
            link?.let(state::openLink)
            onDispose { links?.stop() }
        }
        // Botones laterales del ratón: Atrás y Adelante. Compose no los entrega en Linux, así que se leen de AWT
        // (Linux: 6 y 7; Windows y macOS: 4 y 5).
        DisposableEffect(Unit) {
            val listener = java.awt.event.AWTEventListener { e ->
                if (e.id == java.awt.event.MouseEvent.MOUSE_PRESSED) when ((e as java.awt.event.MouseEvent).button) {
                    4, 6 -> state.nav.back()
                    5, 7 -> state.nav.forward()
                }
            }
            java.awt.Toolkit.getDefaultToolkit().addAWTEventListener(listener, java.awt.AWTEvent.MOUSE_EVENT_MASK)
            onDispose { java.awt.Toolkit.getDefaultToolkit().removeAWTEventListener(listener) }
        }
        App(state)
    }
    // Para arrastrarla a la tele o al otro monitor: solo enseña lo que los jugadores pueden saber.
    if (state.combatUi.playersWindow && state.campaign != null) Window(
        onCloseRequest = { state.combatUi.closePlayers() },
        title = "Ygdrasil: pantalla de jugadores",
        state = rememberWindowState(width = 900.dp, height = 700.dp),
    ) { app.odin.ui.combat.PlayersWindow(state) }
    state.combatUi.boardId?.takeIf { id -> state.campaign?.combats?.any { it.id == id } == true }?.let { id ->
        app.odin.ui.combat.BattlePanel.entries.filter { state.settings.battlePanels[it] == app.odin.ui.combat.PanelMode.OUT }.forEach { p ->
            androidx.compose.runtime.key(p) {
                val big = p == app.odin.ui.combat.BattlePanel.MAP
                if (state.combatUi.battleShown) Window(
                    onCloseRequest = { state.setPanel(p, app.odin.ui.combat.PanelMode.OPEN) }, title = "Ygdrasil: ${p.label.lowercase()}",
                    state = rememberWindowState(width = if (big) 1280.dp else 620.dp, height = if (p == app.odin.ui.combat.BattlePanel.TOOLS) 220.dp else 800.dp),
                ) { app.odin.ui.combat.BattlePanelWindow(state, p) }
            }
        }
        if (state.combatUi.boardForPlayers) BoardWindow(state, platform, "Ygdrasil: tablero de jugadores", { board.open(id) + "&jugadores" }) { state.combatUi.closePlayersBoard() }
    }
    // Sueltas del DM. Son diálogos para que los acomodadores de ventanas (Krohnkite) las dejen flotando: una ventana normal
    // la meten al mosaico y le quitan «siempre encima». En Hyprland «siempre encima» no hace nada: ahí se fija con una regla del compositor.
    if (state.diceWindow) DialogWindow(
        onCloseRequest = { state.closeDiceWindow() },
        title = "Ygdrasil: dados",
        state = rememberDialogState(width = 440.dp, height = 560.dp),
        alwaysOnTop = state.floatOnTop,
    ) { app.odin.ui.DiceWindow(state) }
    if (state.combatUi.turnsWindow && state.campaign != null) DialogWindow(
        onCloseRequest = { state.combatUi.turnsWindow = false },
        title = "Ygdrasil: turnos",
        state = rememberDialogState(width = 360.dp, height = 520.dp),
        alwaysOnTop = state.floatOnTop,
    ) { app.odin.ui.TurnsWindow(state) }
}

@androidx.compose.runtime.Composable
private fun BoardWindow(state: AppState, platform: DesktopPlatform, title: String, address: () -> String, onClose: () -> Unit) = Window(
    onCloseRequest = onClose, title = title, state = rememberWindowState(width = 1280.dp, height = 800.dp),
) {
    val c = state.campaign ?: return@Window
    app.odin.ui.kit.YgTheme(state.settings, c.look) { // theme es null si la campaña usa el general
        val url = remember(state.combatUi.boardId) { runCatching(address) }
        url.getOrNull()?.let { platform.editorHost.Page(it, androidx.compose.ui.Modifier.fillMaxSize()) }
            ?: app.odin.ui.kit.YText("No se pudo abrir el tablero: ${url.exceptionOrNull()?.message}")
    }
}
