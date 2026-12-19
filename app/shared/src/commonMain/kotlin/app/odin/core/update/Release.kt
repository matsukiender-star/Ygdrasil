package app.odin.core.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Un release público de GitHub (solo los campos que usa el actualizador). */
@Serializable
data class Release(
    @SerialName("tag_name") val tag: String,
    val prerelease: Boolean = false,
    val body: String = "",
    val assets: List<Asset> = emptyList(),
)

@Serializable
data class Asset(
    val name: String,
    @SerialName("browser_download_url") val url: String,
    val size: Long = 0,
)

/** Qué paquete corre esta copia de la app. UNKNOWN = no actualizar desde aquí. */
enum class PackageKind { APPIMAGE, EXE, APK, DEB, TARGZ, UNKNOWN }
