package app.odin.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Lee el JSON de una ficha de Nivel 20 (la dirección del personaje + ".json", guardada por el usuario
 * con su propia sesión) y lo convierte en una mini hoja. El formato no está documentado, así que el lector
 * es tolerante: prueba varios nombres por campo y devuelve la lista de lo que no encontró.
 */
object Nivel20Import {
    data class Result(
        val name: String,
        val race: String,
        val stats: StatBlock,
        val notes: Map<String, String>,
        val missing: List<String>,
        /** Nombre del jugador tal como lo guarda Nivel 20 (vacío si no viene). */
        val player: String,
        /** Nombres de los objetos tal como vienen: primero los grupos del JSON, luego `equipment`. */
        val items: List<Pair<String, Int>>,
        /** Las monedas de oro que diga `equipment` ("oro: 610" o "po: 610"), o null si no viene. */
        val gold: Int?,
        /** La hoja completa. El nombre del jugador y la raza van aparte, en [player] y [race]. */
        val sheet: Sheet = Sheet(),
        /** Detalle de cada objeto de `items` (llave: nombre en minúsculas) y si va equipado. */
        val gear: Map<String, Pair<ItemProfile, Boolean>> = emptyMap(),
        /** El texto de `equipment` tal cual, para "Otras posesiones". */
        val equipmentText: String = "",
    )

    /** Clases, trasfondo, habilidades, rasgos y conjuros de la hoja. Todo opcional. */
    data class Sheet(
        val classes: List<ClassLevel> = emptyList(),
        val background: String = "",
        val backgroundText: String = "",
        val alignment: String = "",
        val xp: Int = 0,
        val age: String = "",
        val languages: String = "",
        val appearance: String = "",
        val story: String = "",
        val proficiencyBonus: Int? = null,
        val skills: Map<String, Proficiency> = emptyMap(),
        val skillOverrides: Map<String, Int> = emptyMap(),
        val features: List<Feature> = emptyList(),
        val spellcasting: Spellcasting? = null,
        val saveOverrides: Map<String, Int> = emptyMap(),
        val otherProficiencies: List<String> = emptyList(),
    )

    private val json = Json { ignoreUnknownKeys = true }

    private val abilityKeys = mapOf(
        Ability.STR to "fue", Ability.DEX to "des", Ability.CON to "con",
        Ability.INT to "int", Ability.WIS to "sab", Ability.CHA to "car",
    )

    fun parse(text: String): Result {
        val root = try {
            json.parseToJsonElement(text).jsonObject
        } catch (e: Exception) {
            throw IllegalArgumentException("El archivo no es JSON válido")
        }
        val h = (root["printable_hash"] as? JsonObject) ?: root
        val info = h.obj("info") ?: throw IllegalArgumentException("No parece una ficha compatible: falta \"info\"")
        val missing = mutableListOf<String>()

        val name = info.str("name") ?: "Sin nombre".also { missing += "nombre" }
        val race = info.str("race_name") ?: info.str("race") ?: "".also { missing += "raza" }
        val hp = info.int("hit_points") ?: 1.also { missing += "PG" }
        val level = info.str("level_desc") ?: info.int("level")?.toString() ?: ""
        val ac = h.obj("armor")?.let { it.int("normal") ?: it.int("total") } ?: 10.also { missing += "CA" }
        val speedNum = h.obj("speed")?.let { it.int("total") ?: it.int("total_value") } ?: info.int("speed")
        val speed = speedNum?.let { "$it pies" } ?: "30 pies".also { missing += "velocidad" }

        val abilities = mutableMapOf<String, Int>()
        val abilityObj = h.obj("ability")
        for ((ab, key) in abilityKeys) {
            val v = abilityObj?.get(key)?.let { scoreOf(it) }
            if (v == null) missing += ab.short
            abilities[ab.key] = v ?: 10
        }
        val saves = mutableSetOf<String>()
        h.obj("saving_throw")?.let { st ->
            for ((ab, key) in abilityKeys) {
                val o = st.obj(key) ?: continue
                val prof = o.bool("proficient") ?: (o.str("proficiency")?.let { it != "none" && it.isNotBlank() })
                if (prof == true) saves += ab.key
            }
        }
        val attacks = (h["attacks"] as? JsonArray).orEmpty().mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val n = o.str("name") ?: return@mapNotNull null
            val bonus = o.int("attack_bonus") ?: o.int("bonus") ?: o.int("hit")
            val dmg = o.str("damage") ?: o.str("damage_desc") ?: o.str("dice") ?: ""
            Attack(n, bonus?.let(::formatModifier) ?: (o.str("attack") ?: ""), dmg)
        }
        val fields = h.obj("fields")
        val notes = buildMap {
            fields?.str("alineamiento")?.let { put("Alineamiento", it) }
            fields?.str("apariencia")?.let { put("Apariencia", it) }
            fields?.str("edad")?.let { put("Edad", it) }
            fields?.str("historia")?.let { put("Historia", it) }
            fields?.str("idiomas")?.let { put("Idiomas", it) }
            fields?.str("notas")?.let { put("Notas", it) }
        }.filterValues { it.isNotBlank() }

        val player = info.str("player") ?: ""
        val items = itemNames(listOf(h, info, root))
        val equipment = listOfNotNull(h, info, root, h.obj("fields"), info.obj("fields"), root.obj("fields"))
            .firstNotNullOfOrNull { it.str("equipment") }
            .orEmpty()
        val (equipmentItems, gold) = parseEquipment(equipment)
        val sheet = readSheet(h, fields)

        val stats = StatBlock(
            armorClass = ac,
            hitPoints = hp,
            speed = speed,
            level = level,
            abilities = abilities,
            savingThrows = saves,
            attacks = attacks,
            source = "nivel20",
        )
        return Result(name, race, stats, notes, missing, player, items.map { it to 1 } + equipmentItems, gold, sheet, readGear(h), equipment.trim())
    }

    /** Bloques de la hoja completa: clases, trasfondo, habilidades, rasgos y conjuros. */
    private fun readSheet(h: JsonObject, fields: JsonObject?): Sheet {
        val background = h.obj("background")
        val skillObj = h.obj("skill")
        val skills = buildMap {
            if (skillObj != null) for (skill in Skill.entries) {
                when (skillObj.obj(skill.key)?.str("proficiency")?.lowercase()) {
                    "proficient" -> put(skill.key, Proficiency.PROFICIENT)
                    "expertise" -> put(skill.key, Proficiency.EXPERTISE)
                }
            }
        }
        val overrides = buildMap {
            if (skillObj != null) for (skill in Skill.entries) {
                skillObj.obj(skill.key)?.int("total")?.let { put(skill.key, it) }
            }
        }
        val features = buildList {
            (h["race_feats"] as? JsonArray).orEmpty().forEach { el -> feat(el, "Raza")?.let(::add) }
            (h["feats"] as? JsonArray).orEmpty().forEach { el -> feat(el, "Dote")?.let(::add) }
            (h["professions"] as? JsonArray).orEmpty().forEach { el ->
                val profession = el as? JsonObject ?: return@forEach
                val source = profession.str("name")?.trim().orEmpty()
                (profession["feats"] as? JsonArray).orEmpty().forEach { f -> feat(f, source)?.let(::add) }
            }
        }
        return Sheet(
            classes = (h["professions"] as? JsonArray).orEmpty().mapNotNull { el ->
                val o = el as? JsonObject ?: return@mapNotNull null
                val name = o.str("name")?.trim().orEmpty()
                if (name.isEmpty()) return@mapNotNull null
                ClassLevel(name, o.int("level") ?: 1, o.str("archetype_name")?.trim().orEmpty())
            },
            background = background?.str("name")?.trim().orEmpty(),
            backgroundText = background?.str("description")?.trim().orEmpty(),
            alignment = fields?.str("alineamiento")?.trim().orEmpty(),
            xp = intFrom(fields?.str("puntos_de_experiencia")) ?: 0,
            age = fields?.str("edad")?.trim().orEmpty(),
            languages = fields?.str("idiomas")?.trim().orEmpty(),
            appearance = fields?.str("apariencia")?.trim().orEmpty(),
            story = fields?.str("historia")?.trim().orEmpty(),
            proficiencyBonus = h.obj("proficiency")?.int("proficient"),
            skills = skills,
            skillOverrides = overrides,
            features = features,
            spellcasting = readCasting(h),
            saveOverrides = buildMap {
                val st = h.obj("saving_throw") ?: return@buildMap
                for ((ab, key) in abilityKeys) st.obj(key)?.int("total")?.let { put(ab.key, it) }
            },
            otherProficiencies = h.obj("proficiencies")?.let { pr ->
                listOf("item_groups", "items").flatMap { k -> (pr.obj(k)?.get("proficient") as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() } }
                    .filter { it.isNotEmpty() }.distinct()
            }.orEmpty(),
        )
    }

    /** `items` por grupo: cada objeto con su tipo, ranura, ataque, daño, CA, etiquetas y si va equipado. */
    private fun readGear(h: JsonObject): Map<String, Pair<ItemProfile, Boolean>> {
        val groups = h.obj("items") ?: return emptyMap()
        val out = LinkedHashMap<String, Pair<ItemProfile, Boolean>>()
        for ((groupKey, list) in groups) {
            for (el in (list as? JsonArray).orEmpty()) {
                val o = el as? JsonObject ?: continue
                val name = o.str("name")?.trim().orEmpty()
                if (name.isEmpty()) continue
                val group = o.str("group")?.trim().orEmpty()
                val attack = o.obj("attack")
                val damage = attack?.obj("damage")
                val toHit = attack?.obj("to_hit")?.int("value")
                val type = when {
                    groupKey.startsWith("arma") && !groupKey.startsWith("armadura") -> ItemType.WEAPON
                    groupKey.startsWith("armadura") || group.startsWith("Armadura") || group == "Escudo" -> ItemType.ARMOR
                    else -> ItemType.GEAR
                }
                val profile = ItemProfile(
                    type = type,
                    category = group,
                    slot = o.str("slot")?.trim().orEmpty(),
                    range = attack?.str("range")?.trim().orEmpty(),
                    attackBonus = if (attack != null && toHit != null) formatModifier(toHit) else "",
                    damage = damage?.str("value")?.trim().orEmpty(),
                    damageType = damage?.str("type")?.trim().orEmpty(),
                    versatile = o.obj("fields")?.str("versatil")?.trim().orEmpty(),
                    armorClass = o.obj("armor")?.str("value")?.trim().orEmpty(),
                    description = o.str("description")?.trim().orEmpty(),
                    tags = (o["tags"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }.filter { it.isNotEmpty() },
                )
                out[name.lowercase()] = profile to (o.str("location") == "equipped")
            }
        }
        return out
    }

    private fun feat(el: JsonElement, source: String): Feature? {
        val o = el as? JsonObject ?: return null
        val name = o.str("name")?.trim().orEmpty()
        if (name.isEmpty()) return null
        return Feature(name, source, o.str("description")?.trim().orEmpty())
    }

    /**
     * `spell_books[]` trae los conjuros como pares nivel → lista; el CD y el ataque salen del primer libro.
     * `resources.spell_slots` son los espacios máximos por nivel.
     */
    private fun readCasting(h: JsonObject): Spellcasting? {
        val books = (h["spell_books"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
        val spells = mutableListOf<Spell>()
        for (book in books) {
            val bookSource = book.str("profession_name")?.trim().orEmpty()
            val groups = book["spells"] as? JsonArray ?: continue
            for (group in groups) {
                val pair = group as? JsonArray ?: continue
                val groupLevel = (pair.getOrNull(0) as? JsonPrimitive)?.intOrNull
                val list = pair.getOrNull(1) as? JsonArray ?: continue
                for (el in list) {
                    val o = el as? JsonObject ?: continue
                    val name = o.str("name")?.trim().orEmpty()
                    if (name.isEmpty()) continue
                    spells += Spell(
                        name = name,
                        level = o.int("level") ?: groupLevel ?: 0,
                        text = o.str("description") ?: "",
                        source = o.str("profession_name")?.trim()?.ifBlank { bookSource } ?: bookSource,
                        prepared = o.bool("prepared") ?: false,
                        castingTime = o.str("short_casting_time") ?: "",
                        range = o.str("range") ?: "",
                        duration = o.str("duration") ?: "",
                        school = o.str("spell_school_name")?.trim().orEmpty(),
                        components = o.str("short_components")?.trim().orEmpty(),
                        ritual = o.bool("ritual") ?: false,
                    )
                }
            }
        }
        val slots = buildMap {
            val slotObj = h.obj("resources")?.obj("spell_slots") ?: return@buildMap
            for ((key, value) in slotObj) {
                val level = key.toIntOrNull() ?: continue
                val count = (value as? JsonPrimitive)?.intOrNull ?: continue
                if (level >= 0 && count > 0) put(level, count)
            }
        }
        val first = books.firstOrNull()
        val saveDc = first?.int("spell_save_dc")
        val attack = first?.int("spell_attack_bonus")
        val classes = books.mapNotNull { b ->
            val n = b.str("profession_name")?.trim().orEmpty()
            if (n.isEmpty()) null
            else ClassCasting(n, b.str("spell_ability_name")?.trim().orEmpty(), b.int("spell_save_dc"), b.int("spell_attack_bonus"), b.int("known_spells"), b.int("prepared_spells"))
        }
        if (spells.isEmpty() && slots.isEmpty() && saveDc == null && attack == null) return null
        return Spellcasting(saveDc = saveDc, attackBonus = attack, slots = slots, spells = spells, classes = classes)
    }

    private fun intFrom(text: String?): Int? = text?.filter { it.isDigit() }?.toIntOrNull()

    /** Los objetos vienen en un objeto de grupos (`"armas": [...]`, etc.); cada uno trae `"name"`. */
    private fun itemNames(objects: List<JsonObject>): List<String> {
        for (o in objects) {
            val el = o["items"] ?: continue
            val names = when (el) {
                is JsonArray -> el.mapNotNull { (it as? JsonObject)?.str("name") }
                is JsonObject -> el.values.flatMap { g ->
                    when (g) {
                        is JsonArray -> g.mapNotNull { (it as? JsonObject)?.str("name") }
                        is JsonObject -> listOfNotNull(g.str("name"))
                        else -> emptyList()
                    }
                }
                else -> emptyList()
            }
            return names.map { it.trim() }.filter { it.isNotBlank() }
        }
        return emptyList()
    }

    private val goldLine = Regex("""^(oro|po)\s*:\s*([\d.,\s]+?)\s*(po|oro|mo)?\.?$""", RegexOption.IGNORE_CASE)

    /**
     * `equipment` es texto libre: el oro sale de un renglón `oro: 610` o `po: 610`, y los objetos del lector
     * de listas (con o sin viñeta y con cantidades). Los separadores como `---` no son objetos.
     */
    private fun parseEquipment(text: String): Pair<List<Pair<String, Int>>, Int?> {
        val gold = text.lines()
            .map { it.trim() }
            .mapNotNull { goldLine.matchEntire(it)?.groupValues?.get(2) }
            .mapNotNull { it.filter { ch -> ch.isDigit() }.toIntOrNull() }
            .firstOrNull()
        return ItemListParser.pieces(text) to gold
    }

    /** El puntaje puede venir como número o dentro de un objeto con nombres variables. */
    private fun scoreOf(el: JsonElement): Int? = when (el) {
        is JsonPrimitive -> el.intOrNull
        is JsonObject -> listOf("total", "value", "score", "total_value", "base").firstNotNullOfOrNull { el.int(it) }
        else -> null
    }

    private fun JsonObject.obj(k: String) = this[k] as? JsonObject
    private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.takeIf { it.isString || it.intOrNull != null }?.content?.takeIf { it != "null" }
    private fun JsonObject.int(k: String) = (this[k] as? JsonPrimitive)?.let { it.intOrNull ?: it.content.toDoubleOrNull()?.toInt() }
    private fun JsonObject.bool(k: String) = (this[k] as? JsonPrimitive)?.content?.toBooleanStrictOrNull()
}

/** Lo que aplica la importación a una ficha: la mini hoja y la raza, y el enlace a Nivel 20. */
fun Entry.withNivel20(r: Nivel20Import.Result, url: String, now: Long): Entry {
    val isPlayer = category == Category.PLAYER
    // Un PJ no usa el perfil de NPC: su raza y su nombre de jugador van a [PlayerProfile]. Si ya tenía
    // perfil de NPC (porque fue NPC algún día) se deja como está, sin borrar nada.
    val profile = if (isPlayer) npc else (npc ?: NpcProfile())
    val fields = (profile?.fields ?: emptyMap()).toMutableMap()
    if (!isPlayer && r.race.isNotBlank()) fields[NpcField.RACE.key] = r.race
    if (!isPlayer) {
        r.notes["Apariencia"]?.let { if (fields[NpcField.APPEARANCE.key].isNullOrBlank()) fields[NpcField.APPEARANCE.key] = it }
        r.notes["Edad"]?.let { if (fields[NpcField.AGE.key].isNullOrBlank()) fields[NpcField.AGE.key] = it }
    }
    // En el PJ la hoja completa ya guarda apariencia, edad, historia… así que al cuerpo solo va "Notas".
    val extra = if (isPlayer) r.notes["Notas"].orEmpty()
    else r.notes.filterKeys { it !in setOf("Apariencia", "Edad") }.entries.joinToString("\n\n") { "${it.key}: ${it.value}" }
    val newPlayer = if (isPlayer) {
        val p = this.player ?: PlayerProfile()
        val s = r.sheet
        p.copy(
            playerName = p.playerName.ifBlank { r.player },
            race = p.race.ifBlank { r.race },
            classes = s.classes.ifEmpty { p.classes },
            background = s.background.ifBlank { p.background },
            backgroundText = s.backgroundText.ifBlank { p.backgroundText },
            alignment = s.alignment.ifBlank { p.alignment },
            xp = if (s.xp > 0) s.xp else p.xp,
            age = s.age.ifBlank { p.age },
            languages = s.languages.ifBlank { p.languages },
            appearance = s.appearance.ifBlank { p.appearance },
            story = s.story.ifBlank { p.story },
            proficiencyBonus = s.proficiencyBonus ?: p.proficiencyBonus,
            skills = s.skills.ifEmpty { p.skills },
            skillOverrides = s.skillOverrides.ifEmpty { p.skillOverrides },
            features = s.features.ifEmpty { p.features },
            saveOverrides = s.saveOverrides.ifEmpty { p.saveOverrides },
            otherProficiencies = s.otherProficiencies.ifEmpty { p.otherProficiencies },
            spellcasting = mergeCasting(p.spellcasting, s.spellcasting),
        )
    } else this.player
    // Solo se llena el inventario vacío: si ya tenía algo, no se toca (ni objetos ni monedas).
    val gold = (r.gold ?: 0).coerceIn(0, 9_999_999)
    val addGold = (inventory.money["Oro"] ?: 0) == 0 && gold > 0
    val newInventory = if (isPlayer && inventory.items.isEmpty()) {
        inventory.copy(
            items = mergeItems(r.items).map { row ->
                r.gear[row.name.lowercase()]?.let { (p, eq) -> row.copy(profile = p, equipped = eq) } ?: row
            },
            otherPossessions = inventory.otherPossessions.ifBlank { r.equipmentText },
            money = if (addGold) inventory.money + ("Oro" to gold) else inventory.money,
            ledger = if (addGold) inventory.ledger + MoneyEntry(newId("mov"), "Oro", gold, "Importado desde .json", now) else inventory.ledger,
        )
    } else inventory
    return copy(
        // Una ficha recién creada se llama "PJ sin nombre": ese nombre de fábrica también se reemplaza.
        name = if (name.isBlank() || name == "${category.singular} sin nombre") r.name else name,
        npc = profile?.copy(fields = fields),
        // Lo que lleva el DM en la sesión (PG actuales, temporales, estados y notas) no viene de Nivel 20: se queda.
        stats = r.stats.copy(
            currentHp = stats?.currentHp?.coerceAtMost(r.stats.hitPoints),
            tempHp = stats?.tempHp ?: 0,
            conditions = stats?.conditions ?: emptySet(),
            hpNotes = stats?.hpNotes.orEmpty(),
        ),
        player = newPlayer,
        inventory = newInventory,
        body = if (extra.isBlank() || body.contains(extra)) body else (body + "\n\n" + extra).trim(),
        externalUrl = url.ifBlank { externalUrl },
        importedAt = now,
    )
}

/** Al volver a importar se reemplazan los conjuros, pero se conservan los espacios ya gastados. */
private fun mergeCasting(old: Spellcasting?, incoming: Spellcasting?): Spellcasting? {
    if (incoming == null) return old
    val used = (old?.used ?: emptyMap()).mapValues { (lvl, n) -> minOf(n, incoming.slots[lvl] ?: 0) }.filterValues { it > 0 }
    return incoming.copy(used = used)
}

/** Junta los nombres repetidos (sin distinguir mayúsculas ni espacios de los lados) sumando, hasta 9999 por renglón. */
private fun mergeItems(items: List<Pair<String, Int>>): List<InventoryItem> {
    val merged = LinkedHashMap<String, InventoryItem>()
    for ((name, quantity) in items) {
        val clean = name.trim()
        val key = clean.lowercase().replace(Regex("\\s+"), " ")
        if (key.isBlank()) continue
        val row = merged[key]
        val total = ((row?.quantity ?: 0).toLong() + quantity).coerceIn(1, 9999).toInt()
        merged[key] = row?.copy(quantity = total) ?: InventoryItem(newId("inv"), clean, total)
    }
    return merged.values.toList()
}
