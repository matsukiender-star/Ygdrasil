package app.odin.core.combat

import app.odin.core.Campaign
import app.odin.core.effectiveHp
import app.odin.core.standardConditions
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Una ficha del tablero. Dónde está parada lo guarda el tablero; lo demás sale del combate. */
@Serializable
data class BoardToken(
    val id: String,
    val name: String,
    val pc: Boolean,
    val hp: Int,
    val max: Int,
    /** En pies. */
    val speed: Int,
    /** Casillas por lado. */
    val size: Int,
    val hidden: Boolean,
    val marks: List<String>,
    val portrait: String? = null,
)

/** Lo que el tablero necesita saber de la pelea. */
@Serializable
data class BoardFight(val name: String, val active: String?, val tokens: List<BoardToken>, val conditions: List<String>)

/** Lo que el DM hace en el tablero y le toca cambiar al combate. */
@Serializable
data class BoardAction(val kind: String, val ids: List<String> = emptyList(), val amount: Int = 0, val half: Boolean = false, val text: String = "")

/** Las opciones del tablero como están en la página. La app las dibuja; quien manda es la página. */
@Serializable
data class BoardOptions(
    val tool: String = "mover",
    val view3d: Boolean = false,
    val night: Boolean = false,
    val grid: Boolean = true,
    val sight: Int = 12,
    /** Hay una imagen de mapa; [width], [x] y [y] son sus medidas en casillas. */
    val map: Boolean = false,
    val width: Double = 0.0,
    val x: Double = 0.0,
    val y: Double = 0.0,
    val shape: String = "esfera",
    val style: String = "bloque",
    val boxmode: String = "poner",
    val zonename: String = "",
    val fogmode: String = "revelar",
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        fun parse(text: String): BoardOptions? = runCatching { json.decodeFromString<BoardOptions>(text) }.getOrNull()
    }
}

/** [text] como literal de JavaScript, con sus comillas. */
fun jsText(text: String): String = Json.encodeToString(text)

/** "30 pies, volar 60 pies" o "9 m" → pies de la primera velocidad. 30 si no se entiende. */
fun speedFeet(text: String): Int {
    val m = Regex("""(\d+(?:[.,]\d+)?)\s*(m\b|metros?)?""", RegexOption.IGNORE_CASE).find(text) ?: return 30
    val n = m.groupValues[1].replace(',', '.').toDouble()
    return if (m.groupValues[2].isEmpty()) n.toInt() else kotlin.math.round(n / 1.5).toInt() * 5
}

fun sizeCells(text: String): Int = text.lowercase().let {
    when {
        it.startsWith("grande") -> 2
        it.startsWith("enorme") -> 3
        it.startsWith("gargant") || it.startsWith("colosal") -> 4
        else -> 1
    }
}

/** [cb] como lo dibuja el tablero. La guarida no tiene ficha. */
fun Campaign.boardFight(cb: Combat): BoardFight {
    val players = entries.filter { it.player != null }.mapTo(HashSet()) { it.id }
    val fighters = cb.combatants.filter { !it.lair }
    return BoardFight(
        name = cb.name,
        active = fighters.firstOrNull { it.turnKey == cb.turn }?.id,
        tokens = fighters.mapNotNull { who ->
            val s = statsOf(who) ?: return@mapNotNull null
            BoardToken(
                id = who.id, name = who.name, pc = who.stats == null && who.entryId in players, hp = s.effectiveHp(), max = s.hitPoints,
                speed = speedFeet(s.speed), size = sizeCells(s.size), hidden = who.hidden, marks = s.conditions.sorted(),
                portrait = entries.firstOrNull { it.id == who.entryId }?.portraitPath?.let { "retrato/${who.id}" },
            )
        },
        conditions = standardConditions,
    )
}
