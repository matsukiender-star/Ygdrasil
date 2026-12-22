package app.odin.desktop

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
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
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
        App(state)
    }
}
