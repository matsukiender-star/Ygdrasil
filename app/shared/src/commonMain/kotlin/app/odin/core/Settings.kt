package app.odin.core

import app.odin.ui.kit.BaseTheme
import kotlinx.serialization.Serializable

/** Tamaño de toda la interfaz (accesibilidad). Odin usa el grande. */
@Serializable
enum class UiScale(val factor: Float, val label: String) {
    NORMAL(1f, "Normal"),
    LARGE(1.25f, "Grande"),
    XLARGE(1.5f, "Muy grande"),
}

@Serializable
enum class BoardLayout(val label: String) {
    SNOW("Copo"),
    CORK("Cartas"),
    MANUAL("Libre"),
}

/** Ajustes de la app (no de una campaña). Se guardan en `ajustes.json`. */
@Serializable
data class AppSettings(
    val base: BaseTheme = BaseTheme.DARK,
    val scale: UiScale = UiScale.NORMAL,
    /** Cómo dejó cada panel de la batalla; el que falte está abierto. */
    val battlePanels: Map<app.odin.ui.combat.BattlePanel, app.odin.ui.combat.PanelMode> = emptyMap(),
    /** Ancho en dp de los paneles de la batalla que se hayan estirado. */
    val battleSizes: Map<app.odin.ui.combat.BattlePanel, Int> = emptyMap(),
    /** Pies, metros o casillas al enseñar distancias. */
    val distance: DistanceUnit = DistanceUnit.FEET,
    /** Color de los dados (ARGB); null = el acento del tema. */
    val diceColor: Long? = null,
    val accent: app.odin.ui.kit.Accent = app.odin.ui.kit.Accent.CORAL,
    val backdrop: app.odin.ui.kit.Backdrop = app.odin.ui.kit.Backdrop.NEUTRAL,
    /** Color propio de cada categoría (ARGB); las que no están usan el de fábrica. */
    val categoryColors: Map<Category, Long> = emptyMap(),
    /** Atajos cambiados por el DM, por nombre de acción; los demás usan los de fábrica. */
    val shortcuts: Map<String, StoredKey> = emptyMap(),
    /** Carpeta elegida para los respaldos (por ejemplo, una de Google Drive); null = la de fábrica. */
    val backupFolder: String? = null,
    /** Acciones rápidas a los lados del d20, en orden de izquierda a derecha. */
    val quickButtons: List<QuickButtonAction> = listOf(
        QuickButtonAction.RELATION,
        QuickButtonAction.EMPTY,
        QuickButtonAction.SESSION,
        QuickButtonAction.EMPTY,
    ),
    /** Vista y opciones de relaciones iniciales del tablero. */
    val boardLayout: BoardLayout = BoardLayout.SNOW,
    val boardShowSecrets: Boolean = true,
    val boardShowMembership: Boolean = true,
    val boardShowAllRelations: Boolean = false,
    /** Revisar si hay versión nueva al abrir (como máximo una vez al día). */
    val updateCheck: Boolean = true,
    /** Canal de pruebas: también ofrecer prereleases. */
    val updatePre: Boolean = false,
    /** Última revisión de actualizaciones, en milisegundos. */
    val updateLastCheck: Long = 0,
    /** Editor de la Libreta: true = nativo en Compose (de fábrica desde la 0.4.0, Matsuki 21-12), false = web (CodeMirror, de respaldo). */
    val useNativeEditor: Boolean = true,
    /** Última versión cuyas novedades ya vio; si cambia, al abrir sale la ventana de novedades. */
    val lastSeenVersion: String = "",
    /** Conexión con IA (MCP): servidor local en 127.0.0.1, apagado de fábrica. */
    val mcp: McpSettings = McpSettings(),
    /** Agente de IA: los servicios y qué puede hacer en cada campaña. Las llaves no van aquí. */
    val agent: app.odin.core.agent.AgentSettings = app.odin.core.agent.AgentSettings(),
    /** Sin giros, pulsos ni cosas que vuelan. */
    val reduceMotion: Boolean = false,
    /** Festejar un 20 natural. */
    val celebrate: Boolean = true,
    val shelfSort: ShelfSort = ShelfSort.RECENT,
    /** Ids de las campañas como las acomodó el DM. */
    val shelfOrder: List<String> = emptyList(),
    /** La llave vieja y lo que abre. */
    val oldKey: Boolean = false,
    val beastsFree: Boolean = false,
    /** Versión de los ajustes. Los archivos viejos no la traen y valen 0: ver [migrated]. */
    val settingsVersion: Int = 0,
) {
    /**
     * Cambios de una sola vez al actualizar. v1 (0.4.0): el editor nativo pasa a ser el de fábrica también para quien ya
     * tenía la app (sus ajustes guardaban el web porque era el de fábrica). Si después elige el web, se respeta.
     */
    fun migrated(): AppSettings = if (settingsVersion >= 1) this else copy(useNativeEditor = true, settingsVersion = 1)
}

/** Ajustes del servidor MCP. El token vive aquí, nunca en la campaña ni en un export. */
@Serializable
data class McpSettings(
    val enabled: Boolean = false,
    /** false = «Solo leer»: las herramientas de escritura no se ofrecen. */
    val canWrite: Boolean = false,
    /** true = la IA ve la campaña como la mesa, sin secretos. */
    val mesaView: Boolean = false,
    val port: Int = 47213,
    val token: String = "",
)

@Serializable
enum class QuickButtonAction(val label: String) {
    EMPTY("Vacío"),
    RELATION("Relación"),
    SESSION("Sesión"),
    ROLL("Tirar dados"),
    CALENDAR("Calendario"),
    TIMELINE("Línea de tiempo"),
    GENERATORS("Generadores"),
    SEARCH("Buscar"),
    NOTES("Notas"),
}

/** Una tecla guardada: el código de la tecla y si va con Ctrl o Mayús. */
@Serializable
data class StoredKey(val code: Long, val ctrl: Boolean = false, val shift: Boolean = false)

/** Colores para elegir: los de las categorías y unos más, todos legibles como aro o franja sobre negro y blanco. */
val pickableColors: List<Long> = listOf(
    0xFF2FA4A8, 0xFFE8B23A, 0xFFB23A48, 0xFF3FA36B, 0xFF4A86C8, 0xFFB0703A, 0xFF8E5BB5, 0xFFC9A227, 0xFFD9822B, 0xFF9C9C8C,
    0xFFE91E63, 0xFF00BCD4, 0xFF8BC34A, 0xFFFF7043,
)
