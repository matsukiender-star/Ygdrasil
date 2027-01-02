@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.odin.core.Arc
import app.odin.core.Campaign
import app.odin.core.DmButtons
import app.odin.core.CampaignOps
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.Hierarchy
import app.odin.core.LifeState
import app.odin.core.Mentions
import app.odin.core.RelationOps
import app.odin.core.SrdCreatures
import app.odin.core.text
import app.odin.core.NpcField
import app.odin.core.NpcGenerator
import app.odin.core.NpcProfile
import app.odin.core.SeededRandom
import app.odin.core.StoryRole
import app.odin.core.Tags
import app.odin.core.classText
import app.odin.core.newSeed
import app.odin.core.withCategory
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDivider
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YMenu
import app.odin.ui.kit.YMenuItem
import app.odin.ui.kit.YMentionField
import app.odin.ui.kit.YMentionOption
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YTagField
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat

/** Ficha abierta a la derecha. Sirve para editar y como panel de referencia durante la sesión. */
@Composable
fun EntryPanel(state: AppState, c: Campaign, e: Entry, modifier: Modifier) {
    val save: (Entry) -> Unit = { state.saveEntry(it) }
    val clip = rememberNotifyingClipboardManager(state)
    var more by remember(e.id) { mutableStateOf(false) }
    var confirmDelete by remember(e.id) { mutableStateOf(false) }
    val colors = Yg.c
    // Una ficha recién creada ("… sin nombre") abre en edición; las demás, en lectura.
    var editing by remember(e.id) { mutableStateOf(e.name.endsWith(" sin nombre")) }

    Column(
        modifier.clip(YShape).background(colors.surface).border(1.dp, colors.line, YShape).padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            YText("FICHA · ${e.category.displaySingular().uppercase()}", style = Yg.type.small, color = colors.muted, modifier = Modifier.weight(1f))
            if (editing && e.category != Category.PLAYER && e.npc != null) {
                YButton(
                    "Generar al azar",
                    onClick = {
                        if (e.category == Category.CREATURE) {
                            val r = SrdCreatures.reroll(e)
                            if (r == null) state.notify("Esta criatura ya tiene hoja propia; para otra, búscala en el Bestiario")
                            else save(r)
                        } else {
                            val r = NpcGenerator.fill(if (e.name.endsWith(" sin nombre")) "" else e.name, e.npc)
                            save(e.copy(name = r.name.ifBlank { e.name }, npc = r.profile))
                            state.notify("Se llenaron los campos vacíos sin chincheta")
                        }
                    },
                    icon = Icons.Outlined.Casino,
                )
            }
            YButton(
                if (editing) "Listo" else "Editar",
                onClick = { editing = !editing },
                kind = if (editing) YButtonKind.FILLED else YButtonKind.OUTLINE,
                icon = if (editing) Icons.Outlined.Check else Icons.Outlined.Edit,
            )
            YIconButton(
                if (e.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                if (e.archived) "Desarchivar" else "Archivar",
                onClick = { toggleArchive(state, e.id); state.notify(if (e.archived) "\"${e.name}\" desarchivada" else "\"${e.name}\" archivada. Sigue en la campaña, solo se oculta.") },
            )
            val pinned = DmButtons.isPinned(c, e.id)
            YIconButton(
                if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin, if (pinned) "Quitar de tus botones" else "Fijar en tus botones",
                { state.update { DmButtons.togglePin(it, e) }; state.notify(if (pinned) "\"${e.name}\" ya no está en tus botones" else "\"${e.name}\" quedó en tus botones, junto a los dados") },
            )
            Box {
                YIconButton(Icons.Outlined.MoreHoriz, "Más acciones de la ficha", onClick = { more = true })
                YMenu(more, { more = false }) {
                    YMenuItem("Imprimir o exportar", { more = false; state.exportDraft = app.odin.ui.tools.ExportWhat.OneEntry(e.id) }, Icons.Outlined.Print)
                    YMenuItem("Compartir", { more = false; state.packDraft = app.odin.ui.tools.PackDraft(setOf(e.id)) }, Icons.Outlined.Share)
                    YMenuItem("Copiar enlace", { more = false; clip.setText(androidx.compose.ui.text.AnnotatedString(state.linkTo(app.odin.core.AppLink.Kind.ENTRY, e.id))) }, Icons.Outlined.Link)
                    YMenuItem("Duplicar", { more = false; duplicateEntry(state, e.id) }, Icons.Outlined.ContentCopy)
                }
            }
            YIconButton(Icons.Outlined.Delete, "Eliminar ficha", onClick = { confirmDelete = true })
            YIconButton(Icons.Outlined.Close, "Cerrar (Esc)", onClick = { state.openEntryId = null })
        }
        if (confirmDelete) {
            Row(
                Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.danger, YShape).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                YText("¿Eliminar \"${e.name}\" y sus relaciones? Se puede deshacer con ${state.undoKey()}.", style = Yg.type.small, color = colors.danger, modifier = Modifier.weight(1f))
                YButton("Sí, eliminar", { state.deleteEntry(e.id) }, kind = YButtonKind.DANGER)
                YButton("No", { confirmDelete = false })
            }
        }
        YDivider()
        if (!editing) {
            EntryReadView(state, c, e)
            Spacer(Modifier.height(16.dp))
            return@Column
        }
        Header(state, c, e, save)
        if (e.category == Category.PLAYER) {
            PlayerSummaryCard(state, e)
        }
        // En una criatura la hoja va primero; en un NPC, primero quién es.
        if (e.category == Category.CREATURE) StatBlockSection(state, e, save)
        // Una criatura no es una persona: sin "Quién es", salvo que ya tenga algo escrito ahí.
        val creatureWithoutNpc = e.category == Category.CREATURE && e.npc?.fields.orEmpty().values.all { it.isBlank() }
        if (e.category != Category.PLAYER && e.npc != null && !creatureWithoutNpc) NpcSection(e, e.npc, save)
        if (e.category != Category.PLAYER && e.category.hasInventory) {
            if (e.category != Category.CREATURE && e.category != Category.SHOP) StatBlockSection(state, e, save)
            InventorySection(state, c, e)
        } else if (e.category == Category.PLACE && (e.inventory.items.isNotEmpty() || e.inventory.money.values.any { it > 0 })) {
            InventorySection(state, c, e)
        }
        if (e.category == Category.ITEM) {
            ItemSection(e, save)
            HoldersSection(state, c, e)
        }
        SectionTitle("Notas")
        val mentionCandidates = remember(c.entries, e.id) { c.entries.filter { it.id != e.id && !it.archived } }
        YMentionField(
            value = e.body,
            onChange = { save(e.copy(body = it)) },
            suggest = { text, cursor -> suggestMentions(mentionCandidates, text, cursor) },
            complete = { text, cursor, opt -> Mentions.complete(text, cursor, opt.name, opt.id) },
            placeholder = "Notas del DM… (escribe @ para enlazar otra ficha)",
            singleLine = false,
        )
        MentionsRow(state, c, e)
        RelationsSection(state, c, e)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Header(state: AppState, c: Campaign, e: Entry, save: (Entry) -> Unit) {
    val colors = Yg.c
    val resolvedPortrait = e.portraitPath?.let { state.filePath(it) }
    val image: ImageBitmap? = remember(resolvedPortrait) {
        resolvedPortrait?.let { runCatching { state.platform.loadImage(it) }.getOrNull() }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.size(width = 104.dp, height = 132.dp).clip(YShape).background(colors.bg)
                .border(1.dp, Yg.cat(e.category), YShape)
                .clickable { state.choosePortrait(e.id) },
            contentAlignment = Alignment.Center,
        ) {
            if (image != null) {
                Image(image, e.name, contentScale = ContentScale.Crop, modifier = Modifier.size(width = 104.dp, height = 132.dp))
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    YIcon(Icons.Outlined.Person, null, tint = colors.muted, size = 28.dp)
                    YText("Elegir\nretrato", style = Yg.type.small, color = colors.muted, textAlign = TextAlign.Center)
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            YTextField(e.name, { save(e.copy(name = it)) }, label = "Nombre", placeholder = "Nombre de la ficha")
            if (e.category != Category.CREATURE) YTextField(e.nicknames, { save(e.copy(nicknames = it)) }, placeholder = "Apodo, alias…")
            FlowRow {
                e.npc?.let { p ->
                    if (p.role != StoryRole.NONE) {
                        val roleColor = if (p.role == StoryRole.ANTAGONIST || p.role == StoryRole.RIVAL) colors.danger else colors.accent
                        Seal(p.role.label, roleColor)
                    }
                    if (p.life != LifeState.UNKNOWN) {
                        val lifeColor = if (p.life == LifeState.ALIVE) colors.accent else colors.muted
                        Seal(p.life.label, lifeColor)
                    }
                }
                c.entries.firstOrNull { it.id == e.factionId }?.let { f ->
                    Seal(f.name, Yg.cat(f.category)) { state.openEntryId = f.id }
                }
                if (e.isPrivate) Seal("Secreto", colors.danger)
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val factions = listOf<Entry?>(null) + c.entries.filter { it.category == Category.FACTION && it.id != e.id }
        YPicker("Facción", c.entries.firstOrNull { it.id == e.factionId }?.name ?: "Ninguna", factions, { it?.name ?: "Ninguna" }, { save(e.copy(factionId = it?.id)) })
        val places = listOf<Entry?>(null) + c.entries.filter { it.category == Category.PLACE && it.id != e.id }
        YPicker("Lugar", c.entries.firstOrNull { it.id == e.placeId }?.name ?: "Ninguno", places, { it?.name ?: "Ninguno" }, { save(e.copy(placeId = it?.id)) })
        // En el Copo: de qué ficha cuelga (solo las que la jerarquía permite y sin hacer círculos).
        if (e.category != Category.CREATURE) {
            val parents = remember(c.entries, e.id) { listOf<Entry?>(null) + Hierarchy.possibleParents(c, e) }
            val currentParent = Hierarchy.parentOf(e, c.entries.associateBy { it.id })?.let { id -> c.entries.firstOrNull { it.id == id } }
            YPicker("En el copo cuelga de", currentParent?.name ?: "La campaña", parents, { it?.let { p -> "${p.name} (${p.category.displaySingular()})" } ?: "La campaña" }, { save(Hierarchy.attach(e, it)) })
        }
        val families = listOf<Entry?>(null) + c.entries.filter { it.category == Category.FAMILY && it.id != e.id }
        if (families.size > 1) {
            YPicker("Familia", c.entries.firstOrNull { it.id == e.familyId }?.name ?: "Ninguna", families, { it?.name ?: "Ninguna" }, { save(e.copy(familyId = it?.id)) })
        }
        YPicker("Categoría", e.category.displaySingular(), Category.entries.toList(), { it.displaySingular() }, { cat ->
            save(e.withCategory(cat))
        })
        YPicker("¿Lo saben los jugadores?", if (e.isPrivate) "No, es secreto" else "Sí", listOf(false, true), { if (it) "No, es secreto" else "Sí" }, { save(e.copy(isPrivate = it)) })
    }
    val summaryCandidates = remember(c.entries, e.id) { c.entries.filter { it.id != e.id && !it.archived } }
    YMentionField(
        value = e.summary,
        onChange = { save(e.copy(summary = it)) },
        suggest = { text, cursor -> suggestMentions(summaryCandidates, text, cursor) },
        complete = { text, cursor, opt -> Mentions.complete(text, cursor, opt.name, opt.id) },
        label = "Resumen",
        placeholder = "Una o dos líneas… (escribe @ para enlazar otra ficha)",
        singleLine = false,
    )
    YTagField(
        tags = e.tags,
        onAdd = { raws -> save(e.copy(tags = Tags.addAll(e.tags, raws, c))) },
        onRemove = { tag -> save(e.copy(tags = e.tags.filterNot { it == tag })) },
        suggest = { q -> Tags.suggest(c, q, e.tags) },
        label = "Etiquetas",
    )
}

@Composable
private fun NpcSection(e: Entry, p: NpcProfile, save: (Entry) -> Unit) {
    fun setProfile(np: NpcProfile) = save(e.copy(npc = np))
    val colors = Yg.c
    SectionTitle("Quién es")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        YPicker("Papel", p.role.label, StoryRole.entries.toList(), { it.label }, { setProfile(p.copy(role = it)) })
        YPicker("Estado", p.life.label, LifeState.entries.toList(), { it.label }, { setProfile(p.copy(life = it)) })
        YPicker("Arco", p.arc.label, Arc.entries.toList(), { it.label }, { setProfile(p.copy(arc = it)) })
        YPicker("Importancia", p.importance.label, app.odin.core.Importance.entries.toList(), { it.label }, { setProfile(p.copy(importance = it)) })
    }
    YText(
        "Candado: secreto, los jugadores aún no lo saben · Chincheta: el generador no lo cambia · Dado: volver a tirar ese campo",
        style = Yg.type.small,
        color = colors.muted,
    )
    NpcField.entries.forEach { f ->
        if (f == NpcField.DEATH && p.life != LifeState.DEAD) return@forEach
        val isPrivate = f.key in p.privateFields
        val isPinned = f.key in p.pinnedFields
        val canRoll = f.key in NpcGenerator.order
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                YText(f.label, style = Yg.type.small, color = colors.muted, modifier = Modifier.weight(1f))
                SmallIcon(Icons.Outlined.Lock, if (isPrivate) "Secreto: los jugadores aún no lo saben (quitar)" else "Marcar como secreto", isPrivate, colors.danger) {
                    setProfile(p.copy(privateFields = if (isPrivate) p.privateFields - f.key else p.privateFields + f.key))
                }
                if (canRoll) {
                    SmallIcon(Icons.Outlined.PushPin, if (isPinned) "Quitar chincheta" else "Fijar contra el generador", isPinned, colors.accent) {
                        setProfile(p.copy(pinnedFields = if (isPinned) p.pinnedFields - f.key else p.pinnedFields + f.key))
                    }
                    SmallIcon(Icons.Outlined.Casino, "Volver a tirar", !isPinned, colors.text) {
                        if (isPinned) return@SmallIcon
                        val seed = newSeed()
                        val ctx = p.fields + (NpcGenerator.NAME_KEY to e.name)
                        val value = NpcGenerator.roll(f.key, SeededRandom(seed), ctx)
                        setProfile(p.copy(fields = p.fields + (f.key to value), seeds = p.seeds + (f.key to seed)))
                    }
                }
            }
            YTextField(
                p.get(f),
                { v -> setProfile(p.copy(fields = p.fields + (f.key to v))) },
                placeholder = f.hint,
                singleLine = f in setOf(NpcField.RACE, NpcField.AGE, NpcField.GENDER, NpcField.OCCUPATION, NpcField.LOYALTY),
            )
        }
    }
}

@Composable
internal fun MentionsRow(state: AppState, c: Campaign, e: Entry) {
    val mentioned = Mentions.find(e.body + " " + e.summary, c.entries).filter { it.id != e.id }
    val missing = Mentions.missing(e.body, c.entries)
    val backlinks = CampaignOps.backlinks(c, e.id)
    if (mentioned.isEmpty() && missing.isEmpty() && backlinks.isEmpty()) return
    val colors = Yg.c
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (mentioned.isNotEmpty()) {
            FlowRow {
                YText("Menciona: ", style = Yg.type.small, color = colors.muted, modifier = Modifier.padding(top = 4.dp, end = 4.dp))
                mentioned.forEach { m -> EntryHoverSeal(m, c, state) { state.openEntryId = m.id } }
            }
        }
        if (missing.isNotEmpty()) {
            FlowRow {
                YText("Sin ficha: ", style = Yg.type.small, color = colors.muted, modifier = Modifier.padding(top = 4.dp, end = 4.dp))
                missing.forEach { n -> Seal("+ $n", colors.muted) { state.newEntry(Category.NOTE, name = n) } }
            }
        }
        if (backlinks.isNotEmpty()) {
            FlowRow {
                YText("La mencionan: ", style = Yg.type.small, color = colors.muted, modifier = Modifier.padding(top = 4.dp, end = 4.dp))
                backlinks.forEach { m -> EntryHoverSeal(m, c, state) { state.openEntryId = m.id } }
            }
        }
    }
}

internal fun suggestMentions(entries: List<Entry>, text: String, cursor: Int): List<YMentionOption> {
    val q = Mentions.activeQuery(text, cursor) ?: return emptyList()
    return Mentions.suggest(entries, q).map { entry ->
        YMentionOption(entry.id, entry.name, entry.category.displaySingular(), Color(entry.category.color))
    }
}

@Composable
internal fun PlayerSummaryCard(state: AppState, e: Entry) {
    val colors = Yg.c
    val p = e.player
    val s = e.stats
    val line = listOfNotNull(
        p?.playerName?.takeIf { it.isNotBlank() }?.let { "Jugador: $it" },
        p?.race?.takeIf { it.isNotBlank() },
        p?.classText()?.takeIf { it.isNotBlank() } ?: s?.level?.takeIf { it.isNotBlank() },
    ).joinToString(" · ")
    Column(
        Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (line.isNotBlank()) YText(line, style = Yg.type.body, color = colors.text)
        if (s != null) {
            YText("${termShort("ac")} ${s.armorClass} · ${term("speed")} ${s.speed}", style = Yg.type.small, color = colors.muted)
            PlayerHp(state, e)
            if (s.conditions.isNotEmpty()) YText(s.conditions.joinToString(" · "), style = Yg.type.small, color = colors.danger)
        }
        state.campaign?.let { ResourceCounters(state, it, e) }
        YButton(
            "Abrir hoja completa",
            onClick = { state.openPlayerSheet(e.id) },
            kind = YButtonKind.FILLED,
            icon = Icons.AutoMirrored.Outlined.OpenInNew,
        )
    }
}
