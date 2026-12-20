package app.odin.core

import java.awt.Image
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import javax.swing.ImageIcon

private val imageExts = setOf("png", "jpg", "jpeg", "webp", "gif")

actual fun readClipboardImagePng(): ByteArray? = runCatching {
    val cb = Toolkit.getDefaultToolkit().systemClipboard
    val contents = cb.getContents(null) ?: return null
    if (contents.isDataFlavorSupported(DataFlavor.imageFlavor)) {
        val img = contents.getTransferData(DataFlavor.imageFlavor) as? Image ?: return null
        val loaded = ImageIcon(img)
        val w = loaded.iconWidth
        val h = loaded.iconHeight
        if (w <= 0 || h <= 0) return null
        val buf = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val g = buf.createGraphics()
        try {
            g.drawImage(img, 0, 0, w, h, null)
        } finally {
            g.dispose()
        }
        return ByteArrayOutputStream().use { out ->
            if (ImageIO.write(buf, "png", out)) out.toByteArray() else null
        }
    }
    if (contents.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
        @Suppress("UNCHECKED_CAST")
        val files = contents.getTransferData(DataFlavor.javaFileListFlavor) as? List<File> ?: return null
        val file = files.firstOrNull { it.isFile && it.extension.lowercase() in imageExts } ?: return null
        val img = ImageIO.read(file)
        if (img != null) {
            return ByteArrayOutputStream().use { out ->
                if (ImageIO.write(img, "png", out)) out.toByteArray() else null
            }
        }
        return file.readBytes()
    }
    null
}.getOrNull()
