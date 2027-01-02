package app.odin.core

import app.odin.core.api.Audience
import app.odin.core.api.CampaignApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Archivo de ida y vuelta del jugador (6.10): un PJ con versión, igual que las campañas. El DM se lo exporta, el
 * jugador lo abre en la app (modo jugador), lo actualiza y se lo regresa. Las notas del DM no viajan.
 */
@Serializable
data class PlayerFile(
    val format: String = FORMAT,
    val version: Int = 1,
    val campaignName: String = "",
    val exportedAt: Long = 0,
    /** Con qué reglas está hecha la hoja, para que el jugador la abra igual. */
    val systemId: String = "dnd5e-2014",
    val ownSystem: app.odin.core.system.SystemTemplate? = null,
    val entry: Entry,
) {
    companion object {
        const val FORMAT = "ygdrasil-pj"
        const val EXTENSION = "ygpj"
    }
}

object PlayerExchange {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

    /** El PJ como lo ve el jugador: sin notas del DM, sin secretos ni orden de relaciones. */
    fun export(e: Entry, campaignName: String, now: Long, keepNotes: Boolean = false, rules: Campaign? = null): String {
        require(e.category == Category.PLAYER) { "Solo los PJ se exportan para el jugador" }
        // El filtro de secretos es el de la API (audiencia MESA); aquí se suma lo propio del archivo del jugador.
        val seen = CampaignApi.view(Campaign(id = "", name = campaignName, entries = listOf(e.copy(isPrivate = false))), Audience.MESA).entries.single()
        val clean = seen.copy(body = if (keepNotes) e.body else "", isPrivate = false, relationOrder = emptyList(), npc = null, factionId = null, placeId = null, familyId = null, parentId = null, portraitPath = null)
        return json.encodeToString(PlayerFile.serializer(), PlayerFile(campaignName = campaignName, exportedAt = now, systemId = rules?.systemId ?: "dnd5e-2014", ownSystem = rules?.ownSystem, entry = clean))
    }

    fun read(text: String): PlayerFile {
        val f = runCatching { json.decodeFromString(PlayerFile.serializer(), text) }
            .getOrElse { throw IllegalArgumentException("No es un archivo de personaje de Ygdrasil") }
        require(f.format == PlayerFile.FORMAT) { "No es un archivo de personaje de Ygdrasil" }
        require(f.version <= 1) { "El archivo es de una versión más nueva de Ygdrasil; actualiza la app" }
        require(f.entry.category == Category.PLAYER) { "El archivo no trae un PJ" }
        return f
    }

    /**
     * Lo que trae el jugador sobre el PJ que tiene el DM: hoja, perfil, inventario y eventos vienen del jugador;
     * las notas del DM, etiquetas, lugar, facción, retrato y ranking de relaciones se quedan.
     */
    fun merge(dm: Entry, fromPlayer: Entry, now: Long): Entry = dm.copy(
        name = fromPlayer.name.ifBlank { dm.name },
        nicknames = fromPlayer.nicknames,
        summary = fromPlayer.summary.ifBlank { dm.summary },
        stats = fromPlayer.stats ?: dm.stats,
        player = fromPlayer.player ?: dm.player,
        sheet = fromPlayer.sheet.ifEmpty { dm.sheet },
        inventory = fromPlayer.inventory,
        events = fromPlayer.events,
        updatedAt = now,
    )
}

/** Un cambio entre dos versiones de un PJ, para enseñarlo antes de guardar. */
data class Change(val label: String, val before: String, val after: String)

object PlayerDiff {
    fun diff(before: Entry, after: Entry): List<Change> = buildList {
        fun add(label: String, b: Any?, a: Any?) {
            val bs = b?.toString().orEmpty()
            val aSt = a?.toString().orEmpty()
            if (bs != aSt) this += Change(label, bs.ifBlank { "—" }, aSt.ifBlank { "—" })
        }
        add("Nombre", before.name, after.name)
        val bs = before.stats
        val asv = after.stats
        add("CA", bs?.armorClass, asv?.armorClass)
        add("PG", bs?.hitPoints, asv?.hitPoints)
        add("PG actuales", bs?.currentHp ?: bs?.hitPoints, asv?.currentHp ?: asv?.hitPoints)
        add("PG temporales", bs?.tempHp, asv?.tempHp)
        add("Estados", bs?.conditions?.sorted()?.joinToString(), asv?.conditions?.sorted()?.joinToString())
        add("Notas de PG", bs?.hpNotes?.take(60), asv?.hpNotes?.take(60))
        add("Velocidad", bs?.speed, asv?.speed)
        Ability.entries.forEach { ab -> add(ab.label, bs?.abilities?.get(ab.key), asv?.abilities?.get(ab.key)) }
        (before.sheet.keys + after.sheet.keys).forEach { k -> add(k.substringAfter('.').removePrefix("campo_").replace('_', ' ').replaceFirstChar { it.uppercase() }, before.sheet[k]?.take(60), after.sheet[k]?.take(60)) }
        add("Ataques", bs?.attacks?.joinToString { it.name }, asv?.attacks?.joinToString { it.name })
        val bp = before.player
        val ap = after.player
        add("Clases", bp?.classes?.joinToString { "${it.name} ${it.level}" }, ap?.classes?.joinToString { "${it.name} ${it.level}" })
        add("Raza", bp?.race, ap?.race)
        add("Experiencia", bp?.xp, ap?.xp)
        add("Rasgos", bp?.features?.joinToString { it.name }, ap?.features?.joinToString { it.name })
        add("Conjuros", bp?.spellcasting?.spells?.joinToString { it.name }, ap?.spellcasting?.spells?.joinToString { it.name })
        add("Espacios usados", bp?.spellcasting?.used, ap?.spellcasting?.used)
        add("Recursos", bp?.resources?.joinToString { "${it.nombre} (${it.maximo})" }, ap?.resources?.joinToString { "${it.nombre} (${it.maximo})" })
        val names = (bp?.resources.orEmpty() + ap?.resources.orEmpty()).associate { it.id to it.nombre }
        (bp?.resourcesUsed.orEmpty().keys + ap?.resourcesUsed.orEmpty().keys).forEach { id ->
            // Los de la plantilla (dados_golpe) no traen su nombre en la ficha.
            val name = names[id] ?: id.replace('_', ' ').replaceFirstChar { it.uppercase() }
            add("$name: gastados", bp?.resourcesUsed?.get(id) ?: 0, ap?.resourcesUsed?.get(id) ?: 0)
        }
        add("Inspiración", if (bp?.inspired == true) "Sí" else "No", if (ap?.inspired == true) "Sí" else "No")
        add("Acciones", bp?.actions?.joinToString { it.name }, ap?.actions?.joinToString { it.name })
        add("Registro de dinero", before.inventory.ledger.size.let { "$it movimientos" }, after.inventory.ledger.size.let { "$it movimientos" })
        add("Historia", bp?.story?.take(60), ap?.story?.take(60))
        // Dinero, moneda por moneda.
        (before.inventory.money.keys + after.inventory.money.keys).forEach { m -> add(m, before.inventory.money[m] ?: 0, after.inventory.money[m] ?: 0) }
        // Objetos por nombre: nuevos, que ya no están y los que cambiaron de cantidad.
        val bi = before.inventory.items.groupBy { it.name.lowercase() }.mapValues { (_, v) -> v.sumOf { it.quantity } to v.first().name }
        val ai = after.inventory.items.groupBy { it.name.lowercase() }.mapValues { (_, v) -> v.sumOf { it.quantity } to v.first().name }
        (bi.keys + ai.keys).forEach { k ->
            val b = bi[k]
            val a = ai[k]
            when {
                b == null -> this += Change("Objeto nuevo", "—", "${a!!.second} ×${a.first}")
                a == null -> this += Change("Ya no tiene", "${b.second} ×${b.first}", "—")
                a.first != b.first -> this += Change(b.second, "×${b.first}", "×${a.first}")
            }
        }
        add("Otras posesiones", before.inventory.otherPossessions.take(60), after.inventory.otherPossessions.take(60))
    }
}
