package app.odin.ui

import androidx.compose.ui.input.key.Key

/** Lo que se puede hacer con el teclado. Las teclas se cambian en Configuración. */
enum class ShortcutAction(val label: String) {
    CLOSE("Cerrar ficha o ventana"),
    SEARCH("Buscar"),
    UNDO("Deshacer"),
    REDO("Rehacer"),
    SAVE("Guardar"),
    ROLL("Tirar dados"),
    TABLE("Vista para la mesa"),
    HELP("Atajos de teclado"),
}

data class KeyCombo(val key: Key, val ctrl: Boolean = false, val shift: Boolean = false)

/** Registro central de atajos: ninguna pantalla escucha teclas por su cuenta. */
object Shortcuts {
    val defaults: Map<ShortcutAction, KeyCombo> = mapOf(
        ShortcutAction.CLOSE to KeyCombo(Key.Escape),
        ShortcutAction.SEARCH to KeyCombo(Key.K, ctrl = true),
        ShortcutAction.UNDO to KeyCombo(Key.Z, ctrl = true),
        ShortcutAction.REDO to KeyCombo(Key.Z, ctrl = true, shift = true),
        ShortcutAction.SAVE to KeyCombo(Key.S, ctrl = true),
        ShortcutAction.ROLL to KeyCombo(Key.D, ctrl = true),
        ShortcutAction.TABLE to KeyCombo(Key.M, ctrl = true),
        ShortcutAction.HELP to KeyCombo(Key.F1),
    )

    /** Los de fábrica con los que cambió el DM encima. */
    fun bindings(custom: Map<String, app.odin.core.StoredKey>): Map<ShortcutAction, KeyCombo> =
        defaults + custom.mapNotNull { (name, k) ->
            ShortcutAction.entries.firstOrNull { it.name == name }?.let { it to KeyCombo(Key(k.code), k.ctrl, k.shift) }
        }

    /** "Ctrl+Mayús+K". */
    fun describe(k: KeyCombo): String = buildList {
        if (k.ctrl) add("Ctrl")
        if (k.shift) add("Mayús")
        add(k.key.toString().removePrefix("Key: ").let { if (it == "Escape") "Esc" else it })
    }.joinToString("+")

    fun find(bindings: Map<ShortcutAction, KeyCombo>, key: Key, ctrl: Boolean, shift: Boolean): ShortcutAction? {
        val pressed = KeyCombo(key, ctrl, shift)
        return bindings.entries.firstOrNull { it.value == pressed }?.key
    }
}
