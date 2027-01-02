package app.odin.core.export

import app.odin.core.*
import app.odin.core.api.Audience
import app.odin.core.api.AudienceFilter
import app.odin.core.api.CampaignApi
import app.odin.core.notebook.Block
import app.odin.core.notebook.Blocks
import app.odin.core.notebook.CalloutKind
import app.odin.core.notebook.MdNode
import app.odin.core.notebook.NotebookMd
import app.odin.core.notebook.Page

/** Arma documentos con lo de la campaña. [players] deja fuera lo secreto y lo que es solo para dirigir. */
class DocMaker(campaign: Campaign, private val players: Boolean) {
    /** La campaña como se va a imprimir. */
    val c: Campaign = if (players) CampaignApi.view(campaign, Audience.MESA) else campaign
    private val image = Regex("""!\[[^\]]*]\(([^)\s]+)\)""")

    fun entry(id: String): Doc? = c.entries.firstOrNull { it.id == id }?.let { e -> if (e.category == Category.PLAYER) sheet(e) else Doc(e.name, e.category.singular, entryBlocks(e)) }

    /** Las fichas de una categoría, una tras otra, en orden alfabético. */
    fun entries(cat: Category): Doc = Doc(cat.plural, c.name, list(cat).flatMap { e -> listOf(DocBlock.Heading(2, e.name)) + entryBlocks(e).map { if (it is DocBlock.Heading) it.copy(level = it.level + 2) else it } }, book = true)

    fun cards(cat: Category): Doc = Doc(cat.plural, c.name, listOf(DocBlock.Cards(list(cat).map(::card))))

    private fun list(cat: Category) = c.entries.filter { it.category == cat && !it.archived }.sortedBy { it.name.lowercase() }

    fun page(id: String): Doc? = c.pages.firstOrNull { it.id == id }?.let { Doc(it.title, c.name, markdown(it.body)) }

    /** Una carpeta de la Libreta ("" = toda) como libro: cada subcarpeta es una parte y cada página, un capítulo. */
    fun notebook(folder: String): Doc {
        fun Page.folder() = path.substringBeforeLast('/', "")
        val pages = c.pages.filter { folder.isEmpty() || it.folder() == folder || it.folder().startsWith("$folder/") }
            .sortedWith(compareBy<Page>({ it.folder().lowercase() }, { it.order ?: Int.MAX_VALUE }, { it.title.lowercase() }))
        var part = folder
        val blocks = pages.flatMap { p ->
            val here = p.folder()
            val head = if (here != part && here.isNotEmpty()) { part = here; listOf(DocBlock.Heading(1, here.removePrefix("$folder/").replace("/", " · "))) } else { part = here; emptyList() }
            head + DocBlock.Heading(if (here == folder || here.isEmpty()) 1 else 2, p.title) + markdown(p.body).map { if (it is DocBlock.Heading) it.copy(level = it.level + 2) else it }
        }
        return Doc(folder.substringAfterLast('/').ifEmpty { c.name }, if (folder.isEmpty()) c.summary else c.name, blocks, book = true)
    }

    /** El diario: un capítulo por sesión jugada, con su resumen. */
    fun diary(): Doc = Doc(c.name, "Diario de la campaña", c.sessions.sortedBy { it.number }.filter { it.summary.isNotBlank() || !players && (it.openThreads + it.closedThreads).isNotBlank() }.flatMap { s ->
        buildList {
            add(DocBlock.Heading(1, "Sesión ${s.number}"))
            listOf(s.worldDate, s.realDate).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { null }?.let { add(DocBlock.Text("*$it*")) }
            addAll(markdown(s.summary))
            if (!players && s.closedThreads.isNotBlank()) { add(DocBlock.Heading(3, "Lo que se cerró")); addAll(markdown(s.closedThreads)) }
            if (!players && s.openThreads.isNotBlank()) { add(DocBlock.Heading(3, "Lo que quedó abierto")); addAll(markdown(s.openThreads)) }
            if (!players) s.quickNotes.filter { it.text.isNotBlank() }.takeIf { it.isNotEmpty() }?.let { q -> add(DocBlock.Heading(3, "Notas rápidas")); q.forEach { add(DocBlock.Text(it.text, "•")) } }
        }
    }, book = true)

    private fun sheet(e: Entry): Doc {
        val s = e.stats ?: StatBlock()
        val rules = c.printedSheet(e).filter { it.lines.isNotEmpty() }
        return Doc(e.name, e.sheetSubtitle(), buildList {
            add(DocBlock.Facts(vitals(s)))
            rules.forEach { sec ->
                add(DocBlock.Heading(2, sec.title))
                if (sec.grid) add(DocBlock.Facts(sec.lines.map { it.name to it.value })) else sec.lines.forEach { l -> add(DocBlock.Text("**${l.name}**" + if (l.value.isBlank()) "" else ": ${l.value}", "•")) }
            }
            e.player?.story?.takeIf { it.isNotBlank() }?.let { add(DocBlock.Heading(2, "Historia")); addAll(markdown(it)) }
            if (!players && e.body.isNotBlank()) { add(DocBlock.Heading(2, "Notas")); addAll(markdown(e.body)) }
        })
    }

    private fun vitals(s: StatBlock) = listOf("CA" to "${s.armorClass}", "PG" to "${s.effectiveHp()} de ${s.hitPoints}" + if (s.tempHp > 0) " (+${s.tempHp})" else "", "Velocidad" to s.speed)

    /** La hoja de un PJ como formulario, con lo que ya tiene puesto y espacio para lo que falte. */
    fun form(id: String, compact: Boolean): Form? {
        val e = c.entries.firstOrNull { it.id == id } ?: return null
        val p = e.player ?: PlayerProfile()
        val s = e.stats ?: StatBlock()
        val sections = c.printedSheet(e)
        fun text(sec: SharedSection) = sec.lines.joinToString("\n") { l -> l.name + if (l.value.isBlank()) "" else ": " + NotebookMd.spans(l.value, c).plain().replace('\n', ' ') }
        val (short, long) = sections.partition { it.grid }
        return Form(e.name.ifBlank { "Personaje" }, buildList {
            add(FormGroup("", listOf("Nombre" to e.name, "Clase y nivel" to p.classText().ifBlank { s.level }, "Raza" to p.race, "Trasfondo" to p.background, "Alineamiento" to p.alignment, "Experiencia" to "${p.xp}")))
            add(FormGroup("Combate", listOf("CA" to "${s.armorClass}", "PG máximos" to "${s.hitPoints}", "PG actuales" to "${s.effectiveHp()}", "PG temporales" to "${s.tempHp}", "Velocidad" to s.speed, "Estados" to s.conditions.sorted().joinToString(", "))))
            short.filter { it.lines.isNotEmpty() }.forEach { add(FormGroup(it.title, it.lines.map { l -> l.name to l.value })) }
            long.forEach { sec -> val t = text(sec); add(FormGroup(sec.title, text = t, lines = (t.lines().sumOf { 1 + it.length / 95 } + 2).coerceIn(if (sec.title == "Inventario") 8 else 5, 40))) }
            add(FormGroup("Idiomas y competencias", text = (listOf(p.languages) + p.otherProficiencies).filter { it.isNotBlank() }.joinToString(", "), lines = 3))
            val story = NotebookMd.spans(p.story, c).plain()
            add(FormGroup("Historia", text = story, lines = (story.length / 95 + 4).coerceIn(5, 40)))
            add(FormGroup("Notas", text = "", lines = 6))
        }, compact)
    }

    private fun entryBlocks(e: Entry): List<DocBlock> = buildList {
        if (e.summary.isNotBlank()) add(DocBlock.Text(e.summary))
        facts(e).takeIf { it.isNotEmpty() }?.let { add(DocBlock.Facts(it)) }
        e.portraitPath?.let { add(DocBlock.Image(it)) }
        e.stats?.takeIf { !players && (e.category == Category.CREATURE || e.category == Category.CHARACTER && it != StatBlock()) }?.let { s ->
            add(DocBlock.Facts(vitals(s) + Ability.entries.map { a -> (s.abilities[a.key] ?: 10).let { a.short to "$it (${formatModifier(abilityModifier(it))})" } }))
            s.attacks.forEach { a -> add(DocBlock.Text("**${a.name}**: " + listOf(a.bonus, a.damage).filter { it.isNotBlank() }.joinToString(" · "), "•")) }
            if (s.traits.isNotBlank()) addAll(markdown(s.traits))
        }
        NpcField.entries.filter { !players || it != NpcField.SECRET && it != NpcField.FUTURE }.forEach { f -> e.npc?.get(f)?.takeIf { it.isNotBlank() }?.let { add(DocBlock.Text("**${f.label}:** $it")) } }
        e.item?.description?.takeIf { it.isNotBlank() && it != e.body }?.let { addAll(markdown(it)) }
        if (e.inventory.items.isNotEmpty()) {
            add(DocBlock.Heading(2, "Inventario"))
            add(DocBlock.Table(listOf("Objeto", "Cantidad", "Precio"), e.inventory.items.filter { !players || it.profile?.tags?.contains("secreto") != true }.map { i -> listOf(i.label(c), "${i.quantity}", i.profile?.price.orEmpty()) }))
        }
        if (e.body.isNotBlank()) addAll(markdown(e.body))
        val ties = c.relations.filter { it.sourceId == e.id || it.targetId == e.id }.mapNotNull { r ->
            val other = c.entries.firstOrNull { it.id == if (r.sourceId == e.id) r.targetId else r.sourceId } ?: return@mapNotNull null
            "**${other.name}**: ${r.text()}" + if (r.note.isBlank()) "" else " (${r.note})"
        }
        if (ties.isNotEmpty()) { add(DocBlock.Heading(2, "Relaciones")); ties.forEach { add(DocBlock.Text(it, "•")) } }
        if (e.credit.isNotBlank()) add(DocBlock.Text("*${e.credit}*"))
    }

    private fun facts(e: Entry): List<Pair<String, String>> = buildList {
        fun link(label: String, id: String?) = c.entries.firstOrNull { it.id == id }?.let { add(label to it.name) }
        if (e.nicknames.isNotBlank()) add("También" to e.nicknames)
        link("Lugar", e.placeId); link("Facción", e.factionId); link("Familia", e.familyId)
        e.item?.let { i -> listOf("Tipo" to i.type.label, "Rareza" to i.rarity.label, "Daño" to i.damage, "CA" to i.armorClass, "Precio" to i.price, "Peso" to i.weight, "Propiedades" to i.properties).filter { it.second.isNotBlank() }.forEach(::add) }
        if (e.category == Category.CREATURE && !players) { SrdCreatures.effectiveCr(e).takeIf { it.isNotBlank() }?.let { add("VD" to it) }; SrdCreatures.effectiveType(e).takeIf { it.isNotBlank() }?.let { add("Tipo" to it) } }
    }

    private fun card(e: Entry): Card {
        val s = e.stats?.takeIf { e.category == Category.CREATURE && !players || e.category == Category.PLAYER }
        return Card(e.name, listOfNotNull(e.category.singular, e.item?.rarity?.label, e.player?.classText()?.ifBlank { null }).joinToString(" · "), buildList {
            if (s != null) { add(vitals(s).joinToString(" · ") { "**${it.first}** ${it.second}" }); add(Ability.entries.joinToString(" · ") { a -> "${a.short} ${s.abilities[a.key] ?: 10}" }); s.attacks.forEach { add("**${it.name}** ${it.bonus} ${it.damage}".trim()) } }
            facts(e).takeIf { it.isNotEmpty() && s == null }?.let { f -> add(f.joinToString(" · ") { "**${it.first}:** ${it.second}" }) }
            if (e.summary.isNotBlank()) add(e.summary)
            e.item?.description?.takeIf { it.isNotBlank() }?.let { add(it) }
            s?.traits?.takeIf { it.isNotBlank() }?.let { add(it) }
            if (e.category != Category.PLAYER && e.body.isNotBlank()) add(markdown(e.body).filterIsInstance<DocBlock.Text>().joinToString(" ") { it.text })
        })
    }

    /** Lee Markdown de la app. Para los jugadores solo pasan los recuadros de leer en voz alta, los recortes y las citas. */
    fun markdown(body: String): List<DocBlock> = Blocks.parse(body).flatMap { b ->
        when (b) {
            is Block.Text -> nodes(body.substring(b.start, b.end))
            is Block.Callout -> if (players && b.kind !in setOf(CalloutKind.READ, CalloutKind.CLIP, CalloutKind.OTHER)) emptyList()
            else listOf(DocBlock.Box(b.title.ifBlank { Blocks.check(b)?.let { "CD ${it.dc} ${it.skill}" } ?: if (b.kind == CalloutKind.READ) "" else b.tag.replaceFirstChar { it.uppercase() } }, nodes(b.content)))
        }
    }

    private fun nodes(text: String): List<DocBlock> = NotebookMd.parse(text).map { n ->
        when (n) {
            is MdNode.Heading -> DocBlock.Heading(n.level, n.text)
            is MdNode.Para -> image.matchEntire(n.text.trim())?.let { DocBlock.Image(it.groupValues[1]) } ?: DocBlock.Text(n.text)
            is MdNode.Item -> DocBlock.Text(n.text, when (n.checked) { null -> n.marker; true -> "[x]"; false -> "[ ]" })
            is MdNode.Quote -> DocBlock.Box("", listOf(DocBlock.Text(n.text)))
            is MdNode.Table -> DocBlock.Table(n.header, n.rows)
        }
    }

}
