package app.odin.core.api

enum class Source { APP, AGENT, MCP }

data class LogLine(val source: Source, val changes: List<Change>, val at: Long)

/** Bitácora en memoria de las últimas operaciones (para enseñar qué hizo el agente). */
object ApiLog {
    private const val MAX = 200
    private val lines = ArrayDeque<LogLine>()

    fun record(source: Source, changes: List<Change>, at: Long) {
        if (changes.isEmpty()) return
        lines.addLast(LogLine(source, changes, at))
        while (lines.size > MAX) lines.removeFirst()
    }

    val recent: List<LogLine> get() = lines.toList()
}
