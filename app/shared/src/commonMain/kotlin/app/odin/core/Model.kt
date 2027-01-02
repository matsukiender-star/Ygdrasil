package app.odin.core

import kotlinx.serialization.Serializable

/** Una campaña completa. Se guarda como carpeta, una ficha por archivo (ver FolderCampaignStore). */
@Serializable
data class Campaign(
    val id: String,
    val name: String,
    val summary: String = "",
    /** Solo para leer campañas v4 y anteriores; el sistema de verdad es [systemId]. */
    val system: GameSystem = GameSystem.DND5E_2014,
    /** Id de la plantilla de reglas (ver `core/system`), p. ej. `"dnd5e-2014"`. */
    val systemId: String = "dnd5e-2014",
    /** El sistema que armó el DM para esta campaña; vale cuando [systemId] es su id. */
    val ownSystem: app.odin.core.system.SystemTemplate? = null,
    val coverColor: Long = 0xFF7A2E2E,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val entries: List<Entry> = emptyList(),
    val relations: List<Relation> = emptyList(),
    val board: List<BoardNode> = emptyList(),
    /** Posiciones independientes para la vista Manual del tablero. */
    val manualBoard: List<BoardNode> = emptyList(),
    val calendar: CalendarDef = CalendarDef.default(),
    val calendarEvents: List<CalendarEvent> = emptyList(),
    val timelines: List<Timeline> = emptyList(),
    val sessions: List<SessionLog> = emptyList(),
    val library: List<LibraryItem> = emptyList(),
    val colorGroups: List<ColorGroup> = emptyList(),
    /** Tema visual de esta campaña (6.13); null = el de los ajustes de la app. */
    val theme: app.odin.ui.kit.CampaignTheme? = null,
    /** El tema que armó el DM; manda sobre [theme]. Con los dos en null, el de la app. */
    val ownTheme: app.odin.ui.kit.OwnTheme? = null,
    /** Bloques de la portada; null = los de fábrica (ver [app.odin.core.world.Cover]). */
    val cover: List<app.odin.core.world.CoverBlock>? = null,
    /** Al abrir la campaña se ve la portada en vez del tablero. */
    val openOnCover: Boolean = false,
    val nextSession: String = "",
    /** Fecha de la próxima sesión, "dd/mm/aaaa" (opcional; ordena la agenda). El texto libre es [nextSession]. */
    val nextSessionDate: String = "",
    /** Monedas de la campaña, en orden. Cada ficha guarda cuánto tiene de cada una en [Inventory.money]. */
    val currencies: List<String> = listOf("Oro", "Plata", "Cobre"),
    /** Carátula del libro en la repisa: ruta relativa dentro de la carpeta (`imagenes/…`, PNG 2:3). */
    val coverPath: String? = null,
    val status: CampaignStatus = CampaignStatus.ACTIVE,
    /** Descripción larga con formato ligero (ver MarkdownLite). La corta, para el listado, es [summary]. */
    val description: String = "",
    /** Solo para el DM; no sale en la vista para la mesa ni en archivos de jugador. */
    val privateNotes: String = "",
    /** Formato de guardado: 1 = un JSON (v0.0.2), 2 = una carpeta por campaña, 3 = relaciones de dos lados, 4 = carátula, estado y descripciones, 5 = sistema por id, 6 = Libreta y menciones con id. */
    val pages: List<app.odin.core.notebook.Page> = emptyList(),
    /** Bloc de notas del DM sin sesión en juego (columna Nota). Al cerrarlo se vuelve una ficha Nota. Solo para el DM. */
    val notePad: List<app.odin.core.notebook.QuickNote> = emptyList(),
    /** Carpetas de la Libreta que se crearon a mano, aunque sigan vacías (como en Obsidian, una carpeta no se pierde). */
    val notebookFolders: List<String> = emptyList(),
    /** Peleas preparadas, en curso, en pausa y terminadas. Solo para el DM. */
    val combats: List<app.odin.core.combat.Combat> = emptyList(),
    /** Con qué reglas se mide la dificultad de los encuentros; null = las de su sistema. */
    val encounterRules: app.odin.core.combat.EncounterRules? = null,
    /** Tablas al azar de la campaña. Solo para el DM. */
    val tables: List<app.odin.core.table.RandomTable> = emptyList(),
    val sounds: List<app.odin.core.sound.Sound> = emptyList(),
    /** La barra del DM: tiradas, tablas, fichas fijadas y sonidos. */
    val buttons: List<DmButton> = emptyList(),
    /** Relojes de progreso. Los jugadores solo ven los públicos, y sin su consecuencia. */
    val clocks: List<app.odin.core.world.Clock> = emptyList(),
    /** Lo que hay que descubrir, con sus pistas. Solo para el DM. */
    val mysteries: List<app.odin.core.world.Mystery> = emptyList(),
    /** El Dado de Caras Infinitas ya despertó en esta campaña. */
    val infiniteDie: Boolean = false,
    /** Mapas con pines sobre una imagen. A los jugadores solo les llega lo público. */
    val maps: List<app.odin.core.world.WorldMap> = emptyList(),
    val version: Int = 6,
)

@Serializable
enum class CampaignStatus(val label: String) {
    ACTIVE("Activa"),
    PAUSED("En pausa"),
    FINISHED("Terminada"),
}

/** Una campaña en la papelera. [trashId] es el nombre de su carpeta dentro de `papelera/`. */
data class TrashedCampaign(val trashId: String, val name: String, val deletedAt: Long)

/** Días que una campaña pasa en la papelera antes de borrarse sola. */
const val TRASH_DAYS = 15

@Serializable
enum class GameSystem(val label: String) {
    DND5E_2014("D&D 5e (2014)"),
    DND5E_2024("D&D 5.5 (2024)"),
    PF2("Pathfinder 2"),
    OTHER("Otro"),
}

/** Categorías fijas al estilo Kanka, más "Temas" (tramas y misterios). */
@Serializable
enum class Category(val singular: String, val plural: String, val color: Long, val isHub: Boolean) {
    PLAYER("PJ", "Personajes", 0xFF2FA4A8, false),
    CHARACTER("NPC", "NPC", 0xFFE8B23A, false),
    FACTION("Facción", "Facciones", 0xFFB23A48, true),
    PLACE("Lugar", "Lugares", 0xFF3FA36B, true),
    THEME("Trama", "Tramas", 0xFF4A86C8, true),
    FAMILY("Familia", "Familias", 0xFFB0703A, true),
    CREATURE("Criatura", "Criaturas", 0xFF8E5BB5, false),
    ITEM("Objeto", "Objetos", 0xFFC9A227, false),
    QUEST("Misión", "Misiones", 0xFFD9822B, false),
    SHOP("Tienda", "Tiendas", 0xFF7E9A3C, true),
    NOTE("Nota", "Notas", 0xFF9C9C8C, false),
    ;

    /** PJ, NPC y criaturas llevan hoja e inventario. */
    val hasInventory: Boolean get() = this == PLAYER || this == CHARACTER || this == CREATURE || this == SHOP
}

/** Una ficha de cualquier categoría. Los campos de NPC van en [npc], los del jugador en [player] y la mini hoja en [stats]. */
@Serializable
data class Entry(
    val id: String,
    val category: Category,
    val name: String,
    val nicknames: String = "",
    val summary: String = "",
    val body: String = "",
    val tags: List<String> = emptyList(),
    val parentId: String? = null,
    val factionId: String? = null,
    val placeId: String? = null,
    val familyId: String? = null,
    val isPrivate: Boolean = false,
    val archived: Boolean = false,
    val portraitPath: String? = null,
    val npc: NpcProfile? = null,
    val stats: StatBlock? = null,
    val player: PlayerProfile? = null,
    val inventory: Inventory = Inventory(),
    val item: ItemProfile? = null,
    /** Ranking de relaciones de esta ficha (ids, en orden). Las que no están van al final. */
    val relationOrder: List<String> = emptyList(),
    val events: List<PersonalEvent> = emptyList(),
    /**
     * Valores de la hoja para sistemas que no son 5e (5e usa [stats] y [player]). Clave = id de la plantilla o la
     * ruta `sheet.<clave>` de su campo `guardar`. ponytail: todo como texto; un contador es `pg` + `pg.max`.
     */
    val sheet: Map<String, String> = emptyMap(),
    val externalUrl: String = "",
    /** De dónde salió, si vino de otra parte: fuente, autor y licencia. Se ve al pie de la ficha. */
    val credit: String = "",
    val importedAt: Long = 0,
    val updatedAt: Long = 0,
)

/**
 * Cambia la categoría y asegura lo que la nueva necesita, sin borrar nada: perfil de NPC para NPC y criaturas,
 * perfil de jugador y hoja para PJ, perfil de objeto para Objeto. Así un PJ que pasa a NPC y vuelve conserva todo.
 */
fun Entry.withCategory(cat: Category): Entry = when (cat) {
    Category.CHARACTER, Category.CREATURE -> copy(category = cat, npc = npc ?: NpcProfile())
    Category.PLAYER -> copy(category = cat, player = player ?: PlayerProfile(), stats = stats ?: StatBlock())
    Category.ITEM -> copy(category = cat, item = item ?: ItemProfile())
    else -> copy(category = cat)
}



/** Un renglón del inventario. Si [itemEntryId] apunta a una ficha de Objeto, se muestra con el nombre de esa ficha. */
@Serializable
data class InventoryItem(
    val id: String,
    val name: String,
    val quantity: Int = 1,
    val note: String = "",
    val itemEntryId: String? = null,
    val equipped: Boolean = false,
    /** Datos del objeto (arma, armadura…) si no está enlazado a una ficha de Objeto. */
    val profile: ItemProfile? = null,
    /** El objeto base del que salió ("Arco largo"), solo para enseñarlo. */
    val baseName: String = "",
)

@Serializable
data class Inventory(
    val items: List<InventoryItem> = emptyList(),
    /** Dinero por nombre de moneda (las de [Campaign.currencies]). */
    val money: Map<String, Int> = emptyMap(),
    /** Registro de gastos e ingresos, en el orden en que pasaron. */
    // ponytail: crece sin límite dentro del archivo de la ficha; recortar o pasar a archivo aparte si una ficha llega a miles
    val ledger: List<MoneyEntry> = emptyList(),
    /** "Otras posesiones": texto libre con formato, como lo anota el jugador. */
    val otherPossessions: String = "",
)

/** Un movimiento de dinero: [delta] negativo es gasto. [session] es la sesión más reciente cuando pasó. */
@Serializable
data class MoneyEntry(val id: String, val currency: String, val delta: Int, val note: String = "", val at: Long, val session: Int? = null)

/** Datos de una ficha de Objeto. Ataque y daño van como texto; se vuelven tiradas en la etapa 5. */
@Serializable
data class ItemProfile(
    val type: ItemType = ItemType.OTHER,
    val rarity: Rarity = Rarity.COMMON,
    val attunement: Boolean = false,
    val properties: String = "",
    val attackBonus: String = "",
    val damage: String = "",
    /** "Armas marciales", "Armadura ligera"… */
    val category: String = "",
    /** "Una mano", "Dos manos", "Armadura"… */
    val slot: String = "",
    val range: String = "",
    val damageType: String = "",
    val versatile: String = "",
    /** "15", "11 + Des"… */
    val armorClass: String = "",
    val price: String = "",
    val weight: String = "",
    val description: String = "",
    val tags: List<String> = emptyList(),
)

@Serializable
enum class ItemType(val label: String) {
    WEAPON("Arma"), ARMOR("Armadura"), POTION("Poción"), SCROLL("Pergamino"), RING("Anillo"), WAND("Varita"),
    STAFF("Bastón"), WONDROUS("Objeto maravilloso"), TOOL("Herramienta"), GEAR("Equipo"), TREASURE("Tesoro"), OTHER("Otro"),
}

/** Rarezas del SRD 5.1. */
@Serializable
enum class Rarity(val label: String) {
    COMMON("Común"), UNCOMMON("Poco común"), RARE("Raro"), VERY_RARE("Muy raro"), LEGENDARY("Legendario"), ARTIFACT("Artefacto"),
}

@Serializable
enum class StoryRole(val label: String) {
    NONE("Sin definir"),
    ALLY("Aliado"),
    ANTAGONIST("Antagonista"),
    MENTOR("Mentor"),
    RIVAL("Rival"),
    HENCHMAN("Secuaz"),
    LOVE("Interés amoroso"),
    NEUTRAL("Neutral"),
    PATRON("Patrón"),
}

@Serializable
enum class LifeState(val label: String) {
    UNKNOWN("Sin especificar"),
    ALIVE("Vivo"),
    DEAD("Muerto"),
    MISSING("Desaparecido"),
    UNDEAD("Ni vivo ni muerto"),
}

@Serializable
enum class Arc(val label: String) {
    NONE("Sin definir"),
    POSITIVE("Crece"),
    NEGATIVE("Se corrompe"),
    FLAT("Plano"),
    FALL("Caída"),
    REDEMPTION("Redención"),
}

/** Campos de texto de la ficha de NPC. La clave es estable y se usa para candados y secretos. */
enum class NpcField(val key: String, val label: String, val hint: String) {
    RACE("race", "Raza", "Humano, elfo, tiefling…"),
    AGE("age", "Edad", "Edad"),
    GENDER("gender", "Género", "Género"),
    OCCUPATION("occupation", "Oficio", "Herrero, sacerdotisa, contrabandista…"),
    APPEARANCE("appearance", "Apariencia", "Rasgos, cicatrices, cómo viste…"),
    PERSONALITY("personality", "Personalidad", "Cómo es y cómo trata a los demás…"),
    SPEECH("speech", "Forma de hablar", "Muletillas, acento, si habla poco…"),
    MOTIVATION("motivation", "Motivación", "¿Qué quiere conseguir?"),
    FEAR("fear", "Su mayor miedo", "Lo que no soportaría que pasara…"),
    SECRET("secret", "Secreto que oculta", "Lo que nadie sabe…"),
    FUTURE("future", "Relevancia a futuro", "Para qué servirá en la historia…"),
    LOYALTY("loyalty", "Bando o lealtad", "Casa, gremio, a quién le debe todo…"),
    DEATH("death", "Causa de muerte", "Cómo y cuándo murió…"),
}

/** Qué tanto pesa un NPC en la historia. */
@Serializable
enum class Importance(val label: String) {
    NONE("Sin definir"),
    MAIN("Principal"),
    SECONDARY("Secundario"),
    BACKGROUND("De fondo"),
}

@Serializable
data class NpcProfile(
    val fields: Map<String, String> = emptyMap(),
    val role: StoryRole = StoryRole.NONE,
    val importance: Importance = Importance.NONE,
    val life: LifeState = LifeState.UNKNOWN,
    val arc: Arc = Arc.NONE,
    /** Claves de [NpcField] que solo ve el DM. El secreto empieza privado. */
    val privateFields: Set<String> = setOf(NpcField.SECRET.key),
    /** Claves que el generador no debe tocar (la chincheta). */
    val pinnedFields: Set<String> = emptySet(),
    /** Semilla por campo: la misma semilla da el mismo valor. */
    val seeds: Map<String, Int> = emptyMap(),
) {
    fun get(field: NpcField): String = fields[field.key].orEmpty()
}

@Serializable
data class Attack(val name: String, val bonus: String = "", val damage: String = "")

/** Mini hoja de personaje (5e primero). */
@Serializable
data class StatBlock(
    val armorClass: Int = 10,
    val hitPoints: Int = 1,
    /** PG actuales; null significa igual al máximo [hitPoints] (fichas viejas). */
    val currentHp: Int? = null,
    val tempHp: Int = 0,
    val conditions: Set<String> = emptySet(),
    val hpNotes: String = "",
    val speed: String = "30 pies",
    val level: String = "",
    val abilities: Map<String, Int> = Ability.entries.associate { it.key to 10 },
    val savingThrows: Set<String> = emptySet(),
    val skills: String = "",
    val attacks: List<Attack> = emptyList(),
    val traits: String = "",
    val source: String = "manual",
    /** Valor de desafío (ej. `"1/4"`, `"3"`). */
    val cr: String = "",
    /** Tamaño de la criatura (ej. `"Pequeño"`, `"Mediano"`, `"Grande"`). */
    val size: String = "",
    /** Tipo de criatura (ej. `"Humanoide"`, `"Bestia"`, `"No muerto"`). */
    val creatureType: String = "",
    /** Origen en el bestiario: `"SRD"` o `"Propia"`. */
    val creatureSource: String = "Propia",
)

enum class Ability(val key: String, val short: String, val label: String) {
    STR("str", "FUE", "Fuerza"),
    DEX("dex", "DES", "Destreza"),
    CON("con", "CON", "Constitución"),
    INT("int", "INT", "Inteligencia"),
    WIS("wis", "SAB", "Sabiduría"),
    CHA("cha", "CAR", "Carisma"),
}

fun abilityModifier(score: Int): Int = (score - 10).floorDiv(2)

fun formatModifier(mod: Int): String = if (mod >= 0) "+$mod" else "$mod"

@Serializable
data class PersonalEvent(val title: String, val when_: String = "", val detail: String = "")

@Serializable
data class BoardNode(val entryId: String, val x: Float, val y: Float, val pinned: Boolean = false)

@Serializable
data class ColorGroup(val name: String, val color: Long, val factionId: String? = null, val tag: String? = null)

@Serializable
data class Month(val name: String, val days: Int)

@Serializable
data class CalendarDef(
    val name: String,
    val months: List<Month>,
    val weekdays: List<String>,
    val moons: List<String> = emptyList(),
    val seasons: List<String> = emptyList(),
    val suffix: String = "",
    val currentYear: Int = 1,
    val currentMonth: Int = 0,
    val currentDay: Int = 1,
    val climate: app.odin.core.world.Climate = app.odin.core.world.Climate.TEMPERATE,
) {
    companion object {
        fun default() = CalendarDef(
            name = "Calendario del reino",
            months = listOf(
                "Escarcha", "Deshielo", "Brotes", "Lluvias", "Floración", "Solsticio",
                "Cosecha", "Vendimia", "Brumas", "Hojarasca", "Penumbra", "Larga Noche",
            ).map { Month(it, 30) },
            weekdays = listOf("Lunadía", "Ferrodía", "Aguadía", "Vientodía", "Fuegodía", "Tierradía", "Soldía"),
            moons = listOf("Selûn"),
            seasons = listOf("Invierno", "Primavera", "Verano", "Otoño"),
            suffix = "DA",
            currentYear = 1492,
        )
    }
}

@Serializable
data class CalendarEvent(
    val id: String,
    val title: String,
    val year: Int,
    val month: Int,
    val day: Int,
    val entryIds: List<String> = emptyList(),
    val detail: String = "",
    val secret: Boolean = false,
)

@Serializable
data class Timeline(
    val id: String,
    val name: String,
    val eras: List<Era> = emptyList(),
    /** Si es una rama: de qué línea sale y en qué hecho. */
    val branchOf: String? = null,
    val branchAt: String? = null,
    val secret: Boolean = false,
)

@Serializable
data class Era(val id: String, val name: String, val items: List<TimelineItem> = emptyList())

@Serializable
data class TimelineItem(val id: String, val title: String, val date: String = "", val entryId: String? = null, val detail: String = "")

@Serializable
data class SessionLog(
    val id: String,
    val number: Int,
    val realDate: String = "",
    val worldDate: String = "",
    val summary: String = "",
    val openThreads: String = "",
    val closedThreads: String = "",
    val entryIds: List<String> = emptyList(),
    val pageIds: List<String> = emptyList(),
    val attachments: List<app.odin.core.notebook.Attachment> = emptyList(),
    val blockState: Map<String, app.odin.core.notebook.BlockMark> = emptyMap(),
    val quickNotes: List<app.odin.core.notebook.QuickNote> = emptyList(),
    val carriedFrom: List<String> = emptyList(),
    val status: app.odin.core.notebook.SessionStatus = app.odin.core.notebook.SessionStatus.PREPARING,
)

@Serializable
enum class LibraryKind(val label: String) { PDF("PDF"), BOOK("Libro"), LINK("Enlace"), FILE("Archivo") }

@Serializable
data class LibraryItem(
    val id: String,
    val kind: LibraryKind,
    val title: String,
    val location: String,
    val tags: List<String> = emptyList(),
    val entryIds: List<String> = emptyList(),
    val note: String = "",
)
