package app.odin.core.update

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Lógica pura del actualizador: qué versión hay, qué paquete bajar y si la descarga es la buena. */
object Updater {
    const val REPO = "matsukiender-star/Ygdrasil"
    private const val DAY_MS = 24L * 60 * 60 * 1000

    // coerceInputValues: GitHub manda "body": null en releases sin notas.
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    /** JSON de la API pública de releases de GitHub. */
    fun parseReleases(json: String): List<Release> =
        this.json.decodeFromString(ListSerializer(Release.serializer()), json)

    /**
     * La versión más alta mayor que [current] (compara 0.3.10 > 0.3.4). Null si no hay ninguna.
     * "De prueba" = etiqueta con guion (`v0.3.4-pre`), no la marca prerelease de GitHub: el CI publica todo
     * como prerelease mientras la app sea 0.x. Quien tiene la de prueba recibe la final del mismo número.
     */
    fun newer(current: String, releases: List<Release>, includePre: Boolean): Release? {
        val base = versionOf(current)
        return releases
            .filter { includePre || !isTest(it) }
            .filter { r -> compare(versionOf(r.tag), base).let { it > 0 || (it == 0 && '-' in current && !isTest(r)) } }
            .maxWithOrNull { a, b -> compare(versionOf(a.tag), versionOf(b.tag)) }
    }

    /** El paquete que corresponde a [kind]. DEB y TARGZ van null: se descargan a mano desde la página. */
    fun pick(r: Release, kind: PackageKind): Asset? {
        val ext = when (kind) {
            PackageKind.APPIMAGE -> ".AppImage"
            PackageKind.EXE -> ".exe"
            PackageKind.APK -> ".apk"
            PackageKind.DEB, PackageKind.TARGZ, PackageKind.UNKNOWN -> return null
        }
        return r.assets.firstOrNull { it.name.endsWith(ext, ignoreCase = true) }
    }

    /** Busca la línea `<hash>  <nombre>` (formato de sha256sum) con el nombre exacto. */
    fun sha256Of(sums: String, fileName: String): String? =
        sums.lineSequence()
            .map { it.trim() }
            .mapNotNull { line -> SUM_LINE.matchEntire(line)?.destructured }
            .firstOrNull { (_, name) -> name == fileName }
            ?.component1()
            ?.lowercase()

    /** Como máximo una revisión cada 24 h. Un reloj que retrocede también cuenta como vencido. */
    fun shouldCheck(lastCheck: Long, now: Long): Boolean =
        now < lastCheck || now - lastCheck >= DAY_MS

    fun isTest(r: Release): Boolean = '-' in r.tag

    /** Muestra siempre la versión con una sola "v" minúscula al principio ("0.3.5" -> "v0.3.5"). */
    fun formatVersion(raw: String): String =
        raw.trim().let { if (it.startsWith("v", ignoreCase = true)) "v" + it.drop(1) else "v$it" }

    private val SUM_LINE = Regex("""([0-9a-fA-F]{64})\s+\*?(.+)""")

    /** "v0.3.4-pre" -> [0, 3, 4]. Lo que va después del guion no cuenta. */
    private fun versionOf(tag: String): List<Int> =
        tag.removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }

    private fun compare(a: List<Int>, b: List<Int>): Int {
        for (i in 0 until maxOf(a.size, b.size)) {
            val c = a.getOrElse(i) { 0 }.compareTo(b.getOrElse(i) { 0 })
            if (c != 0) return c
        }
        return 0
    }
}
