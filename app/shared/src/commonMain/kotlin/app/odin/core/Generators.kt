package app.odin.core

/** Los 7 generadores rápidos para el DM en mesa (diseño 6.8). */
enum class GeneratorKind(val label: String, val targetCategory: Category, val description: String) {
    NPC("NPC", Category.CHARACTER, "Personaje no jugador completo con rasgos, motivación y secreto."),
    TAVERN_SHOP("Tabernas y tiendas", Category.SHOP, "Local, dueño, ambiente, mercancía con precio y un objeto secreto."),
    PLACE("Lugares", Category.PLACE, "Nombre, tipo, rasgo distintivo, ambiente y secreto del lugar."),
    LOOT("Botín", Category.ITEM, "Tesoro u objeto inspirado en SRD 5.1 con rareza, valor y detalle."),
    ENCOUNTER("Encuentros", Category.NOTE, "Situación rápida en camino o mazmorra con complicación y pista."),
    RUMOR("Rumores", Category.NOTE, "Chisme de taberna con fuente, veracidad y a quién afecta."),
    HOOK("Ganchos", Category.QUEST, "Semilla de misión con patrón, objetivo, giro y recompensa."),
}

data class GenField(val key: String, val label: String, val multiline: Boolean = false)

data class GenState(
    val kind: GeneratorKind,
    val values: Map<String, String> = emptyMap(),
    val pinned: Set<String> = emptySet(),
    val seeds: Map<String, Int> = emptyMap(),
    /** Inventario estructurado de una tienda dinámica (con precios y objeto secreto). */
    val shopStock: List<ShopStockRow> = emptyList(),
)

/**
 * Generadores por campo con chincheta, dado individual y semilla propia (mismo sistema que [NpcGenerator]).
 * Listas propias del proyecto y referencias generales del SRD 5.1.
 */
object CampaignGenerators {
    fun fields(kind: GeneratorKind): List<GenField> = when (kind) {
        GeneratorKind.NPC -> listOf(
            GenField(NpcField.RACE.key, "Raza"),
            GenField(NpcField.GENDER.key, "Género"),
            GenField(NpcGenerator.NAME_KEY, "Nombre"),
            GenField(NpcField.AGE.key, "Edad"),
            GenField(NpcField.OCCUPATION.key, "Oficio"),
            GenField(NpcField.APPEARANCE.key, "Apariencia", multiline = true),
            GenField(NpcField.PERSONALITY.key, "Personalidad", multiline = true),
            GenField(NpcField.SPEECH.key, "Forma de hablar"),
            GenField(NpcField.MOTIVATION.key, "Motivación", multiline = true),
            GenField(NpcField.FEAR.key, "Su mayor miedo"),
            GenField(NpcField.SECRET.key, "Secreto que oculta", multiline = true),
            GenField(NpcField.FUTURE.key, "Relevancia a futuro", multiline = true),
        )
        GeneratorKind.TAVERN_SHOP -> listOf(
            GenField("shopType", "Tipo de local"),
            GenField("name", "Nombre del local"),
            GenField("owner", "Dueño o encargado"),
            GenField("vibe", "Ambiente y clientela", multiline = true),
            GenField("stock", "Especialidad o mercancía y precio", multiline = true),
            GenField("secretItem", "Objeto oculto o especial", multiline = true),
            GenField("rumor", "Chisme o problema del local", multiline = true),
        )
        GeneratorKind.PLACE -> listOf(
            GenField("placeType", "Tipo de lugar"),
            GenField("name", "Nombre"),
            GenField("landmark", "Rasgo distintivo", multiline = true),
            GenField("atmosphere", "Ambiente"),
            GenField("danger", "Peligro o tensión actual", multiline = true),
            GenField("secret", "Secreto del lugar", multiline = true),
        )
        GeneratorKind.LOOT -> listOf(
            GenField("rarity", "Rareza"),
            GenField("itemType", "Tipo"),
            GenField("name", "Objeto"),
            GenField("coins", "Monedas o valor"),
            GenField("detail", "Aspecto o marca", multiline = true),
            GenField("quirk", "Propiedad o peculiaridad", multiline = true),
        )
        GeneratorKind.ENCOUNTER -> listOf(
            GenField("terrain", "Entorno"),
            GenField("title", "Título"),
            GenField("foes", "Criaturas o grupo", multiline = true),
            GenField("activity", "Qué están haciendo", multiline = true),
            GenField("twist", "Giro o complicación", multiline = true),
            GenField("clue", "Botín o pista", multiline = true),
        )
        GeneratorKind.RUMOR -> listOf(
            GenField("source", "Quién lo cuenta"),
            GenField("title", "Tema"),
            GenField("rumor", "El rumor", multiline = true),
            GenField("truth", "Veracidad"),
            GenField("target", "A quién afecta"),
            GenField("consequence", "Qué pasa si investigan", multiline = true),
        )
        GeneratorKind.HOOK -> listOf(
            GenField("patron", "Patrón o detonante"),
            GenField("title", "Título de la misión"),
            GenField("goal", "Objetivo", multiline = true),
            GenField("location", "Lugar"),
            GenField("twist", "Giro inesperado", multiline = true),
            GenField("reward", "Recompensa"),
        )
    }

    fun initial(kind: GeneratorKind, seedFor: (String) -> Int = { newSeed() }): GenState =
        roll(GenState(kind), overwrite = true, only = null, seedFor = seedFor)

    fun togglePin(state: GenState, key: String): GenState =
        state.copy(pinned = if (key in state.pinned) state.pinned - key else state.pinned + key)

    fun setValue(state: GenState, key: String, value: String): GenState =
        state.copy(values = state.values + (key to value))

    /** Vuelve a tirar todos los campos sin chincheta, o solo [only] si se indica. */
    fun roll(
        state: GenState,
        overwrite: Boolean = true,
        only: String? = null,
        seedFor: (String) -> Int = { newSeed() },
    ): GenState {
        if (state.kind == GeneratorKind.NPC) {
            val profile = NpcProfile(
                fields = state.values.filterKeys { it != NpcGenerator.NAME_KEY },
                pinnedFields = state.pinned,
                seeds = state.seeds,
            )
            val res = NpcGenerator.fill(state.values[NpcGenerator.NAME_KEY].orEmpty(), profile, overwrite, only, seedFor)
            val next = res.profile.fields + (NpcGenerator.NAME_KEY to res.name)
            return state.copy(values = next, seeds = res.profile.seeds)
        }
        val values = state.values.toMutableMap()
        val seeds = state.seeds.toMutableMap()
        var nextStock = state.shopStock
        if (state.kind == GeneratorKind.TAVERN_SHOP) {
            val shopTypeField = "shopType"
            if ((only == null || only == shopTypeField) && shopTypeField !in state.pinned) {
                val cur = values[shopTypeField].orEmpty()
                if (cur.isBlank() || overwrite || only != null) {
                    val s = seedFor(shopTypeField)
                    seeds[shopTypeField] = s
                    values[shopTypeField] = SeededRandom(s).pick(ShopGenerator.shopTypes)
                }
            }
            val type = values[shopTypeField].orEmpty().ifBlank { ShopGenerator.shopTypes.first() }
            val rerollStock = (only == null || only == "stock" || only == "secretItem" || only == shopTypeField) &&
                ("stock" !in state.pinned || "secretItem" !in state.pinned)
            if (rerollStock || nextStock.isEmpty()) {
                val stockSeed = seedFor("stock")
                seeds["stock"] = stockSeed
                val generated = ShopGenerator.generateStock(type, stockSeed)
                val keepRegular = "stock" in state.pinned && nextStock.any { !it.secret }
                val keepSecret = "secretItem" in state.pinned && nextStock.any { it.secret }
                val merged = (if (keepRegular) nextStock.filterNot { it.secret } else generated.filterNot { it.secret }) +
                    (if (keepSecret) nextStock.filter { it.secret } else generated.filter { it.secret })
                nextStock = merged
                if (!keepRegular) values["stock"] = ShopGenerator.formatStockSummary(merged)
                if (!keepSecret) values["secretItem"] = ShopGenerator.formatSecretSummary(merged)
            }
            for (f in fields(state.kind)) {
                if (f.key == shopTypeField || f.key == "stock" || f.key == "secretItem") continue
                if (only != null && f.key != only) continue
                if (f.key in state.pinned) continue
                val current = values[f.key].orEmpty()
                if (current.isNotBlank() && !overwrite && only == null) continue
                val seed = seedFor(f.key)
                seeds[f.key] = seed
                values[f.key] = rollShop(f.key, SeededRandom(seed), values)
            }
            return state.copy(values = values, seeds = seeds, shopStock = nextStock)
        }
        for (f in fields(state.kind)) {
            if (only != null && f.key != only) continue
            if (f.key in state.pinned) continue
            val current = values[f.key].orEmpty()
            if (current.isNotBlank() && !overwrite && only == null) continue
            val seed = seedFor(f.key)
            seeds[f.key] = seed
            values[f.key] = rollField(state.kind, f.key, SeededRandom(seed), values)
        }
        return state.copy(values = values, seeds = seeds, shopStock = nextStock)
    }

    /** Convierte el resultado actual en una ficha lista para guardar en la campaña. */
    fun toEntry(state: GenState, now: Long = nowMillis()): Entry {
        val v = state.values
        val id = newId("e")
        return when (state.kind) {
            GeneratorKind.NPC -> {
                val name = v[NpcGenerator.NAME_KEY].orEmpty().ifBlank { "NPC sin nombre" }
                val profile = NpcProfile(
                    fields = v.filterKeys { it != NpcGenerator.NAME_KEY && it.isNotBlank() },
                    pinnedFields = state.pinned,
                    seeds = state.seeds,
                )
                Entry(
                    id = id,
                    category = Category.CHARACTER,
                    name = name,
                    summary = listOfNotNull(profile.get(NpcField.RACE).ifBlank { null }, profile.get(NpcField.OCCUPATION).ifBlank { null }).joinToString(" · "),
                    npc = profile,
                    updatedAt = now,
                )
            }
            GeneratorKind.TAVERN_SHOP -> Entry(
                id = id,
                category = Category.SHOP,
                name = v["name"].orEmpty().ifBlank { "Tienda sin nombre" },
                summary = listOfNotNull(v["shopType"]?.ifBlank { null }, v["owner"]?.ifBlank { null }).joinToString(" · "),
                body = formatBody(state),
                inventory = Inventory(items = ShopGenerator.toInventoryItems(state.shopStock)),
                tags = listOf(v["shopType"].orEmpty().lowercase()).filter { it.isNotBlank() },
                updatedAt = now,
            )
            GeneratorKind.PLACE -> Entry(
                id = id,
                category = Category.PLACE,
                name = v["name"].orEmpty().ifBlank { "Lugar sin nombre" },
                summary = listOfNotNull(v["placeType"]?.ifBlank { null }, v["atmosphere"]?.ifBlank { null }).joinToString(" · "),
                body = formatBody(state),
                tags = listOfNotNull(v["placeType"]?.lowercase()?.ifBlank { null }),
                updatedAt = now,
            )
            GeneratorKind.LOOT -> {
                val rarity = Rarity.entries.firstOrNull { it.label.equals(v["rarity"], ignoreCase = true) } ?: Rarity.COMMON
                val itemType = ItemType.entries.firstOrNull { it.label.equals(v["itemType"], ignoreCase = true) } ?: ItemType.TREASURE
                Entry(
                    id = id,
                    category = Category.ITEM,
                    name = v["name"].orEmpty().ifBlank { "Objeto sin nombre" },
                    summary = listOfNotNull(rarity.label, v["coins"]?.ifBlank { null }).joinToString(" · "),
                    body = formatBody(state),
                    item = ItemProfile(
                        type = itemType,
                        rarity = rarity,
                        price = v["coins"].orEmpty(),
                        properties = v["quirk"].orEmpty(),
                        description = listOfNotNull(v["detail"]?.ifBlank { null }, v["quirk"]?.ifBlank { null }).joinToString("\n"),
                    ),
                    tags = listOf("botín"),
                    updatedAt = now,
                )
            }
            GeneratorKind.ENCOUNTER -> Entry(
                id = id,
                category = Category.NOTE,
                name = v["title"].orEmpty().ifBlank { "Encuentro rápido" },
                summary = listOfNotNull(v["terrain"]?.ifBlank { null }, v["foes"]?.ifBlank { null }).joinToString(" · "),
                body = formatBody(state),
                tags = listOf("encuentro"),
                updatedAt = now,
            )
            GeneratorKind.RUMOR -> Entry(
                id = id,
                category = Category.NOTE,
                name = v["title"].orEmpty().ifBlank { "Rumor de taberna" },
                summary = listOfNotNull(v["truth"]?.ifBlank { null }, v["source"]?.ifBlank { null }).joinToString(" · "),
                body = formatBody(state),
                tags = listOf("rumor"),
                updatedAt = now,
            )
            GeneratorKind.HOOK -> Entry(
                id = id,
                category = Category.QUEST,
                name = v["title"].orEmpty().ifBlank { "Misión nueva" },
                summary = listOfNotNull(v["patron"]?.ifBlank { null }, v["reward"]?.ifBlank { null }).joinToString(" · "),
                body = formatBody(state),
                tags = listOf("gancho"),
                updatedAt = now,
            )
        }
    }

    private fun formatBody(state: GenState): String = fields(state.kind)
        .mapNotNull { f -> state.values[f.key]?.trim()?.takeIf { it.isNotBlank() }?.let { "**${f.label}:** $it" } }
        .joinToString("\n\n")

    private fun rollField(kind: GeneratorKind, key: String, r: SeededRandom, ctx: Map<String, String>): String = when (kind) {
        GeneratorKind.TAVERN_SHOP -> rollShop(key, r, ctx)
        GeneratorKind.PLACE -> rollPlace(key, r, ctx)
        GeneratorKind.LOOT -> rollLoot(key, r, ctx)
        GeneratorKind.ENCOUNTER -> rollEncounter(key, r, ctx)
        GeneratorKind.RUMOR -> rollRumor(key, r)
        GeneratorKind.HOOK -> rollHook(key, r)
        GeneratorKind.NPC -> ""
    }

    private fun rollShop(key: String, r: SeededRandom, ctx: Map<String, String>): String {
        val type = ctx["shopType"].orEmpty()
        return when (key) {
            "shopType" -> r.pick(shopTypes)
            "name" -> when (type) {
                "Taberna", "Posada" -> "${r.pick(tavernAdj)} ${r.pick(tavernNoun)}"
                "Herrería" -> "Forja ${r.pick(forgeNames)}"
                "Boticario" -> "Botica ${r.pick(apothecaryNames)}"
                "Panadería" -> "Horno ${r.pick(bakeryNames)}"
                else -> "Casa ${r.pick(shopNames)}"
            }
            "owner" -> "${ShopGenerator.vendorTitle(type)}: ${r.pick(ownerFirst)} ${r.pick(ownerLast)}, ${r.pick(ownerQuirks)}"
            "vibe" -> r.pick(shopVibes)
            "stock" -> when (type) {
                "Taberna", "Posada" -> "${r.pick(tavernMenu)} (${r.int(2, 8)} pp) · Cuarto privado (${r.int(5, 15)} pp)"
                "Herrería" -> "${r.pick(smithStock)} (${r.int(8, 45)} po) · Afilado y reparación (${r.int(1, 5)} po)"
                "Boticario" -> "${r.pick(potionStock)} (${r.int(15, 65)} po) · Ungüento común (${r.int(3, 12)} po)"
                "Panadería" -> "${r.pick(bakeryStock)} (${r.int(1, 4)} po) · Hogaza de viaje (${r.int(2, 6)} pp)"
                else -> "${r.pick(generalStock)} (${r.int(5, 35)} po)"
            }
            "secretItem" -> when (type) {
                "Panadería" -> "Un pan trenzado con harina lunar que quita 1 nivel de agotamiento (${r.int(35, 80)} po, solo a conocidos)."
                "Herrería" -> "Una daga de plata fría escondida bajo el yunque, eficaz contra espectros (${r.int(90, 180)} po)."
                "Boticario" -> "Un frasco sin etiqueta que concede visión en la oscuridad por 1 hora (${r.int(60, 120)} po)."
                else -> r.pick(secretShopItems)
            }
            "rumor" -> r.pick(shopRumors)
            else -> ""
        }
    }

    private fun rollPlace(key: String, r: SeededRandom, ctx: Map<String, String>): String {
        val type = ctx["placeType"].orEmpty()
        return when (key) {
            "placeType" -> r.pick(placeTypes)
            "name" -> {
                val prefix = when (type) {
                    "Puerto" -> r.pick(listOf("Puerto", "Cala", "Bahía", "Muelle"))
                    "Fortaleza" -> r.pick(listOf("Bastión", "Fuerte", "Torreón", "Alcázar"))
                    "Bosque" -> r.pick(listOf("Bosque", "Espesura", "Arboleda", "Senda"))
                    "Ruinas" -> r.pick(listOf("Ruinas de", "Tumba de", "Restos de", "Cripta de"))
                    "Montaña" -> r.pick(listOf("Pico", "Paso", "Cumbre", "Sierra"))
                    else -> r.pick(listOf("Villa", "Aldea", "Valle", "Paso", "Monte", "Roca"))
                }
                "$prefix ${r.pick(placeSuffixes)}"
            }
            "landmark" -> r.pick(placeLandmarks)
            "atmosphere" -> r.pick(placeAtmospheres)
            "danger" -> r.pick(placeDangers)
            "secret" -> r.pick(placeSecrets)
            else -> ""
        }
    }

    private fun rollLoot(key: String, r: SeededRandom, ctx: Map<String, String>): String {
        val rarity = ctx["rarity"].orEmpty()
        return when (key) {
            "rarity" -> r.pick(listOf("Común", "Común", "Poco común", "Poco común", "Raro", "Muy raro"))
            "itemType" -> r.pick(listOf("Arma", "Armadura", "Poción", "Anillo", "Objeto maravilloso", "Tesoro", "Pergamino"))
            "name" -> when (ctx["itemType"]) {
                "Arma" -> "${r.pick(srdWeapons)} ${r.pick(lootSuffixes)}"
                "Armadura" -> "${r.pick(srdArmors)} ${r.pick(lootSuffixes)}"
                "Poción" -> r.pick(lootPotions)
                "Pergamino" -> "Pergamino de ${r.pick(srdSpells)}"
                else -> r.pick(lootTreasures)
            }
            "coins" -> when (rarity) {
                "Común" -> "${r.int(5, 35)} po y ${r.int(10, 60)} pp"
                "Poco común" -> "${r.int(60, 220)} po"
                "Raro" -> "${r.int(350, 1200)} po"
                "Muy raro" -> "${r.int(1800, 5000)} po"
                else -> "${r.int(10, 50)} po"
            }
            "detail" -> r.pick(lootDetails)
            "quirk" -> r.pick(lootQuirks)
            else -> ""
        }
    }

    private fun rollEncounter(key: String, r: SeededRandom, ctx: Map<String, String>): String = when (key) {
        "terrain" -> r.pick(terrains)
        "title" -> "${r.pick(encounterTitles)} en ${ctx["terrain"].orEmpty().lowercase().ifBlank { "el camino" }}"
        "foes" -> r.pick(srdEncounterFoes)
        "activity" -> r.pick(encounterActivities)
        "twist" -> r.pick(encounterTwists)
        "clue" -> r.pick(encounterClues)
        else -> ""
    }

    private fun rollRumor(key: String, r: SeededRandom): String = when (key) {
        "source" -> r.pick(rumorSources)
        "title" -> r.pick(rumorTitles)
        "rumor" -> r.pick(rumorTexts)
        "truth" -> r.pick(listOf("Verdadero", "Media verdad", "Exagerado", "Falso (trampa)"))
        "target" -> r.pick(rumorTargets)
        "consequence" -> r.pick(rumorConsequences)
        else -> ""
    }

    private fun rollHook(key: String, r: SeededRandom): String = when (key) {
        "patron" -> r.pick(hookPatrons)
        "title" -> r.pick(hookTitles)
        "goal" -> r.pick(hookGoals)
        "location" -> "${r.pick(listOf("Las ruinas de", "El puerto de", "La torre de", "Los túneles bajo"))} ${r.pick(placeSuffixes)}"
        "twist" -> r.pick(hookTwists)
        "reward" -> "${r.int(80, 450)} po y ${r.pick(hookExtraRewards)}"
        else -> ""
    }

    // Listas propias del proyecto y referencias SRD 5.1
    private val shopTypes = listOf("Taberna", "Posada", "Herrería", "Boticario", "Panadería", "Tienda general", "Casa de empeño", "Librería arcana")
    private val tavernAdj = listOf("El Ciervo", "La Campana", "El Farol", "La Bota", "El Cuervo", "El Ancla", "La Espiga")
    private val tavernNoun = listOf("Dormido", "de Bronce", "Roto", "del Norte", "Cantor", "de Sal", "Torcido")
    private val forgeNames = listOf("del Yunque Gris", "de los Tres Martillos", "Hierro Vivo", "Brasa Alta", "del Dragón Ciego")
    private val apothecaryNames = listOf("de la Raíz Negra", "del Búho Blanco", "El Mortero de Jade", "Hierba y Ceniza")
    private val bakeryNames = listOf("de la Espiga Dorada", "del Molino Viejo", "Corteza Tibia", "Harina y Miel")
    private val shopNames = listOf("del Viajero", "de los Mil Clavos", "Balanza Justa", "El Cofre Abierto", "Piedra y Cuerda")
    private val ownerFirst = listOf("Bram", "Mireya", "Tadeo", "Oskar", "Salma", "Garrick", "Nadia", "Félix")
    private val ownerLast = listOf("Piedradura", "del Muelle", "Cenicero", "Hojalata", "Vientobajo", "Robles")
    private val ownerQuirks = listOf("siempre limpia un vaso", "anota todo en un libro grasiento", "habla con su gato", "regatea por deporte", "mira la puerta cada minuto")
    private val shopVibes = listOf(
        "Cálido y ruidoso, huele a leña húmeda y guiso de cordero.",
        "Silencioso y polvoriento; cada paso hace crujir las tablas.",
        "Lleno de marineros y mercenarios jugando a los dados en el rincón.",
        "Pulcro y elegante, con música suave y guardias discretos en la entrada.",
        "Caótico, con estantes hasta el techo y cosas colgando de vigas.",
    )
    private val tavernMenu = listOf("Estofado de jabalí con pan negro", "Cerveza negra especiada", "Vino dulce de la sierra", "Caldo picante de pescado")
    private val smithStock = listOf("Espada corta bien templada", "Escudo reforzado de roble", "Hacha de mano equilibrada", "Cota de malla reparada")
    private val potionStock = listOf("Poción de curación", "Antídoto contra veneno común", "Aceite para pulir armas", "Incienso calmante")
    private val bakeryStock = listOf("Pan especiado de miel", "Empanada de carne y cebolla", "Galletas de ración para 5 días", "Tarta de frutos rojos")
    private val generalStock = listOf("Cuerda de seda (50 pies)", "Linterna sorda con aceite", "Juego de ganzúas discretas", "Capa impermeable encerada")
    private val secretShopItems = listOf(
        "Un mapa viejo de túneles bajo la ciudad guardado en un doble fondo.",
        "Un anillo de sello robado de una casa noble caída.",
        "Una llave de latón que vibra cerca de cerraduras mágicas.",
        "Un diario cifrado que dejó un aventurero que nunca volvió a pagar su cuenta.",
    )
    private val shopRumors = listOf(
        "Un cobrador del gremio local viene mañana por una deuda atrasada.",
        "Desaparecen provisiones del sótano cada luna nueva.",
        "Un cliente habitual dejó una caja cerrada y pidió que nadie la abra.",
        "La guardia busca a alguien que cenó aquí anoche.",
    )

    private val placeTypes = listOf("Pueblo", "Ciudad", "Puerto", "Fortaleza", "Bosque", "Ruinas", "Montaña", "Templo")
    private val placeSuffixes = listOf("Gris", "del Alba", "Ceniza", "Hondo", "Bruma", "Escarcha", "de Sal", "Piedra Alta", "Largo", "Ocaso", "Cuervo", "de Hierro")
    private val placeLandmarks = listOf(
        "Un puente de piedra partido a la mitad y reparado con madera.",
        "Una estatua enorme sin cabeza en la plaza principal.",
        "Un faro apagado que a veces enciende solo en noches de tormenta.",
        "Árboles de corteza plateada que zumban con el viento.",
        "Murallas cubiertas de enredaderas rojas y marcas de asedio.",
    )
    private val placeAtmospheres = listOf("Próspero pero tenso", "Aislado y desconfiado", "Festivo y caótico", "Decadente y melancólico", "Militarizado y vigilado")
    private val placeDangers = listOf(
        "Bandidos cobran peaje en el único camino de entrada.",
        "Una plaga leve mantiene las puertas cerradas al anochecer.",
        "Dos facciones locales están a punto de irse a las armas.",
        "Bestias nocturnas merodean los alrededores desde hace una semana.",
    )
    private val placeSecrets = listOf(
        "Debajo de la plaza hay catacumbas selladas con runas antiguas.",
        "El líder local responde en secreto a una potencia extranjera.",
        "El agua del pozo central tiene un rastro débil de magia ilusoria.",
        "Un contrabandista famoso vive aquí bajo identidad falsa.",
    )

    private val srdWeapons = listOf("Daga", "Espada corta", "Espada larga", "Hacha de batalla", "Arco largo", "Maza", "Lanza")
    private val srdArmors = listOf("Armadura de cuero", "Camisote de malla", "Escudo", "Coraza")
    private val srdSpells = listOf("Identificar", "Curar heridas", "Paso brumoso", "Detectar magia", "Invisibilidad", "Escudo")
    private val lootSuffixes = listOf("de acero azulado", "grabada con runas viejas", "de empuñadura de hueso", "equilibrada a mano", "con sello de gremio")
    private val lootPotions = listOf("Poción de curación", "Poción de trepar", "Poción de respiración acuática", "Poción de resistencia al fuego")
    private val lootTreasures = listOf("Cáliz de plata repujada", "Broche de ámbar con insecto", "Brújula de latón antiguo", "Amuleto de jade tallado", "Anillo de sello real")
    private val lootDetails = listOf(
        "Lleva grabadas las iniciales de una casa noble olvidada.",
        "Está manchado de hollín pero no tiene un solo rasguño.",
        "Pesa menos de lo que aparenta y se siente frío al tacto.",
        "Viene envuelto en terciopelo raído con olor a sal marina.",
    )
    private val lootQuirks = listOf(
        "Brilla tenuemente cuando hay muertos vivientes cerca.",
        "Siempre cae apuntando al norte si se suelta al suelo.",
        "Produce un leve zumbido en presencia de mentiras.",
        "Se limpia solo de sangre y barro al amanecer.",
        "Un coleccionista local pagaría el doble por recuperarlo.",
    )

    private val terrains = listOf("Camino real", "Bosque cerrado", "Pantano", "Ruinas", "Montaña", "Callejón urbano", "Costa rocosa")
    private val encounterTitles = listOf("Emboscada", "Cruce tenso", "Caravana varada", "Rastro fresco", "Disputa armada", "Patrulla inesperada")
    private val srdEncounterFoes = listOf(
        "4 bandidos y 1 capitán discutiendo por un cofre",
        "6 goblins con un lobo encadenado",
        "3 esqueletos custodiando un altar derruido",
        "2 osos lechuza territoriales cerca de su guarida",
        "Una patrulla de 4 guardias buscando a un fugitivo",
        "5 cultistas realizando un círculo de sal",
    )
    private val encounterActivities = listOf(
        "Están repartiendo un botín recién robado sin poner vigías.",
        "Intentan sacar una carreta atascada antes de que caiga la noche.",
        "Rodean a un viajero herido que todavía sostiene una carta sellada.",
        "Buscan algo perdido entre los escombros con antorchas.",
    )
    private val encounterTwists = listOf(
        "Empieza una lluvia torrencial que apaga llamas y vuelve resbaloso el suelo.",
        "Uno de los enemigos intenta rendirse y ofrece información si lo dejan vivir.",
        "Hay un tercero observando desde arriba esperando a que se debiliten.",
        "El terreno cede y abre una grieta hacia un sótano antiguo.",
    )
    private val encounterClues = listOf(
        "Una carta con sello roto que menciona una cita mañana en la ciudad.",
        "Un mapa tosco con tres cruces marcadas cerca del río.",
        "Una insignia de facción que no debería estar en esta región.",
        "Una bolsa con monedas extranjeras y una llave numerada.",
    )

    private val rumorSources = listOf("Un tabernero nervioso", "Un niño mensajero", "Una guardia fuera de servicio", "Un mercader borracho", "Una anciana en el mercado")
    private val rumorTitles = listOf("Luces en el torreón", "El barco fantasma", "Desapariciones en el muelle", "La deuda del alcalde", "Bestia en el camino")
    private val rumorTexts = listOf(
        "Dicen que en el torreón abandonado se ven luces verdes después de medianoche.",
        "Aseguran que un barco llegó sin tripulación y la guardia cerró el muelle.",
        "Cuentan que alguien está comprando todas las armas de plata de la comarca.",
        "Murmuran que el magistrado recibe cartas de una facción prohibida.",
        "Juraron ver a un muerto caminando cerca del cementerio viejo.",
    )
    private val rumorTargets = listOf("La guardia local", "El gremio de mercaderes", "Una familia noble", "El templo del Alba", "Los viajeros del camino norte")
    private val rumorConsequences = listOf(
        "Lleva directamente a un escondite vigilado con pistas del arco actual.",
        "Alguien les ofrece dinero para que dejen de hacer preguntas.",
        "Descubren que el rumor encubre un robo mucho más grande.",
        "Un testigo clave acepta hablar con ellos en secreto.",
    )

    private val hookPatrons = listOf("Un mercader desesperado", "Una sacerdotisa herida", "Un noble en apuros", "Un cartel de recompensa", "Un viejo amigo del grupo")
    private val hookTitles = listOf("La carga perdida", "Rescate antes del alba", "El sello robado", "Silencio en la mina", "Escolta a contrarreloj")
    private val hookGoals = listOf(
        "Recuperar un cofre robado antes de que salga del puerto esta noche.",
        "Encontrar a una expedición que dejó de enviar señales hace tres días.",
        "Escoltar a un testigo incómodo hasta la capital sin llamar la atención.",
        "Investigar por qué los mineros abandonaron el nivel inferior de golpe.",
    )
    private val hookTwists = listOf(
        "Quien contrata al grupo omitió que el objeto en realidad pertenece a otra facción.",
        "La persona desaparecida no fue secuestrada: huyó por voluntad propia.",
        "El verdadero culpable es alguien que acompaña o ayudó al grupo al inicio.",
        "Hay un segundo grupo de mercenarios buscando exactamente lo mismo.",
    )
    private val hookExtraRewards = listOf("un favor político", "alojamiento y suministros gratis", "un mapa a unas ruinas cercanas", "acceso a la biblioteca privada")
}
