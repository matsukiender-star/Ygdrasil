package app.odin.core.update

import app.odin.core.Platform
import app.odin.core.sha256Hex

/** Los pasos de red del actualizador: buscar, bajar y verificar. La lógica pura vive en [Updater]. */
object UpdateRun {
    /** El release más nuevo que [current], o null si no hay, no hay internet o la respuesta no se entiende. */
    suspend fun check(p: Platform, current: String, includePre: Boolean): Release? {
        val bytes = p.httpGet("https://api.github.com/repos/${Updater.REPO}/releases") ?: return null
        return runCatching { Updater.newer(current, Updater.parseReleases(bytes.decodeToString()), includePre) }.getOrNull()
    }

    /** Resultado de [download]: la ruta del paquete verificado, o el motivo en español. */
    data class Downloaded(val path: String? = null, val error: String? = null)

    /** Verifica [data] contra la línea de [name] en el texto de `SHA256SUMS`. */
    fun verify(data: ByteArray, sums: String, name: String): Boolean =
        Updater.sha256Of(sums, name) == sha256Hex(data)

    /** Baja el paquete de [r] y su `SHA256SUMS`, comprueba el hash y lo guarda en [folder]. */
    suspend fun download(p: Platform, r: Release, kind: PackageKind, folder: String): Downloaded {
        val asset = Updater.pick(r, kind) ?: return Downloaded(error = "Este paquete se actualiza a mano desde la página del release.")
        val sumsUrl = r.assets.firstOrNull { it.name == "SHA256SUMS" }?.url ?: return Downloaded(error = "El release no trae SHA256SUMS; no se puede verificar.")
        val sums = p.httpGet(sumsUrl)?.decodeToString() ?: return Downloaded(error = "No se pudo bajar SHA256SUMS.")
        val data = p.httpGet(asset.url) ?: return Downloaded(error = "No se pudo bajar el paquete.")
        if (!verify(data, sums, asset.name)) return Downloaded(error = "La descarga no coincide con su sha256; se descartó.")
        val path = "$folder/${asset.name}"
        return runCatching { p.writeBytes(path, data); Downloaded(path = path) }
            .getOrElse { Downloaded(error = "No se pudo guardar la descarga: ${it.message}") }
    }
}
