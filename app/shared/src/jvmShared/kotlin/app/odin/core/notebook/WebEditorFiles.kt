package app.odin.core.notebook

import app.odin.resources.Res
import java.io.File

/**
 * Copia el editor web (y las fuentes de la app) a [dir] para que el navegador lo abra como archivo local.
 * Se reescribe cada vez que abre la app: así una versión nueva nunca usa el editor viejo. Devuelve el index.html.
 */
suspend fun extractWebEditor(dir: File): File {
    File(dir, "fonts").mkdirs()
    for (name in WEB_EDITOR_FILES) File(dir, name).writeBytes(Res.readBytes("files/editor/$name"))
    for (font in listOf("opensans_regular", "opensans_semibold", "montserrat_semibold", "montserrat_bold")) {
        runCatching { File(dir, "fonts/$font.ttf").writeBytes(Res.readBytes("font/$font.ttf")) }
    }
    return File(dir, "index.html")
}
