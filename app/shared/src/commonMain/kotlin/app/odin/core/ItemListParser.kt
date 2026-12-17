package app.odin.core

/**
 * Lee una lista de objetos pegada a mano: una por renglón o separadas por comas o punto y coma. Entiende
 * cantidades como "3 pociones", "3x Poción", "Poción x3", "Poción ×3" y "Poción (3)". Un número que no va
 * al principio ni con una x se queda en el nombre ("raciones para 5 días"). Ignora pedazos sin letras
 * (como los separadores `---`) y las líneas de oro, que Nivel 20 lee por su cuenta.
 */
object ItemListParser {

    /** Pares (nombre, cantidad) en el orden en que aparecen; los repetidos se juntan sumando y se queda el primer nombre. */
    fun parse(text: String): List<Pair<String, Int>> {
        val merged = LinkedHashMap<String, Pair<String, Int>>()
        for ((name, quantity) in pieces(text)) {
            val key = name.lowercase()
            val previous = merged[key]
            merged[key] = if (previous == null) name to quantity
            else previous.first to (previous.second.toLong() + quantity).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        }
        return merged.values.toList()
    }

    /**
     * Cada objeto por separado, sin juntar los repetidos. Nivel 20 lo usa para conservar los nombres tal
     * como vienen en `equipment`; quien arma el inventario los junta después.
     */
    internal fun pieces(text: String): List<Pair<String, Int>> = split(text).mapNotNull(::piece)

    private val whitespace = Regex("\\s+")
    private val goldLine = Regex("""^(oro|po)\s*:""", RegexOption.IGNORE_CASE)
    private val parentheses = Regex("""^(.*?)\s*\((\d+)\)$""")
    private val prefixWithX = Regex("""^(\d+)\s*(?:[xX](?!\p{L})|×)\s*(.+)$""")
    private val prefixNumber = Regex("""^(\d+)\s+(\D.*)$""")
    private val suffixWithX = Regex("""^(.+?)\s*(?:(?<![\p{L}\d])[xX]|×)\s*(\d+)$""")

    /** Parte por saltos de línea, comas y punto y coma, pero no dentro de paréntesis. */
    private fun split(text: String): List<String> {
        val pieces = mutableListOf<String>()
        val current = StringBuilder()
        var depth = 0
        for (ch in text) {
            when {
                ch == '(' -> { depth++; current.append(ch) }
                ch == ')' -> { if (depth > 0) depth--; current.append(ch) }
                ch == '\n' || (depth == 0 && (ch == ',' || ch == ';')) -> {
                    depth = 0 // un paréntesis sin cerrar no se come los renglones siguientes
                    pieces += current.toString()
                    current.clear()
                }
                else -> current.append(ch)
            }
        }
        pieces += current.toString()
        return pieces
    }

    private fun piece(raw: String): Pair<String, Int>? {
        val text = raw.trim().trimStart { it == '*' || it == '-' || it == '•' }.trim()
        if (text.isEmpty() || goldLine.find(text)?.range?.first == 0) return null

        var name = text
        var quantity = 1
        val parenthesized = parentheses.matchEntire(text)
        if (parenthesized != null) {
            name = parenthesized.groupValues[1]
            quantity = parenthesized.groupValues[2].toIntOrNull() ?: Int.MAX_VALUE
        } else {
            val prefixX = prefixWithX.matchEntire(text)
            val prefixN = if (prefixX == null) prefixNumber.matchEntire(text) else null
            val suffix = if (prefixX == null && prefixN == null) suffixWithX.matchEntire(text) else null
            when {
                prefixX != null -> {
                    quantity = prefixX.groupValues[1].toIntOrNull() ?: Int.MAX_VALUE
                    name = prefixX.groupValues[2]
                }
                prefixN != null -> {
                    quantity = prefixN.groupValues[1].toIntOrNull() ?: Int.MAX_VALUE
                    name = prefixN.groupValues[2]
                }
                suffix != null -> {
                    name = suffix.groupValues[1]
                    quantity = suffix.groupValues[2].toIntOrNull() ?: Int.MAX_VALUE
                }
            }
        }
        name = name.trim().trimStart('*', '-', '•').trim().replace(whitespace, " ")
        if (name.none { it.isLetter() }) return null
        return name to quantity.coerceAtLeast(1)
    }
}
