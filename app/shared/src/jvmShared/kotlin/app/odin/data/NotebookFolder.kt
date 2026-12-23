package app.odin.data

import app.odin.core.newId
import app.odin.core.notebook.Blocks
import app.odin.core.notebook.Page
import app.odin.core.notebook.PageFile
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class NotebookRead(val pages: List<Page>, val warnings: List<String>)

private val INVALID = Regex("[<>:\"/\\\\|?*\\u0000-\\u001f]")
private val RESERVED = Regex("(?i)(con|prn|aux|nul|com[1-9]|lpt[1-9])(\\..*)?")
private const val MAX_TITLE = 120

/** Nombre de archivo `.md` válido en Windows y Linux, que no choca (sin distinguir mayúsculas) con [taken]. */
fun fileNameFor(title: String, taken: Set<String>): String {
    var base = title.replace(INVALID, "-").trim().trimEnd('.', ' ')
    if (base.length > MAX_TITLE) base = base.take(MAX_TITLE).let { if (it.last().isHighSurrogate()) it.dropLast(1) else it }.trimEnd('.', ' ')
    if (base.isEmpty()) base = "Sin título"
    if (RESERVED.matches(base)) base = "_$base"
    val lower = taken.map { it.lowercase() }.toSet()
    var name = "$base.md"
    var n = 2
    while (name.lowercase() in lower) name = "$base (${n++}).md"
    return name
}

/** La Libreta de una campaña: los `.md` de `libreta/`. Solo se usa desde [FolderCampaignStore] (con el lock de `save`). */
class NotebookFolder(private val campaignDir: File) {
    /** Se llama con la ruta antes de cada escritura (las pruebas la usan para simular un corte). */
    var onWrite: (String) -> Unit = {}

    /** Avisos del último [write] (conflictos, archivos que no se pudieron escribir). */
    var lastWarnings: List<String> = emptyList()
        private set

    private val libreta = File(campaignDir, "libreta")
    private val stamps = HashMap<String, Pair<Long, Long>>() // ruta -> (fecha, tamaño) al leer o escribir
    private val pathById = HashMap<String, String>()

    private fun stamp(f: File) = f.lastModified() to f.length()
    private fun pageId() = "pg-" + newId("x").substringAfter('_')
    private fun blockId() = "b-" + newId("x").substringAfter('_')

    fun readAll(newId: () -> String): NotebookRead {
        stamps.clear(); pathById.clear()
        if (!libreta.isDirectory) return NotebookRead(emptyList(), emptyList())
        val warnings = mutableListOf<String>()
        val pages = mutableListOf<Page>()
        val seen = HashSet<String>()
        val files = libreta.walkTopDown().onEnter { it == libreta || !it.name.startsWith(".") }
            .filter { it.isFile && it.name.endsWith(".md") && !it.name.startsWith(".") }.sortedBy { it.path }
        for (f in files) {
            val rel = f.relativeTo(libreta).invariantSeparatorsPath
            val text = runCatching { f.readText() }.getOrElse { warnings += "No se pudo leer la página \"$rel\"; se dejó tal cual."; continue }
            var fresh = false
            var p = PageFile.parse(rel, text) { fresh = true; newId() }
            if (!seen.add(p.id)) { p = p.copy(id = newId()); fresh = true; seen += p.id }
            val body = Blocks.ensureIds(p.body, ::blockId)
            p = p.copy(body = body)
            // Un .md sin cabecera o con ids repetidos se completa en disco, para que su id no cambie en la próxima lectura.
            if (fresh || body != PageFile.parse(rel, text) { "" }.body) {
                runCatching { atomicWrite(f, PageFile.write(p)) }.onFailure { warnings += "No se pudo completar la cabecera de \"$rel\"." }
            }
            stamps[rel] = stamp(f); pathById[p.id] = rel
            pages += p
        }
        return NotebookRead(pages, warnings)
    }

    fun write(before: List<Page>, after: List<Page>, now: Long): List<String> {
        val warnings = mutableListOf<String>()
        val written = mutableListOf<String>()
        val old = before.associateBy { it.id }
        val keep = after.map { it.id }.toSet()
        for (b in before) if (b.id !in keep) pathById.remove(b.id)?.let { trash(it, now) }
        for (p in after) {
            if (old[p.id] == p) continue
            val cur = pathById[p.id]
            val curFile = cur?.let { File(libreta, it) }?.takeIf { it.isFile }
            val folder = p.path.substringBeforeLast('/', "").split('/').map { it.replace(INVALID, "-").trim() }
                .filter { it.isNotEmpty() && it != "." && it != ".." && !it.startsWith(".") }.joinToString("/")
            val text = PageFile.write(p.copy(body = Blocks.ensureIds(p.body, ::blockId)))
            if (curFile != null && stamps[cur] != stamp(curFile)) {
                val at = DateTimeFormatter.ofPattern("yyyy-MM-dd HHmm").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(now))
                val rel = place(cur!!.substringBeforeLast('/', ""), "${p.title.take(80)} (conflicto $at)", null)
                onWrite("libreta/$rel")
                atomicWrite(File(libreta, rel), PageFile.write(p.copy(id = pageId(), body = Blocks.ensureIds(p.body, ::blockId))))
                stamps[rel] = stamp(File(libreta, rel)); written += "libreta/$rel"
                warnings += "La página \"${p.title}\" cambió en la app y también fuera de ella. Se guardó tu versión como \"${rel.substringAfterLast('/')}\"; la otra quedó intacta."
                continue
            }
            val renamed = cur == null || folder != cur.substringBeforeLast('/', "") || old[p.id]?.let { it.title != p.title } == true
            val target = if (renamed) place(folder, p.title, cur) else cur!!
            onWrite("libreta/$target")
            if (curFile != null) snapshot(p.id, curFile, now)
            if (curFile != null && target != cur) {
                File(libreta, target).parentFile.mkdirs()
                Files.move(curFile.toPath(), File(libreta, target).toPath())
                stamps.remove(cur)
            }
            atomicWrite(File(libreta, target), text)
            stamps[target] = stamp(File(libreta, target)); pathById[p.id] = target; written += "libreta/$target"
        }
        lastWarnings = warnings
        return written
    }

    /** Ids cuyo `.md` cambió fuera de la app (fecha o tamaño distintos a los de la última lectura o escritura). */
    /** Carpetas que hay en disco dentro de `libreta/` (sin las ocultas como `.historial`), también las vacías. */
    fun folders(): List<String> = if (!libreta.isDirectory) emptyList() else
        libreta.walkTopDown().onEnter { it == libreta || !it.name.startsWith(".") }
            .filter { it.isDirectory && it != libreta }.map { it.relativeTo(libreta).invariantSeparatorsPath }.sorted().toList()

    /** Crea en disco las carpetas vacías de la Libreta, para que Obsidian también las vea. Rutas raras se ignoran. */
    fun makeFolders(paths: List<String>) = paths.filter(::safeFolder).forEach { File(libreta, it).mkdirs() }

    fun changedOnDisk(pages: List<Page>): List<String> = pages.filter { p ->
        val rel = pathById[p.id] ?: return@filter false
        val f = File(libreta, rel)
        !f.isFile || stamps[rel] != stamp(f)
    }.map { it.id }

    fun history(pageId: String): List<Pair<Long, String>> =
        File(libreta, ".historial/$pageId").listFiles { f -> f.name.endsWith(".md") }.orEmpty()
            .mapNotNull { f -> f.name.removeSuffix(".md").toLongOrNull()?.let { it to ".historial/$pageId/${f.name}" } }
            .sortedByDescending { it.first }

    fun restore(pageId: String, at: Long): String = File(libreta, ".historial/$pageId/$at.md").readText()

    /** los `.md` de `plantillas/` de la campaña: nombre sin `.md` -> texto. */
    fun templates(): Map<String, String> =
        File(campaignDir, "plantillas").listFiles { f -> f.isFile && f.name.endsWith(".md") }.orEmpty()
            .sortedBy { it.name }.associate { it.name.removeSuffix(".md") to it.readText() }

    /** Ruta libre dentro de [folder] para [title]; [own] es el archivo actual de la página (no cuenta como ocupado). */
    private fun place(folder: String, title: String, own: String?): String {
        val dir = if (folder.isEmpty()) libreta else File(libreta, folder)
        val ownName = own?.takeIf { it.substringBeforeLast('/', "") == folder }?.substringAfterLast('/')
        val taken = dir.list().orEmpty().filter { it != ownName }.toSet()
        val name = fileNameFor(title, taken)
        return if (folder.isEmpty()) name else "$folder/$name"
    }

    /** Copia lo que hay en disco a `.historial/<id>/<fecha>.md` si pasaron más de 10 minutos; deja máximo 30. */
    private fun snapshot(id: String, current: File, now: Long) {
        val copies = history(id)
        if (copies.isNotEmpty() && now - copies.first().first <= 10 * 60_000L) return
        val dir = File(libreta, ".historial/$id").also { it.mkdirs() }
        Files.copy(current.toPath(), File(dir, "$now.md").toPath(), StandardCopyOption.REPLACE_EXISTING)
        history(id).drop(30).forEach { File(libreta, it.second).delete() }
    }

    /** Nunca se borra: la página se mueve a `libreta/.borradas/`. */
    private fun trash(rel: String, now: Long) {
        val f = File(libreta, rel).takeIf { it.isFile } ?: return
        val dir = File(libreta, ".borradas").also { it.mkdirs() }
        var dest = File(dir, f.name)
        if (dest.exists()) dest = File(dir, "${f.nameWithoutExtension} ($now).md")
        Files.move(f.toPath(), dest.toPath())
        stamps.remove(rel)
    }

    private fun atomicWrite(target: File, text: String) {
        target.parentFile.mkdirs()
        val tmp = File(target.path + ".tmp")
        FileOutputStream(tmp).use { it.write(text.toByteArray(Charsets.UTF_8)); it.fd.sync() }
        try {
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (e: java.nio.file.AtomicMoveNotSupportedException) {
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }
}

/** Una carpeta de la Libreta: relativa, sin `..`, sin partes ocultas ni caracteres que Windows no acepta. */
internal fun safeFolder(path: String): Boolean = path.isNotBlank() && path.split('/').all { part ->
    part.isNotBlank() && !part.startsWith(".") && part.none { it in "\\:*?\"<>|" || it < ' ' }
}
