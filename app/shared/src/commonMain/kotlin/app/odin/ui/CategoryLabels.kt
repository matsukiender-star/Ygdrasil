package app.odin.ui

import app.odin.core.Category

/** Nombre legible de la categoría; PJ se reserva para acciones cortas. */
internal fun Category.displaySingular(): String =
    if (this == Category.PLAYER) "Personaje" else singular
