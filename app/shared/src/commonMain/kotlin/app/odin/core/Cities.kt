package app.odin.core

/** Una población con su gente y sus negocios. Las proporciones son propias, redondeadas para que se jueguen bien, no un estudio histórico. */
data class City(
    val name: String,
    val population: Int,
    val people: List<Pair<String, Int>>,
    /** Negocio u oficio y cuántos hay. */
    val trades: List<Pair<String, Int>>,
    val guards: Int,
    val clergy: Int,
    val nobles: Int,
    val rule: String,
    val livesFrom: String,
    val trouble: String,
) {
    val homes: Int get() = (population / 5).coerceAtLeast(1)
    val size: String get() = Cities.sizes.last { population >= it.second }.first

    fun body(): String = buildString {
        appendLine("**$size** de ${Cities.number(population)} habitantes en unas ${Cities.number(homes)} casas.")
        appendLine("\n- **Gobierna:** $rule\n- **Vive de:** $livesFrom\n- **Problema:** $trouble")
        appendLine("- **Guardia:** $guards · **Clero:** $clergy · **Casas nobles:** $nobles")
        appendLine("\n## Su gente\n")
        people.forEach { (n, p) -> appendLine("- $n: $p %") }
        appendLine("\n## Negocios y oficios\n")
        trades.forEach { (n, k) -> appendLine("- $n: $k") }
    }.trim()
}

object Cities {
    val sizes = listOf("Caserío" to 0, "Aldea" to 100, "Pueblo" to 1000, "Ciudad" to 6000, "Gran ciudad" to 25000)

    /** Un negocio por cada tantos habitantes. Los primeros son los tipos que arma el generador de tiendas. */
    private val per = listOf(
        "Taberna" to 400, "Posada" to 1800, "Herrería" to 600, "Panadería" to 700, "Tienda general" to 500, "Boticario" to 1500, "Casa de empeño" to 3500, "Librería arcana" to 9000,
        "Zapatero" to 350, "Sastre" to 450, "Carpintero" to 550, "Carnicería" to 900, "Curandero" to 1100, "Molino" to 800, "Establo" to 1400, "Templo" to 900, "Joyería" to 2800, "Escriba" to 2500, "Casa de baños" to 4000, "Teatro" to 15000,
    )
    private val folk = listOf("Humanos", "Elfos", "Enanos", "Medianos", "Gnomos", "Semiorcos", "Tieflings", "Dracónidos")
    private val rules = listOf("un consejo de gremios", "una alcaldesa elegida cada dos años", "un noble que casi nunca está", "el capitán de la guardia, «por mientras»", "la sacerdotisa mayor", "una familia de mercaderes", "una asamblea donde todos gritan", "un consejo de ancianos")
    private val livings = listOf("la pesca y la sal", "una mina de hierro", "el trigo y los molinos", "el paso de caravanas", "la madera del bosque cercano", "la lana y los telares", "los peregrinos", "una cantera de piedra blanca", "el vino y las colmenas", "el puente, que cobra peaje")
    private val troubles = listOf("los impuestos subieron dos veces este año", "falta agua limpia desde hace semanas", "dos familias se disputan el mercado", "alguien roba en las tumbas", "los graneros amanecen vacíos", "hay más forasteros que camas", "la guardia cobra por mirar a otro lado", "una banda de niños sabe demasiado", "nadie quiere hablar del pozo viejo")

    fun number(n: Int): String = n.toString().reversed().chunked(3).joinToString(",").reversed()

    fun roll(name: String, population: Int, r: SeededRandom): City {
        val pop = population.coerceIn(20, 2_000_000)
        // Hay uno por cada tantos; lo que sobra es la probabilidad de que haya otro.
        fun count(each: Int) = pop / each + if (r.int(1, each) <= pop % each) 1 else 0
        val main = r.int(45, 80)
        val rest = folk.sortedBy { r.nextInt() }.take(r.int(2, 4))
        val people = mutableListOf(rest[0] to main)
        var left = 100 - main
        rest.drop(1).forEachIndexed { i, f -> val p = if (i == rest.size - 2) left else r.int(left / 2, (left * 4 / 5).coerceAtLeast(left / 2)); if (p > 0) people += f to p; left -= p }
        return City(
            name, pop, people, per.map { (n, e) -> n to count(e) }.filter { it.second > 0 }, count(150).coerceAtLeast(1), count(200), count(1000), r.pick(rules), r.pick(livings), r.pick(troubles),
        )
    }

    fun toEntry(city: City, now: Long): Entry = Entry(
        newId("e"), Category.PLACE, city.name.ifBlank { "${city.size} sin nombre" }, summary = "${city.size} de ${number(city.population)} habitantes. Vive de ${city.livesFrom}.",
        body = city.body(), tags = listOf(city.size.lowercase()), updatedAt = now,
    )

    /** Una tienda ya surtida de cada tipo que hay en la ciudad, colgada de ella. */
    fun shops(city: City, place: Entry, now: Long, seedFor: (String) -> Int = { newSeed() }): List<Entry> = city.trades.map { it.first }.filter { it in ShopGenerator.shopTypes }.map { type ->
        val start = GenState(GeneratorKind.TAVERN_SHOP, mapOf("shopType" to type), setOf("shopType"))
        Hierarchy.attach(CampaignGenerators.toEntry(CampaignGenerators.roll(start, seedFor = seedFor), now), place)
    }
}
