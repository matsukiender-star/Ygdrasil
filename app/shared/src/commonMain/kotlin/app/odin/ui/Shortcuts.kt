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
    PREV_BLOCK("Subir el bloque (Libreta y Mesa)"),
    NEXT_BLOCK("Bajar el bloque (Libreta y Mesa)"),
    QUICK_NOTE("Nota rápida"),
    TOGGLE_MESA("Modo Mesa (dirigir)"),
    RUN_BLOCK("Hacer el bloque actual (Mesa)"),
}

data class KeyCombo(val key: Key, val ctrl: Boolean = false, val shift: Boolean = false, val alt: Boolean = false)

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
        ShortcutAction.PREV_BLOCK to KeyCombo(Key.DirectionUp, alt = true),
        ShortcutAction.NEXT_BLOCK to KeyCombo(Key.DirectionDown, alt = true),
        ShortcutAction.QUICK_NOTE to KeyCombo(Key.N, ctrl = true, shift = true),
        ShortcutAction.TOGGLE_MESA to KeyCombo(Key.E, ctrl = true),
        ShortcutAction.RUN_BLOCK to KeyCombo(Key.Enter, ctrl = true),
    )

    /** Los de fábrica con los que cambió el DM encima. */
    fun bindings(custom: Map<String, app.odin.core.StoredKey>): Map<ShortcutAction, KeyCombo> =
        defaults + custom.mapNotNull { (name, k) ->
            ShortcutAction.entries.firstOrNull { it.name == name }?.let { it to KeyCombo(Key(k.code), k.ctrl, k.shift) }
        }

    /** "Ctrl+Mayús+K". */
    fun describe(k: KeyCombo): String = buildList {
        if (k.ctrl) add("Ctrl")
        if (k.alt) add("Alt")
        if (k.shift) add("Mayús")
        add(k.key.toString().removePrefix("Key: ").let { when (it) { "Escape" -> "Esc"; "DirectionUp" -> "↑"; "DirectionDown" -> "↓"; "Enter" -> "Enter"; else -> it } })
    }.joinToString("+")

    fun find(bindings: Map<ShortcutAction, KeyCombo>, key: Key, ctrl: Boolean, shift: Boolean, alt: Boolean = false): ShortcutAction? {
        val pressed = KeyCombo(key, ctrl, shift, alt)
        return bindings.entries.firstOrNull { it.value == pressed }?.key
    }
}
