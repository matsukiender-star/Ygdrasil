package app.odin.ui

import androidx.compose.ui.graphics.ImageBitmap
import app.odin.core.system.BuiltInSystems
import app.odin.core.system.rules
import app.odin.core.Campaign
import app.odin.core.CampaignStatus
import app.odin.core.Starters
import app.odin.core.nowMillis

/** Tope de la descripción corta (la que sale en el listado). */
const val SUMMARY_MAX = 300

/** Tamaño de la carátula guardada: PNG 2:3. */
private const val COVER_W = 600
private const val COVER_H = 900

/**
 * Lo que se llena en la ventana de crear o editar campaña.
 * [newCover] son los bytes ya recortados (se guardan al darle Crear/Guardar); [removeCover] quita la que hay.
 */
data class CampaignForm(
    val name: String = "",
    val systemId: String = BuiltInSystems.dnd5e2014.id,
    val status: CampaignStatus = CampaignStatus.ACTIVE,
    val nextSession: String = "",
    val nextSessionDate: String = "",
    val summary: String = "",
    val description: String = "",
    val privateNotes: String = "",
    val newCover: ByteArray? = null,
    val removeCover: Boolean = false,
    /** Con qué empieza: el id de un [Starters] o `campana:<id>` para tomar otra como molde. */
    val start: String = Starters.EMPTY,
    /** Al tomar otra campaña como molde, llevarse también a sus PJ. */
    val withPlayers: Boolean = false,
) {
    val isValid: Boolean get() = name.isNotBlank()

    /** Aplica los campos a [c] (no toca la carátula: eso lo hace quien guarda). */
    fun applyTo(c: Campaign): Campaign = c.copy(
        name = name.trim(),
        systemId = systemId,
        status = status,
        nextSession = nextSession.trim(),
        nextSessionDate = nextSessionDate.trim(),
        summary = summary.take(SUMMARY_MAX),
        description = description,
        privateNotes = privateNotes,
    )

    companion object {
        fun of(c: Campaign) = CampaignForm(
            name = c.name,
            systemId = c.rules.id,
            status = c.status,
            nextSession = c.nextSession,
            nextSessionDate = c.nextSessionDate,
            summary = c.summary,
            description = c.description,
            privateNotes = c.privateNotes,
        )
    }
}

/**
 * Crea la campaña y se queda en la repisa con ella elegida (no la abre).
 * Devuelve false si no se pudo guardar: la ventana se queda abierta con lo escrito.
 */
fun AppState.createCampaign(form: CampaignForm): Boolean {
    if (!form.isValid) return false
    val now = nowMillis()
    val name = form.name.trim()
    val from = form.start.removePrefix(Starters.FROM).takeIf { it != form.start }
    // De otra campaña: se copia entera (con sus imágenes) y se le quita lo que ya se jugó.
    val base = if (from == null) Starters.build(form.start, name, now) else runCatching { Starters.asTemplate(repo.importYgd(repo.exportYgd(from)), name, form.withPlayers, now) }
        .getOrElse { notify("No se pudo copiar la campaña: ${it.message}"); return false }
    return saveShelfCampaign(form.applyTo(base).copy(updatedAt = now), form, oldCover = null)
}

/** Guarda lo editado en la ventana. La carátula vieja se borra solo después de guardar la nueva. */
fun AppState.updateCampaignDetails(id: String, form: CampaignForm): Boolean {
    if (!form.isValid) return false
    val current = runCatching { repo.load(id) }.getOrNull() ?: return false.also { notify("No se encontró la campaña") }
    return saveShelfCampaign(form.applyTo(current).copy(updatedAt = nowMillis()), form, oldCover = current.coverPath)
}

/**
 * Primero la campaña; si eso falla no se guardó nada y devuelve false.
 * Si después falla la carátula, la campaña ya quedó guardada (sin la carátula nueva): se avisa y cuenta como guardada,
 * para que volver a darle Crear no la repita.
 */
private fun AppState.saveShelfCampaign(c: Campaign, form: CampaignForm, oldCover: String?): Boolean {
    val keepCover = if (form.removeCover) c.copy(coverPath = null) else c
    runCatching { repo.save(keepCover) }.onFailure {
        notify("No se pudo guardar la campaña: ${it.message}")
        return false
    }
    var saved = keepCover
    form.newCover?.let { cover ->
        // Nombre único: si se repitiera "caratula.png", la caché seguiría enseñando la imagen anterior.
        runCatching {
            val rel = repo.storeFile(c.id, "imagenes", "caratula-${nowMillis()}.png", cover)
            saved = keepCover.copy(coverPath = rel)
            repo.save(saved)
        }.onFailure { notify("La campaña se guardó, pero no la carátula: ${it.message}") }
    }
    if (oldCover != null && oldCover != saved.coverPath) {
        runCatching { coverCache.remove(repo.absolutePath(c.id, oldCover)); repo.deleteFile(c.id, oldCover) }
    }
    shelfSelectedId = saved.id
    refresh()
    return true
}

/**
 * Edita la campaña abierta (ficha del núcleo del Copo). Pasa por [AppState.update] para que entre al historial y al
 * guardado normal; guardar directo al disco lo pisaría el siguiente guardado de la campaña abierta.
 */
fun AppState.updateOpenCampaignDetails(form: CampaignForm): Boolean {
    val c = campaign ?: return false
    if (!form.isValid) return false
    if (tableView) return false.also { notify("En la vista para la mesa no se puede editar") }
    var cover = if (form.removeCover) null else c.coverPath
    form.newCover?.let { bytes ->
        runCatching { repo.storeFile(c.id, "imagenes", "caratula-${nowMillis()}.png", bytes) }
            .onSuccess { cover = it }
            .onFailure { notify("No se pudo guardar la carátula: ${it.message}") }
    }
    // ponytail: la carátula vieja se queda en la carpeta para que Deshacer la recupere; limpiar huérfanas al cerrar si estorban
    update { form.applyTo(it).copy(coverPath = cover) }
    return true
}

/** Manda a la papelera; el panel pasa a la primera que quede. */
fun AppState.trashCampaign(id: String) {
    val name = campaigns.firstOrNull { it.id == id }?.name ?: "La campaña"
    runCatching { repo.trash(id, nowMillis()) }
        .onSuccess {
            if (shelfSelectedId == id) shelfSelectedId = null
            refresh()
            notify("«$name» está en la papelera")
        }
        .onFailure { notify("No se pudo mandar a la papelera: ${it.message}") }
}

fun AppState.restoreCampaign(trashId: String) {
    runCatching { repo.restore(trashId) }
        .onSuccess {
            shelfSelectedId = it.id
            refresh()
            notify("«${it.name}» regresó a la repisa")
        }
        .onFailure { notify("No se pudo restaurar: ${it.message}") }
}

fun AppState.deleteCampaignForever(trashId: String) {
    runCatching { repo.deleteForever(trashId) }
        .onSuccess { refresh() }
        .onFailure { notify("No se pudo borrar: ${it.message}") }
}

/** Abre el selector de imagen; si se puede leer, entrega los bytes originales y la imagen para el recorte. */
fun AppState.pickCover(onPicked: (bytes: ByteArray, image: ImageBitmap) -> Unit) {
    platform.pickOpenFile("Elegir carátula", listOf("png", "jpg", "jpeg", "webp")) { path ->
        if (path == null) return@pickOpenFile
        val bytes = runCatching { platform.readBytes(path) }.getOrElse { return@pickOpenFile notify("No se pudo leer la imagen: ${it.message}") }
        val image = runCatching { platform.loadImage(path) }.getOrNull() ?: return@pickOpenFile notify("Esa imagen no se puede abrir")
        onPicked(bytes, image)
    }
}

/** Recorta en 2:3 y devuelve el PNG de 600×900 que se guarda como carátula. */
fun AppState.cropCover(bytes: ByteArray, centerX: Float, centerY: Float, zoom: Float): ByteArray =
    runCatching { platform.cropPng(bytes, centerX, centerY, zoom, COVER_W, COVER_H) }.getOrDefault(bytes)

/** La carátula de [c] o null si no tiene, no existe o no se puede leer (el libro usa su color). */
fun AppState.coverImage(c: Campaign): ImageBitmap? {
    val rel = c.coverPath ?: return null
    val path = runCatching { repo.absolutePath(c.id, rel) }.getOrNull() ?: return null
    return coverCache.getOrPut(path) { runCatching { platform.loadImage(path) }.getOrNull() }
}
