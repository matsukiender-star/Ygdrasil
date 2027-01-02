package app.odin.desktop

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import app.odin.core.Platform
import app.odin.core.computeAspectCrop
import app.odin.core.computeSquareCrop
import app.odin.core.update.PackageKind
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Duration

class DesktopPlatform : Platform {
    override val multiWindow = true

    override fun pickOpenFile(title: String, extensions: List<String>, onPicked: (String?) -> Unit) = onPicked(pickOpen(title, extensions))

    override fun pickSaveFile(title: String, defaultName: String, onPicked: (String?) -> Unit) = onPicked(pickSave(title, defaultName))

    override fun pickFolder(title: String, onPicked: (String?) -> Unit) {
        val chooser = javax.swing.JFileChooser().apply {
            dialogTitle = title
            fileSelectionMode = javax.swing.JFileChooser.DIRECTORIES_ONLY
        }
        onPicked(if (chooser.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) chooser.selectedFile.absolutePath else null)
    }

    private fun pickOpen(title: String, extensions: List<String>): String? {
        val dialog = FileDialog(null as Frame?, title, FileDialog.LOAD)
        if (extensions.isNotEmpty()) {
            dialog.setFilenameFilter { _, name -> extensions.any { name.endsWith(".$it", ignoreCase = true) } }
            // En Windows el filtro anterior no se aplica; el patrón sí.
            dialog.file = extensions.joinToString(";") { "*.$it" }
        }
        dialog.isVisible = true
        val file = dialog.file ?: return null
        return File(dialog.directory, file).absolutePath
    }

    private fun pickSave(title: String, defaultName: String): String? {
        val dialog = FileDialog(null as Frame?, title, FileDialog.SAVE)
        dialog.file = defaultName
        dialog.isVisible = true
        val file = dialog.file ?: return null
        return File(dialog.directory, file).absolutePath
    }

    override fun readText(path: String): String {
        val f = File(path)
        require(f.isFile) { "No existe el archivo $path" }
        require(f.length() < 50L * 1024 * 1024) { "El archivo es demasiado grande" }
        return f.readText(Charsets.UTF_8)
    }

    /** Primero a un temporal y luego se reemplaza: un corte no deja el archivo vacío ni a medias. */
    override fun writeText(path: String, text: String) {
        val target = File(path)
        val tmp = File(target.path + ".tmp")
        java.io.FileOutputStream(tmp).use { out -> out.write(text.toByteArray(Charsets.UTF_8)); out.fd.sync() }
        try {
            java.nio.file.Files.move(tmp.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE)
        } catch (e: java.nio.file.AtomicMoveNotSupportedException) {
            java.nio.file.Files.move(tmp.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        }
    }

    override fun readBytes(path: String): ByteArray {
        val f = File(path)
        require(f.isFile) { "No existe el archivo $path" }
        // ponytail: se lee entero en memoria; pasar a streams si una campaña con PDFs pasa de 1 GB
        require(f.length() < 1024L * 1024 * 1024) { "El archivo es demasiado grande (más de 1 GB)" }
        return f.readBytes()
    }

    override fun writeBytes(path: String, bytes: ByteArray) = File(path).writeBytes(bytes)

    override fun open(location: String): Boolean = try {
        if (!Desktop.isDesktopSupported()) {
            false
        } else if (location.startsWith("http://") || location.startsWith("https://")) {
            Desktop.getDesktop().browse(URI(location))
            true
        } else {
            val f = File(location)
            if (f.exists()) {
                Desktop.getDesktop().open(f)
                true
            } else {
                false
            }
        }
    } catch (e: Exception) {
        false
    }

    override fun packageKind(): PackageKind = when {
        !System.getenv("APPIMAGE").isNullOrBlank() -> PackageKind.APPIMAGE
        System.getProperty("os.name").orEmpty().startsWith("Windows") -> PackageKind.EXE
        else -> PackageKind.UNKNOWN
    }

    override fun updatesFolder(): String? = runCatching {
        File(System.getProperty("user.home"), ".local/share/Ygdrasil/actualizaciones").also { it.mkdirs() }.path
    }.getOrNull()

    override suspend fun httpGet(url: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            val client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build()
            val request = HttpRequest.newBuilder(URI(url))
                .timeout(Duration.ofSeconds(15))
                .header("User-Agent", "Ygdrasil")
                .GET().build()
            val response = client.send(request, HttpResponse.BodyHandlers.ofByteArray())
            response.body().takeIf { response.statusCode() == 200 }
        }.getOrNull()
    }

    private val keys by lazy { DesktopSecrets() }
    override fun secrets(): app.odin.core.agent.SecretStore? = keys

    /** Sin seguir redirecciones: la llave solo va a la dirección que puso el DM. Cancelar la corrutina corta la conexión. */
    private val aiClient by lazy { HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).followRedirects(HttpClient.Redirect.NEVER).build() }

    override suspend fun httpJson(url: String, headers: Map<String, String>, body: String?): app.odin.core.agent.HttpReply {
        val b = HttpRequest.newBuilder(URI(url)).timeout(Duration.ofMinutes(10)).header("User-Agent", "Ygdrasil").header("Content-Type", "application/json")
        headers.forEach { (k, v) -> b.header(k, v) }
        val r = (if (body == null) b.GET() else b.POST(HttpRequest.BodyPublishers.ofString(body))).build()
        return kotlinx.coroutines.suspendCancellableCoroutine { c ->
            val f = aiClient.sendAsync(r, HttpResponse.BodyHandlers.ofString())
            c.invokeOnCancellation { f.cancel(true) }
            f.whenComplete { ok, err -> c.resumeWith(if (err != null) Result.failure(err.cause ?: err) else Result.success(app.odin.core.agent.HttpReply(ok.statusCode(), ok.body(), ok.headers().map().entries.associate { it.key.lowercase() to it.value.first() }))) }
        }
    }

    /** AppImage: guarda el actual en actualizaciones/anterior y reemplaza $APPIMAGE. EXE: abre el instalador. */
    override fun installUpdate(file: String, kind: PackageKind): Boolean = runCatching {
        when (kind) {
            PackageKind.APPIMAGE -> {
                val target = File(System.getenv("APPIMAGE"))
                val anterior = File(System.getProperty("user.home"), ".local/share/Ygdrasil/actualizaciones/anterior")
                anterior.mkdirs()
                Files.copy(target.toPath(), File(anterior, target.name).toPath(), StandardCopyOption.REPLACE_EXISTING)
                // Temporal junto al destino (mismo disco) para que el reemplazo sea atómico.
                val tmp = File(target.parentFile, target.name + ".nueva")
                Files.copy(File(file).toPath(), tmp.toPath(), StandardCopyOption.REPLACE_EXISTING)
                tmp.setExecutable(true, false)
                try {
                    Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
                } catch (e: java.nio.file.AtomicMoveNotSupportedException) {
                    Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
                }
                true
            }
            PackageKind.EXE -> {
                Desktop.getDesktop().open(File(file))
                true
            }
            else -> false
        }
    }.getOrDefault(false)

    private val soundPlayer = DesktopSoundPlayer()
    override fun sound() = soundPlayer
    override fun registerLinks() = LinkOpener.register()
    private val pdfPrinter = PdfPrinter()
    override fun printer() = pdfPrinter
    private val pdfEngine = PdfBoxEngine()
    override fun pdf() = pdfEngine
    /** Chromium para el editor Libre; sus archivos van junto a los datos de la app. */
    val editorHost = KcefEditorHost(app.odin.data.FolderCampaignStore.defaultRoot().parentFile)
    override fun webEditor() = editorHost
    /** Lo pone Main: necesita el estado de la app. */
    var boardHost: app.odin.ui.combat.BoardHost? = null
    override fun board() = boardHost

    override fun loadImage(path: String): ImageBitmap? {
        val f = File(path)
        if (!f.isFile || f.length() > 20L * 1024 * 1024) return null
        return Image.makeFromEncoded(f.readBytes()).toComposeImageBitmap()
    }

    override fun releaseNotes(): String? =
        javaClass.getResourceAsStream("/novedades.md")?.use { it.readBytes().decodeToString() }?.takeIf { it.isNotBlank() }

    override fun cropPortraitPng(bytes: ByteArray, centerX: Float, centerY: Float, zoom: Float, outSize: Int): ByteArray = runCatching {
        val src = Image.makeFromEncoded(bytes)
        val crop = computeSquareCrop(src.width, src.height, centerX, centerY, zoom)
        if (crop.size <= 0f) return bytes
        val surface = Surface.makeRasterN32Premul(outSize, outSize)
        // La imagen entera se dibuja escalada; si el cuadro se sale de ella (zoom < 1), lo de afuera queda transparente.
        val k = outSize / crop.size
        surface.canvas.drawImageRect(src, Rect.makeXYWH(-crop.left * k, -crop.top * k, src.width * k, src.height * k))
        surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)?.bytes ?: bytes
    }.getOrDefault(bytes)

    override fun cropPng(bytes: ByteArray, centerX: Float, centerY: Float, zoom: Float, outW: Int, outH: Int): ByteArray = runCatching {
        val src = Image.makeFromEncoded(bytes)
        val crop = computeAspectCrop(src.width, src.height, centerX, centerY, zoom, outW.toFloat() / outH)
        if (crop.width <= 0f) return bytes
        val surface = Surface.makeRasterN32Premul(outW, outH)
        surface.canvas.drawImageRect(src, Rect.makeXYWH(crop.left, crop.top, crop.width, crop.height), Rect.makeWH(outW.toFloat(), outH.toFloat()))
        surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)?.bytes ?: bytes
    }.getOrDefault(bytes)
}
