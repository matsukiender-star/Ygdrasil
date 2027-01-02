package app.odin.core.world

import app.odin.core.Campaign
import kotlinx.serialization.Serializable
import kotlin.math.hypot

@Serializable
enum class PinKind(val label: String) {
    PLACE("Lugar"), ROOM("Sala"), PERSON("Persona"), CREATURE("Criatura"), TRAP("Trampa"), TREASURE("Tesoro"), PORTAL("Otro mapa"), NOTE("Nota")
}

@Serializable
enum class MapLayer(val label: String) { NONE("Sin capa"), NIGHT("Noche"), RAIN("Lluvia"), FOG("Niebla"), SNOW("Nieve") }

/** Un punto del mapa, de 0 a 1 en cada lado, para que no dependa del tamaño de la imagen. */
@Serializable
data class MapPoint(val x: Float, val y: Float)

@Serializable
data class MapPin(
    val id: String,
    val x: Float,
    val y: Float,
    val kind: PinKind = PinKind.PLACE,
    val name: String = "",
    /** Para el DM; no se enseña a los jugadores. */
    val note: String = "",
    val entryId: String? = null,
    /** A qué mapa lleva. */
    val mapId: String? = null,
    val secret: Boolean = true,
    /** Ya pasó: la trampa se disparó, el tesoro se lo llevaron, la sala se limpió. */
    val done: Boolean = false,
)

/** Un mapa: una imagen de la campaña con pines, cuadrícula, ruta del grupo y una capa de ambiente. */
@Serializable
data class WorldMap(
    val id: String,
    val name: String,
    val image: String,
    val pins: List<MapPin> = emptyList(),
    val route: List<MapPoint> = emptyList(),
    val layer: MapLayer = MapLayer.NONE,
    /** Casillas a lo ancho; 0 = sin cuadrícula. */
    val grid: Int = 0,
    /** Cuánto mide de lado a lado, en [unit]; 0 = sin escala. */
    val across: Float = 0f,
    val unit: String = "km",
    /** Si es un piso de otro mapa: cuál es la planta baja y qué piso es (negativo = sótano). */
    val floorOf: String? = null,
    val floor: Int = 0,
    val public: Boolean = false,
)

object Maps {
    /** Los pisos del mismo edificio, de abajo hacia arriba; vacío si no tiene más pisos. */
    fun floors(c: Campaign, m: WorldMap): List<WorldMap> {
        val base = m.floorOf ?: m.id
        return c.maps.filter { it.id == base || it.floorOf == base }.sortedBy { it.floor }.takeIf { it.size > 1 }.orEmpty()
    }

    /** Los mapas con un pin que lleva a [m] o a otro de sus pisos. */
    fun above(c: Campaign, m: WorldMap): List<WorldMap> {
        val here = (floors(c, m).map { it.id } + m.id).toSet()
        return c.maps.filter { x -> x.id !in here && x.pins.any { it.mapId in here } }
    }

    /** Largo de la ruta en la unidad del mapa; null si no tiene escala. [ratio] es alto entre ancho de la imagen. */
    fun distance(m: WorldMap, ratio: Float): Float? =
        if (m.across <= 0) null else m.route.zipWithNext { a, b -> hypot(b.x - a.x, (b.y - a.y) * ratio) }.sum() * m.across

    /** Lo que ven los jugadores: los mapas públicos con sus pines públicos, sin notas ni portales a mapas que no conocen. */
    fun public(maps: List<WorldMap>, visibleEntries: Set<String>): List<WorldMap> {
        val open = maps.filter { it.public }
        val ids = open.mapTo(HashSet()) { it.id }
        return open.map { m ->
            m.copy(
                floorOf = m.floorOf?.takeIf { it in ids },
                pins = m.pins.filter { !it.secret }.map { p -> p.copy(note = "", mapId = p.mapId?.takeIf { it in ids }, entryId = p.entryId?.takeIf { it in visibleEntries }) },
            )
        }
    }

    /** Borra un mapa: sus pisos quedan sueltos y los pines que llevaban a él dejan de hacerlo. */
    fun delete(c: Campaign, id: String): Campaign = c.copy(
        maps = c.maps.filter { it.id != id }.map { m -> m.copy(floorOf = m.floorOf?.takeIf { it != id }, pins = m.pins.map { if (it.mapId == id) it.copy(mapId = null) else it }) },
    )
}
