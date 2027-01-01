package app.odin.core.notebook

import app.odin.core.Campaign

enum class CalloutKind(val tag: String?) {
    READ("leer"), CHECK("cd"), SECRET("secreto"), ENCOUNTER("encuentro"), NOTE("nota"),
    QUESTION("pregunta"), CLIP("recorte"), OTHER(null)
}

data class Check(val dc: Int, val skill: String)

/** Trozo del cuerpo. [start]/[end] (fin exclusivo, sin el `\n` final) son offsets en el body; los bloques cubren todo. */
sealed interface Block {
    val id: String?
    val start: Int
    val end: Int

    data class Text(override val start: Int, override val end: Int) : Block { override val id: String? get() = null }

    /** [tag] es lo de dentro de `[! ]` (p. ej. `cd 15 Percepción`); [content] sin los `> ` ni el id. */
    data class Callout(
        val kind: CalloutKind, val tag: String, val title: String, val content: String,
        override val id: String?, override val start: Int, override val end: Int,
    ) : Block
}

object Blocks {
    private val head = Regex("^> ?\\[!([^\\]]+)](.*)$")
    private val idTail = Regex("[ \t]\\^(b-[A-Za-z0-9]+)[ \t]*$")
    private val check = Regex("^cd[ \t]+(\\d+)[ \t]+(.+)$", RegexOption.IGNORE_CASE)
    private val checkTitle = Regex("^(?:cd[ \t]+)?(\\d+)[ \t]+(.+)$", RegexOption.IGNORE_CASE)
    private val creature = Regex("(\\d+)[ \t]*[×xX*][ \t]*@\\[([^\\]]+)](?:\\(([^)\\s]+)\\))?")

    fun parse(body: String): List<Block> {
        val out = mutableListOf<Block>()
        var textStart = 0
        var pos = 0
        var fence: String? = null
        // (inicio, fin) de cada renglón, sin el \n
        val lines = ArrayList<Pair<Int, Int>>()
        while (pos <= body.length) {
            val nl = body.indexOf('\n', pos).let { if (it < 0) body.length else it }
            lines += pos to nl
            pos = nl + 1
        }
        var i = 0
        while (i < lines.size) {
            val (s, e) = lines[i]
            val line = body.substring(s, e)
            val trimmed = line.trimStart()
            if (fence != null) {
                if (trimmed.startsWith(fence)) fence = null
            } else if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
                fence = trimmed.take(3)
            } else {
                val m = head.matchEntire(line)
                if (m != null) {
                    var j = i
                    while (j + 1 < lines.size && body.startsWith(">", lines[j + 1].first)) j++
                    if (s > textStart) out += Block.Text(textStart, s)
                    out += callout(body, s, lines[j].second, m.groupValues[1].trim(), i, j, lines)
                    textStart = lines[j].second
                    i = j
                }
            }
            i++
        }
        if (textStart < body.length) out += Block.Text(textStart, body.length)
        return out
    }

    private fun callout(body: String, s: Int, e: Int, tag: String, i: Int, j: Int, lines: List<Pair<Int, Int>>): Block.Callout {
        val raw = (i..j).map { body.substring(lines[it].first, lines[it].second) }.toMutableList()
        val id = idTail.find(raw.last())?.also { raw[raw.size - 1] = raw.last().removeRange(it.range).trimEnd() }?.groupValues?.get(1)
        val title = head.matchEntire(raw[0])!!.groupValues[2].trim()
        val content = raw.drop(1).joinToString("\n") { it.removePrefix(">").removePrefix(" ") }
        val word = tag.substringBefore(' ').lowercase()
        val kind = CalloutKind.entries.firstOrNull { it.tag == word } ?: CalloutKind.OTHER
        return Block.Callout(kind, tag, title, content, id, s, e)
    }

    private val headingLine = Regex("^#{1,6} +(.+)$")

    /** El título con que empieza [text], sin los `#`; null si empieza con otra cosa. */
    fun heading(text: String): String? = headingLine.matchEntire(text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty())?.groupValues?.get(1)?.trim()

    /** Parte [text] antes de cada título. Un `#` dentro de un bloque de código no cuenta. */
    fun byHeading(text: String): List<String> {
        val out = mutableListOf(StringBuilder())
        var fence: String? = null
        text.lines().forEach { line ->
            val t = line.trimStart()
            if (fence != null) { if (t.startsWith(fence!!)) fence = null }
            else if (t.startsWith("```") || t.startsWith("~~~")) fence = t.take(3)
            else if (headingLine.matches(line) && out.last().isNotBlank()) out += StringBuilder()
            out.last().append(line).append('\n')
        }
        return out.map { it.toString() }
    }

    /** Pone `^b-xxxx` a los callouts conocidos sin id y cambia los ids repetidos (el segundo). */
    fun ensureIds(body: String, newId: () -> String): String {
        val callouts = parse(body).filterIsInstance<Block.Callout>()
        val used = callouts.mapNotNull { it.id }.toMutableSet()
        val seen = mutableSetOf<String>()
        val fixes = mutableListOf<Pair<Block.Callout, String>>()
        for (c in callouts) {
            val dup = c.id != null && !seen.add(c.id)
            if (c.kind == CalloutKind.OTHER) continue
            if (c.id == null || dup) {
                var n = newId()
                while (!used.add(n)) n = newId()
                fixes += c to n
            }
        }
        var out = body
        for ((c, n) in fixes.asReversed()) {
            val ls = out.lastIndexOf('\n', c.end - 1) + 1
            val last = out.substring(ls, c.end)
            val clean = idTail.find(last)?.let { last.removeRange(it.range) }?.trimEnd() ?: last.trimEnd()
            out = out.substring(0, ls) + clean + " ^" + n + out.substring(c.end)
        }
        return out
    }

    fun check(b: Block): Check? {
        if (b !is Block.Callout || b.kind != CalloutKind.CHECK) return null
        val m = check.matchEntire(b.tag)
            ?: if (b.tag.equals("cd", ignoreCase = true)) checkTitle.matchEntire(b.title.trim()) else null
        return m?.let { Check(it.groupValues[1].toInt(), it.groupValues[2].trim()) }
    }

    /** "3 × @[Lobo](id)" -> (3, id). Sin id se busca la ficha por nombre; si no existe, se omite. */
    fun encounterCreatures(b: Block, c: Campaign): List<Pair<Int, String>> {
        if (b !is Block.Callout || b.kind != CalloutKind.ENCOUNTER) return emptyList()
        return creature.findAll(b.content).mapNotNull { m -> creatureId(m, c)?.let { m.groupValues[1].toInt() to it } }.toList()
    }

    /**
     * El [content] de un Encuentro con [crew] como sus criaturas: cambia las cantidades donde están, quita las que ya no van
     * y agrega las nuevas al final. Las notas y las criaturas cuya ficha no existe se quedan como estaban.
     */
    fun withEncounterCreatures(content: String, c: Campaign, crew: List<Pair<Int, String>>): String {
        val left = LinkedHashMap<String, Int>()
        crew.forEach { (n, id) -> if (n > 0) left[id] = (left[id] ?: 0) + n }
        fun token(n: Int, id: String) = "$n × " + app.odin.core.Mentions.link(c.entries.firstOrNull { it.id == id }?.name ?: id, id)
        val lines = content.lines().mapNotNull { line ->
            var removed = false
            val next = creature.replace(line) { m ->
                val id = creatureId(m, c)?.takeIf { id -> c.entries.any { it.id == id } } ?: return@replace m.value
                left.remove(id)?.let { token(it, id) } ?: "".also { removed = true }
            }
            when {
                !removed -> next
                next.none { it.isLetterOrDigit() } -> null
                else -> next.trim().trim(',').trim()
            }
        }
        val kept = lines.joinToString("\n").trimEnd()
        return (listOf(kept).filter { it.isNotEmpty() } + left.map { (id, n) -> token(n, id) }).joinToString("\n")
    }

    /** Lo que no sale como criatura: notas y renglones cuya ficha no existe (así no se pierden de vista). */
    fun encounterNotes(b: Block.Callout, c: Campaign): String = b.content.lines()
        .filterNot { line -> creature.findAll(line).toList().let { ms -> ms.isNotEmpty() && ms.all { creatureId(it, c) != null } } }
        .joinToString("\n").trim()

    private fun creatureId(m: MatchResult, c: Campaign): String? =
        m.groupValues[3].ifEmpty { c.entries.firstOrNull { it.name.equals(m.groupValues[2], true) }?.id }
}
