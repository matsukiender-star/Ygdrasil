package app.odin.desktop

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
import java.io.File

/** Clase de la ventana en Linux (WM_CLASS): con ella la barra del escritorio encuentra el ícono en el `.desktop`. */
private fun setLinuxWindowClass() {
    if (!System.getProperty("os.name").orEmpty().startsWith("Linux")) return
    runCatching {
        val tk = java.awt.Toolkit.getDefaultToolkit()
        tk.javaClass.getDeclaredField("awtAppClassName").apply { isAccessible = true }.set(tk, "Ygdrasil")
    }
}

fun main() {
    setLinuxWindowClass()
    app()
}

private fun app() = application {
    val scope = rememberCoroutineScope()
    val platform = remember { DesktopPlatform() }
    val state = remember {
        val store = FolderCampaignStore()
        val settings = SettingsStore(File(FolderCampaignStore.defaultRoot().parentFile, "ajustes.json"))
        AppState(store, platform, scope, settings.load(), settings::save)
    }
    val mcpWindow = remember { arrayOfNulls<java.awt.Window>(1) }
    val mcp = remember {
        DesktopMcpServer(state) { mcpWindow[0] }.also { state.mcp.host = it; it.apply(state.settings.mcp) }
    }
    Window(
        onCloseRequest = { state.requestExit { mcp.stop(); platform.editorHost.dispose(); exitApplication() } },
        title = "Ygdrasil: organizador de campañas",
        state = rememberWindowState(width = 1500.dp, height = 920.dp),
        icon = remember { Thread.currentThread().contextClassLoader.getResourceAsStream("ygdrasil.png")?.use { BitmapPainter(it.readAllBytes().decodeToImageBitmap()) } },
        onPreviewKeyEvent = { ev ->
            ev.type == KeyEventType.KeyDown && state.onKey(ev.key, ev.isCtrlPressed, ev.isShiftPressed, ev.isAltPressed)
        },
    ) {
        mcpWindow[0] = window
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
        onCloseRequest = { state.combatUi.playersWindow = false },
        title = "Ygdrasil: pantalla de jugadores",
        state = rememberWindowState(width = 900.dp, height = 700.dp),
    ) { app.odin.ui.combat.PlayersWindow(state) }
    // Sueltas del DM. Son diálogos para que los acomodadores de ventanas (Krohnkite) las dejen flotando: una ventana normal
    // la meten al mosaico y le quitan «siempre encima». En Hyprland «siempre encima» no hace nada: ahí se fija con una regla del compositor.
    if (state.diceWindow) DialogWindow(
        onCloseRequest = { state.diceWindow = false },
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
