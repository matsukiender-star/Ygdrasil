package app.odin.core.notebook

import app.odin.core.Campaign
import app.odin.core.Category
import kotlin.random.Random

/** Plantilla de página. [forSession] = lleva bloques de rol (es de sesión). */
data class Template(val id: String, val title: String, val forSession: Boolean, val text: String)

object Templates {
    val builtIn: List<Template> = listOf(
        Template("lazy-dm", "Preparación rápida de sesión", true, TemplateTexts.LAZY_DM),
        Template("tres-actos", "Sesión en tres actos", true, TemplateTexts.TRES_ACTOS),
        Template("cinco-salas", "Mazmorra en cinco salas", true, TemplateTexts.CINCO_SALAS),
        Template("lugar", "Lugar", false, TemplateTexts.LUGAR),
        Template("faccion", "Facción", false, TemplateTexts.FACCION),
        Template("capitulo", "Capítulo de novela", false, TemplateTexts.CAPITULO),
    )

    /** Plantillas propias de la campaña: `plantillas/<id>.md` en el mapa ruta -> texto. */
    fun fromCampaign(files: Map<String, String>): List<Template> =
        files.filterKeys { it.startsWith("plantillas/") && it.endsWith(".md") }.toSortedMap().map { (path, text) ->
            val id = path.removePrefix("plantillas/").removeSuffix(".md")
            Template(id, id, Blocks.parse(text).any { it is Block.Callout }, text)
        }

    private val markers = mapOf("{npc}" to Category.CHARACTER, "{lugar}" to Category.PLACE, "{faccion}" to Category.FACTION)
    private val marker = Regex("( ?)\\{(npc|lugar|faccion|fecha)}")

    /** Cambia los marcadores por fichas al azar de la campaña (`@[Nombre](id)`); sin fichas, los quita. */
    fun fill(t: Template, c: Campaign, rng: Random, now: Long): String =
        marker.replace(t.text) { m ->
            val key = "{" + m.groupValues[2] + "}"
            if (key == "{fecha}") return@replace m.groupValues[1] + isoDate(now)
            val pool = c.entries.filter { it.category == markers.getValue(key) }
            if (pool.isEmpty()) "" else pool.random(rng).let { m.groupValues[1] + "@[${it.name}](${it.id})" }
        }

    /** aaaa-mm-dd (UTC) desde milisegundos de época; algoritmo civil_from_days. */
    internal fun isoDate(ms: Long): String {
        val z = ms.floorDiv(86_400_000L) + 719_468
        val era = z.floorDiv(146_097L)
        val doe = z - era * 146_097
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = doy - (153 * mp + 2) / 5 + 1
        val m = if (mp < 10) mp + 3 else mp - 9
        val y = yoe + era * 400 + if (m <= 2) 1 else 0
        return "$y-${m.toString().padStart(2, '0')}-${d.toString().padStart(2, '0')}"
    }
}
