package app.odin.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.odin.core.*
import app.odin.core.table.InfiniteDie
import app.odin.core.table.InfiniteEvent
import app.odin.core.table.Markov
import app.odin.ui.AppState
import app.odin.ui.MarkdownText
import app.odin.ui.kit.*
import app.odin.ui.rememberNotifyingClipboardManager

/** Generadores que no son una lista de campos: nombres, poblaciones y tesoros. */
internal enum class Maker(val label: String) { NAMES("Nombres"), CITY("Poblaciones"), TREASURE("Tesoros") }

@Composable
internal fun ColumnScope.MakerPanel(state: AppState, c: Campaign, maker: Maker) = Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
    when (maker) { Maker.NAMES -> NamesPanel(state, c); Maker.CITY -> CityPanel(state); Maker.TREASURE -> TreasurePanel(state, c) }
}

@Composable
private fun NamesPanel(state: AppState, c: Campaign) {
    val mine = "Los de mi campaña"
    val custom = "Mi lista"
    val bases = NpcGenerator.nameBases
    var base by remember { mutableStateOf(bases.keys.first()) }
    var text by remember { mutableStateOf("") }
    var seed by remember { mutableStateOf(newSeed()) }
    val samples = when (base) {
        mine -> c.entries.filter { it.category == Category.CHARACTER || it.category == Category.PLAYER }.map { it.name.substringBefore(' ') }
        custom -> text.split('\n', ',')
        else -> bases.getValue(base)
    }
    val names = remember(base, text, seed, samples) { Markov.names(samples, 16, SeededRandom(seed)) }
    val clip = rememberNotifyingClipboardManager(state)
    YText("NOMBRES", style = Yg.type.title)
    YText("Inventa nombres que suenan como los de una lista.", style = Yg.type.small, color = Yg.c.muted)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = androidx.compose.ui.Alignment.Bottom) {
        YPicker("Que suenen como", base, bases.keys.toList() + mine + custom, { it }, { base = it })
        YButton("Otros", { seed = newSeed() }, icon = Icons.Outlined.Casino)
    }
    if (base == custom) YTextField(text, { text = it }, Modifier.fillMaxWidth(), label = "Ejemplos, separados por comas o renglones (mientras más, mejor)", singleLine = false)
    if (names.isEmpty()) YText("Hacen falta más nombres de ejemplo.", color = Yg.c.muted)
    names.forEach { n ->
        Row(Modifier.widthIn(max = 560.dp).fillMaxWidth().background(Yg.c.bg, YShape).border(1.dp, Yg.c.line, YShape).padding(8.dp), Arrangement.spacedBy(8.dp), androidx.compose.ui.Alignment.CenterVertically) {
            YText(n, Modifier.weight(1f))
            YButton("Copiar", { clip.setText(AnnotatedString(n)) })
            YButton("NPC", { state.newEntry(Category.CHARACTER, random = true, name = n) })
            YButton("Lugar", { state.newEntry(Category.PLACE, name = n) })
        }
    }
}

@Composable
private fun CityPanel(state: AppState) {
    var name by remember { mutableStateOf("") }
    var people by remember { mutableStateOf("1200") }
    var city by remember { mutableStateOf<City?>(null) }
    var shops by remember { mutableStateOf(true) }
    fun roll(population: Int) {
        val r = SeededRandom(newSeed())
        val called = name.trim().ifBlank { Markov.names(NpcGenerator.nameBases.getValue("Lugares"), 1, r).firstOrNull().orEmpty() }
        people = "$population"; city = Cities.roll(called, population, r)
    }
    YText("POBLACIONES", style = Yg.type.title)
    YText("Cuánta gente hay, de qué vive y qué negocios alcanza a tener.", style = Yg.type.small, color = Yg.c.muted)
    ToolButtons {
        YTextField(name, { name = it }, Modifier.width(220.dp), label = "Nombre", placeholder = "Se inventa uno")
        YTextField(people, { t -> people = t.filter { it.isDigit() }.take(7) }, Modifier.width(120.dp), label = "Habitantes")
        YPicker("Tamaño", "Elegir…", Cities.sizes, { it.first }, { s ->
            val at = Cities.sizes.indexOf(s)
            roll(SeededRandom(newSeed()).int(s.second.coerceAtLeast(20), (Cities.sizes.getOrNull(at + 1)?.second ?: 80_000) - 1))
        })
    }
    ToolButtons { YButton("Tirar", { roll(people.toIntOrNull() ?: 1200) }, icon = Icons.Outlined.Casino, kind = YButtonKind.FILLED) }
    city?.let { x ->
        Column(Modifier.fillMaxWidth().background(Yg.c.bg, YShape).border(1.dp, Yg.c.line, YShape).padding(14.dp), Arrangement.spacedBy(8.dp)) {
            YText(x.name, style = Yg.type.title)
            MarkdownText(x.body())
        }
        YCheckbox(shops, { shops = it }, "Crear también una tienda surtida de cada tipo que tiene")
        YButton("Guardar como lugar", {
            val now = nowMillis()
            val place = Cities.toEntry(x, now)
            val more = if (shops) Cities.shops(x, place, now) else emptyList()
            state.update { it.copy(entries = it.entries + place + more, updatedAt = now) }
            state.openEntryId = place.id
            state.notify("«${place.name}» guardado" + if (more.isEmpty()) "" else " con ${more.size} tiendas")
        }, kind = YButtonKind.FILLED)
    }
}

@Composable
private fun TreasurePanel(state: AppState, c: Campaign) {
    var level by remember { mutableStateOf(c.entries.filter { it.player != null }.maxOfOrNull { it.playerLevel() }?.coerceIn(1, 20) ?: 1) }
    var size by remember { mutableStateOf(Treasures.Size.CHEST) }
    var loot by remember { mutableStateOf<Treasure?>(null) }
    YText("TESOROS", style = Yg.type.title)
    YText("Monedas y objetos según el nivel del grupo. Las cantidades son una propuesta: quita lo que sobre antes de entregarlo.", style = Yg.type.small, color = Yg.c.muted)
    ToolButtons {
        YPicker("Nivel del grupo", "$level", (1..20).toList(), { "$it" }, { level = it })
        YPicker("De dónde sale", size.label, Treasures.Size.entries, { it.label }, { size = it })
    }
    ToolButtons { YButton("Tirar", { loot = Treasures.roll(level, size, SeededRandom(newSeed())) }, icon = Icons.Outlined.Casino, kind = YButtonKind.FILLED) }
    loot?.let { t ->
        Column(Modifier.fillMaxWidth().background(Yg.c.bg, YShape).border(1.dp, Yg.c.line, YShape).padding(14.dp), Arrangement.spacedBy(8.dp)) {
            YText(Money.text(c, t.copper), style = Yg.type.heading)
            t.items.forEach { i ->
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), androidx.compose.ui.Alignment.CenterVertically) {
                    YText(listOfNotNull(i.name + if (i.quantity > 1) " ×${i.quantity}" else "", i.profile?.price?.ifBlank { null }).joinToString(" · "), Modifier.weight(1f))
                    YButton("Quitar", { loot = t.copy(items = t.items - i) })
                }
            }
        }
        val owners = c.entries.filter { it.category.hasInventory && !it.archived }.sortedBy { it.category != Category.PLAYER }
        YPicker("Guardar en el inventario de", "Elegir…", owners, { it.name }, { o ->
            state.update { Treasures.give(it, t, o.id, nowMillis()) }; state.notify("Tesoro entregado a ${o.name}"); loot = null
        })
    }
}

/** El Dado de Caras Infinitas. La primera vez avisa lo que puede hacer. */
@Composable
internal fun InfiniteDieDialog(state: AppState, c: Campaign) {
    val close = { state.infiniteOpen = false }
    var event by remember { mutableStateOf<InfiniteEvent?>(null) }
    fun roll() { state.campaign?.let { event = InfiniteDie.roll(it, SeededRandom(newSeed()), nowMillis()) } }
    YDialog("Dado de Caras Infinitas", close, actions = {
        if (!c.infiniteDie) {
            YButton("Dejarlo dormir", close)
            YButton("Despertarlo", { state.update { it.copy(infiniteDie = true) }; roll() }, kind = YButtonKind.FILLED)
        } else {
            YButton("Cerrar", close)
            event?.let { e -> YButton("Que pase", { state.update { InfiniteDie.save(it, e, nowMillis()) }; state.notify("Guardado en Notas" + if (e.invented.isEmpty()) "" else ", con ${e.invented.size} fichas nuevas"); event = null }) }
            YButton(if (event == null) "Tirar" else "Otra cara", ::roll, kind = YButtonKind.FILLED)
        }
    }) {
        val e = event
        when {
            !c.infiniteDie -> {
                YText("Este dado no da números: da sucesos, con la gente y los lugares de tu campaña y con cosas que nadie había visto.")
                YText("Puede cambiar mucho la historia. Es para ti, no para que lo tiren los jugadores. Nada se guarda hasta que tú digas.", color = Yg.c.muted)
            }
            e == null -> YText("El dado espera.", color = Yg.c.muted)
            else -> {
                YText(e.title, style = Yg.type.title)
                MarkdownText(e.text)
                e.invented.forEach { YText("Nuevo: ${it.name}. ${it.summary}", style = Yg.type.small, color = Yg.c.muted) }
            }
        }
    }
}
