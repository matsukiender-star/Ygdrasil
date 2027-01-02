package app.odin.core.table

import app.odin.core.*

/** Lo que sacó el Dado de Caras Infinitas. [invented] son las fichas que no existían y se crean al guardarlo. */
data class InfiniteEvent(val title: String, val text: String, val invented: List<Entry>)

/** Mezcla lo que ya hay en la campaña con un catálogo propio y arma un suceso. */
object InfiniteDie {
    const val TAG = "del Dado Infinito"
    private val words = setOf("infinito", "infinit", "infi", "inf")
    fun wakes(text: String): Boolean = text.trim().lowercase().removePrefix("1d").removePrefix("d") in words

    private val catalog: Map<Category, List<Pair<String, String>>> = mapOf(
        Category.CHARACTER to listOf("El Cobrador de Ayeres" to "Compra recuerdos y paga con suerte.", "Doña Sin Sombra" to "Perdió su sombra en una apuesta y la busca.", "El Cartero Equivocado" to "Entrega cartas que todavía no se escriben.", "La Niña que Cuenta" to "Cuenta hacia atrás y nadie sabe desde cuánto.", "Maese Casi" to "Está a punto de hacer algo importante desde hace años."),
        Category.CREATURE to listOf("Un ciervo de vidrio" to "Se quiebra si alguien miente cerca.", "El enjambre de llaves" to "Abre todo lo que toca, también heridas.", "Una marea con patas" to "Camina tierra adentro por las noches.", "El perro de dos mañanas" to "Ladra un día antes de que pase algo."),
        Category.PLACE to listOf("La Posada de Ayer" to "Solo abre en el día anterior.", "El Pozo que Responde" to "Contesta con la verdad, pero a otra pregunta.", "La Escalera de Más" to "Tiene un piso que no estaba.", "El Mercado Callado" to "Ahí se vende todo sin decir una palabra."),
        Category.ITEM to listOf("Una moneda de tres caras" to "La tercera cae cuando conviene menos.", "La última página" to "Cuenta cómo termina algo, sin decir qué.", "Un reloj sin hoy" to "Brinca de ayer a mañana.", "La campana prestada" to "Suena cuando su dueño viene por ella."),
        Category.FACTION to listOf("Los Herederos del Martes" to "Dicen que un día de la semana les pertenece.", "La Cofradía del Hilo" to "Cosen lo que el mundo va soltando.", "Los Que Ya Estuvieron" to "Recuerdan cosas que no han pasado."),
    )
    private val events = listOf(
        "{a} despierta en {l} con {o} en las manos y sin recordar los últimos siete días.",
        "{f} ofrece una fortuna por {o}. {a} dice que lo tiró en {l}.",
        "En {l} aparece otra persona idéntica a {a}. Las dos dicen la verdad.",
        "{b} empieza a seguir a {a} por {l} y no ataca: le lleva cosas.",
        "{a} se cambia al lado de {f} a mitad de la noche y nadie sabe por qué.",
        "Todo {l} olvida que {a} existió. Solo quien toca {o} lo recuerda.",
        "{o} empieza a hablar y pide que lo lleven con {f}.",
        "{b} toma {l} y pone reglas. Son razonables.",
        "{a} y {f} se declaran la guerra por {o}, que resulta ser falso.",
        "El tiempo se atora en {l}: el mismo atardecer se repite hasta que alguien le regrese {o} a {b}.",
        "{a} muere de viejo en una noche. {f} jura que eso ya estaba escrito.",
        "{l} amanece a un día de camino de donde estaba, con {b} adentro.",
    )
    private val results = listOf(
        "Si nadie hace nada, en tres días pasa otra vez, más cerca.", "Desde ahora, alguien del grupo sueña con esto cada noche.", "Una facción cambia de bando por lo que vio.", "Algo que los jugadores daban por seguro deja de serlo.",
        "Queda una deuda con alguien que no dice su nombre.", "Un lugar conocido cierra sus puertas.", "Un enemigo viejo pide ayuda.", "El siguiente reloj de la campaña avanza un segmento.", "Nadie más lo recuerda al amanecer.",
    )

    fun roll(c: Campaign, r: SeededRandom, now: Long): InfiniteEvent {
        val invented = mutableListOf<Entry>()
        fun pick(vararg from: Category): String {
            val have = c.entries.filter { it.category in from && !it.archived && it.name.isNotBlank() }
            val e = if (have.isNotEmpty() && r.int(1, 100) <= 65) r.pick(have) else {
                val cat = from.first()
                val (name, about) = r.pick(catalog.getValue(cat))
                c.entries.firstOrNull { it.name == name } ?: Entry(newId("e"), cat, name, summary = about, tags = listOf(TAG), updatedAt = now).withCategory(cat).also { invented += it }
            }
            return Mentions.link(e.name, e.id)
        }
        val text = Regex("""\{(\w)\}""").replace(r.pick(events)) { m ->
            when (m.groupValues[1]) {
                "a" -> pick(Category.CHARACTER, Category.PLAYER)
                "b" -> pick(Category.CREATURE)
                "l" -> pick(Category.PLACE)
                "o" -> pick(Category.ITEM)
                else -> pick(Category.FACTION)
            }
        }.replaceFirstChar { it.uppercase() }
        return InfiniteEvent("Cara ${r.int(7, 999_999)}", text + "\n\n" + r.pick(results), invented)
    }

    /** Guarda el suceso como nota, junto con las fichas nuevas que menciona. */
    fun save(c: Campaign, e: InfiniteEvent, now: Long): Campaign =
        c.copy(entries = c.entries + e.invented + Entry(newId("e"), Category.NOTE, e.title, body = e.text, tags = listOf(TAG), updatedAt = now), updatedAt = now)
}
