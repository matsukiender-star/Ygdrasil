package app.odin.ui.tools

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import app.odin.core.newId
import app.odin.core.nowMillis
import app.odin.core.sound.Sound
import app.odin.core.sound.soundTypes
import app.odin.ui.AppState
import kotlinx.coroutines.launch

/** Mesa de sonido: qué está sonando y el volumen general. Los sonidos viven en la campaña. */
class SoundDesk(private val app: AppState) {
    private val player get() = app.platform.sound()
    /** Si no hay con qué tocar (celular), la pantalla lo dice. */
    val available get() = player != null
    private val playing = mutableStateMapOf<String, Int>()
    private var turn = 0
    /** Volumen general, de 0 a 100. No se guarda. */
    var master by mutableIntStateOf(100)
        private set

    val anyPlaying get() = playing.isNotEmpty()
    fun isPlaying(id: String) = id in playing

    fun toggle(s: Sound) = if (isPlaying(s.id)) stop(s.id) else play(s)

    fun play(s: Sound) {
        val p = player ?: return app.notify("Los sonidos solo se tocan en la computadora")
        val mine = ++turn
        playing[s.id] = mine
        p.play(s.id, app.filePath(s.path), s.loop, gain(s)) { error ->
            app.scope.launch {
                if (playing[s.id] == mine) playing.remove(s.id)
                if (error != null) app.notify("No se pudo tocar \"${s.name}\": $error")
            }
        }
    }

    fun stop(id: String) {
        playing.remove(id)
        player?.stop(id)
    }

    fun stopAll() = playing.keys.toList().forEach(::stop)

    /** Deja solo el ambiente de [scene]: para lo que se repite en otras escenas y pone lo que se repite en esta. Los efectos sueltos siguen. */
    fun playScene(scene: String) {
        val loops = app.campaign?.sounds.orEmpty().filter { it.loop }
        loops.filter { it.scene != scene && isPlaying(it.id) }.forEach { stop(it.id) }
        loops.filter { it.scene == scene && !isPlaying(it.id) }.forEach(::play)
    }

    fun changeMaster(v: Int) {
        master = v.coerceIn(0, 100)
        app.campaign?.sounds.orEmpty().filter { isPlaying(it.id) }.forEach { player?.setVolume(it.id, gain(it)) }
    }

    private fun gain(s: Sound) = s.volume / 100f * (master / 100f)

    fun add() {
        val c = app.campaign ?: return
        app.platform.pickOpenFile("Agregar un sonido", soundTypes) { path ->
            if (path == null) return@pickOpenFile
            val name = app.platform.displayName(path)
            if (name.substringAfterLast('.', "").lowercase() !in soundTypes) return@pickOpenFile app.notify("Se pueden tocar archivos ${soundTypes.joinToString(", ")}")
            runCatching { app.repo.storeFile(c.id, "sonidos", name, app.platform.readBytes(path)) }
                .onSuccess { rel -> save(Sound(newId("son"), name.substringBeforeLast('.'), rel)) }
                .onFailure { app.notify("No se pudo copiar el sonido: ${it.message}") }
        }
    }

    fun save(s: Sound) {
        app.update("sound:${s.id}") { c ->
            c.copy(sounds = if (c.sounds.any { it.id == s.id }) c.sounds.map { if (it.id == s.id) s else it } else c.sounds + s, updatedAt = nowMillis())
        }
        if (isPlaying(s.id)) player?.setVolume(s.id, gain(s))
    }

    fun delete(id: String) {
        stop(id)
        app.update { c -> c.copy(sounds = c.sounds.filter { it.id != id }, updatedAt = nowMillis()) }
        app.notify("Sonido quitado. Se puede deshacer.")
    }
}
