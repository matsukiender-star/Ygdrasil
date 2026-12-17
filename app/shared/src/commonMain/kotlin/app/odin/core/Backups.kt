package app.odin.core

/** Un respaldo `.ygd` de una campaña. [millis] es la fecha del nombre del archivo (o la de modificación si el nombre no la trae). */
data class BackupInfo(val path: String, val name: String, val millis: Long)

/** Días sin respaldo a partir de los cuales se avisa. */
const val STALE_BACKUP_DAYS = 7

/** Los respaldos del más nuevo al más viejo. */
fun sortBackups(list: List<BackupInfo>): List<BackupInfo> = list.sortedWith(compareByDescending<BackupInfo> { it.millis }.thenByDescending { it.name })

/** La carpeta elegida por la persona, o la de fábrica si no eligió (o quedó en blanco). */
fun effectiveBackupFolder(custom: String?, default: String): String = custom?.takeIf { it.isNotBlank() } ?: default

/** True si no hay respaldo ([lastMillis] null) o el último tiene más de [days] días. */
fun isBackupStale(lastMillis: Long?, now: Long, days: Int = STALE_BACKUP_DAYS): Boolean =
    lastMillis == null || now - lastMillis > days * 86_400_000L

/** "2026-12-17_14-30-05.ygd" a "17/12/2026 14:30". Si el nombre no tiene ese formato, se muestra tal cual. */
fun backupLabel(name: String): String {
    val m = Regex("""(\d{4})-(\d{2})-(\d{2})_(\d{2})-(\d{2})-\d{2}""").find(name) ?: return name.removeSuffix(".ygd")
    val (y, mo, d, h, mi) = m.destructured
    return "$d/$mo/$y $h:$mi"
}
