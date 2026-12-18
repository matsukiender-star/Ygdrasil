package app.odin.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import app.odin.core.system.BuiltInSystems
import app.odin.core.system.SystemTemplate

/** Plantilla que aporta los nombres de reglas a las pantallas del árbol de composición. */
internal val LocalSystem = staticCompositionLocalOf<SystemTemplate> { BuiltInSystems.dnd5e2014 }

/** Nombre largo de una regla del sistema activo. */
@Composable
fun term(key: String): String {
    val system = LocalSystem.current
    return system.vocabulario[key]?.nombre
        ?: system.atributos.firstOrNull { it.id == key }?.nombre
        ?: (system.habilidades + system.salvaciones).firstOrNull { it.id == key }?.nombre
        ?: system.derivados.firstOrNull { it.id == key }?.nombre
        ?: system.recursos.firstOrNull { it.id == key }?.nombre
        ?: key
}

/** Nombre corto de una regla del sistema activo. */
@Composable
fun termShort(key: String): String {
    val system = LocalSystem.current
    return system.vocabulario[key]?.corto
        ?: system.atributos.firstOrNull { it.id == key }?.corto
        ?: term(key)
}
