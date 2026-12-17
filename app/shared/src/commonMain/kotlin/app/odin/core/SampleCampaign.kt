package app.odin.core

/** Campaña de ejemplo con los nombres de los conceptos de interfaz. Sirve para probar y para enseñar la app. */
object SampleCampaign {
    fun build(name: String, now: Long): Campaign {
        val ids = mutableMapOf<String, String>()
        fun id(key: String) = ids.getOrPut(key) { newId("e") }
        val entries = mutableListOf<Entry>()

        // [under]: de qué ficha cuelga en el Copo (campaña → facciones → lugares → tiendas → personajes).
        fun hub(key: String, cat: Category, n: String, summary: String, under: String? = null) {
            val e = Entry(id(key), cat, n, summary = summary, updatedAt = now)
            entries += when (val parent = under?.let { k -> entries.first { it.id == id(k) } }) {
                null -> e
                else -> Hierarchy.attach(e, parent)
            }
        }
        hub("gremio", Category.FACTION, "Gremio de la Ceniza", "Contrabandistas y alquimistas que controlan el puerto de noche.")
        hub("iglesia", Category.FACTION, "Iglesia del Alba", "Culto solar que gobierna la ciudad alta.")
        hub("puerto", Category.PLACE, "Puerto Gris", "Ciudad portuaria envuelta en niebla.", under = "gremio")
        hub("ciudad", Category.PLACE, "Ciudad hundida", "Ruinas bajo la bahía; se ven con la marea baja.", under = "iglesia")
        hub("ancla", Category.SHOP, "El Ancla Oxidada", "Taberna del puerto; el dueño vende mapas bajo la barra.", under = "puerto")
        hub("eclipse", Category.THEME, "El eclipse", "Dentro de tres lunas el sol se apagará un día entero.")
        hub("reliquia", Category.THEME, "La reliquia", "Una llave que abre la ciudad hundida.")
        hub("pacto", Category.THEME, "El pacto", "Acuerdo secreto entre el Gremio y la Iglesia.")

        data class N(val key: String, val name: String, val nick: String, val role: StoryRole, val faction: String?, val place: String?, val race: String, val job: String)
        val npcs = listOf(
            N("varn", "Lord Varn", "El Ceniciento", StoryRole.ANTAGONIST, "gremio", "puerto", "Humano", "Maestre del Gremio"),
            N("ilse", "Ilse Montaraz", "", StoryRole.ALLY, "iglesia", "puerto", "Semielfa", "Sacerdotisa"),
            N("varek", "Varek", "", StoryRole.HENCHMAN, "gremio", "puerto", "Semiorco", "Matón del Gremio"),
            N("rogan", "Rogan Hierroviejo", "", StoryRole.NEUTRAL, null, "puerto", "Enano", "Herrero"),
            N("elara", "Elara Lunaverde", "", StoryRole.MENTOR, "iglesia", "ciudad", "Elfa", "Archivista"),
            N("nyra", "Nyra", "La Muda", StoryRole.RIVAL, "gremio", "ciudad", "Tiefling", "Ladrona"),
            N("tadeo", "Tadeo Molinero", "", StoryRole.NEUTRAL, null, "puerto", "Humano", "Tabernero"),
            N("selene", "Madre Selene", "", StoryRole.PATRON, "iglesia", "puerto", "Humana", "Suma sacerdotisa"),
        )
        for (n in npcs) {
            val fields = mutableMapOf(
                NpcField.RACE.key to n.race,
                NpcField.OCCUPATION.key to n.job,
            )
            if (n.key == "varn") {
                fields[NpcField.MOTIVATION.key] = "Controlar el puerto antes del eclipse."
                fields[NpcField.FEAR.key] = "Que la Iglesia descubra su pasado."
                fields[NpcField.SECRET.key] = "Fue sacerdote del Alba y robó la reliquia."
                fields[NpcField.FUTURE.key] = "Su caída deja el Gremio sin líder: guerra de sucesión."
            }
            entries += Entry(
                id = id(n.key),
                category = Category.CHARACTER,
                name = n.name,
                nicknames = n.nick,
                factionId = n.faction?.let(::id),
                placeId = n.place?.let(::id),
                npc = NpcProfile(fields = fields, role = n.role, life = LifeState.ALIVE),
                stats = if (n.key == "varn") {
                    StatBlock(
                        armorClass = 16, hitPoints = 52, speed = "30 pies",
                        abilities = mapOf("str" to 14, "dex" to 12, "con" to 16, "int" to 10, "wis" to 14, "cha" to 18),
                        attacks = listOf(Attack("Espada larga", "+7", "1d8+4"), Attack("Filo ceniciento", "+6", "1d10+3")),
                    )
                } else {
                    null
                },
                updatedAt = now,
            )
        }
        // Un objeto con ficha propia y dos PJ con hoja e inventario, para enseñar la etapa 1 al abrir la campaña.
        hub("llave", Category.ITEM, "Llave de la marea", "La reliquia: abre la ciudad hundida cuando baja la marea.")
        fun row(name: String, qty: Int = 1, note: String = "", item: String? = null) = InventoryItem(newId("inv"), name, qty, note, item?.let(::id))
        entries += Entry(
            id("kael"), Category.PLAYER, "Kael Rocanegra",
            summary = "Guerrero exiliado que busca a quien quemó su aldea.",
            player = PlayerProfile("Beto", "Humano"),
            stats = StatBlock(
                armorClass = 17, hitPoints = 31, speed = "30 pies", level = "Guerrero 3",
                abilities = mapOf("str" to 16, "dex" to 12, "con" to 15, "int" to 10, "wis" to 11, "cha" to 9),
                savingThrows = setOf("str", "con"),
                attacks = listOf(Attack("Espada larga", "+5", "1d8+3")),
            ),
            inventory = Inventory(
                listOf(row("Poción de curación", 3, "2d4+2 PG"), row("Cuerda de cáñamo", 1, "15 m"), row("Raciones", 5)),
                mapOf("Oro" to 45, "Plata" to 12),
            ),
            updatedAt = now,
        )
        entries += Entry(
            id("mirra"), Category.PLAYER, "Mirra Solveig",
            summary = "Pícara que le debe dinero al Gremio.",
            player = PlayerProfile("Caro", "Mediana"),
            stats = StatBlock(
                armorClass = 14, hitPoints = 21, speed = "25 pies", level = "Pícara 3",
                abilities = mapOf("str" to 8, "dex" to 17, "con" to 12, "int" to 13, "wis" to 10, "cha" to 14),
                savingThrows = setOf("dex", "int"),
                attacks = listOf(Attack("Daga", "+5", "1d4+3")),
            ),
            inventory = Inventory(
                listOf(row("Herramientas de ladrón"), row("Llave de la marea", item = "llave"), row("Daga", 2)),
                mapOf("Oro" to 8, "Cobre" to 30),
            ),
            updatedAt = now,
        )
        // Relaciones al estilo StoryCamp: mutuas (línea sólida) y de una dirección (flecha). Varn e Ilse tienen las tres.
        data class R(val a: String, val b: String, val k: RelationKind, val label: String, val lvl: Int, val mutual: Boolean, val secret: Boolean = false)
        val rel = listOf(
            R("varn", "varek", RelationKind.ALLY, "Jefe", 3, false),
            R("varek", "varn", RelationKind.ALLY, "Lealtad jurada", 4, false),
            R("varn", "ilse", RelationKind.ENEMY, "Rivales", 3, true),
            R("ilse", "varn", RelationKind.NEMESIS, "Juró matarlo", 5, false),
            R("varn", "ilse", RelationKind.ROMANCE, "Amor no correspondido", 2, false, secret = true),
            R("elara", "ilse", RelationKind.FRIEND, "Mentor", 4, false),
            R("nyra", "varn", RelationKind.OTHER, "Espía", 2, false, secret = true),
            R("rogan", "tadeo", RelationKind.FRIEND, "Compañeros", 3, true),
            R("selene", "varn", RelationKind.ALLY, "Socios", 2, true, secret = true),
            R("kael", "mirra", RelationKind.FRIEND, "Compañeros", 2, true),
            R("mirra", "varn", RelationKind.DEBT, "Le debe dinero", 3, false),
        )
        val relations = rel.map { r -> Relation(newId("r"), id(r.a), id(r.b), r.k, r.label, r.lvl, r.mutual, secret = r.secret) }
        return Campaign(
            id = newId("camp"),
            name = name.ifBlank { "Bruma sobre Puerto Gris" },
            summary = "Campaña de ejemplo: un puerto con niebla, un gremio, una iglesia y un eclipse que se acerca.",
            createdAt = now,
            updatedAt = now,
            entries = entries,
            relations = relations,
            calendarEvents = listOf(
                CalendarEvent(newId("ev"), "El eclipse", 1492, 2, 14, listOf(id("eclipse")), "El sol se apaga un día entero."),
                CalendarEvent(newId("ev"), "Subasta del Gremio", 1492, 0, 20, listOf(id("varn"), id("gremio"))),
            ),
            sessions = listOf(SessionLog(newId("s"), 1, summary = "Llegan a Puerto Gris y conocen a @Ilse Montaraz.", entryIds = listOf(id("ilse")))),
            timelines = listOf(
                Timeline(
                    newId("t"), "Historia del puerto",
                    listOf(
                        Era(newId("era"), "Era de las mareas", listOf(TimelineItem(newId("ti"), "Se hunde la ciudad", "Año 900", id("ciudad")))),
                        Era(newId("era"), "Era del Alba", listOf(TimelineItem(newId("ti"), "Se firma el pacto", "Año 1480", id("pacto")))),
                    ),
                ),
            ),
            nextSession = "Viernes 9 p. m.",
        )
    }
}
