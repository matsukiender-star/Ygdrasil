package app.odin.data

import app.odin.core.BackupInfo
import app.odin.core.BoardNode
import app.odin.core.effectiveBackupFolder
import app.odin.core.sortBackups
import app.odin.core.Campaign
import app.odin.core.notebook.upgradedToV6
import app.odin.core.system.upgradedToV5
import app.odin.core.CampaignRepository
import app.odin.core.Entry
import app.odin.core.LibraryKind
import app.odin.core.Relation
import app.odin.core.SessionLog
import app.odin.core.TrashedCampaign
import app.odin.core.newId
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import app.odin.core.RelationMigration
import app.odin.core.RelationOps
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonArray
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Lo que va en `campana.json`: la campaña sin fichas, relaciones, tablero ni diario, y el orden de fichas y sesiones. */
@Serializable
private data class CampaignMeta(
    val campaign: Campaign,
    val entryOrder: List<String> = emptyList(),
    val sessionOrder: List<String> = emptyList(),
)

/** Lo que va en `papelera/<carpeta>/borrada.json`. */
@Serializable
private data class TrashMarker(val id: String, val name: String, val deletedAt: Long)

/**
 * Cada campaña es una carpeta, como una bóveda de Obsidian:
 * `campana.json`, `fichas/<id>.json`, `relaciones.json`, `tablero.json`, `diario/<id>.json`, `imagenes/` y `biblioteca/`.
 * Al guardar solo se escribe lo que cambió, cada archivo de forma atómica (temporal y luego mover).
 */
class FolderCampaignStore(private val root: File = defaultRoot()) : CampaignRepository {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** Lo último que se guardó o leyó de cada campaña, para escribir solo lo que cambió. */
    private val lastSaved = HashMap<String, Campaign>()

    /** Archivos de fichas o del diario que no se pudieron leer, por campaña. Nunca se borran al guardar. */
    private val unreadable = HashMap<String, Set<String>>()

    /** La Libreta (`libreta/`) de cada carpeta de campaña; guarda fechas y rutas para detectar cambios de afuera. */
    private val notebooks = HashMap<String, NotebookFolder>()
    private fun notebook(dir: File) = notebooks.getOrPut(dir.path) { NotebookFolder(dir) }

    /** Rutas relativas escritas en el último [save] (para pruebas). */
    internal var lastWrites: List<String> = emptyList()
        private set

    /** Avisos del último [load] o [list], en español. */
    override var lastWarnings: List<String> = emptyList()
        private set

    /** Solo pruebas: falla después de escribir este número de archivos, como si se fuera la luz. */
    internal var failAfterWrites: Int? = null

    /** Límites al importar un `.ygd` (contando los bytes reales al descomprimir). */
    internal var maxEntries = 20_000
    internal var maxFileBytes = 200L * 1024 * 1024
    internal var maxTotalBytes = 2L * 1024 * 1024 * 1024

    /** Avisos de la migración al iniciar; salen en el primer [list]. */
    private val startupWarnings = mutableListOf<String>()

    init {
        root.mkdirs()
        migrateLegacy()
    }

    override fun list(): List<Campaign> {
        val warnings = startupWarnings.toMutableList().also { startupWarnings.clear() }
        // ponytail: lee todas las fichas de todas las campañas; leer solo campana.json si la repisa se vuelve lenta
        val all = root.listFiles { f -> f.isDirectory && File(f, CAMPAIGN_FILE).isFile }.orEmpty()
            .filter { it.name.matches(ID) }
            .mapNotNull { dir ->
                runCatching { readFrom(dir).also { lastSaved[it.id] = it } }
                    .onSuccess { warnings += lastWarnings }
                    .onFailure { warnings += "No se pudo abrir la campaña de la carpeta \"${dir.name}\" (${it.message?.take(120)}). No se borró nada." }
                    .getOrNull()
            }
            .sortedByDescending { it.updatedAt }
        lastWarnings = warnings
        return all
    }

    override fun load(id: String): Campaign? =
        folderOf(id).takeIf { File(it, CAMPAIGN_FILE).isFile }?.let { dir -> readFrom(dir).also { lastSaved[it.id] = it } }

    @Synchronized
    override fun save(campaign: Campaign) {
        writeCampaign(folderOf(campaign.id), campaign, lastSaved[campaign.id])
        lastSaved[campaign.id] = campaign
    }

    /** Escribe [campaign] en [dir]; si hay [before], solo lo que cambió. */
    private fun writeCampaign(dir: File, campaign: Campaign, before: Campaign?) {
        val writes = mutableListOf<String>()
        fun put(rel: String, text: String) {
            failAfterWrites?.let { if (writes.size >= it) error("Corte simulado después de $it archivos") }
            writeAtomic(File(dir, rel), text)
            writes += rel
        }
        // ponytail: sin diario de operaciones; se pierden a lo mucho los segundos del último guardado; los respaldos .ygd de la etapa 7 cubren lo demás
        try {
            // 1. Fichas primero: así una relación nunca apunta a una ficha que no alcanzó a guardarse.
            val oldEntries = before?.entries?.associateBy { it.id }.orEmpty()
            for (e in campaign.entries) if (before == null || oldEntries[e.id] != e) put("$ENTRIES/${checkId(e.id)}.json", encode(Entry.serializer(), e))
            if (before == null || before.relations != campaign.relations) put(RELATIONS_FILE, encode(ListSerializer(Relation.serializer()), campaign.relations))
            if (before == null || before.board != campaign.board) put(BOARD_FILE, encode(ListSerializer(BoardNode.serializer()), campaign.board))
            val oldSessions = before?.sessions?.associateBy { it.id }.orEmpty()
            for (s in campaign.sessions) if (before == null || oldSessions[s.id] != s) put("$SESSIONS/${checkId(s.id)}.json", encode(SessionLog.serializer(), s))
            // Páginas de la Libreta: después de las fichas (los enlaces apuntan a fichas, no al revés).
            val nb = notebook(dir)
            nb.onWrite = { rel -> failAfterWrites?.let { if (writes.size >= it) error("Corte simulado después de $it archivos") }; writes += rel }
            nb.write(before?.pages.orEmpty(), campaign.pages, System.currentTimeMillis())
            nb.makeFolders(campaign.notebookFolders)
            if (nb.lastWarnings.isNotEmpty()) lastWarnings = nb.lastWarnings
            val meta = metaOf(campaign)
            if (before == null || metaOf(before) != meta) put(CAMPAIGN_FILE, encode(CampaignMeta.serializer(), meta))
            // 2. Al final, borrar lo que ya no existe.
            val keep = unreadable[campaign.id].orEmpty()
            removeStale(File(dir, ENTRIES), campaign.entries.map { it.id }.toSet(), keep)
            removeStale(File(dir, SESSIONS), campaign.sessions.map { it.id }.toSet(), keep)
        } finally {
            lastWrites = writes
        }
    }

    /** No borra: mueve la carpeta a `papelera/<id>-<now>` con `borrada.json` (id, nombre y fecha). */
    @Synchronized
    override fun trash(id: String, now: Long) {
        val dir = folderOf(id)
        if (!dir.exists()) return
        val name = runCatching { decode(CampaignMeta.serializer(), File(dir, CAMPAIGN_FILE)).campaign.name }.getOrDefault(id)
        val dest = File(trashRoot, "${dir.name}-$now")
        dest.parentFile.mkdirs()
        Files.move(dir.toPath(), dest.toPath())
        writeAtomic(File(dest, TRASH_MARKER), encode(TrashMarker.serializer(), TrashMarker(id, name, now)))
        lastSaved.remove(id)
        unreadable.remove(id)
    }

    override fun listTrash(): List<TrashedCampaign> =
        trashRoot.listFiles { f -> f.isDirectory && f.name.matches(ID) }.orEmpty()
            .map { dir -> markerOf(dir).let { TrashedCampaign(dir.name, it.name, it.deletedAt) } }
            .sortedByDescending { it.deletedAt }

    @Synchronized
    override fun restore(trashId: String): Campaign {
        val dir = trashFolder(trashId)
        // Leer antes de tocar nada: si la campaña está dañada, se queda en la papelera con su fecha original.
        var c = readFrom(dir)
        if (folderOf(c.id).exists()) {
            // Ya hay una campaña viva con ese id (se importó una copia): la restaurada se queda con uno nuevo.
            c = c.copy(id = newId("camp"))
            writeAtomic(File(dir, CAMPAIGN_FILE), encode(CampaignMeta.serializer(), metaOf(c)))
        }
        Files.move(dir.toPath(), folderOf(c.id).toPath())
        File(folderOf(c.id), TRASH_MARKER).delete()
        lastSaved.remove(c.id)
        return load(c.id) ?: c
    }

    @Synchronized
    override fun deleteForever(trashId: String) {
        trashFolder(trashId).deleteRecursively()
    }

    @Synchronized
    override fun purgeTrash(now: Long, days: Int): Int {
        val limit = days * DAY_MS
        return trashRoot.listFiles { f -> f.isDirectory && f.name.matches(ID) }.orEmpty()
            .filter { now - markerOf(it).deletedAt > limit }
            .count { it.deleteRecursively() }
    }

    override fun deleteFile(campaignId: String, relative: String) {
        File(absolutePath(campaignId, relative)).takeIf { it.isFile }?.delete()
    }

    private val trashRoot get() = File(root, TRASH)

    private fun trashFolder(trashId: String): File {
        val dir = File(trashRoot, checkId(trashId))
        require(dir.isDirectory) { "No está en la papelera: $trashId" }
        return dir
    }

    /** Lo que dice `borrada.json`; si falta o está dañado, el nombre de la carpeta y su fecha de modificación. */
    private fun markerOf(dir: File): TrashMarker =
        runCatching { decode(TrashMarker.serializer(), File(dir, TRASH_MARKER)) }.getOrNull()
            ?: TrashMarker(
                id = dir.name,
                name = runCatching { decode(CampaignMeta.serializer(), File(dir, CAMPAIGN_FILE)).campaign.name }.getOrDefault(dir.name),
                deletedAt = dir.lastModified(),
            )

    /** La carpeta de la campaña en un zip. Solo entran los archivos de la campaña (los mismos que acepta [importYgd]). */
    private var customBackupFolder: String? = null
    override val backupFolder: String get() = effectiveBackupFolder(customBackupFolder, File(root.parentFile, "respaldos").path)
    override fun setBackupFolder(path: String?) { customBackupFolder = path }

    override fun listBackups(id: String): List<BackupInfo> = sortBackups(
        File(backupFolder, id).listFiles { f -> f.isFile && f.name.endsWith(".ygd") }.orEmpty().map { BackupInfo(it.path, it.name, stampMillis(it)) },
    )
    override val dataFolder: String get() = root.path

    /** La fecha va en el nombre del respaldo; la de modificación cambia si la carpeta se sincroniza (Drive). */
    private fun stampMillis(f: File): Long = runCatching {
        java.time.LocalDateTime.parse(f.name.removeSuffix(".ygd"), java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"))
            .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    }.getOrElse { f.lastModified() }

    override fun backup(id: String): String {
        val dir = File(backupFolder, id).apply { mkdirs() }
        val stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"))
        val file = File(dir, "$stamp.ygd")
        writeAtomic(file, exportYgd(id))
        dir.listFiles { f -> f.name.endsWith(".ygd") }.orEmpty().sortedByDescending { it.name }.drop(KEEP_BACKUPS).forEach { it.delete() }
        return file.path
    }

    override fun exportYgd(id: String): ByteArray {
        val dir = folderOf(id)
        require(File(dir, CAMPAIGN_FILE).isFile) { "No existe la campaña $id" }
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            val files = dir.walkTopDown().filter { it.isFile && !it.name.endsWith(".tmp") }.map { it to it.relativeTo(dir).invariantSeparatorsPath }.toList()
            // Un respaldo que deja fuera un archivo sin decir nada es peor que un error: se avisa cuál es.
            val outside = files.map { it.second }.filterNot { YGD_NAME.matches(it) && !isBlocked(it) }
            require(outside.isEmpty()) { "Estos archivos de la campaña no se pueden respaldar (nombre no válido): ${outside.joinToString()}" }
            for ((f, name) in files) {
                zip.putNextEntry(ZipEntry(name))
                f.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    /**
     * Importa un `.ygd`. Se descomprime en una carpeta temporal y solo al final se mueve a su lugar; si algo falla,
     * la temporal se borra. Nombres con lista blanca, sin repetidos, y límites de cantidad y tamaño.
     */
    override fun importYgd(bytes: ByteArray): Campaign {
        val tmp = File(root, "${newId("ygd")}.importando")
        try {
            unzipChecked(bytes, tmp)
            require(File(tmp, CAMPAIGN_FILE).isFile) { "El archivo no es una campaña de Ygdrasil: falta campana.json" }
            fun own(path: String) = path.startsWith("$IMAGES/") && YGD_NAME.matches(path)
            val read = readFrom(tmp)
            checkId(read.id)
            // Un .ygd ajeno no puede apuntar fuera de su carpeta: solo enlaces web y archivos que trae adentro.
            var c = read.copy(
                coverPath = read.coverPath?.takeIf(::own),
                maps = read.maps.map { if (own(it.image)) it else it.copy(image = "") },
                library = read.library.filter { l ->
                    if (l.kind == LibraryKind.LINK) l.location.startsWith("https://") || l.location.startsWith("http://")
                    else l.location.startsWith("$LIBRARY/") && YGD_NAME.matches(l.location)
                },
                sounds = read.sounds.filter { it.path.startsWith("$SOUNDS/") && YGD_NAME.matches(it.path) },
                entries = read.entries.map { e ->
                    if (e.portraitPath == null || own(e.portraitPath)) e else e.copy(portraitPath = null)
                },
            )
            if (folderOf(c.id).exists()) c = c.copy(id = newId("camp"), name = c.name + " (importada)")
            writeCampaign(tmp, c, read)
            move(tmp, folderOf(c.id))
            lastSaved[c.id] = c
            return c
        } finally {
            tmp.deleteRecursively()
        }
    }

    private fun unzipChecked(bytes: ByteArray, dest: File) {
        val seen = HashSet<String>()
        var total = 0L
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                if (entry.isDirectory) {
                    require(name.removeSuffix("/") in YGD_FOLDERS || YGD_NAME.matches(name.removeSuffix("/") + "/x.md") && name.startsWith("libreta")) { "Carpeta no permitida en el archivo: $name" }
                    continue
                }
                require(YGD_NAME.matches(name)) { "Archivo no permitido en el .ygd: $name" }
                require(!isBlocked(name)) { "El .ygd trae un programa ejecutable; no se importa: $name" }
                require(seen.add(name)) { "Archivo repetido en el .ygd: $name" }
                require(seen.size <= maxEntries) { "El .ygd tiene demasiados archivos" }
                val target = File(dest, name)
                // Defensa extra: nada fuera de la carpeta, aunque el sistema normalice nombres (Windows quita puntos y espacios finales).
                require(target.canonicalPath.startsWith(dest.canonicalPath + File.separator)) { "Archivo no permitido en el .ygd: $name" }
                target.parentFile.mkdirs()
                var size = 0L
                target.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = zip.read(buffer)
                        if (n < 0) break
                        size += n
                        total += n
                        require(size <= maxFileBytes) { "Un archivo del .ygd es demasiado grande: $name" }
                        require(total <= maxTotalBytes) { "El .ygd es demasiado grande al descomprimirlo" }
                        out.write(buffer, 0, n)
                    }
                }
            }
        }
    }

    /** Importa una campaña de la v0.0.2 (un JSON). Si su id ya existe, recibe uno nuevo y el nombre "(importada)". */
    override fun importLegacyJson(text: String): Campaign {
        var c = decodeLegacy(text)
        if (folderOf(c.id).exists()) c = c.copy(id = newId("camp"), name = c.name + " (importada)")
        c = withCopiedPortraits(folderOf(c.id), c)
        save(c)
        return c
    }

    /** Copia un archivo a `imagenes/` o `biblioteca/` de la campaña, con nombre seguro y sin pisar otro. */
    override fun storeFile(campaignId: String, folder: String, name: String, bytes: ByteArray): String {
        require(folder == SOUNDS || folder == IMAGES || folder == LIBRARY || folder == "$IMAGES/recortes") { "Carpeta no permitida: $folder" }
        require(bytes.size <= maxFileBytes) { "El archivo pesa más de ${maxFileBytes / (1024 * 1024)} MB: no se podría restaurar del respaldo" }
        require(!isBlocked(name)) { "No se pueden agregar programas ejecutables a la campaña: $name" }
        return copyInto(folderOf(campaignId), folder, name, bytes)
    }

    override fun readText(campaignId: String, relative: String): String? =
        File(absolutePath(campaignId, relative)).takeIf { it.isFile }?.readText(Charsets.UTF_8)

    override fun writeText(campaignId: String, relative: String, text: String) =
        writeAtomic(File(absolutePath(campaignId, relative)), text)

    override fun pageHistory(campaignId: String, pageId: String): List<Long> =
        notebook(folderOf(campaignId)).history(pageId).map { it.first }

    override fun pageVersion(campaignId: String, pageId: String, at: Long): String? =
        runCatching { notebook(folderOf(campaignId)).restore(pageId, at) }.getOrNull()

    override fun campaignTemplates(campaignId: String): Map<String, String> =
        runCatching { notebook(folderOf(campaignId)).templates() }.getOrDefault(emptyMap())

    /** Ruta en disco de un archivo de la campaña. Rechaza rutas que se salgan de la carpeta de la campaña. */
    override fun absolutePath(campaignId: String, relative: String): String {
        val dir = folderOf(campaignId).canonicalFile
        val file = File(dir, relative).canonicalFile
        require(!isRootedPath(relative) && file.path.startsWith(dir.path + File.separator)) { "Ruta fuera de la campaña: $relative" }
        return file.path
    }

    private fun readFrom(dir: File): Campaign {
        val meta = decode(CampaignMeta.serializer(), File(dir, CAMPAIGN_FILE))
        val failed = mutableSetOf<String>()
        val entries = ordered(readAll(File(dir, ENTRIES), Entry.serializer(), failed), meta.entryOrder) { it.id }
        val sessions = ordered(readAll(File(dir, SESSIONS), SessionLog.serializer(), failed), meta.sessionOrder) { it.id }
        val (relations, relationProblems) = readRelations(dir)
        val board = File(dir, BOARD_FILE).takeIf { it.isFile }?.let { decode(ListSerializer(BoardNode.serializer()), it) }.orEmpty()
        // Al leerla ya quedó en el formato actual (las relaciones viejas se convirtieron arriba).
        val nb = notebook(dir).readAll { newId("pg").replace('_', '-') }
        val (c5, systemWarning) = meta.campaign
            .copy(entries = entries, relations = relations, board = board, sessions = sessions, pages = nb.pages, notebookFolders = (meta.campaign.notebookFolders + notebook(dir).folders()).distinct(), version = maxOf(meta.campaign.version, 4))
            .upgradedToV5()
        val (c, v6Warnings) = c5.upgradedToV6()
        if (dir.parentFile == root && dir.name == c.id) unreadable[c.id] = failed
        lastWarnings = buildList {
            systemWarning?.let(::add)
            addAll(v6Warnings)
            addAll(nb.warnings)
            if (failed.isNotEmpty()) {
                add("En \"${c.name}\" no se pudieron leer: ${failed.joinToString()}. Se dejaron tal cual en la carpeta; no se borró nada.")
            }
            if (relationProblems > 0) add("En \"${c.name}\" no se pudo leer $relationProblems relación(es) vieja(s); se saltaron.")
            addAll(missingReferences(c))
        }
        return c
    }

    /**
     * Lee `relaciones.json`. Las relaciones del formato viejo (v0.2.0 y antes) se convierten con [RelationMigration]
     * y, si la carpeta es de una campaña guardada, el archivo se reescribe ya convertido. Una que no se pueda leer
     * se salta (se cuenta para el aviso) en vez de tumbar la campaña.
     */
    private fun readRelations(dir: File): Pair<List<Relation>, Int> {
        val file = File(dir, RELATIONS_FILE).takeIf { it.isFile } ?: return emptyList<Relation>() to 0
        val array = json.parseToJsonElement(file.readText()) as? JsonArray ?: return emptyList<Relation>() to 0
        var upgraded = false
        var problems = 0
        val decoded = array.flatMap { el ->
            val o = el as? JsonObject ?: return@flatMap emptyList<Relation>().also { problems++ }
            if (!RelationMigration.isCurrent(o)) upgraded = true
            runCatching { RelationMigration.upgrade(o).map { json.decodeFromJsonElement(Relation.serializer(), it) } }
                .getOrElse { problems++; emptyList() }
        }
        val list = if (upgraded) RelationOps.mergeSlots(decoded) else decoded
        if (upgraded && dir.parentFile == root) writeAtomic(file, encode(ListSerializer(Relation.serializer()), list))
        return list to problems
    }

    /** Referencias a fichas que no existen. Se conservan (por si la ficha vuelve) y se avisa una sola vez. */
    private fun missingReferences(c: Campaign): List<String> {
        val ids = c.entries.map { it.id }.toSet()
        val missing = buildSet {
            c.relations.forEach { r -> listOf(r.sourceId, r.targetId).filterNot { it in ids }.forEach(::add) }
            c.board.map { it.entryId }.filterNot { it in ids }.forEach(::add)
            c.entries.forEach { e -> listOfNotNull(e.factionId, e.placeId, e.familyId, e.parentId).filterNot { it in ids }.forEach(::add) }
        }
        return if (missing.isEmpty()) emptyList()
        else listOf("En \"${c.name}\" faltan ${missing.size} ficha(s) que usan relaciones o el tablero. No se borró nada; revisa la carpeta de la campaña.")
    }

    /** Lee todos los JSON de [folder]; los que no se pueden leer se anotan en [failed] (`carpeta/archivo.json`). */
    private fun <T> readAll(folder: File, serializer: KSerializer<T>, failed: MutableSet<String>): List<T> =
        folder.listFiles { f -> f.isFile && f.name.endsWith(".json") }.orEmpty().sortedBy { it.name }
            .mapNotNull { f -> runCatching { decode(serializer, f) }.onFailure { failed += "${folder.name}/${f.name}" }.getOrNull() }

    /** Primero en el orden guardado; lo que no está en el orden (por ejemplo, tras un corte) va al final. */
    private fun <T> ordered(items: List<T>, order: List<String>, id: (T) -> String): List<T> {
        val byId = items.associateBy(id)
        val known = order.mapNotNull { byId[it] }
        val inOrder = order.toSet()
        val rest = items.filter { id(it) !in inOrder }
        return known + rest
    }

    /**
     * Convierte cada `<id>.json` de la v0.0.2 en una carpeta. Si se corta a la mitad, al iniciar de nuevo se reintenta:
     * se migra en `<id>.migrando`, se verifica y se mueve a `<id>`; al final el original se renombra a `.v1`. Nada se borra.
     */
    private fun migrateLegacy() {
        root.listFiles { f -> f.isFile && f.name.endsWith(".json") }.orEmpty()
            .filter { it.name.removeSuffix(".json").matches(ID) }
            .forEach { file ->
                runCatching { migrateOne(file.name.removeSuffix(".json"), file) }.onFailure {
                    startupWarnings += "No se pudo convertir ${file.name} al formato nuevo (${it.message?.take(120)}). El archivo sigue intacto."
                }
            }
    }

    private fun migrateOne(id: String, file: File) {
        val target = File(root, id)
        if (!File(target, CAMPAIGN_FILE).isFile) {
            val tmp = File(root, "$id.migrando")
            tmp.deleteRecursively() // un intento anterior que se cortó; el original sigue intacto
            val c = withCopiedPortraits(tmp, decodeLegacy(file.readText(Charsets.UTF_8)).copy(id = id))
            writeCampaign(tmp, c, null)
            check(readFrom(tmp) == c) { "la copia convertida no coincide con el original" }
            move(tmp, target)
        }
        move(file, File(root, "$id.json.v1"))
        File(root, "$id.json.bak").takeIf { it.isFile }?.let { move(it, File(root, "$id.json.bak.v1")) }
    }

    private fun decodeLegacy(text: String): Campaign = try {
        val root = json.parseToJsonElement(text).jsonObject
        val rels = (root["relations"] as? JsonArray)?.flatMap { (it as? JsonObject)?.let(RelationMigration::upgrade).orEmpty() }
        val fixed = if (rels == null) root else JsonObject(root + ("relations" to JsonArray(rels)))
        val c = json.decodeFromJsonElement(Campaign.serializer(), fixed)
        c.copy(version = 4, relations = RelationOps.mergeSlots(c.relations)).upgradedToV5().first.upgradedToV6().first
    } catch (e: Exception) {
        throw IllegalArgumentException("El archivo no es una campaña válida: ${e.message?.take(160)}")
    }

    /** Copia a `imagenes/` de [dir] los retratos con ruta absoluta que existan; los que no existen quedan sin retrato. */
    private fun withCopiedPortraits(dir: File, c: Campaign): Campaign = c.copy(
        entries = c.entries.map { e ->
            val path = e.portraitPath ?: return@map e
            val src = File(path)
            when {
                !isRootedPath(path) -> e
                src.isFile -> e.copy(portraitPath = copyInto(dir, IMAGES, src.name, src.readBytes()))
                else -> e.copy(portraitPath = null)
            }
        },
    )

    /** True si [path] es absoluta en este SO o empieza por `/` o `\` (en Windows `File("/x").isAbsolute` es false). */
    private fun isRootedPath(path: String): Boolean =
        File(path).isAbsolute || path.startsWith("/") || path.startsWith("\\")

    /** Guarda [bytes] en `dir/folder/` con un nombre seguro que no choca; devuelve la ruta relativa. */
    private fun copyInto(dir: File, folder: String, name: String, bytes: ByteArray): String {
        val safe = safeName(name)
        val base = safe.substringBeforeLast('.', safe)
        val ext = safe.substringAfterLast('.', "").let { if (it.isEmpty() || it == safe) "" else ".$it" }
        val folderFile = File(dir, folder).apply { mkdirs() }
        // El nombre completo (con "-2", "-3"… y la extensión) nunca pasa de 80 caracteres, para que entre al .ygd.
        fun named(suffix: String) = base.take(MAX_NAME - ext.length - suffix.length).trimEnd('-', '.') + suffix + ext
        var candidate = named("")
        var n = 2
        while (File(folderFile, candidate).exists()) candidate = named("-${n++}")
        writeAtomic(File(folderFile, candidate), bytes)
        return "$folder/$candidate"
    }

    private fun metaOf(c: Campaign) = CampaignMeta(
        campaign = c.copy(entries = emptyList(), relations = emptyList(), board = emptyList(), sessions = emptyList(), pages = emptyList()),
        entryOrder = c.entries.map { it.id },
        sessionOrder = c.sessions.map { it.id },
    )

    private fun removeStale(folder: File, keep: Set<String>, unreadableFiles: Set<String>) {
        folder.listFiles { f -> f.isFile && f.name.endsWith(".json") }.orEmpty()
            .filter { it.name.removeSuffix(".json") !in keep && "${folder.name}/${it.name}" !in unreadableFiles }
            .forEach { it.delete() }
    }

    private fun <T> encode(serializer: KSerializer<T>, value: T) = json.encodeToString(serializer, value)

    private fun <T> decode(serializer: KSerializer<T>, file: File): T = try {
        json.decodeFromString(serializer, file.readText(Charsets.UTF_8))
    } catch (e: Exception) {
        throw IllegalArgumentException("No se pudo leer ${file.name}: ${e.message?.take(160)}")
    }

    private fun writeAtomic(target: File, text: String) = writeAtomic(target, text.toByteArray(Charsets.UTF_8))

    private fun writeAtomic(target: File, bytes: ByteArray) {
        target.parentFile.mkdirs()
        val tmp = File(target.path + ".tmp")
        // sync: que los bytes lleguen al disco antes de mover; si no, un corte de luz puede dejar el archivo en 0 bytes.
        FileOutputStream(tmp).use { it.write(bytes); it.fd.sync() }
        move(tmp, target)
    }

    private fun move(from: File, to: File) {
        try {
            Files.move(from.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (e: java.nio.file.AtomicMoveNotSupportedException) {
            Files.move(from.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun folderOf(id: String) = File(root, checkId(id))

    private fun checkId(id: String): String {
        require(id != TRASH && id != "archivadas") { "Id reservado: $id" }
        require(id.matches(ID)) { "Id inválido: $id" }
        return id
    }

    companion object {
        private val ID = Regex("[a-zA-Z0-9_-]+")
        const val CAMPAIGN_FILE = "campana.json"
        const val RELATIONS_FILE = "relaciones.json"
        const val BOARD_FILE = "tablero.json"
        const val ENTRIES = "fichas"
        const val SESSIONS = "diario"
        const val IMAGES = "imagenes"
        const val LIBRARY = "biblioteca"
        const val SOUNDS = "sonidos"
        /** Mapas de batalla, uno por combate. */
        const val MAPS = "tableros"
        const val TRASH = "papelera"
        const val TRASH_MARKER = "borrada.json"
        private const val DAY_MS = 24L * 60 * 60 * 1000

        /** Únicos nombres que puede traer un `.ygd`: deja fuera rutas absolutas, `\\`, `C:`, `..` y carpetas de más. */
        private val YGD_NAME = Regex("^(campana\\.json|relaciones\\.json|tablero\\.json|(fichas|diario|tableros)/[A-Za-z0-9_-]{1,64}\\.json|(imagenes(/recortes)?|biblioteca|sonidos)/[A-Za-z0-9_-][A-Za-z0-9._-]{0,79}|plantillas/[^/\\\\:*?\"<>|\\u0000-\\u001f]+\\.md|libreta/(?:(?!\\.{1,2}/)[^/\\\\:*?\"<>|\\u0000-\\u001f]+/)*[^/\\\\:*?\"<>|\\u0000-\\u001f]+\\.md)$")
        private val YGD_FOLDERS = setOf(ENTRIES, SESSIONS, IMAGES, LIBRARY, SOUNDS, MAPS)
        private const val MAX_NAME = 80

        /** Programas y scripts: no entran a la campaña porque abrirlos desde la Biblioteca los ejecutaría. */
        private val BLOCKED = setOf("exe", "msi", "bat", "cmd", "com", "scr", "ps1", "vbs", "js", "jar", "lnk", "sh", "app", "apk", "dll", "reg", "hta", "url")

        private fun isBlocked(name: String) = name.substringAfterLast('.', "").lowercase() in BLOCKED

        /** Nombre de archivo seguro: sin rutas, sin acentos ni espacios, máximo 80 caracteres. */
        fun safeName(name: String): String {
            val plain = java.text.Normalizer.normalize(name.substringAfterLast('/').substringAfterLast('\\'), java.text.Normalizer.Form.NFD)
                .replace(Regex("\\p{M}+"), "")
            val cleaned = plain.replace(Regex("[^A-Za-z0-9._-]+"), "-").replace(Regex("\\.{2,}"), ".").trim('-', '.')
            val ext = cleaned.substringAfterLast('.', "").take(10)
            val base = cleaned.substringBeforeLast('.', cleaned).take(80 - ext.length - 1).trim('-', '.').ifEmpty { "archivo" }
            return if (ext.isEmpty() || ext == cleaned) base else "$base.$ext"
        }

        /** La misma carpeta que usaba la v0.0.2; el cambio a `Ygdrasil` es de la etapa 7. */
        fun defaultRoot(): File {
            val base = System.getenv("APPDATA")?.let { File(it) } ?: File(System.getProperty("user.home"), ".local/share")
            // Si la copia falla (disco lleno, archivo bloqueado), se sigue con la carpeta vieja y se reintenta la próxima vez.
            return File(runCatching { migrateDataDir(base) }.getOrElse { File(base, "OdinApp") }, "campanas")
        }

        /**
         * La carpeta de datos pasó de `OdinApp` a `Ygdrasil` (etapa 7). La primera vez se copia completa (primero a una
         * carpeta temporal y luego se renombra, así un corte no deja una copia a medias); `OdinApp` se queda como respaldo.
         */
        fun migrateDataDir(base: File): File {
            val new = File(base, "Ygdrasil")
            val old = File(base, "OdinApp")
            if (!new.exists() && old.isDirectory) {
                val tmp = File(base, "Ygdrasil.copiando")
                tmp.deleteRecursively()
                old.copyRecursively(tmp)
                if (!tmp.renameTo(new)) throw java.io.IOException("No se pudo crear ${new.path}")
            }
            return new
        }

        const val KEEP_BACKUPS = 10
    }
}
