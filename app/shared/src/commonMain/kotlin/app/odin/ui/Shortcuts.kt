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
    PREV_BLOCK("Bloque anterior o, en un combate, turno anterior"),
    NEXT_BLOCK("Bloque siguiente o, en un combate, siguiente turno"),
    QUICK_NOTE("Nota rápida"),
    TOGGLE_MESA("Modo Mesa (dirigir)"),
    RUN_BLOCK("Hacer el bloque actual (Mesa)"),
    BOLD("Negritas (Libreta)"),
    ITALIC("Cursivas (Libreta)"),
    STRIKETHROUGH("Tachado (Libreta)"),
    PASTE_IMAGE("Pegar imagen (Mesa)"),
    BACK("Atrás (pantalla anterior)"),
    FORWARD("Adelante"),
    AGENT("Agente de IA"),
}

data class KeyCombo(val key: Key, val ctrl: Boolean = false, val shift: Boolean = false, val alt: Boolean = false)

/** Registro central de atajos: ninguna pantalla escucha teclas por su cuenta. */
object Shortcuts {
    val defaults: Map<ShortcutAction, KeyCombo> = mapOf(
        ShortcutAction.CLOSE to KeyCombo(Key.Escape),
        ShortcutAction.SEARCH to KeyCombo(Key.K, ctrl = true),
        ShortcutAction.UNDO to KeyCombo(Key.Z, ctrl = true),
        ShortcutAction.REDO to KeyCombo(Key.Y, ctrl = true),
        ShortcutAction.SAVE to KeyCombo(Key.S, ctrl = true),
        ShortcutAction.ROLL to KeyCombo(Key.D, ctrl = true),
        ShortcutAction.TABLE to KeyCombo(Key.M, ctrl = true),
        ShortcutAction.HELP to KeyCombo(Key.F1),
        ShortcutAction.PREV_BLOCK to KeyCombo(Key.DirectionUp, alt = true),
        ShortcutAction.NEXT_BLOCK to KeyCombo(Key.DirectionDown, alt = true),
        ShortcutAction.QUICK_NOTE to KeyCombo(Key.N, ctrl = true, shift = true),
        ShortcutAction.TOGGLE_MESA to KeyCombo(Key.E, ctrl = true),
        ShortcutAction.RUN_BLOCK to KeyCombo(Key.Enter, ctrl = true),
        ShortcutAction.BOLD to KeyCombo(Key.B, ctrl = true),
        ShortcutAction.ITALIC to KeyCombo(Key.I, ctrl = true),
        ShortcutAction.STRIKETHROUGH to KeyCombo(Key.X, ctrl = true, shift = true),
        ShortcutAction.PASTE_IMAGE to KeyCombo(Key.V, ctrl = true),
        ShortcutAction.BACK to KeyCombo(Key.DirectionLeft, alt = true),
        ShortcutAction.FORWARD to KeyCombo(Key.DirectionRight, alt = true),
        ShortcutAction.AGENT to KeyCombo(Key.J, ctrl = true),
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
        add(k.key.toString().removePrefix("Key: ").let { when (it) { "Escape" -> "Esc"; "DirectionUp" -> "↑"; "DirectionDown" -> "↓"; "DirectionLeft" -> "←"; "DirectionRight" -> "→"; "Enter" -> "Enter"; else -> it } })
    }.joinToString("+")

    /** La tecla de Compose que corresponde al nombre que da el navegador (`KeyboardEvent.key`), o null. */
    fun keyFromWeb(name: String): Key? = when {
        name.length == 1 && name[0].uppercaseChar() in 'A'..'Z' -> letters[name[0].uppercaseChar() - 'A']
        name.length == 1 && name[0] in '0'..'9' -> digits[name[0] - '0']
        name.matches(Regex("F([1-9]|1[0-2])")) -> fKeys[name.drop(1).toInt() - 1]
        else -> when (name) {
            "Escape" -> Key.Escape; "Enter" -> Key.Enter; "Tab" -> Key.Tab
            "ArrowUp" -> Key.DirectionUp; "ArrowDown" -> Key.DirectionDown; "ArrowLeft" -> Key.DirectionLeft; "ArrowRight" -> Key.DirectionRight
            else -> null
        }
    }
    private val letters = listOf(Key.A, Key.B, Key.C, Key.D, Key.E, Key.F, Key.G, Key.H, Key.I, Key.J, Key.K, Key.L, Key.M, Key.N, Key.O, Key.P, Key.Q, Key.R, Key.S, Key.T, Key.U, Key.V, Key.W, Key.X, Key.Y, Key.Z)
    private val digits = listOf(Key.Zero, Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine)
    private val fKeys = listOf(Key.F1, Key.F2, Key.F3, Key.F4, Key.F5, Key.F6, Key.F7, Key.F8, Key.F9, Key.F10, Key.F11, Key.F12)

    fun find(bindings: Map<ShortcutAction, KeyCombo>, key: Key, ctrl: Boolean, shift: Boolean, alt: Boolean = false): ShortcutAction? {
        val pressed = KeyCombo(key, ctrl, shift, alt)
        return bindings.entries.firstOrNull { it.value == pressed }?.key
    }
}
