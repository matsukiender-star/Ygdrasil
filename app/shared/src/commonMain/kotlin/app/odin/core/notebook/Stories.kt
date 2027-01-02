package app.odin.core.notebook

import app.odin.core.Campaign
import app.odin.core.api.ApiResult
import app.odin.core.api.CampaignApi

/** Una página por escribir: su carpeta dentro de la historia, su título y qué conviene resolver ahí. */
data class StoryStep(val part: String, val title: String, val guide: String)

/** Esqueleto de una historia larga. Las guías son propias; las estructuras en sí son de uso común. */
data class StoryShape(val id: String, val title: String, val hint: String, val steps: List<StoryStep>)

object Stories {
    val shapes: List<StoryShape> = listOf(
        StoryShape("tres-actos", "Tres actos", "Nueve capítulos con principio, medio y final.", listOf(
            StoryStep("Acto 1", "El mundo de siempre", "¿Cómo es un día normal de quien protagoniza? ¿Qué le falta, aunque no lo diga?"),
            StoryStep("Acto 1", "Algo se rompe", "¿Qué pasa que ya no se puede ignorar? ¿Quién sale perdiendo si nadie hace nada?"),
            StoryStep("Acto 1", "La decisión", "¿Qué elige y a qué renuncia? Después de este capítulo no debe haber camino de regreso."),
            StoryStep("Acto 2", "Terreno nuevo", "¿Qué reglas desconoce? ¿Quién le ayuda y quién finge hacerlo?"),
            StoryStep("Acto 2", "La mitad", "Algo cambia el sentido de todo: una victoria que cuesta caro o una verdad incómoda. ¿Cuál?"),
            StoryStep("Acto 2", "Se cierra el cerco", "¿Cómo aprieta quien se opone? ¿Qué error propio empeora las cosas?"),
            StoryStep("Acto 2", "Lo peor", "¿Qué pierde aquí? Debe doler por lo que se contó en el Acto 1."),
            StoryStep("Acto 3", "El último intento", "¿Qué entiende ahora que antes no? ¿Cómo lo usa?"),
            StoryStep("Acto 3", "Lo que queda", "¿En qué se nota el cambio? Cierra con una imagen, no con una explicación."),
        )),
        StoryShape("viaje", "Viaje de ida y vuelta", "Salir, cambiar y regresar con algo distinto.", listOf(
            StoryStep("Parte 1, la salida", "Antes de partir", "¿Qué lugar deja y qué le ata a él?"),
            StoryStep("Parte 1, la salida", "El llamado y la duda", "¿Quién o qué le pide ir? ¿Por qué no quiere?"),
            StoryStep("Parte 1, la salida", "El umbral", "¿Qué frontera cruza y qué deja de funcionar del otro lado?"),
            StoryStep("Parte 2, el camino", "Compañía y pruebas", "¿Quién se suma? ¿Qué prueba gana y cuál pierde?"),
            StoryStep("Parte 2, el camino", "Lo más hondo", "¿Cuál es el lugar o la persona que menos quería enfrentar?"),
            StoryStep("Parte 2, el camino", "El precio", "¿Qué consigue y qué le cuesta?"),
            StoryStep("Parte 3, el regreso", "Perseguidos", "¿Qué se niega a soltarle?"),
            StoryStep("Parte 3, el regreso", "La última prueba", "¿Cómo demuestra que ya no es la misma persona?"),
            StoryStep("Parte 3, el regreso", "En casa", "¿Qué trae consigo? ¿Cabe todavía en el lugar del que salió?"),
        )),
        StoryShape("misterio", "Misterio", "Se escribe desde la solución hacia atrás.", listOf(
            StoryStep("Parte 1, el caso", "Lo que de verdad pasó", "Escribe primero la solución completa: quién, cómo, por qué y qué rastro dejó. Esta página no se publica."),
            StoryStep("Parte 1, el caso", "El hecho", "¿Qué se ve a simple vista y qué detalle no cuadra?"),
            StoryStep("Parte 1, el caso", "Las personas", "Cada quien miente en algo. ¿En qué, y por qué no siempre por culpa?"),
            StoryStep("Parte 2, la búsqueda", "Primeras pistas", "Da al menos tres pistas que lleven a la misma verdad por caminos distintos."),
            StoryStep("Parte 2, la búsqueda", "La pista falsa", "¿Qué conclusión razonable resulta equivocada?"),
            StoryStep("Parte 2, la búsqueda", "Alguien se adelanta", "¿Qué hace quien se sabe descubierto?"),
            StoryStep("Parte 3, la verdad", "Las piezas juntas", "Quien lee debe poder decir: lo tenía enfrente. ¿Qué pista lo cierra?"),
            StoryStep("Parte 3, la verdad", "Después", "¿Se hace justicia? ¿Para quién?"),
        )),
        StoryShape("cuento", "Cuento corto", "Tres escenas y nada de más.", listOf(
            StoryStep("", "Entrada", "Empieza lo más tarde posible. ¿Quién quiere qué, ahora mismo?"),
            StoryStep("", "Giro", "¿Qué descubre o pierde que le obliga a cambiar de plan?"),
            StoryStep("", "Salida", "Termina en cuanto se entienda el cambio. ¿Cuál es la última imagen?"),
        )),
    )

    /** Crea la historia [name] como carpeta: una página por paso. Sin [shape], solo el primer capítulo en blanco. */
    fun create(c: Campaign, name: String, shape: StoryShape?, guides: Boolean, now: Long): ApiResult {
        val base = name.trim().replace('/', '-').ifBlank { "Historia" }
        val used = (c.pages.map { it.path.substringBefore('/') } + c.notebookFolders.map { it.substringBefore('/') }).map { it.lowercase() }.toSet()
        val root = if (base.lowercase() !in used) base else generateSequence(2) { it + 1 }.map { "$base $it" }.first { it.lowercase() !in used }
        val steps = shape?.steps ?: listOf(StoryStep("", "Capítulo 1", ""))
        var cur = c
        val changes = mutableListOf<app.odin.core.api.Change>()
        steps.forEachIndexed { i, s ->
            val body = if (guides && s.guide.isNotBlank()) "> [!nota] Guía\n> ${s.guide}\n\n" else ""
            val r = CampaignApi.createPage(cur, s.title, if (s.part.isEmpty()) root else "$root/${s.part}", PageMode.FREE, body, now)
            if (r !is ApiResult.Ok) return r
            val id = r.changes.first().id
            cur = r.campaign.copy(pages = r.campaign.pages.map { if (it.id == id) it.copy(order = i) else it })
            changes += r.changes
        }
        return ApiResult.Ok(cur, changes)
    }

    /** Palabras escritas en un texto, sin contar las guías. */
    fun words(body: String): Int = Blocks.parse(body).sumOf { b ->
        when (b) {
            is Block.Text -> count(body.substring(b.start, b.end))
            is Block.Callout -> if (b.kind == CalloutKind.NOTE || b.kind == CalloutKind.QUESTION) 0 else count(b.content)
        }
    }

    private fun count(t: String) = t.split(Regex("\\s+")).count { w -> w.any { it.isLetterOrDigit() } }
}
