package app.odin.core.sound

import kotlinx.serialization.Serializable

/** Un sonido de la campaña. [path] es relativo (`sonidos/…`), [volume] va de 0 a 100 y los de una misma [scene] suenan juntos. */
@Serializable
data class Sound(
    val id: String,
    val name: String,
    val path: String,
    val loop: Boolean = false,
    val volume: Int = 80,
    val scene: String = "",
)

/** Lo que sí se puede tocar. */
val soundTypes = listOf("mp3", "ogg", "wav", "aiff", "au")

/** Toca archivos de audio de la computadora; varios a la vez, cada uno con su [id]. */
interface SoundPlayer {
    /** [onEnd] llega cuando se acaba solo o falla (con el motivo), no al pararlo. Puede llegar en otro hilo. */
    fun play(id: String, file: String, loop: Boolean, volume: Float, onEnd: (String?) -> Unit)
    fun setVolume(id: String, volume: Float)
    /** Se apaga poco a poco. */
    fun stop(id: String)
}
