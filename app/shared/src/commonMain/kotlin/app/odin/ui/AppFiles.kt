package app.odin.ui

import app.odin.core.BackupInfo
import app.odin.core.backupLabel
import app.odin.core.CampaignOps
import app.odin.core.CampaignRepository
import app.odin.core.LibraryItem
import app.odin.core.LibraryKind
import app.odin.core.newId
import app.odin.core.nowMillis

// Archivos de la campaña: retratos, Biblioteca, exportar, importar y restaurar respaldos.

/** Elige una imagen; si se puede previsualizar, abre el recorte con zoom antes de guardarla en `imagenes/`. */
fun AppState.choosePortrait(entryId: String) {
    val c = campaign ?: return
    platform.pickOpenFile("Elegir retrato", listOf("png", "jpg", "jpeg", "webp")) { path ->
        if (path == null) return@pickOpenFile
        val name = platform.displayName(path)
        val bytes = runCatching { platform.readBytes(path) }.getOrElse {
            notify("No se pudo leer el retrato: ${it.message}")
            return@pickOpenFile
        }
        val img = runCatching { platform.loadImage(path) }.getOrNull()
        if (img != null) {
            portraitCropDraft = PortraitCropDraft(entryId, name, bytes, img)
        } else {
            runCatching { repo.storeFile(c.id, "imagenes", name, bytes) }
                .onSuccess { rel -> entry(entryId)?.let { saveEntry(it.copy(portraitPath = rel)) } }
                .onFailure { notify("No se pudo copiar el retrato: ${it.message}") }
        }
    }
}

/** Recorta y guarda el retrato elegido en `imagenes/` como PNG cuadrado. */
fun AppState.saveCroppedPortrait(draft: PortraitCropDraft, centerX: Float, centerY: Float, zoom: Float) {
    val c = campaign ?: return
    val cropped = runCatching { platform.cropPortraitPng(draft.bytes, centerX, centerY, zoom) }.getOrDefault(draft.bytes)
    val pngName = draft.fileName.substringBeforeLast('.').ifBlank { "retrato" } + ".png"
    runCatching { repo.storeFile(c.id, "imagenes", pngName, cropped) }
        .onSuccess { rel ->
            entry(draft.entryId)?.let { saveEntry(it.copy(portraitPath = rel)) }
            portraitCropDraft = null
        }
        .onFailure { notify("No se pudo guardar el retrato: ${it.message}") }
}

/** Elige un archivo, lo copia a `biblioteca/` de la campaña y lo agrega a la Biblioteca (PDF o archivo). */
fun AppState.addLibraryFile() {
    val c = campaign ?: return
    platform.pickOpenFile("Agregar a la biblioteca", emptyList()) { path ->
        if (path == null) return@pickOpenFile
        val name = platform.displayName(path)
        val kind = if (name.endsWith(".pdf", ignoreCase = true)) LibraryKind.PDF else LibraryKind.FILE
        runCatching { repo.storeFile(c.id, "biblioteca", name, platform.readBytes(path)) }
            .onSuccess { rel -> update { CampaignOps.upsertLibrary(it, LibraryItem(newId("lib"), kind, name.substringBeforeLast('.'), rel), nowMillis()) } }
            .onFailure { notify("No se pudo copiar el archivo: ${it.message}") }
    }
}

fun AppState.exportCampaign() {
    val c = campaign ?: return
    // Si no se pudo guardar, el .ygd saldría con la versión vieja del disco.
    if (!flush()) return notify(lastError ?: "No se pudo guardar")
    platform.pickSaveFile("Exportar campaña", c.name.replace(Regex("[^\\p{L}\\p{N} _-]"), "") + ".ygd") { path ->
        if (path == null) return@pickSaveFile
        runCatching { platform.writeBytes(path, repo.exportYgd(c.id)) }
            .onSuccess { notify("Campaña exportada") }
            .onFailure { notify("No se pudo exportar: ${it.message}") }
    }
}

/**
 * Restaura un respaldo. Como el [CampaignRepository.importYgd] no pisa una campaña con el mismo id, queda una copia
 * llamada "<campaña> (restaurada <fecha>)"; la campaña actual no se toca.
 */
fun AppState.restoreBackup(b: BackupInfo) {
    val current = campaign ?: return
    try {
        val restored = repo.importYgd(platform.readBytes(b.path))
        repo.save(restored.copy(name = "${current.name} (restaurada ${backupLabel(b.name)})", updatedAt = nowMillis()))
        refresh()
        notify("Copia restaurada en la repisa; la campaña actual sigue igual")
    } catch (e: Exception) {
        notify(e.message ?: "No se pudo restaurar")
    }
}

fun AppState.importCampaign() {
    platform.pickOpenFile("Importar campaña", listOf("ygd", "json")) { path -> if (path != null) importFrom(path) }
}

private fun AppState.importFrom(path: String) {
    try {
        // El repositorio le da id nuevo si ya existe y la guarda como carpeta.
        val c = if (platform.displayName(path).endsWith(".json", ignoreCase = true)) {
            repo.importLegacyJson(platform.readText(path))
        } else {
            repo.importYgd(platform.readBytes(path))
        }
        refresh()
        notify("Campaña \"${c.name}\" importada")
    } catch (e: Exception) {
        notify(e.message ?: "No se pudo importar")
    }
}
