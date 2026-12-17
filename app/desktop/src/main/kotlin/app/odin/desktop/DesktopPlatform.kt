package app.odin.desktop

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import app.odin.core.Platform
import app.odin.core.computeAspectCrop
import app.odin.core.computeSquareCrop
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.net.URI

class DesktopPlatform : Platform {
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

    override fun loadImage(path: String): ImageBitmap? {
        val f = File(path)
        if (!f.isFile || f.length() > 20L * 1024 * 1024) return null
        return Image.makeFromEncoded(f.readBytes()).toComposeImageBitmap()
    }

    override fun cropPortraitPng(bytes: ByteArray, centerX: Float, centerY: Float, zoom: Float, outSize: Int): ByteArray = runCatching {
        val src = Image.makeFromEncoded(bytes)
        val crop = computeSquareCrop(src.width, src.height, centerX, centerY, zoom)
        if (crop.size <= 0f) return bytes
        val surface = Surface.makeRasterN32Premul(outSize, outSize)
        val srcRect = Rect.makeXYWH(crop.left, crop.top, crop.size, crop.size)
        val dstRect = Rect.makeWH(outSize.toFloat(), outSize.toFloat())
        surface.canvas.drawImageRect(src, srcRect, dstRect)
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
