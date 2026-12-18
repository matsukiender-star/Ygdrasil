package app.odin.core

// Fuera del objeto: `SrdCreatures.all` se arma al cargarlo y ya usa estos patrones; dentro aún serían null.
private val sizePatterns: List<Pair<Regex, String>> = listOf(
    Regex("""\bdiminut[oa]\b""", RegexOption.IGNORE_CASE) to "Diminuto",
    Regex("""\bpequeñ[oa]\b""", RegexOption.IGNORE_CASE) to "Pequeño",
    Regex("""\bmedian[oa]\b""", RegexOption.IGNORE_CASE) to "Mediano",
    Regex("""\bgrande\b""", RegexOption.IGNORE_CASE) to "Grande",
    Regex("""\benorme\b""", RegexOption.IGNORE_CASE) to "Enorme",
    Regex("""\b(?:gargantuesc[oa]|gigantesc[oa]|colosal)\b""", RegexOption.IGNORE_CASE) to "Gargantuesco",
)

private val crPattern = Regex("""\b(\d+/\d+|\d+)\b""")

/**
 * Criaturas del SRD 5.1 (Wizards of the Coast, CC-BY-4.0; ver THIRD_PARTY.md), traducidas y resumidas por nosotros.
 * Los ataques llevan la fórmula de daño tal cual para tirarla con un clic.
 */
object SrdCreatures {
    data class Creature(
        val name: String,
        val type: String,
        val cr: String,
        val stats: StatBlock,
    ) {
        fun toEntry(now: Long): Entry = Entry(
            id = newId("e"),
            category = Category.CREATURE,
            name = name,
            summary = type,
            stats = stats,
            npc = NpcProfile(),
            updatedAt = now,
        )
    }

    private val xp = mapOf("0" to 10, "1/8" to 25, "1/4" to 50, "1/2" to 100, "1" to 200, "2" to 450, "3" to 700, "4" to 1100, "5" to 1800, "6" to 2300, "10" to 5900)

    private fun c(
        name: String, type: String, ac: Int, hp: Int, speed: String, ab: String, cr: String,
        skills: String = "", saves: String = "", traits: String = "", vararg attacks: String,
    ): Creature {
        val (str, dex, con, int, wis, cha) = ab.split(" ").map { it.toInt() }
        val keys = listOf("str", "dex", "con", "int", "wis", "cha")
        val (creatureType, size) = parseCreatureTypeAndSize(type)
        return Creature(
            name, type, cr,
            StatBlock(
                armorClass = ac,
                hitPoints = hp,
                speed = speed,
                level = "VD $cr (${xp[cr] ?: 0} PX)",
                abilities = keys.zip(listOf(str, dex, con, int, wis, cha)).toMap(),
                savingThrows = saves.split(" ").filter { it.isNotBlank() }.toSet(),
                skills = skills,
                attacks = attacks.map { a -> a.split("|").let { Attack(it[0], it.getOrElse(1) { "" }, it.getOrElse(2) { "" }) } },
                traits = traits,
                source = "srd",
                cr = cr,
                size = size,
                creatureType = creatureType,
                creatureSource = SOURCE_SRD,
            ),
        )
    }

    private operator fun <T> List<T>.component6() = this[5]

    val all: List<Creature> = listOf(
        c("Arpía", "Monstruosidad mediana, caótica malvada", 11, 38, "20 pies, volar 40 pies", "12 13 12 7 10 13", "1",
            traits = "Ataque múltiple: garras y garrote.\nCanto seductor: quien lo oiga a 300 pies hace salvación de SAB CD 11 o queda hechizado.",
            attacks = arrayOf("Garras|+3|2d4+1", "Garrote|+3|1d4+1")),
        c("Araña gigante", "Bestia grande", 14, 26, "30 pies, trepar 30 pies", "14 16 12 2 11 4", "1", "Sigilo +7",
            traits = "Trepar como araña, sentir por la telaraña, caminar por la telaraña. Visión ciega 10 pies, visión en la oscuridad 60 pies.\nTelaraña (recarga 5-6): +5, alcance 30/60 pies, queda apresado (CD 12 para romperla).",
            attacks = arrayOf("Mordisco (perforante + veneno, CON CD 11 mitad)|+5|1d8+3+2d8")),
        c("Bandido", "Humanoide mediano, cualquier alineamiento no legal", 12, 11, "30 pies", "11 12 12 10 10 10", "1/8",
            attacks = arrayOf("Cimitarra|+3|1d6+1", "Ballesta ligera|+3|1d8+1")),
        c("Basilisco", "Monstruosidad mediana", 15, 52, "20 pies", "16 8 15 2 8 7", "3",
            traits = "Mirada petrificante: quien empiece su turno a 30 pies y lo vea hace salvación de CON CD 12; si falla, empieza a volverse piedra.\nVisión en la oscuridad 60 pies.",
            attacks = arrayOf("Mordisco (perforante + veneno)|+5|2d6+3+2d6")),
        c("Caballero", "Humanoide mediano, cualquier alineamiento", 18, 52, "30 pies", "16 11 14 11 11 15", "3", saves = "con wis",
            traits = "Valiente: ventaja en salvaciones contra miedo.\nAtaque múltiple: dos ataques cuerpo a cuerpo.\nLiderazgo (1 vez por descanso), Parada (reacción, +2 a la CA).",
            attacks = arrayOf("Espadón|+5|2d6+3", "Ballesta pesada|+2|1d10")),
        c("Capitán bandido", "Humanoide mediano, cualquier alineamiento no legal", 15, 65, "30 pies", "15 16 14 14 11 14", "2", "Atletismo +4, Engaño +4", "str dex wis",
            traits = "Ataque múltiple: dos con cimitarra y uno con daga.\nParada (reacción): +2 a la CA contra un ataque.",
            attacks = arrayOf("Cimitarra|+5|1d6+3", "Daga|+5|1d4+3")),
        c("Dragón rojo joven", "Dragón grande, caótico malvado", 18, 178, "40 pies, trepar 40 pies, volar 80 pies", "23 10 21 14 11 19", "10", "Percepción +8, Sigilo +4", "dex con wis cha",
            traits = "Inmune al fuego. Visión ciega 30 pies, visión en la oscuridad 120 pies.\nAtaque múltiple: mordisco y dos garras.\nAliento de fuego (recarga 5-6): cono de 30 pies, DES CD 17, 16d6 de fuego (mitad si pasa).",
            attacks = arrayOf("Mordisco (perforante + fuego)|+10|2d10+6+1d6", "Garra|+10|2d6+6", "Aliento de fuego|CD 17|16d6")),
        c("Esqueleto", "No muerto mediano, legal malvado", 13, 13, "30 pies", "10 14 15 6 8 5", "1/4",
            traits = "Vulnerable al contundente. Inmune al veneno y al cansancio. Visión en la oscuridad 60 pies.",
            attacks = arrayOf("Espada corta|+4|1d6+2", "Arco corto|+4|1d6+2")),
        c("Gigante de las colinas", "Gigante enorme, caótico malvado", 13, 105, "40 pies", "21 8 19 5 9 6", "5", "Percepción +2",
            traits = "Ataque múltiple: dos con el gran garrote.",
            attacks = arrayOf("Gran garrote|+8|3d8+5", "Roca (alcance 60/240)|+8|3d10+5")),
        c("Gnoll", "Humanoide mediano, caótico malvado", 15, 22, "30 pies", "14 12 11 6 10 7", "1/2",
            traits = "Desenfreno: si deja a una criatura a 0 PG, puede moverse y morder como acción adicional. Visión en la oscuridad 60 pies.",
            attacks = arrayOf("Mordisco|+4|1d4+2", "Lanza|+4|1d6+2", "Arco largo|+3|1d8+1")),
        c("Goblin", "Humanoide pequeño (goblinoide), neutral malvado", 15, 7, "30 pies", "8 14 10 10 8 8", "1/4", "Sigilo +6",
            traits = "Escape ágil: se retira o se esconde como acción adicional. Visión en la oscuridad 60 pies.",
            attacks = arrayOf("Cimitarra|+4|1d6+2", "Arco corto|+4|1d6+2")),
        c("Guardia", "Humanoide mediano, cualquier alineamiento", 16, 11, "30 pies", "13 12 12 10 11 10", "1/8", "Percepción +2",
            attacks = arrayOf("Lanza|+3|1d6+1")),
        c("Hobgoblin", "Humanoide mediano (goblinoide), legal malvado", 18, 11, "30 pies", "13 12 12 10 10 9", "1/2",
            traits = "Ventaja marcial: una vez por turno, +2d6 de daño si un aliado está a 5 pies del objetivo. Visión en la oscuridad 60 pies.",
            attacks = arrayOf("Espada larga|+3|1d8+1", "Arco largo|+3|1d8+1")),
        c("Kobold", "Humanoide pequeño, legal malvado", 12, 5, "30 pies", "7 15 9 8 7 8", "1/8",
            traits = "Sensible a la luz del sol. Tácticas de manada. Visión en la oscuridad 60 pies.",
            attacks = arrayOf("Daga|+4|1d4+2", "Honda|+4|1d4+2")),
        c("Lobo", "Bestia mediana", 13, 11, "40 pies", "12 15 12 3 12 6", "1/4", "Percepción +3, Sigilo +4",
            traits = "Oído y olfato agudos. Tácticas de manada.\nMordisco: el objetivo hace salvación de FUE CD 11 o cae derribado.",
            attacks = arrayOf("Mordisco|+4|2d4+2")),
        c("Lobo terrible", "Bestia grande", 14, 37, "50 pies", "17 15 15 3 12 7", "1", "Percepción +3, Sigilo +4",
            traits = "Oído y olfato agudos. Tácticas de manada.\nMordisco: salvación de FUE CD 13 o cae derribado.",
            attacks = arrayOf("Mordisco|+5|2d6+3")),
        c("Mago", "Humanoide mediano, cualquier alineamiento", 12, 40, "30 pies", "9 14 11 17 12 11", "6", "Arcanos +6, Historia +6", "int wis",
            traits = "Lanzador de conjuros de nivel 9 (INT, CD 14, +6). Entre ellos: proyectil mágico, armadura de mago (CA 15), contraconjuro, bola de fuego, invisibilidad mayor, cono de frío.",
            attacks = arrayOf("Daga|+5|1d4+2", "Bola de fuego|CD 14|8d6")),
        c("Matón", "Humanoide mediano, cualquier alineamiento no bueno", 11, 32, "30 pies", "15 11 14 10 10 11", "1/2", "Intimidación +2",
            traits = "Tácticas de manada.\nAtaque múltiple: dos con la maza.",
            attacks = arrayOf("Maza|+4|1d6+2", "Ballesta pesada|+2|1d10")),
        c("Minotauro", "Monstruosidad grande, caótico malvado", 14, 76, "40 pies", "18 11 16 6 16 9", "3", "Percepción +7",
            traits = "Carga: si se mueve 10 pies en línea recta y cornea, +2d8 de daño y FUE CD 14 o cae derribado.\nRecuerdo laberíntico, temerario. Visión en la oscuridad 60 pies.",
            attacks = arrayOf("Gran hacha|+6|2d12+4", "Cornada|+6|2d8+4")),
        c("Necrófago", "No muerto mediano, caótico malvado", 12, 22, "30 pies", "13 15 10 7 10 6", "1",
            traits = "Inmune al veneno, al hechizado y al cansancio. Visión en la oscuridad 60 pies.\nGarras: salvación de CON CD 10 o queda paralizado 1 minuto (los elfos no).",
            attacks = arrayOf("Mordisco|+2|2d6+2", "Garras|+4|2d4+2")),
        c("Ogro", "Gigante grande, caótico malvado", 11, 59, "40 pies", "19 8 16 5 7 7", "2",
            traits = "Visión en la oscuridad 60 pies.",
            attacks = arrayOf("Gran garrote|+6|2d8+4", "Jabalina|+6|2d6+4")),
        c("Orco", "Humanoide mediano (orco), caótico malvado", 13, 15, "30 pies", "16 12 16 7 11 10", "1/2", "Intimidación +2",
            traits = "Agresivo: como acción adicional se mueve hacia un enemigo que vea. Visión en la oscuridad 60 pies.",
            attacks = arrayOf("Gran hacha|+5|1d12+3", "Jabalina|+5|1d6+3")),
        c("Osgo", "Humanoide mediano (goblinoide), caótico malvado", 16, 27, "30 pies", "15 14 13 8 11 9", "1", "Sigilo +6, Supervivencia +2",
            traits = "Bruto: un dado de daño extra en armas cuerpo a cuerpo (ya sumado).\nAtaque sorpresa: +2d6 si sorprende al objetivo. Visión en la oscuridad 60 pies.",
            attacks = arrayOf("Lucero del alba|+4|2d8+2", "Jabalina|+4|2d6+2")),
        c("Oso negro", "Bestia mediana", 11, 19, "40 pies, trepar 30 pies", "15 10 14 2 12 7", "1/2", "Percepción +3",
            traits = "Olfato agudo.\nAtaque múltiple: mordisco y garras.",
            attacks = arrayOf("Mordisco|+3|1d6+2", "Garras|+3|2d4+2")),
        c("Oso pardo", "Bestia grande", 11, 34, "40 pies, trepar 30 pies", "19 10 16 2 13 7", "1", "Percepción +3",
            traits = "Olfato agudo.\nAtaque múltiple: mordisco y garras.",
            attacks = arrayOf("Mordisco|+6|1d8+4", "Garras|+6|2d6+4")),
        c("Osolechuza", "Monstruosidad grande", 13, 59, "40 pies", "20 12 17 3 12 7", "3", "Percepción +3",
            traits = "Vista y olfato agudos. Visión en la oscuridad 60 pies.\nAtaque múltiple: pico y garras.",
            attacks = arrayOf("Pico|+7|1d10+5", "Garras|+7|2d8+5")),
        c("Rata gigante", "Bestia pequeña", 12, 7, "30 pies", "7 15 11 2 10 4", "1/8",
            traits = "Olfato agudo. Tácticas de manada. Visión en la oscuridad 60 pies.",
            attacks = arrayOf("Mordisco|+4|1d4+2")),
        c("Sacerdote", "Humanoide mediano, cualquier alineamiento", 13, 27, "25 pies", "10 10 12 13 16 13", "2", "Medicina +7, Persuasión +3, Religión +4",
            traits = "Eminencia divina: +3d6 de daño radiante una vez por turno gastando un espacio de conjuro.\nLanzador de conjuros de nivel 5 (SAB, CD 13): curar heridas, guía, arma espiritual, guardianes espirituales.",
            attacks = arrayOf("Maza|+2|1d6")),
        c("Sectario", "Humanoide mediano, cualquier alineamiento no bueno", 12, 9, "30 pies", "11 12 10 10 11 10", "1/8", "Engaño +2, Religión +2",
            traits = "Devoción oscura: ventaja en salvaciones contra hechizado y asustado.",
            attacks = arrayOf("Cimitarra|+3|1d6+1")),
        c("Trol", "Gigante grande, caótico malvado", 15, 84, "30 pies", "18 13 20 7 9 7", "5", "Percepción +2",
            traits = "Olfato agudo. Regeneración: recupera 10 PG al empezar su turno salvo que haya recibido ácido o fuego.\nAtaque múltiple: mordisco y dos garras. Visión en la oscuridad 60 pies.",
            attacks = arrayOf("Mordisco|+7|1d6+4", "Garra|+7|2d6+4")),
        c("Tumulario", "No muerto mediano, neutral malvado", 14, 45, "30 pies", "15 14 16 10 13 15", "3", "Percepción +3, Sigilo +4",
            traits = "Resiste el daño necrótico y el de armas no mágicas que no sean de plata. Sensible a la luz del sol. Visión en la oscuridad 60 pies.\nAtaque múltiple: dos con espada larga, o dos con arco; puede cambiar uno por Drenar vida.",
            attacks = arrayOf("Drenar vida (necrótico)|+4|1d6+2", "Espada larga|+4|1d8+2", "Arco largo|+4|1d8+2")),
        c("Veterano", "Humanoide mediano, cualquier alineamiento", 17, 58, "30 pies", "16 13 14 10 11 10", "3", "Atletismo +5, Percepción +2",
            traits = "Ataque múltiple: dos con espada larga; si tiene la espada corta en mano, puede hacer otro con ella.",
            attacks = arrayOf("Espada larga|+5|1d8+3", "Espada corta|+5|1d6+3", "Ballesta pesada|+3|1d10+1")),
        c("Zombi", "No muerto mediano, neutral malvado", 8, 22, "20 pies", "13 6 16 3 6 5", "1/4", saves = "wis",
            traits = "Fortaleza de no muerto: si queda a 0 PG, salvación de CON (CD 5 + el daño) para quedar con 1 PG, salvo daño radiante o crítico.\nInmune al veneno. Visión en la oscuridad 60 pies.",
            attacks = arrayOf("Golpe|+3|1d6+1")),
    )

    /**
     * "Generar al azar" en una ficha de Criatura: pone otra criatura del bestiario (hoja, tipo y, si no tiene nombre
     * propio, su nombre). Solo si la hoja está vacía o sigue tal cual salió de aquí; si el DM ya la editó, null.
     */
    fun reroll(e: Entry, random: kotlin.random.Random = kotlin.random.Random): Entry? {
        if (e.stats != null && e.stats != StatBlock() && all.none { it.stats == e.stats }) return null
        val cr = all.filter { it.stats != e.stats }.random(random)
        val generic = e.name.isBlank() || e.name.endsWith(" sin nombre") || all.any { it.name == e.name }
        val genericSummary = e.summary.isBlank() || all.any { it.type == e.summary }
        return e.copy(
            name = if (generic) cr.name else e.name,
            summary = if (genericSummary) cr.type else e.summary,
            stats = cr.stats,
        )
    }

    fun search(query: String): List<Creature> {
        val q = query.trim().lowercase()
        return if (q.isEmpty()) all else all.filter { q in it.name.lowercase() || q in it.type.lowercase() }
    }

    const val SOURCE_SRD = "SRD"
    const val SOURCE_CUSTOM = "Propia"


    /** Extrae `(tipo, tamaño)` de una línea descriptiva en español, ej. `"Humanoide pequeño (goblinoide), neutral"`. */
    fun parseCreatureTypeAndSize(line: String): Pair<String, String> {
        val head = line.substringBefore(",").substringBefore("(").trim()
        if (head.isEmpty()) return "" to ""
        for ((regex, canonical) in sizePatterns) {
            val match = regex.find(head)
            if (match != null) {
                val rawType = head.substring(0, match.range.first).trim().trimEnd(',', ';', '-')
                val type = rawType.replaceFirstChar { it.uppercase() }
                return type to canonical
            }
        }
        return head.replaceFirstChar { it.uppercase() } to ""
    }

    /** Extrae solo el valor numérico o fracción del VD (ej. `"1/4 (50 PX)"` -> `"1/4"`). */
    fun extractCr(raw: String): String = crPattern.find(raw.trim())?.groupValues?.get(1).orEmpty()

    /** Convierte un VD en número para ordenar; sin VD queda al final. */
    fun crToNumeric(cr: String): Double {
        val clean = extractCr(cr)
        if (clean.isEmpty()) return Double.MAX_VALUE
        if ("/" in clean) {
            val parts = clean.split("/")
            val num = parts.getOrNull(0)?.toDoubleOrNull() ?: return Double.MAX_VALUE
            val den = parts.getOrNull(1)?.toDoubleOrNull()?.takeIf { it != 0.0 } ?: return Double.MAX_VALUE
            return num / den
        }
        return clean.toDoubleOrNull() ?: Double.MAX_VALUE
    }

    fun effectiveCr(e: Entry): String =
        e.stats?.cr?.takeIf { it.isNotBlank() } ?: extractCr(e.stats?.level.orEmpty())

    fun effectiveSize(e: Entry): String =
        e.stats?.size?.takeIf { it.isNotBlank() } ?: parseCreatureTypeAndSize(e.summary).second

    fun effectiveType(e: Entry): String =
        e.stats?.creatureType?.takeIf { it.isNotBlank() } ?: parseCreatureTypeAndSize(e.summary).first

    fun effectiveSource(e: Entry): String {
        val st = e.stats ?: return SOURCE_CUSTOM
        if (st.creatureSource.equals(SOURCE_SRD, ignoreCase = true)) return SOURCE_SRD
        if (st.source.equals("srd", ignoreCase = true)) return SOURCE_SRD
        return st.creatureSource.ifBlank { SOURCE_CUSTOM }
    }

    /** Crea una copia editable de la criatura marcada como `"Propia"` con nombre `"<nombre> (variante)"`. */
    fun duplicateAsVariant(entry: Entry, now: Long): Entry {
        val baseStats = entry.stats ?: StatBlock()
        return entry.copy(
            id = newId("e"),
            name = "${entry.name} (variante)",
            archived = false,
            updatedAt = now,
            stats = baseStats.copy(
                source = "manual",
                cr = effectiveCr(entry),
                size = effectiveSize(entry),
                creatureType = effectiveType(entry),
                creatureSource = SOURCE_CUSTOM,
            ),
        )
    }
}

enum class BestiarySort(val label: String) {
    NAME("Nombre"),
    CR_ASC("VD (menor a mayor)"),
    CR_DESC("VD (mayor a menor)"),
    UPDATED("Modificación"),
}

/** Filtra y ordena criaturas para la pantalla del Bestiario. */
fun filterAndSortBestiary(
    entries: List<Entry>,
    query: String = "",
    cr: String? = null,
    type: String? = null,
    source: String? = null,
    sort: BestiarySort = BestiarySort.NAME,
): List<Entry> {
    val q = query.trim()
    val filtered = entries.filter { e ->
        val eCr = SrdCreatures.effectiveCr(e)
        val eType = SrdCreatures.effectiveType(e)
        val eSize = SrdCreatures.effectiveSize(e)
        val eSource = SrdCreatures.effectiveSource(e)
        val matchesQuery = q.isEmpty() ||
            e.name.contains(q, true) ||
            e.summary.contains(q, true) ||
            eType.contains(q, true) ||
            eSize.contains(q, true) ||
            e.tags.any { it.contains(q, true) }
        matchesQuery &&
            (cr == null || eCr == cr) &&
            (type == null || eType.equals(type, ignoreCase = true)) &&
            (source == null || eSource.equals(source, ignoreCase = true))
    }
    return when (sort) {
        BestiarySort.NAME -> filtered.sortedBy { it.name.lowercase() }
        BestiarySort.CR_ASC -> filtered.sortedWith(
            compareBy<Entry> { SrdCreatures.crToNumeric(SrdCreatures.effectiveCr(it)) }
                .thenBy { it.name.lowercase() },
        )
        BestiarySort.CR_DESC -> filtered.sortedWith(
            compareBy<Entry> { SrdCreatures.effectiveCr(it).isBlank() }
                .thenByDescending {
                    val v = SrdCreatures.crToNumeric(SrdCreatures.effectiveCr(it))
                    if (v == Double.MAX_VALUE) -1.0 else v
                }
                .thenBy { it.name.lowercase() },
        )
        BestiarySort.UPDATED -> filtered.sortedByDescending { it.updatedAt }
    }
}
