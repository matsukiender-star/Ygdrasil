// Partes de este archivo se basan en DesktopBrowserRuntime y WebBrowserView de Sumizuri
// (Copyright not-akari, GPL-3.0, https://github.com/not-akari/sumizuri): cómo arrancar KCEF y meter Chromium en Compose.
package app.odin.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.unit.dp
import app.odin.core.notebook.WEB_EDITOR_TIMEOUT_MS
import app.odin.core.notebook.WebEditorBridge
import app.odin.core.notebook.WebEditorHost
import app.odin.core.notebook.extractWebEditor
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import dev.datlag.kcef.KCEF
import dev.datlag.kcef.KCEFBrowser
import dev.datlag.kcef.KCEFClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.cef.browser.CefBrowser
import org.cef.browser.CefFrame
import org.cef.browser.CefMessageRouter
import org.cef.browser.CefRendering
import org.cef.callback.CefQueryCallback
import org.cef.handler.CefLifeSpanHandlerAdapter
import org.cef.handler.CefMessageRouterHandlerAdapter
import java.io.File
import java.time.Instant
import javax.swing.SwingUtilities

/**
 * Editor Libre en Chromium (KCEF). Chromium arranca la primera vez que se abre una página en modo Libre.
 * En Linux necesita tres cosas que ya se probaron en Hyprland: `--ozone-platform=x11` (si no, se abre en otra ventana),
 * crear el navegador con la ventana ya en pantalla y esconderlo mientras hay un menú o ventana encima (si no, los tapa).
 */
class KcefEditorHost(private val dataDir: File) : WebEditorHost {
    private val starter = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private var starting: Deferred<String?>? = null
    private var failedReason: String? = null
    private var page: File? = null
    private val osName = System.getProperty("os.name").orEmpty()
    private val isLinux = osName.startsWith("Linux")
    private val isWindows = osName.startsWith("Windows")
    private val isMac = osName.startsWith("Mac")

    /**
     * Busca el bundle de Chromium ya instalado sin descargar nada de internet:
     * 1. Carpeta empacada dentro del instalador (solo lectura).
     * 2. Carpeta de datos del usuario (`<datos>/navegador`), útil en desarrollo (`gradlew run`).
     */
    private fun resolveInstallDir(): File? {
        val bundled = System.getProperty("compose.application.resources.dir")
            ?.takeIf { it.isNotBlank() }
            ?.let { File(it, "navegador") }
        if (bundled != null && isReadyJcefDir(bundled)) return bundled

        val local = File(dataDir, "navegador")
        if (isReadyJcefDir(local)) return local

        return null
    }

    private fun isReadyJcefDir(dir: File): Boolean {
        if (!dir.isDirectory || !File(dir, "install.lock").isFile) return false
        return when {
            isLinux -> File(dir, "jcef_helper").isFile
            isWindows -> File(dir, "jcef_helper.exe").isFile
            else -> true
        }
    }

    override fun logError(message: String, cause: Throwable?) {
        val line = buildString {
            append(Instant.now()).append(" [KCEF] ").append(message).append('\n')
            if (cause != null) append(cause.stackTraceToString()).append('\n')
        }
        System.err.print(line)
        runCatching {
            dataDir.mkdirs()
            File(dataDir, "editor.log").appendText(line, Charsets.UTF_8)
        }
    }

    /** El cliente nuevo, o el motivo por el que no se pudo. */
    private suspend fun client(): Result<KCEFClient> {
        val start = lock.withLock {
            failedReason?.let { return Result.failure(IllegalStateException(it)) }
            starting ?: starter.async { start() }.also { starting = it }
        }
        // start() devuelve null cuando todo salió bien: se envuelve para no confundirlo con el tiempo agotado.
        val result = withTimeoutOrNull(WEB_EDITOR_TIMEOUT_MS) { Result.success(start.await()) }
        if (result == null) {
            val msg = "El editor tardó más de 20 s en arrancar."
            lock.withLock { if (failedReason == null) failedReason = msg }
            logError("Chromium tardó más de 20 s en arrancar.")
            return Result.failure(IllegalStateException(msg))
        }
        result.getOrNull()?.let { msg ->
            lock.withLock { failedReason = msg }
            return Result.failure(IllegalStateException(msg))
        }
        return KCEF.newClientOrNull()?.let { Result.success(it) } ?: run {
            val msg = "No se pudo abrir el editor."
            logError(msg)
            Result.failure(IllegalStateException(msg))
        }
    }

    private suspend fun start(): String? {
        var failure: String? = null
        val resolvedDir = resolveInstallDir()
        if (resolvedDir == null) {
            val msg = "El navegador interno no está instalado en este equipo. Puedes seguir con el editor de Bloques."
            logError("No se encontró un bundle de JCEF listo ni en recursos empacados ni en ${File(dataDir, "navegador").absolutePath}.")
            return msg
        }
        page = runCatching { extractWebEditor(File(dataDir, "editor")) }.getOrElse {
            val msg = "No se pudo preparar el editor: ${it.message}"
            logError(msg, it)
            return msg
        }
        try {
            KCEF.init(
                builder = {
                    // Chromium solo lee sus opciones desde aquí (la lista del arranque se pierde en Windows y Linux).
                    val args = listOf("--no-first-run", "--no-default-browser-check", "--disable-component-update", "--disable-background-networking") +
                        if (isLinux) listOf("--ozone-platform=x11") else emptyList()
                    appHandler(KCEF.AppHandler(args.toTypedArray()))
                    installDir(resolvedDir)
                    settings {
                        // Chromium no los encuentra solo desde donde está Java en Windows y Linux.
                        if (!isMac) {
                            localesDirPath = File(resolvedDir, "locales").absolutePath
                            resourcesDirPath = resolvedDir.absolutePath
                            browserSubProcessPath = File(resolvedDir, if (isLinux) "jcef_helper" else "jcef_helper.exe").absolutePath
                        }
                        cachePath = File(dataDir, "navegador-cache").absolutePath
                    }
                },
                onError = {
                    failure = "No se pudo abrir el editor: ${it?.message}"
                    logError(failure!!, it)
                },
                onRestartRequired = {
                    failure = "El editor quedó instalado. Cierra y vuelve a abrir Ygdrasil."
                    logError(failure!!)
                },
            )
        } catch (e: Exception) {
            failure = "No se pudo abrir el editor: ${e.message}"
            logError(failure!!, e)
        }
        return failure
    }

    @Composable
    override fun Editor(bridge: WebEditorBridge, covered: Boolean, modifier: Modifier, onError: (String) -> Unit) {
        var browser by remember(bridge) { mutableStateOf<KCEFBrowser?>(null) }
        var client by remember(bridge) { mutableStateOf<KCEFClient?>(null) }
        var problem by remember(bridge) { mutableStateOf<String?>(null) }
        LaunchedEffect(bridge) {
            val c = client().getOrElse {
                val msg = it.message ?: "No se pudo abrir el editor."
                problem = msg
                onError(msg)
                return@LaunchedEffect
            }
            val router = CefMessageRouter.create()
            router.addHandler(object : CefMessageRouterHandlerAdapter() {
                override fun onQuery(b: CefBrowser, f: CefFrame, id: Long, request: String, persistent: Boolean, cb: CefQueryCallback): Boolean {
                    SwingUtilities.invokeLater { bridge.receive(request) }
                    cb.success("")
                    return true
                }
            }, true)
            c.addMessageRouter(router)
            // Nada de ventanas emergentes: los enlaces los decide la app.
            c.addLifeSpanHandler(object : CefLifeSpanHandlerAdapter() {
                override fun onBeforePopup(b: CefBrowser, f: CefFrame, url: String, name: String?) = true
            })
            val b = runCatching { c.createBrowser(page!!.toURI().toString(), CefRendering.DEFAULT, false) }.getOrElse {
                val msg = "No se pudo crear la vista del editor: ${it.message}"
                logError(msg, it)
                c.dispose()
                problem = msg
                onError(msg)
                return@LaunchedEffect
            }
            bridge.attach { json -> b.executeJavaScript(WebEditorBridge.script(json), "", 0) }
            client = c
            browser = b
        }
        DisposableEffect(bridge) {
            onDispose {
                bridge.attach(null)
                browser?.dispose()
                client?.dispose()
            }
        }
        val b = browser
        // Chromium es una ventana nativa que se pinta encima de todo, y su hueco tapa lo que Compose dibuje ahí.
        // Mientras haya un menú o ventana abierta, el hueco sale de la pantalla (el navegador sigue vivo) y vuelve al cerrarla,
        // como hace Sumizuri. Si Chromium recarga la página al volver, el editor avisa "ready" y la app le manda la página otra vez.
        if (b != null && !covered) SwingPanel(factory = { b.uiComponent }, modifier = modifier, background = Yg.c.bg)
        else Box(modifier.padding(24.dp), contentAlignment = Alignment.Center) {
            if (b == null) YText(problem ?: "Abriendo el editor…", color = if (problem != null) Yg.c.danger else Yg.c.muted)
        }
    }

    /** Una página propia de la app (el tablero) a ventana completa. */
    @Composable
    fun Page(url: String, modifier: Modifier, covered: Boolean = false, commands: kotlinx.coroutines.flow.Flow<String>? = null) {
        var open by remember(url) { mutableStateOf<Pair<KCEFClient, KCEFBrowser>?>(null) }
        var problem by remember(url) { mutableStateOf<String?>(null) }
        LaunchedEffect(url) {
            val c = client().getOrElse { problem = it.message ?: "No se pudo abrir el tablero."; return@LaunchedEffect }
            c.addLifeSpanHandler(object : CefLifeSpanHandlerAdapter() {
                override fun onBeforePopup(b: CefBrowser, f: CefFrame, url: String, name: String?) = true
            })
            runCatching { c.createBrowser(url, CefRendering.DEFAULT, false) }
                .onSuccess { open = c to it }
                .onFailure { logError("No se pudo crear la vista del tablero", it); c.dispose(); problem = "No se pudo abrir el tablero: ${it.message}" }
        }
        DisposableEffect(url) { onDispose { open?.let { (c, b) -> b.dispose(); c.dispose() } } }
        val b = open?.second
        LaunchedEffect(b, commands) { if (b != null) commands?.collect { b.executeJavaScript(it, url, 0) } }
        // El navegador es nativo y taparía los menús de la app: mientras hay uno encima se esconde.
        if (b != null && covered) Box(modifier) else if (b != null) SwingPanel(factory = { b.uiComponent }, modifier = modifier, background = Yg.c.bg)
        else Box(modifier.padding(24.dp), contentAlignment = Alignment.Center) { YText(problem ?: "Abriendo el tablero…", color = if (problem != null) Yg.c.danger else Yg.c.muted) }
    }

    fun dispose() = runCatching { KCEF.disposeBlocking() }
}
