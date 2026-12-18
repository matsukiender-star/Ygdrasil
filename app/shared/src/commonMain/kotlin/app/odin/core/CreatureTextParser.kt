package app.odin.core

/**
 * Lee el bloque de texto de una criatura que el DM copia y pega (por ejemplo de Nivel 20, que no da `.json` de
 * criaturas). Se guía por las etiquetas fijas en español: Clase de armadura, Puntos de golpe, Velocidad,
 * FUE DES CON INT SAB CAR, Tiradas de salvación, Habilidades, Sentidos, Idiomas, Desafío, Acciones.
 * Lo que no reconoce va a "Rasgos y acciones", así no se pierde nada.
 */
object CreatureTextParser {
    data class Result(val name: String, val type: String, val stats: StatBlock, val missing: List<String>)

    private val labels = listOf(
        "clase de armadura", "ca ", "puntos de golpe", "pg ", "velocidad", "fue", "tiradas de salvación", "salvaciones",
        "habilidades", "sentidos", "idiomas", "desafío", "vd ", "iniciativa", "acciones", "resistencias", "inmunidades",
        "vulnerabilidades", "bonificador por competencia",
    )
    private val abilityKeys = mapOf("fue" to "str", "des" to "dex", "con" to "con", "int" to "int", "sab" to "wis", "car" to "cha")
    private val score = Regex("""(\d{1,2})\s*\(\s*[+\-−–]?\s*\d+\s*\)""")
    private val damage = Regex("""\(\s*(\d+d\d+(?:\s*[+\-−–]\s*\d+)?)\s*\)""")
    private val toHit = Regex("""([+\-−–]\s*\d+)\s*(?:al ataque|para impactar|a impactar)""", RegexOption.IGNORE_CASE)

    fun parse(text: String): Result {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        require(lines.isNotEmpty()) { "El texto está vacío" }
        fun starts(l: String, vararg ls: String) = ls.any { l.lowercase().startsWith(it) }
        fun firstInt(s: String) = Regex("""\d+""").find(s)?.value?.toInt()

        val name = lines.first()
        val type = lines.getOrNull(1)?.takeUnless { l -> labels.any { starts(l, it) } }.orEmpty()
        var ac: Int? = null
        var hp: Int? = null
        var speed = ""
        var cr = ""
        var skills = ""
        val saves = mutableSetOf<String>()
        val extra = mutableListOf<String>()
        val attacks = mutableListOf<Attack>()
        var abilities: Map<String, Int>? = null
        var inActions = false
        val start = if (type.isEmpty()) 1 else 2
        var i = start
        while (i < lines.size) {
            val l = lines[i]
            val low = l.lowercase()
            when {
                starts(l, "clase de armadura", "ca ") -> ac = firstInt(l)
                starts(l, "puntos de golpe", "pg ") -> hp = firstInt(l)
                starts(l, "velocidad") -> speed = l.substringAfter("elocidad").trim().trimStart(':').trim()
                starts(l, "desafío", "vd ") -> cr = l.substringAfter(" ").trim().trimStart(':').trim()
                starts(l, "habilidades") -> skills = l.substringAfter(" ").trim().trimStart(':').trim()
                starts(l, "tiradas de salvación", "salvaciones") ->
                    abilityKeys.forEach { (es, key) -> if (Regex("""\b$es\w*\s*[+\-−]""", RegexOption.IGNORE_CASE).containsMatchIn(l)) saves += key }
                low.startsWith("fue") && "des" in low && "car" in low -> {
                    // Los números pueden venir en la misma línea o en las siguientes.
                    val window = lines.drop(i).take(13).joinToString(" ")
                    val found = score.findAll(window).map { it.groupValues[1].toInt() }.take(6).toList()
                    if (found.size == 6) {
                        abilities = listOf("str", "dex", "con", "int", "wis", "cha").zip(found).toMap()
                        // Salta las líneas que solo traían los números.
                        while (i + 1 < lines.size && score.containsMatchIn(lines[i + 1]) && !lines[i + 1].contains(".")) i++
                    }
                }
                low == "acciones" || low.startsWith("acciones ") -> { inActions = true; extra += l }
                inActions && (toHit.containsMatchIn(l) || damage.containsMatchIn(l)) -> {
                    val n = l.substringBefore(".").trim()
                    val bonus = toHit.find(l)?.groupValues?.get(1)?.replace(" ", "")?.replace("−", "-")?.replace("–", "-").orEmpty()
                    val dmg = damage.findAll(l).joinToString("+") { it.groupValues[1].replace(" ", "").replace("−", "-").replace("–", "-") }
                    attacks += Attack(n, bonus, dmg)
                    extra += l
                }
                else -> extra += l
            }
            i++
        }
        val missing = buildList {
            if (ac == null) add("Clase de armadura")
            if (hp == null) add("Puntos de golpe")
            if (abilities == null) add("Características")
        }
        val (creatureType, size) = SrdCreatures.parseCreatureTypeAndSize(type)
        val parsedCr = SrdCreatures.extractCr(cr)
        val stats = StatBlock(
            armorClass = ac ?: 10,
            hitPoints = hp ?: 1,
            speed = speed.ifBlank { "30 pies" },
            level = if (cr.isBlank()) "" else "VD $cr",
            abilities = abilities ?: StatBlock().abilities,
            savingThrows = saves,
            skills = skills,
            attacks = attacks,
            traits = extra.joinToString("\n"),
            source = "texto",
            cr = parsedCr,
            size = size,
            creatureType = creatureType,
            creatureSource = SrdCreatures.SOURCE_CUSTOM,
        )
        return Result(name, type, stats, missing)
    }
}
