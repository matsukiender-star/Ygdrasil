package app.odin.android

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.odin.core.Platform
import app.odin.core.computeAspectCrop
import app.odin.core.computeSquareCrop
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

private const val MAX_TEXT = 50L * 1024 * 1024
private const val MAX_IMAGE_SIDE = 1024

/**
 * Archivos con el selector del sistema (Storage Access Framework). Las rutas que devuelve son content://
 * con permiso de lectura persistente, así los retratos y la biblioteca siguen abriendo después de reiniciar.
 * Se crea en onCreate porque los launchers deben registrarse antes de que la actividad arranque.
 */
class AndroidPlatform(private val activity: ComponentActivity) : Platform {
    override val isMobile: Boolean = true
    private var pending: ((String?) -> Unit)? = null
    private val editorHost by lazy { AndroidWebEditorHost(activity.filesDir) }

    override fun webEditor() = editorHost

    private val openLauncher = activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { activity.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        deliver(uri?.toString())
    }

    private val saveLauncher = activity.registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        deliver(uri?.toString())
    }

    private fun deliver(value: String?) {
        val callback = pending
        pending = null
        callback?.invoke(value)
    }

    override fun pickOpenFile(title: String, extensions: List<String>, onPicked: (String?) -> Unit) {
        pending = onPicked
        // Muchos administradores de archivos marcan .json como octet-stream, así que solo las imágenes se filtran.
        val images = extensions.isNotEmpty() && extensions.all { it in setOf("png", "jpg", "jpeg", "webp") }
        openLauncher.launch(arrayOf(if (images) "image/*" else "*/*"))
    }

    override fun pickSaveFile(title: String, defaultName: String, onPicked: (String?) -> Unit) {
        pending = onPicked
        saveLauncher.launch(defaultName)
    }

    override fun displayName(path: String): String {
        if (!path.startsWith("content://")) return super.displayName(path)
        return runCatching {
            activity.contentResolver.query(Uri.parse(path), arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: "Archivo"
    }

    override fun readBytes(path: String): ByteArray = input(path).use { it.readBytes() }

    override fun readText(path: String): String = String(readBytes(path), Charsets.UTF_8)

    override fun writeBytes(path: String, bytes: ByteArray) {
        if (path.startsWith("content://")) {
            val out = activity.contentResolver.openOutputStream(Uri.parse(path), "wt") ?: error("No se pudo escribir el archivo")
            out.use { it.write(bytes) }
        } else {
            File(path).writeBytes(bytes)
        }
    }

    override fun writeText(path: String, text: String) {
        if (path.startsWith("content://")) {
            val out = activity.contentResolver.openOutputStream(Uri.parse(path), "wt") ?: error("No se pudo escribir el archivo")
            out.use { it.write(text.toByteArray(Charsets.UTF_8)) }
        } else {
            File(path).writeText(text, Charsets.UTF_8)
        }
    }

    override fun open(location: String): Boolean {
        val uri = Uri.parse(location)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            if (location.startsWith("content://")) {
                setDataAndType(uri, activity.contentResolver.getType(uri))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } else {
                data = uri
            }
        }
        return try {
            activity.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            false
        } catch (e: SecurityException) {
            false
        }
    }

    override fun loadImage(path: String): ImageBitmap? = runCatching {
        // Primero solo el tamaño, para reducir fotos grandes y no llenar la memoria.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        input(path).use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= MAX_IMAGE_SIDE || bounds.outHeight / (sample * 2) >= MAX_IMAGE_SIDE) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        input(path).use { BitmapFactory.decodeStream(it, null, options) }?.asImageBitmap()
    }.getOrNull()

    override fun cropPortraitPng(bytes: ByteArray, centerX: Float, centerY: Float, zoom: Float, outSize: Int): ByteArray = runCatching {
        val src = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return bytes
        val crop = computeSquareCrop(src.width, src.height, centerX, centerY, zoom)
        if (crop.size <= 0f) return bytes
        val dst = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(dst)
        // Igual que en escritorio: la imagen entera escalada; lo que quede fuera de ella (zoom < 1) es transparente.
        val k = outSize / crop.size
        canvas.drawBitmap(src, null, android.graphics.RectF(-crop.left * k, -crop.top * k, (src.width - crop.left) * k, (src.height - crop.top) * k), null)
        val out = ByteArrayOutputStream()
        dst.compress(Bitmap.CompressFormat.PNG, 100, out)
        src.recycle()
        dst.recycle()
        out.toByteArray()
    }.getOrDefault(bytes)

    override fun cropPng(bytes: ByteArray, centerX: Float, centerY: Float, zoom: Float, outW: Int, outH: Int): ByteArray = runCatching {
        val src = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return bytes
        val crop = computeAspectCrop(src.width, src.height, centerX, centerY, zoom, outW.toFloat() / outH)
        if (crop.width <= 0f) return bytes
        val dst = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val srcRect = Rect(crop.left.toInt(), crop.top.toInt(), (crop.left + crop.width).toInt(), (crop.top + crop.height).toInt())
        Canvas(dst).drawBitmap(src, srcRect, Rect(0, 0, outW, outH), null)
        val out = ByteArrayOutputStream()
        dst.compress(Bitmap.CompressFormat.PNG, 100, out)
        src.recycle()
        dst.recycle()
        out.toByteArray()
    }.getOrDefault(bytes)

    private fun input(path: String): InputStream =
        if (path.startsWith("content://")) {
            activity.contentResolver.openInputStream(Uri.parse(path)) ?: error("No se pudo abrir el archivo")
        } else {
            File(path).also { require(it.isFile) { "No existe el archivo $path" } }.inputStream()
        }
}
