@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui.session

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.checkBonus
import app.odin.core.SessionLog
import app.odin.core.nowMillis
import app.odin.core.notebook.BlockMark
import app.odin.core.notebook.BlockState
import app.odin.core.notebook.Blocks
import app.odin.core.notebook.CalloutKind
import app.odin.ui.AppState
import app.odin.ui.DiceTray
import app.odin.ui.kit.LocalWidePanes
import app.odin.ui.kit.ThreePane
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YDivider
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTooltip
import app.odin.ui.kit.Yg
import app.odin.ui.notebook.BlockView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Modo Mesa: escenas a la izquierda, el bloque actual al centro (sin edición) y dados y enemigos a la derecha. */
@Composable
fun MesaView(state: AppState, c: Campaign) {
    val ui = state.sessionUi
    var leftOpen by remember { mutableStateOf(true) }
    var rightOpen by remember { mutableStateOf(true) }
    val (scenes, steps) = ui.build(c)
    val marks = ui.marks(c)
    val play = steps.filter { it.playable }
    val curStep = play.getOrNull(ui.cur)
    val session = c.sessions.firstOrNull { it.id == ui.mesaSessionId }
    val listState = rememberLazyListState()
    // El atajo de nota rápida abre el panel; ahí la casilla toma el cursor.
    LaunchedEffect(ui.quickNoteOpen) { if (ui.quickNoteOpen) rightOpen = true }
    val loose = if (state.tableView) null else state.combatUi.loose(c)
    val above = if (loose == null) 0 else 1
    val scope = rememberCoroutineScope()
    LaunchedEffect(ui.cur, steps.size) {
        val i = steps.indexOfFirst { it.id != null && it.id == curStep?.id }
        if (i >= 0) listState.animateScrollToItem((i - 1).coerceAtLeast(0) + above)
    }
    // Al empezarla y al cerrar la ventana de criaturas, a la vista desde sus botones.
    val looseOpen = loose != null && state.combatUi.current(c)?.id == loose.id
    LaunchedEffect(loose?.id, state.combatUi.adding) {
        if (!looseOpen || state.combatUi.adding) return@LaunchedEffect
        androidx.compose.runtime.withFrameNanos { }
        listState.scrollToItem(0)
    }
    ThreePane(
        left = { Scenes(ui, scenes, steps, marks, curStep) { scene ->
            // Una escena sin nada que jugar solo se enseña.
            val i = steps.indexOfFirst { it.scene >= scene }
            if (i >= 0) scope.launch { listState.animateScrollToItem(i + above) }
        } },
        center = {
            val inPanel = LocalWidePanes.current && !state.tableView
            DisposableEffect(inPanel) { ui.notesInPanel = inPanel; onDispose { ui.notesInPanel = false } }
            Column(Modifier.fillMaxSize()) {
                Header(
                    state,
                    ui,
                    session,
                    c,
                    steps,
                    leftOpen = leftOpen,
                    rightOpen = rightOpen,
                    onToggleLeft = { leftOpen = !leftOpen },
                    onToggleRight = { rightOpen = !rightOpen },
                )
                YDivider()
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), listState, contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (loose != null) item(key = "loose") {
                        Column(Modifier.fillMaxWidth().background(Yg.c.surface, YShape).border(1.5.dp, Yg.c.accent, YShape).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            YText(loose.name, style = Yg.type.heading)
                            app.odin.ui.combat.CombatInBlock(state, c, loose)
                        }
                    }
                    items(steps) { step ->
                        val i = play.indexOfFirst { it.id == step.id }
                        StepView(state, ui, c, step, i, marks[step.id], curStep != null && step.id == curStep.id)
                    }
                }
            }
        },
        right = { Right(state, ui, c) },
        leftOpen = leftOpen, rightOpen = rightOpen,
        onToggleLeft = { leftOpen = !leftOpen }, onToggleRight = { rightOpen = !rightOpen },
        showBar = false,
    )
}

@Composable
private fun Header(
    state: AppState,
    ui: SessionUi,
    session: SessionLog?,
    c: Campaign,
    steps: List<MesaStep>,
    leftOpen: Boolean,
    rightOpen: Boolean,
    onToggleLeft: () -> Unit,
    onToggleRight: () -> Unit,
) {
    val title = session?.let { "Sesión ${it.number}" } ?: c.pages.firstOrNull { p -> steps.firstOrNull()?.pageId == p.id }?.title ?: "Mesa"
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (LocalWidePanes.current) {
            YIconButton(Icons.Outlined.Folder, if (leftOpen) "Plegar escenas" else "Mostrar escenas", onToggleLeft)
        }
        YText(title, style = Yg.type.heading, modifier = Modifier.weight(1f), maxLines = 1)
        Clock(ui.startedAt)
        if (!state.tableView && state.combatUi.loose(c) == null) YTooltip("Una pelea que no estaba preparada: entra el grupo y eliges criaturas") {
            YButton("Combate", { state.combatUi.improvise() })
        }
        YButton("Reglas", { state.rulesOpen = true })
        YButton("Salir de Mesa", { ui.exitMesa() })
        if (LocalWidePanes.current) {
            YIconButton(Icons.Outlined.Info, if (rightOpen) "Plegar panel" else "Mostrar panel", onToggleRight)
        }
    }
}

@Composable
private fun Clock(start: Long) {
    var now by remember { mutableLongStateOf(nowMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = nowMillis() } }
    val s = ((now - start) / 1000).coerceAtLeast(0)
    YText("%02d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60), style = Yg.type.heading, color = Yg.c.accent)
}

@Composable
private fun Scenes(ui: SessionUi, scenes: List<MesaScene>, steps: List<MesaStep>, marks: Map<String, BlockMark>, curStep: MesaStep?, onShow: (Int) -> Unit) {
    val colors = Yg.c
    val play = steps.filter { it.playable }
    Column(Modifier.fillMaxSize().background(colors.surface).verticalScroll(rememberScrollState()).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        YText("ESCENAS", style = Yg.type.label, color = colors.muted)
        scenes.forEachIndexed { i, sc ->
            val mine = play.filter { it.scene == i }
            val status = when {
                mine.isEmpty() -> ""
                curStep != null && curStep.scene == i -> "Activa"
                mine.all { it.id in marks } -> "Resuelta"
                else -> "Pendiente"
            }
            val active = status == "Activa"
            val bg = if (active) colors.accent else androidx.compose.ui.graphics.Color.Transparent
            val fg = if (active) colors.onAccent else colors.text
            val sub = if (active) colors.onAccent else colors.muted
            Column(
                Modifier.fillMaxWidth().background(bg, YShape)
                    .clickable(role = Role.Button) {
                        val j = play.indexOfFirst { it.scene == i && it.id !in marks }.takeIf { it >= 0 } ?: play.indexOfFirst { it.scene == i }
                        if (j >= 0) ui.cur = j else onShow(i)
                    }.padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                YText(sc.title, color = fg, maxLines = 2)
                if (status.isNotEmpty()) YText(status, style = Yg.type.small, color = sub)
            }
        }
    }
}

@Composable
private fun StepView(state: AppState, ui: SessionUi, c: Campaign, step: MesaStep, index: Int, mark: BlockMark?, current: Boolean) {
    val colors = Yg.c
    val onMention = { id: String -> state.openEntryId = id }
    if (!step.playable) return app.odin.ui.editor.ReadOnlyDocumentView(step.raw, c, onMention, book = true)
    val b = step.callout!!
    if (mark != null) {
        // Jugado: una línea con palomita.
        val what = when (b.kind) {
            CalloutKind.CHECK -> Blocks.check(b)?.let { "CD ${it.dc} ${it.skill}" } ?: b.tag
            CalloutKind.SECRET -> "Revelado"
            CalloutKind.ENCOUNTER -> "Encuentro: " + b.title.ifBlank { "resuelto" }
            else -> "Leído: " + b.title.ifBlank { "bloque" }
        }
        Row(Modifier.fillMaxWidth().background(colors.surface, YShape).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            YIcon(Icons.Outlined.Check, "Jugado", tint = colors.muted, size = 18.dp)
            YText(listOf(what, mark.result.takeIf { it.isNotBlank() }?.let { if (b.kind == CalloutKind.CHECK && it.first().isDigit()) "sacó $it" else it }).filterNotNull().joinToString(" · "), Modifier.weight(1f), color = colors.muted, maxLines = 1)
            YButton("Reabrir", { ui.reopen(index, step) })
        }
        return
    }
    val cardMod = Modifier.fillMaxWidth().background(colors.surface, YShape)
        .let { if (current) it.border(1.5.dp, colors.accent, YShape) else it }
        .padding(12.dp)
    Column(cardMod, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (b.kind == CalloutKind.SECRET) Secret(state, c, step, onMention)
        else app.odin.ui.editor.ReadOnlyDocumentView(step.raw, c, onMention, book = true, framed = false)
        // La pelea se juega dentro de su bloque, sin perder el texto de alrededor.
        val fight = state.combatUi.ofBlock(c, b.id)
        if (fight != null) return@Column app.odin.ui.combat.CombatInBlock(state, c, fight)
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (b.kind) {
                CalloutKind.READ -> YButton("Leído", { ui.runAt(index) }, kind = YButtonKind.FILLED)
                CalloutKind.CHECK -> {
                    val party = c.entries.filter { it.category == Category.PLAYER && !it.archived && it.player != null }
                    val skill = Blocks.check(b)?.skill.orEmpty()
                    fun roll(who: List<Entry>) { ui.cur = index; ui.rollCheck(step, who); ui.move(1) }
                    party.forEach { e -> YButton("${e.name} ${e.checkBonus(skill).let { if (it < 0) "$it" else "+$it" }}", { roll(listOf(e)) }, kind = YButtonKind.FILLED) }
                    if (party.size > 1) YButton("Todo el grupo", { roll(party) })
                    YButton("d20 sin bono", { roll(emptyList()) })
                }
                CalloutKind.SECRET -> YButton("Marcar como revelado", { ui.runAt(index) })
                else -> {
                    YButton("Iniciar combate", { ui.cur = index; state.combatUi.create(b.title, Blocks.encounterCreatures(b, c), b.id) }, kind = YButtonKind.FILLED)
                    YButton("Abrir enemigos", { ui.showEnemies(step) })
                    YButton("Resuelto", { ui.runAt(index) })
                }
            }
        }
    }
}

/** El secreto va tapado; solo se ve mientras se mantiene presionado. */
@Composable
private fun Secret(state: AppState, c: Campaign, step: MesaStep, onMention: (String) -> Unit) {
    val colors = Yg.c
    var held by remember(step.id) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().pointerInput(step.id) { detectTapGestures(onPress = { held = true; tryAwaitRelease(); held = false }) }) {
        if (held) app.odin.ui.editor.ReadOnlyDocumentView(step.raw, c, onMention, book = true, framed = false)
        else Row(Modifier.fillMaxWidth().background(colors.line, YShape).padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            YIcon(Icons.Outlined.Lock, null, size = 18.dp)
            YText("Secreto · Mantener para ver")
        }
    }
}

@Composable
private fun Right(state: AppState, ui: SessionUi, c: Campaign) {
    val colors = Yg.c
    var zoomed by remember { mutableStateOf<String?>(null) }
    val images = ui.mesaImages(c)
    Column(Modifier.fillMaxSize().background(colors.surface).verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!state.tableView) PartyPanel(state, c)
        if (!state.tableView) {
            YText("NOTAS", style = Yg.type.label, color = colors.muted)
            app.odin.ui.notebook.QuickNotes(state, c)
            YDivider()
        }
        YText("DADOS", style = Yg.type.label, color = colors.muted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            YButton("Tirar dados", { state.diceRollerOpen = true })
        }
        DiceTray(state, Modifier.fillMaxWidth())
        YDivider()
        YText("IMÁGENES", style = Yg.type.label, color = colors.muted)
        YButton("Pegar imagen", { ui.pasteMesaImage() }, icon = Icons.Outlined.ContentPaste)
        if (images.isEmpty()) {
            YText("Pulsa Ctrl+V para pegar una imagen del portapapeles.", style = Yg.type.small, color = colors.muted)
        } else {
            images.forEach { rel ->
                MesaImageCard(state, rel, onZoom = { zoomed = rel }, onRemove = { ui.removeMesaImage(rel) })
            }
        }
        val list = ui.enemies.mapNotNull { (n, id) -> c.entries.firstOrNull { it.id == id }?.let { n to it } }
        if (list.isNotEmpty()) { YDivider(); YText("ENEMIGOS", style = Yg.type.label, color = colors.muted) }
        list.forEach { (n, e) -> Enemy(state, e, n) }
    }
    zoomed?.let { rel ->
        val bmp = state.pageImage(rel)
        YDialog(
            title = rel.substringAfterLast('/'),
            onDismiss = { zoomed = null },
            actions = {
                YButton("Quitar", { ui.removeMesaImage(rel); zoomed = null })
                YButton("Cerrar", { zoomed = null }, kind = YButtonKind.FILLED)
            },
        ) {
            if (bmp != null) {
                Image(bmp, contentDescription = rel.substringAfterLast('/'), modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp), contentScale = ContentScale.Fit)
            } else {
                YText("No se pudo cargar la imagen.", color = colors.muted)
            }
        }
    }
}

@Composable
private fun MesaImageCard(state: AppState, relative: String, onZoom: () -> Unit, onRemove: () -> Unit) {
    val colors = Yg.c
    val name = relative.substringAfterLast('/')
    val bmp = state.pageImage(relative)
    Column(Modifier.fillMaxWidth().background(colors.bg, YShape).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            YText(name, style = Yg.type.small, color = colors.muted, modifier = Modifier.weight(1f), maxLines = 1)
            YIconButton(Icons.Outlined.Close, "Quitar imagen", onClick = { if (state.combatUi.shownImage == relative) state.combatUi.showImage(null); onRemove() })
        }
        if (bmp != null && state.platform.multiWindow) {
            val shown = state.combatUi.shownImage == relative && state.combatUi.playersWindow
            YButton(if (shown) "Dejar de enseñar" else "Enseñar a los jugadores", { state.combatUi.showImage(if (shown) null else relative) }, kind = if (shown) YButtonKind.FILLED else YButtonKind.OUTLINE)
        }
        if (bmp != null) {
            Image(
                bmp,
                contentDescription = name,
                modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp).clickable(role = Role.Button, onClick = onZoom),
                contentScale = ContentScale.Fit,
            )
        } else {
            YText("No se pudo cargar la imagen.", style = Yg.type.small, color = colors.muted)
        }
    }
}

@Composable
private fun Enemy(state: AppState, e: Entry, count: Int) {
    val colors = Yg.c
    Column(Modifier.fillMaxWidth().background(colors.bg, YShape).padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        YText(if (count > 1) "${e.name} ×$count" else e.name, style = Yg.type.heading)
        val st = e.stats
        if (st == null) YText("Sin hoja de combate.", color = colors.muted)
        else {
            YText("CA ${st.armorClass} · PG ${st.currentHp ?: st.hitPoints}/${st.hitPoints}")
            st.attacks.forEach { a -> YText(listOf(a.name, a.bonus, a.damage).filter { it.isNotBlank() }.joinToString(" · "), style = Yg.type.small) }
        }
        YButton("Ver ficha", { state.openEntryId = e.id })
    }
}
