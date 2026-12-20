package app.odin.android

import android.annotation.SuppressLint
import android.util.Log
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.odin.core.notebook.WebEditorBridge
import app.odin.core.notebook.WebEditorHost
import app.odin.core.notebook.extractWebEditor
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.ByteArrayInputStream
import java.io.File
import java.time.Instant

/**
 * Editor Libre en Android usando el WebView del sistema sin acceso a red.
 * Extrae el editor web y las fuentes a [dataDir]/editor, expone `YgdAndroid.post(json)`
 * y manda mensajes hacia JS con `evaluateJavascript("window.ygd && window.ygd.receive(...)")`.
 */
class AndroidWebEditorHost(private val dataDir: File) : WebEditorHost {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private var prepared: Deferred<Result<File>>? = null

    override fun logError(message: String, cause: Throwable?) {
        Log.e("YgdrasilWebEditor", message, cause)
        val line = buildString {
            append(Instant.now()).append(" [WebView] ").append(message).append('\n')
            if (cause != null) append(cause.stackTraceToString()).append('\n')
        }
        runCatching {
            dataDir.mkdirs()
            File(dataDir, "editor.log").appendText(line, Charsets.UTF_8)
        }
    }

    private suspend fun prepareEditor(): Result<File> {
        val task = lock.withLock {
            prepared ?: scope.async {
                runCatching { extractWebEditor(File(dataDir, "editor")) }
            }.also { prepared = it }
        }
        return task.await()
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Composable
    override fun Editor(
        bridge: WebEditorBridge,
        covered: Boolean,
        modifier: Modifier,
        onError: (String) -> Unit,
    ) {
        var indexFile by remember(bridge) { mutableStateOf<File?>(null) }
        val bgColor = Yg.c.bg.toArgb()

        LaunchedEffect(bridge) {
            prepareEditor()
                .onSuccess { indexFile = it }
                .onFailure {
                    val msg = "No se pudo preparar el editor: ${it.message}"
                    logError(msg, it)
                    onError(msg)
                }
        }

        val file = indexFile
        if (file == null) {
            Box(modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                YText("Abriendo el editor…", color = Yg.c.muted)
            }
            return
        }

        val indexUrl = remember(file) { file.toURI().toString() }
        key(bridge) {
            AndroidView(
                modifier = modifier,
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(bgColor)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = true
                        @Suppress("DEPRECATION")
                        settings.allowFileAccessFromFileURLs = true
                        @Suppress("DEPRECATION")
                        settings.allowUniversalAccessFromFileURLs = false
                        settings.blockNetworkLoads = true
                        settings.blockNetworkImage = true
                        settings.cacheMode = WebSettings.LOAD_NO_CACHE

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                return request.url.toString() != indexUrl
                            }

                            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                                val scheme = request.url.scheme?.lowercase()
                                return if (scheme == "file" || scheme == "data" || scheme == "blob") {
                                    null
                                } else {
                                    WebResourceResponse(
                                        "text/plain",
                                        "utf-8",
                                        403,
                                        "Blocked",
                                        emptyMap(),
                                        ByteArrayInputStream(ByteArray(0)),
                                    )
                                }
                            }

                            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                                if (request.isForMainFrame) {
                                    val msg = "No se pudo cargar el editor: ${error.description}"
                                    logError("Error en WebView (${error.errorCode}): ${error.description}")
                                    onError(msg)
                                }
                            }
                        }

                        addJavascriptInterface(JsBridge(this, bridge), "YgdAndroid")
                        bridge.attach { json ->
                            post { evaluateJavascript(WebEditorBridge.script(json), null) }
                        }
                        loadUrl(indexUrl)
                    }
                },
                update = { wv ->
                    wv.visibility = if (covered) View.INVISIBLE else View.VISIBLE
                    wv.setBackgroundColor(bgColor)
                },
                onRelease = { wv ->
                    bridge.attach(null)
                    wv.removeJavascriptInterface("YgdAndroid")
                    wv.stopLoading()
                    wv.destroy()
                },
            )
        }
    }

    private class JsBridge(
        private val webView: WebView,
        private val bridge: WebEditorBridge,
    ) {
        @JavascriptInterface
        fun post(json: String) {
            webView.post { bridge.receive(json) }
        }
    }
}
