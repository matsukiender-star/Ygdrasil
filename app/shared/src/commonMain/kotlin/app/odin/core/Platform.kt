package app.odin.core

import androidx.compose.ui.graphics.ImageBitmap
import app.odin.core.notebook.PdfEngine
import app.odin.core.update.PackageKind

expect fun nowMillis(): Long

/** Hoy en la zona horaria del equipo, en días de época. */
expect fun today(): Long

/** Días de época de una fecha; null si no existe. */
expect fun epochDay(year: Int, month: Int, day: Int): Long?

/** sha256 en hexadecimal minúsculas. */
expect fun sha256Hex(bytes: ByteArray): String

/** Lo que depende del sistema: archivos, abrir enlaces e imágenes. Lo implementa cada plataforma. */
interface Platform {
    /** True en celular o tableta (Android); false en computadora de escritorio. */
    val isMobile: Boolean get() = false
    /** True donde la app puede abrir una segunda ventana (escritorio). */
    val multiWindow: Boolean get() = false
    /**
     * Pide un archivo y llama a [onPicked] con su ruta (o un content:// en Android), o con null si se canceló.
     * En escritorio responde al momento; en Android cuando el usuario regresa del selector.
     * [extensions] sin punto, por ejemplo "json".
     */
    fun pickOpenFile(title: String, extensions: List<String>, onPicked: (String?) -> Unit)
    fun pickSaveFile(title: String, defaultName: String, onPicked: (String?) -> Unit)
    /** Pide una carpeta y llama a [onPicked] con su ruta, o con null si se canceló. Solo en escritorio; en Android no hay. */
    fun pickFolder(title: String, onPicked: (String?) -> Unit) = onPicked(null)
    /** Nombre del archivo para mostrarlo (en Android la ruta es un content:// sin nombre). */
    fun displayName(path: String): String = path.substringAfterLast('\\').substringAfterLast('/')
    fun readText(path: String): String
    fun writeText(path: String, text: String)
    fun readBytes(path: String): ByteArray
    fun writeBytes(path: String, bytes: ByteArray)
    /** Abre un enlace o un archivo con el programa del sistema. Devuelve false si no se pudo. */
    fun open(location: String): Boolean
    fun loadImage(path: String): ImageBitmap?
    /** Lector de PDF en panel; null donde no hay (Android abre el PDF con la app del sistema). */
    fun pdf(): PdfEngine? = null
    /** Editor Libre con CodeMirror en el navegador de la plataforma; null donde no hay (se usa el editor de Compose). */
    fun board(): app.odin.ui.combat.BoardHost? = null
    /** Con qué tocar los sonidos de la campaña; null donde no hay. */
    fun sound(): app.odin.core.sound.SoundPlayer? = null
    /** Hace que el sistema abra con esta app los enlaces `ygdrasil://`. Devuelve null si quedó, o por qué no se pudo. */
    fun registerLinks(): String? = "solo se puede en la app instalada en una computadora"
    /** Quién arma los PDF y las imágenes para imprimir; null donde no hay. */
    fun printer(): app.odin.core.export.DocPrinter? = null
    fun webEditor(): app.odin.core.notebook.WebEditorHost? = null
    /** Qué paquete corre la app (AppImage, exe, apk...). UNKNOWN = el actualizador queda apagado. */
    fun packageKind(): PackageKind = PackageKind.UNKNOWN
    /** Baja una dirección (GET) y devuelve el cuerpo, o null si falla o no hay internet. */
    suspend fun httpGet(url: String): ByteArray? = null
    /** Manda [body] como JSON (o un GET si es null) y espera la respuesta, con calma: un modelo puede tardar minutos. Lanza si no hay conexión. */
    suspend fun httpJson(url: String, headers: Map<String, String>, body: String?): app.odin.core.agent.HttpReply = throw IllegalStateException("No disponible en esta plataforma.")
    /** Dónde guardar las llaves de los servicios de IA; null donde no hay agente. */
    fun secrets(): app.odin.core.agent.SecretStore? = null
    /** Carpeta donde se guardan las descargas del actualizador (ya creada), o null si no hay. */
    fun updatesFolder(): String? = null
    /** Aplica un paquete descargado. Devuelve false si no se pudo. */
    fun installUpdate(file: String, kind: PackageKind): Boolean = false
    /** Notas de esta versión (`notas/vX.Y.Z.md` metidas en la app al compilar), o null si no vienen. */
    fun releaseNotes(): String? = null
    /** Recorta un retrato cuadrado a PNG de [outSize]×[outSize]. */
    fun cropPortraitPng(bytes: ByteArray, centerX: Float, centerY: Float, zoom: Float, outSize: Int = 512): ByteArray = bytes
    /** Recorta con [computeAspectCrop] (proporción outW/outH) y devuelve un PNG de [outW]×[outH]. */
    fun cropPng(bytes: ByteArray, centerX: Float, centerY: Float, zoom: Float, outW: Int, outH: Int): ByteArray = bytes
}

/** Dónde viven las campañas. En escritorio y Android, una carpeta por campaña ([app.odin.data.FolderCampaignStore]). */
interface CampaignRepository {
    fun list(): List<Campaign>
    fun load(id: String): Campaign?
    fun save(campaign: Campaign)
    /** Manda la campaña a la papelera (no borra). Se borra sola a los [TRASH_DAYS] días. */
    fun trash(id: String, now: Long)
    fun listTrash(): List<TrashedCampaign>
    /** Regresa la campaña a la repisa. Si ya hay una con el mismo id, la restaurada recibe uno nuevo. */
    fun restore(trashId: String): Campaign
    fun deleteForever(trashId: String)
    /** Borra lo que lleva más de [days] días en la papelera. Devuelve cuántas borró. */
    fun purgeTrash(now: Long, days: Int = TRASH_DAYS): Int
    /** Borra un archivo de la campaña (por ejemplo, la carátula vieja). No hace nada si no existe. */
    fun deleteFile(campaignId: String, relative: String)
    /** La campaña completa en un `.ygd` (zip), para compartir o respaldar. */
    fun exportYgd(id: String): ByteArray
    fun importYgd(bytes: ByteArray): Campaign
    /** Una campaña de la v0.0.2 (un solo JSON). */
    fun importLegacyJson(text: String): Campaign
    /** Copia un archivo dentro de la campaña y devuelve su ruta relativa, por ejemplo `imagenes/retrato.png`. */
    fun storeFile(campaignId: String, folder: String, name: String, bytes: ByteArray): String
    fun absolutePath(campaignId: String, relative: String): String
    /** Avisos en español del último [load] o [list] (por ejemplo, fichas que faltan). */
    val lastWarnings: List<String> get() = emptyList()
    /** Guarda un `.ygd` de respaldo de la campaña y deja solo los más nuevos. Devuelve dónde quedó, o null si no hay respaldos. */
    fun backup(id: String): String? = null
    /** Carpeta de los respaldos y de los datos, para abrirlas desde Configuración. */
    val backupFolder: String? get() = null
    /** Usa [path] como carpeta de respaldos; null vuelve a la de fábrica. */
    fun setBackupFolder(path: String?) {}
    /** Los respaldos de la campaña, del más nuevo al más viejo. */
    fun listBackups(id: String): List<BackupInfo> = emptyList()
    val dataFolder: String? get() = null
    /** Lee un archivo de la campaña como texto; null si no existe. */
    fun readText(campaignId: String, relative: String): String? = null
    /** Escribe un archivo de la campaña (escritura atómica). */
    fun writeText(campaignId: String, relative: String, text: String) {}
    /** Fechas (ms) de las versiones anteriores de una página de la Libreta, de la más nueva a la más vieja. */
    fun pageHistory(campaignId: String, pageId: String): List<Long> = emptyList()
    /** El `.md` completo de una versión anterior de la página, o null. */
    fun pageVersion(campaignId: String, pageId: String, at: Long): String? = null
    /** Plantillas propias de la campaña (`plantillas/<nombre>.md`): nombre sin extensión -> texto. */
    fun campaignTemplates(campaignId: String): Map<String, String> = emptyMap()
}
