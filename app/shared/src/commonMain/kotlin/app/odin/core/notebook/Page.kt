package app.odin.core.notebook

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
enum class PageMode { BLOCKS, FREE }

@Serializable
enum class SessionRole { SESSION, PART }

/**
 * Una página de la Libreta (un `.md` en `libreta/`). [path] y [body] no van en ningún JSON: viven en el `.md`.
 * [extraHeader] es el YAML que la app no conoce y se respeta tal cual.
 */
@Serializable
data class Page(
    val id: String,
    @Transient val path: String = "",
    val title: String,
    val mode: PageMode = PageMode.FREE,
    val sessionId: String? = null,
    val sessionRole: SessionRole? = null,
    val template: String? = null,
    val private: Boolean = false,
    @Transient val body: String = "",
    val extraHeader: String = "",
    /** Lugar dentro de su carpeta en el índice (`orden:` en la cabecera); sin él, va después y por título. */
    val order: Int? = null,
)

@Serializable
enum class BlockState { READ, ROLLED, REVEALED, RESOLVED }

@Serializable
data class BlockMark(val state: BlockState, val result: String = "")

@Serializable
data class QuickNote(val id: String, val at: Long, val text: String, val processed: Boolean = false)

@Serializable
enum class SessionStatus { PREPARING, READY, PLAYED }

@Serializable
enum class AttachmentKind { LIBRARY, CREATURE, IMAGE, PAGE }

@Serializable
data class Attachment(val kind: AttachmentKind, val refId: String, val note: String = "")
