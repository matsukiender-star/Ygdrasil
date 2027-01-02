package app.odin.core

import app.odin.core.notebook.PageMode
import app.odin.core.notebook.Page
import app.odin.core.notebook.TemplateTexts
import app.odin.core.table.RandomTable
import app.odin.core.table.TableRow
import app.odin.core.world.Clock
import app.odin.core.world.Clue
import app.odin.core.world.Mystery

data class Starter(val id: String, val title: String, val hint: String)

/** Con qué puede nacer una campaña. El contenido es propio y se cambia o se borra como cualquier otro. */
object Starters {
    const val EMPTY = ""
    /** Antes del id de la campaña que sirve de molde. */
    const val FROM = "campana:"

    val all = listOf(
        Starter(EMPTY, "En blanco", "Sin nada escrito."),
        Starter("ejemplo", "Campaña de ejemplo", "Puerto Gris, con fichas de todo tipo para conocer la app."),
        Starter("pueblo", "Un pueblo con problemas", "Un pueblo, su gente, una amenaza con reloj, pistas y rumores. Para empezar a jugar hoy."),
        Starter("misterio", "Un misterio en la ciudad", "Un caso con su verdad, sospechosos y pistas de sobra."),
        Starter("mazmorra", "Una mazmorra", "Cinco salas, quién la habita y qué se encuentra adentro."),
        Starter("escritor", "Un mundo para escribir", "Lugares, bandos y una página por cada pregunta del mundo. Sin nada de dados."),
    )

    fun build(id: String, name: String, now: Long): Campaign {
        if (id == "ejemplo") return SampleCampaign.build(name, now)
        val b = Builder(Campaign(id = newId("camp"), name = name.ifBlank { "Campaña nueva" }, createdAt = now, updatedAt = now), now)
        when (id) {
            "pueblo" -> b.village(); "misterio" -> b.mystery(); "mazmorra" -> b.dungeon(); "escritor" -> b.writer()
        }
        return b.done()
    }

    /** [c] lista para volver a jugarse: se queda el mundo y se va lo que ya pasó. */
    fun asTemplate(c: Campaign, name: String, players: Boolean, now: Long): Campaign {
        val gone = c.entries.filter { it.category == Category.PLAYER && !players }.mapTo(HashSet()) { it.id }
        return c.copy(
            name = name, createdAt = now, updatedAt = now, coverPath = c.coverPath, nextSession = "", nextSessionDate = "",
            entries = c.entries.filter { it.id !in gone }, relations = c.relations.filter { it.sourceId !in gone && it.targetId !in gone },
            board = c.board.filter { it.entryId !in gone }, manualBoard = c.manualBoard.filter { it.entryId !in gone },
            sessions = emptyList(), combats = emptyList(), notePad = emptyList(),
            pages = c.pages.filter { it.sessionId == null },
            clocks = c.clocks.map { it.copy(filled = 0) }, mysteries = c.mysteries.map { m -> m.copy(solved = false, clues = m.clues.map { it.copy(found = false) }) },
            maps = c.maps.map { it.copy(route = emptyList()) }, infiniteDie = false,
        )
    }

    private class Builder(val base: Campaign, val now: Long) {
        val entries = mutableListOf<Entry>(); val relations = mutableListOf<Relation>(); val pages = mutableListOf<Page>()
        val tables = mutableListOf<RandomTable>(); val clocks = mutableListOf<Clock>(); val mysteries = mutableListOf<Mystery>()

        fun add(cat: Category, name: String, summary: String, place: Entry? = null, faction: Entry? = null, fields: Map<NpcField, String> = emptyMap()): Entry =
            Entry(newId("e"), cat, name, summary = summary, updatedAt = now, placeId = place?.id, factionId = faction?.id, npc = if (cat == Category.CHARACTER) NpcProfile(fields = fields.mapKeys { it.key.key }) else null).also { entries += it }
        fun npc(name: String, job: String, wants: String, secret: String, place: Entry? = null, faction: Entry? = null) =
            add(Category.CHARACTER, name, job, place, faction, mapOf(NpcField.OCCUPATION to job, NpcField.MOTIVATION to wants, NpcField.SECRET to secret))
        fun tie(a: Entry, b: Entry, kind: RelationKind, label: String, secret: Boolean = false) { relations += Relation(newId("r"), a.id, b.id, kind, label, secret = secret) }
        fun page(folder: String, title: String, body: String, mode: PageMode = PageMode.FREE) { pages += Page(newId("pag"), (if (folder.isEmpty()) "" else "$folder/") + "$title.md", title, mode, body = body) }
        fun table(name: String, vararg rows: String) { tables += RandomTable(newId("t"), name, rows.map { TableRow(text = it) }, fuente = "Ygdrasil", licencia = "GPL-3.0", autor = "Ygdrasil") }
        fun mystery(truth: String, vararg clues: Pair<String, Entry?>) { mysteries += Mystery(newId("m"), truth, clues.map { (t, e) -> Clue(newId("p"), t, e?.id) }) }
        fun at(e: Entry) = Mentions.link(e.name, e.id)
        fun done() = base.copy(entries = entries, relations = relations, pages = pages, tables = tables, clocks = clocks, mysteries = mysteries)

        fun village() {
            val town = add(Category.PLACE, "Vado del Sauce", "Pueblo de paso junto a un río. Vive del molino y de quien cruza.")
            val mill = add(Category.PLACE, "El molino viejo", "Lleva diez días parado. De noche se ve luz.", town)
            val council = add(Category.FACTION, "El concejo", "Cinco vecinos que deciden todo y no se ponen de acuerdo en nada.")
            val mayor = npc("Remedios Alcor", "Preside el concejo", "Que nadie de fuera se entere de lo del molino.", "Vendió el grano que falta.", town, council)
            val miller = npc("Tobías Requena", "Molinero", "Recuperar su molino sin que nadie salga herido.", "Su hermana está entre los que se metieron.", town)
            val boss = npc("La Garza", "Jefa de los salteadores del río", "Un lugar seguro antes del invierno.", "Alguien del concejo le paga.", mill)
            tie(mayor, boss, RelationKind.OTHER, "Trato a escondidas", secret = true)
            clocks += Clock(newId("k"), "Se acaba el pan", 6, entryId = town.id, outcome = "El pueblo se divide y una parte se va.", everyDays = 2)
            mystery("Remedios vendió el grano y deja que culpen a los salteadores.", "Las cuentas del concejo no cuadran." to mayor, "Hay costales con la marca del pueblo río abajo." to mill, "La Garza pide hablar: también la engañaron." to boss)
            table("Rumores del pueblo", "En el molino hay luz por las noches.", "El grano no se lo llevaron de un jalón: salió poco a poco.", "Tobías ya no duerme en su casa.", "Dicen que en el río se ahogó un cobrador.", "El concejo se reúne sin avisar.", "Alguien compra pan con monedas nuevas.")
            page("", "Primera sesión", "## Cómo empieza\n\n> [!leer] Llegada\n> El camino baja hasta un vado ancho. Del otro lado, el pueblo huele a río y a leña, pero no a pan.\n\nLos recibe ${at(miller)}. Pide ayuda con ${at(mill)} y no dice todo lo que sabe.\n\n> [!cd 13 Perspicacia] Tobías\n> Se le nota que protege a alguien.\n\n## Si preguntan de más\n\n${at(mayor)} intenta pagarles para que sigan su camino.\n\n> [!secreto] El trato\n> ${at(mayor)} vendió el grano. ${at(boss)} tiene los recibos.\n", PageMode.BLOCKS)
        }

        fun mystery() {
            val city = add(Category.PLACE, "Barrio de las Campanas", "Talleres de fundidores, calles estrechas y una torre sin campana.")
            val shop = add(Category.PLACE, "Taller Ordóñez", "Aquí fundían la campana nueva. Aquí lo encontraron.", city)
            val guild = add(Category.FACTION, "Gremio de fundidores", "Cuidan sus secretos más que a su gente.")
            val dead = npc("Anselmo Ordóñez", "Maestro fundidor, muerto hace dos noches", "Terminar la campana.", "Mezcló el bronce con metal robado.", shop, guild)
            val child = npc("Julia Ordóñez", "Aprendiz e hija de Anselmo", "Saber qué pasó, aunque duela.", "Discutió con él esa noche.", shop, guild)
            val rival = npc("Crispín Vela", "Fundidor rival", "Quedarse con el encargo.", "Entró al taller, pero ya estaba muerto.", city, guild)
            val priest = npc("Hermano Lucio", "Encargado de la torre", "Que la campana nunca suene.", "Sabe de dónde salió el metal. Él lo mató.", city)
            tie(rival, dead, RelationKind.DISLIKE, "Competencia de años"); tie(priest, dead, RelationKind.OTHER, "Le pidió parar", secret = true)
            mystery("El hermano Lucio mató a Anselmo para que el metal de la cripta no se volviera campana.", "Cera de vela de la torre en el piso del taller." to shop, "En el molde falta un pedazo con una inscripción." to shop, "Crispín vio salir a alguien con hábito." to rival, "El libro de la torre tiene una hoja arrancada." to priest)
            clocks += Clock(newId("k"), "Cierran el caso", 4, entryId = guild.id, outcome = "El gremio culpa a Julia.", everyDays = 1)
            page("", "El caso", "## Lo que se sabe\n\nAnselmo apareció junto al horno. El gremio dice que fue un accidente.\n\n> [!leer] El taller\n> El horno sigue tibio. La campana está a medio sacar del molde, torcida, como si alguien hubiera querido romperla.\n\n## A quién ver\n\n- ${at(child)}\n- ${at(rival)}\n- ${at(priest)}\n\n> [!pregunta] ¿Qué hace quien mató a Anselmo si el grupo se tarda?\n", PageMode.BLOCKS)
            table("Lo que alguien vio", "Una luz en la torre pasada la medianoche.", "A Julia llorando en el puente.", "A Crispín con las manos quemadas.", "Un carro sin faroles.", "Nada, pero lo dice demasiado rápido.", "Un hábito colgado a secar.")
        }

        fun dungeon() {
            val gate = add(Category.PLACE, "La cisterna sellada", "Un depósito de agua que alguien cerró por dentro.")
            val cult = add(Category.FACTION, "Los que esperan", "Guardan el fondo. No recuerdan qué esperan.")
            val chief = npc("Mara sin Voz", "Guía de los que esperan", "Que el agua vuelva a subir.", "Ya no cree en nada de esto.", gate, cult)
            add(Category.ITEM, "Llave de bronce verde", "Abre la compuerta. Siempre está mojada.")
            clocks += Clock(newId("k"), "Sube el agua", 6, entryId = gate.id, outcome = "La sala del fondo queda bajo el agua.")
            page("", "Las cinco salas", TemplateTexts.CINCO_SALAS + "\n\nQuién la habita: ${at(chief)}, de ${at(cult)}.\n", PageMode.BLOCKS)
            table("Mientras exploran", "Gotea cada vez más rápido.", "Una huella mojada que no es de ustedes.", "Se apaga una luz.", "Se oye rezar del otro lado del muro.", "Un escalón cede.", "Silencio. Demasiado.")
            table("En los bolsillos de los muertos", "{1d6} monedas de cobre.", "Una carta que el agua borró a la mitad.", "Cuerda de 10 metros, buena.", "Un silbato que no suena.", "Un mapa de otra sala.", "Nada.")
        }

        fun writer() {
            val home = add(Category.PLACE, "El lugar donde empieza todo", "Cámbiale el nombre. ¿Qué se oye ahí de mañana?")
            val power = add(Category.FACTION, "Quienes mandan", "¿Quién decide, y quién paga por sus decisiones?")
            val hero = npc("Protagonista", "¿De qué vive?", "¿Qué quiere?", "¿Qué no le dice a nadie?", home)
            val against = npc("Quien se opone", "¿Qué lugar ocupa?", "¿Por qué tiene algo de razón?", "¿Qué teme?", home, power)
            tie(hero, against, RelationKind.OTHER, "¿Qué les une?")
            listOf("Reglas del mundo" to "¿Qué es posible aquí que no lo es en el nuestro? ¿Cuánto cuesta?\n", "Lo que pasó antes" to "Tres hechos que todos recuerdan, y uno que nadie menciona.\n", "Voces" to "Una frase que solo diría cada personaje.\n\n- ${at(hero)}:\n- ${at(against)}:\n")
                .forEach { (t, b) -> page("Mundo", t, b) }
        }
    }
}
