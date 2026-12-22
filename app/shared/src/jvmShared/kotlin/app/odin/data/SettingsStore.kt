package app.odin.data

import app.odin.core.AppSettings
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Guarda los ajustes de la app en un JSON. Si falta o está roto, se usan los de fábrica. */
class SettingsStore(private val file: File) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun load(): AppSettings = runCatching { json.decodeFromString(AppSettings.serializer(), file.readText()) }
        // Ya había ajustes de una versión sin este dato: es una actualización, así que sí verá las novedades.
        .map { if (it.lastSeenVersion.isEmpty()) it.copy(lastSeenVersion = "previa") else it }
        // Instalación nueva: no hay novedades que contar.
        .getOrDefault(AppSettings(lastSeenVersion = app.odin.ui.settings.APP_VERSION))
        .migrated()

    fun save(s: AppSettings) {
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp")
        tmp.writeText(json.encodeToString(AppSettings.serializer(), s))
        try {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (e: java.nio.file.AtomicMoveNotSupportedException) {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
