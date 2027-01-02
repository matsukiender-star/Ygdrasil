package app.odin.core

/**
 * Generador de NPC por campo. Cada campo tiene su propia semilla: volver a tirar cambia solo ese campo
 * y los campos con chincheta (pinnedFields) no se tocan. Los campos que van después ven a los anteriores
 * (el nombre sigue a la raza). Listas propias del proyecto.
 */
object NpcGenerator {
    const val NAME_KEY = "name"

    /** Orden en que se tiran los campos. */
    val order: List<String> = listOf(
        NpcField.RACE.key, NpcField.GENDER.key, NAME_KEY, NpcField.AGE.key, NpcField.OCCUPATION.key,
        NpcField.APPEARANCE.key, NpcField.PERSONALITY.key, NpcField.SPEECH.key, NpcField.MOTIVATION.key,
        NpcField.FEAR.key, NpcField.SECRET.key, NpcField.FUTURE.key,
    )

    data class Result(val name: String, val profile: NpcProfile)

    /**
     * Llena los campos vacíos (o todos si [overwrite]) que no tengan chincheta.
     * [only] limita la tirada a un campo (el dado de ese campo).
     */
    fun fill(name: String, profile: NpcProfile, overwrite: Boolean = false, only: String? = null, seedFor: (String) -> Int = { newSeed() }): Result {
        val values = profile.fields.toMutableMap()
        values[NAME_KEY] = name
        val seeds = profile.seeds.toMutableMap()
        for (key in order) {
            if (only != null && key != only) continue
            if (key in profile.pinnedFields) continue
            val current = values[key].orEmpty()
            if (current.isNotBlank() && !overwrite && only == null) continue
            val seed = seedFor(key)
            seeds[key] = seed
            values[key] = roll(key, SeededRandom(seed), values)
        }
        val newName = values.remove(NAME_KEY).orEmpty()
        return Result(newName, profile.copy(fields = values, seeds = seeds))
    }

    fun roll(key: String, r: SeededRandom, ctx: Map<String, String>): String = when (key) {
        NpcField.RACE.key -> r.pick(races)
        NpcField.GENDER.key -> r.pick(listOf("Hombre", "Mujer", "Hombre", "Mujer", "No binario"))
        NAME_KEY -> personName(r, ctx[NpcField.RACE.key].orEmpty(), ctx[NpcField.GENDER.key].orEmpty())
        NpcField.AGE.key -> age(r, ctx[NpcField.RACE.key].orEmpty())
        NpcField.OCCUPATION.key -> r.pick(occupations)
        NpcField.APPEARANCE.key -> "${r.pick(builds)}, ${r.pick(features)}. ${r.pick(clothes)}."
        NpcField.PERSONALITY.key -> "${r.pick(traits)} y ${r.pick(traits2)}; ${r.pick(manners)}."
        NpcField.SPEECH.key -> r.pick(speech)
        NpcField.MOTIVATION.key -> r.pick(motivations)
        NpcField.FEAR.key -> r.pick(fears)
        NpcField.SECRET.key -> r.pick(secrets)
        NpcField.FUTURE.key -> r.pick(futures)
        else -> ""
    }

    private fun age(r: SeededRandom, race: String): String = when (race) {
        "Elfo", "Semielfo" -> "${r.int(30, 400)} años"
        "Enano" -> "${r.int(25, 250)} años"
        "Mediano", "Gnomo" -> "${r.int(18, 150)} años"
        "Orco", "Semiorco" -> "${r.int(14, 60)} años"
        else -> "${r.int(16, 75)} años"
    }

    private fun personName(r: SeededRandom, race: String, gender: String): String {
        val female = gender == "Mujer" || (gender == "No binario" && r.chance(0.5))
        val (first, last) = when (race) {
            "Elfo", "Semielfo" -> (if (female) elfF else elfM) to elfLast
            "Enano" -> (if (female) dwarfF else dwarfM) to dwarfLast
            "Mediano", "Gnomo" -> (if (female) smallF else smallM) to smallLast
            "Orco", "Semiorco" -> orcFirst to orcLast
            "Tiefling" -> tieflingFirst to humanLast
            else -> (if (female) humanF else humanM) to humanLast
        }
        return "${r.pick(first)} ${r.pick(last)}"
    }

    private val races = listOf(
        "Humano", "Humano", "Humano", "Elfo", "Semielfo", "Enano", "Mediano", "Gnomo",
        "Tiefling", "Dracónido", "Semiorco", "Orco",
    )
    private val humanM = listOf("Aldric", "Bastián", "Corvin", "Darío", "Emeric", "Fausto", "Gael", "Horacio", "Iván", "Joaquín", "Lisandro", "Matías", "Nicanor", "Osric", "Rodrigo", "Tadeo", "Ulrico", "Varn")
    private val humanF = listOf("Alba", "Brisa", "Celia", "Dalia", "Elena", "Fiona", "Greta", "Inés", "Jimena", "Liria", "Mara", "Nerea", "Olvido", "Rosalba", "Selene", "Úrsula", "Vera", "Ximena")
    private val humanLast = listOf("del Puerto", "Hierroviejo", "Montaraz", "Valcárcel", "de la Ceniza", "Altamira", "Cuervoscuro", "Molinero", "Salvatierra", "Robledo", "Vientonorte", "Escarcha")
    private val elfM = listOf("Aerendil", "Caelion", "Elion", "Faelar", "Ithrandir", "Lorien", "Sylvar", "Thalion", "Vaerion")
    private val elfF = listOf("Aelia", "Elarwen", "Ilyana", "Liriel", "Nimue", "Sarethiel", "Thaelia", "Yavanna")
    private val elfLast = listOf("Canavi", "Hojaplata", "Lunaverde", "Brisa Alta", "Estelar", "Ramaclara", "Sauceblanco")
    private val dwarfM = listOf("Balgrim", "Dorn", "Grimbold", "Korrin", "Thrain", "Ulfgar", "Brokk")
    private val dwarfF = listOf("Agnar", "Dagna", "Helga", "Kathra", "Riswynn", "Vistra")
    private val dwarfLast = listOf("Barbapétrea", "Yunquefuerte", "Martillohondo", "Picogris", "Forjaroja")
    private val smallM = listOf("Bimbo", "Cardo", "Fitz", "Milo", "Pippo", "Tobías", "Zook")
    private val smallF = listOf("Bella", "Lila", "Margarita", "Nim", "Rosi", "Tula")
    private val smallLast = listOf("Pies Ligeros", "Colina Verde", "Hojablanda", "Engranaje", "Tetera")
    private val orcFirst = listOf("Grashna", "Krull", "Murza", "Ogdrak", "Thokk", "Ugra", "Varga")
    private val orcLast = listOf("Rompehuesos", "Colmillo Negro", "Tres Cicatrices", "del Clan Ceniza")
    private val tieflingFirst = listOf("Akmenos", "Bryseis", "Kallista", "Mordai", "Nemeia", "Orianna", "Zariel", "Esperanza", "Tormento")

    private val placeNames = listOf(
        "Alcorza", "Almenar", "Barranca", "Belmonte", "Bramadero", "Calderón", "Canteras", "Cerralbo", "Corvera", "Dorantes", "Encinar", "Escalona", "Espinar", "Galerna", "Hondarra", "Lamadrid", "Montalbo",
        "Navarredo", "Olmeda", "Peñalta", "Piedralba", "Quintanar", "Robledal", "Salinera", "Sotomar", "Tejeda", "Torralba", "Umbría", "Valdemar", "Valsombra", "Villarejo", "Zarzal",
    )

    /** Listas de ejemplo para inventar nombres parecidos. */
    val nameBases: Map<String, List<String>> = mapOf(
        "Humanos" to humanM + humanF, "Elfos" to elfM + elfF, "Enanos" to dwarfM + dwarfF, "Medianos y gnomos" to smallM + smallF, "Orcos" to orcFirst + listOf("Brakka", "Dursk", "Gorzha", "Harrug", "Morgash", "Shurka", "Tarzok", "Urzoth"),
        "Tieflings" to tieflingFirst, "Lugares" to placeNames,
    )

    private val occupations = listOf(
        "Tabernero", "Herrera", "Sacerdote del Alba", "Contrabandista", "Guardia de la ciudad", "Escriba",
        "Mercader de especias", "Cazadora de recompensas", "Boticario", "Bardo ambulante", "Capitana de barco",
        "Noble arruinado", "Espía de un gremio", "Ermitaño", "Cartógrafo", "Domadora de bestias", "Sepulturero",
    )
    private val builds = listOf("Alto y delgado", "Bajo y fornido", "Corpulento", "Enjuto", "De complexión atlética", "Encorvado")
    private val features = listOf(
        "con una cicatriz que le cruza la ceja", "de ojos de distinto color", "con tatuajes rituales en las manos",
        "de cabello cano antes de tiempo", "con un diente de oro", "con quemaduras viejas en el cuello", "de sonrisa ladeada",
    )
    private val clothes = listOf(
        "Viste ropa remendada pero limpia", "Lleva un abrigo de cuero gastado", "Viste sedas caras pasadas de moda",
        "Siempre lleva una capa con capucha", "Lleva el uniforme de su gremio", "Carga demasiados amuletos",
    )
    private val traits = listOf("Desconfiado", "Generoso", "Orgulloso", "Nervioso", "Calculador", "Alegre", "Melancólico", "Leal", "Ambicioso", "Curioso")
    private val traits2 = listOf("terco", "amable con los niños", "rencoroso", "supersticioso", "impaciente", "muy observador", "cobarde ante la magia", "honesto hasta doler")
    private val manners = listOf(
        "nunca mira a los ojos", "cuenta las monedas dos veces", "se ríe de sus propios chistes",
        "interrumpe a todos", "recuerda cada favor que le deben", "colecciona chismes",
    )
    private val speech = listOf(
        "Habla muy bajo y obliga a acercarse", "Usa refranes para todo", "Trata a todos de usted, incluso a los niños",
        "Termina cada frase con una pregunta", "Habla de sí mismo en tercera persona", "Tartamudea cuando miente",
        "Mezcla palabras de otro idioma", "Casi no habla; responde con gestos",
    )
    private val motivations = listOf(
        "Pagar una deuda con el gremio antes de fin de mes", "Encontrar a su hermana desaparecida", "Recuperar el título de su familia",
        "Vengarse de quien quemó su aldea", "Proteger un secreto de la iglesia", "Juntar dinero para huir de la ciudad",
        "Demostrar que no es un cobarde", "Descubrir qué hay detrás de la puerta sellada",
    )
    private val fears = listOf(
        "Que descubran quién fue antes", "Morir olvidado", "El agua profunda", "Perder la poca magia que le queda",
        "Que su hijo siga sus pasos", "Volver a la prisión", "La oscuridad total", "Quedarse solo",
    )
    private val secrets = listOf(
        "Trabaja en secreto para la facción enemiga", "Robó la reliquia que todos buscan", "Es hijo ilegítimo de un noble",
        "Mató al antiguo dueño de su negocio", "Hizo un pacto con un demonio menor", "Sabe dónde está la entrada a la ciudad hundida",
        "Está muriendo de una maldición lenta", "Su identidad es falsa: el verdadero murió hace años",
    )
    private val futures = listOf(
        "Puede traicionar al grupo en el momento clave", "Tiene la pista que lleva al siguiente arco", "Será el contacto para entrar al palacio",
        "Su muerte puede detonar una guerra entre facciones", "Puede convertirse en aliado si le ayudan con su deuda",
        "Es la víctima perfecta del villano principal", "Guarda un objeto que los jugadores necesitarán",
    )
}
