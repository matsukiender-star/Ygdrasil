package app.odin.core.notebook

/**
 * Lee y escribe el `.md` de una página: cabecera YAML de llaves planas (`id, modo, sesion, rol, plantilla, privada, orden`)
 * y el cuerpo. El título sale del nombre del archivo, no del primer `#`.
 *
 * - Lo que no se reconoce en la cabecera va a [Page.extraHeader] tal cual y se reescribe después de las llaves conocidas.
 * - Un comentario al final de una llave conocida (`modo: libre  # ...`) se descarta al leer.
 * - `write` usa siempre `\n`, orden fijo y omite lo que tiene valor por defecto; `modo` se escribe siempre (explícito).
 */
object PageFile {
    private val keyLine = Regex("^([A-Za-z_]+):[ \t]*(.*)$")
    private val comment = Regex("[ \t]+#.*$")

    fun parse(path: String, text: String, newId: () -> String): Page {
        val t = text.replace("\r\n", "\n")
        val title = path.substringAfterLast('/').substringAfterLast('\\').removeSuffix(".md")
        var body = t
        var id: String? = null
        var mode = PageMode.FREE
        var sessionId: String? = null
        var role: SessionRole? = null
        var template: String? = null
        var private = false
        var order: Int? = null
        val extra = mutableListOf<String>()
        if (t.startsWith("---\n")) {
            var pos = 4
            val lines = mutableListOf<String>()
            var closed = false
            while (pos <= t.length) {
                val nl = t.indexOf('\n', pos).let { if (it < 0) t.length else it }
                val line = t.substring(pos, nl)
                pos = nl + 1
                if (line == "---") { closed = true; break }
                if (nl >= t.length) break
                lines += line
            }
            if (closed) {
                body = if (pos >= t.length) "" else t.substring(pos)
                for (line in lines) {
                    val m = keyLine.matchEntire(line)
                    val v = m?.groupValues?.get(2)?.replace(comment, "")?.trim().orEmpty()
                    when (m?.groupValues?.get(1)) {
                        "id" -> id = v.ifEmpty { null }
                        "modo" -> when (v) { "bloques" -> mode = PageMode.BLOCKS; "libre" -> mode = PageMode.FREE; else -> extra += line }
                        "sesion" -> sessionId = v.ifEmpty { null }
                        "rol" -> when (v) { "sesion" -> role = SessionRole.SESSION; "parte" -> role = SessionRole.PART; else -> extra += line }
                        "plantilla" -> template = v.ifEmpty { null }
                        "privada" -> when (v) { "true" -> private = true; "false" -> {}; else -> extra += line }
                        "orden" -> v.toIntOrNull()?.let { order = it } ?: run { extra += line }
                        else -> extra += line
                    }
                }
            }
        }
        return Page(id ?: newId(), path, title, mode, sessionId, role, template, private, body, extra.joinToString("\n"), order)
    }

    fun write(page: Page): String = buildString {
        append("---\nid: ").append(page.id).append('\n')
        append("modo: ").append(if (page.mode == PageMode.BLOCKS) "bloques" else "libre").append('\n')
        page.sessionId?.let { append("sesion: ").append(it).append('\n') }
        page.sessionRole?.let { append("rol: ").append(if (it == SessionRole.SESSION) "sesion" else "parte").append('\n') }
        page.template?.let { append("plantilla: ").append(it).append('\n') }
        if (page.private) append("privada: true\n")
        page.order?.let { append("orden: ").append(it).append('\n') }
        if (page.extraHeader.isNotEmpty()) append(page.extraHeader).append('\n')
        append("---\n").append(page.body.replace("\r\n", "\n"))
    }
}
