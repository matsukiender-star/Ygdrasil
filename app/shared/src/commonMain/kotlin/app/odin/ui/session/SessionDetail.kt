@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui.session

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.SessionLog
import app.odin.core.notebook.Attachment
import app.odin.core.notebook.AttachmentKind
import app.odin.core.notebook.BlockMark
import app.odin.core.notebook.BlockState
import app.odin.core.notebook.Blocks
import app.odin.core.notebook.SessionFlow
import app.odin.core.notebook.SessionStatus
import app.odin.ui.AppState
import app.odin.ui.ConfirmDeleteDialog
import app.odin.ui.Tab
import app.odin.ui.api
import app.odin.ui.kit.LocalWidePanes
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YCheckbox
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg

private val APPEAR = setOf(Category.PLACE, Category.PLAYER, Category.CHARACTER, Category.THEME)

@Composable
private fun SessionCard(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val colors = Yg.c
    Column(
        modifier.fillMaxWidth().background(colors.surface, YShape).border(1.dp, colors.line, YShape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        YText(title.uppercase(), style = Yg.type.label, color = colors.muted)
        content()
    }
}

/** Una sesión: páginas, pendiente de la anterior, adjuntos, notas rápidas y el diario de después. */
@Composable
fun SessionDetail(
    state: AppState,
    c: Campaign,
    s: SessionLog,
    showLeftToggle: Boolean = false,
    onOpenLeft: () -> Unit = {},
) {
    val colors = Yg.c
    val ui = state.sessionUi
    var diaryOpen by remember(s.id) { mutableStateOf(s.summary.isNotBlank() || s.status == SessionStatus.PLAYED) }
    var nextOpen by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val pages = sessionPages(c, s)
    val prev = c.sessions.filter { it.number < s.number }.maxByOrNull { it.number }

    val planCard: @Composable () -> Unit = {
        SessionCard("Plan de sesión (Libreta)") {
            if (pages.isEmpty()) YText("Esta sesión aún no tiene páginas.", color = colors.muted)
            pages.forEach { p ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    YText(p.title, Modifier.weight(1f).clickable(role = Role.Button) { state.tab = Tab.NOTEBOOK; state.notebook.open(p.id) }, color = colors.accent, maxLines = 1)
                    YIconButton(Icons.Outlined.Close, "Quitar de la sesión", onClick = { ui.markPage(p.id, null) })
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val free = c.pages.filter { p -> pages.none { it.id == p.id } }
                if (free.isNotEmpty()) YPicker(null, "Vincular página existente", free, { it.title }, { ui.markPage(it.id, s.id) })
                YPicker(null, "Crear página nueva", remember { ui.sessionTemplates() }, { it.title }, { ui.newSessionPage(s.id, it.id) })
            }
        }
    }
    val diaryCard: @Composable () -> Unit = {
        SessionCard("Diario de después") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                YText(if (diaryOpen) "▾ Ocultar diario" else "▸ Abrir diario", Modifier.clickable(role = Role.Button) { diaryOpen = !diaryOpen }, style = Yg.type.label, color = colors.accent)
            }
            if (diaryOpen) Diary(state, c, s)
        }
    }
    val pendingCard: @Composable () -> Unit = {
        SessionCard("Pendiente de la sesión anterior") { Pending(state, c, s, prev) }
    }
    val attachmentsCard: @Composable () -> Unit = {
        SessionCard("Adjuntos de sesión") {
            s.attachments.forEach { a -> AttachmentRow(state, c, s, a) }
            if (s.attachments.isEmpty()) YText("Sin adjuntos.", color = colors.muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                fun attach(kind: AttachmentKind, id: String) = state.api { cc, now -> SessionFlow.attach(cc, s.id, Attachment(kind, id), now) }
                if (c.library.isNotEmpty()) YPicker(null, "Adjuntar de la Biblioteca", c.library, { it.title }, { attach(AttachmentKind.LIBRARY, it.id) })
                val creatures = c.entries.filter { it.category == Category.CREATURE && !it.archived }
                if (creatures.isNotEmpty()) YPicker(null, "Adjuntar criatura", creatures, { it.name }, { attach(AttachmentKind.CREATURE, it.id) })
                if (c.pages.isNotEmpty()) YPicker(null, "Enlazar página", c.pages, { it.title }, { attach(AttachmentKind.PAGE, it.id) })
                YButton("Adjuntar imagen", {
                    state.platform.pickOpenFile("Elegir imagen", listOf("png", "jpg", "jpeg", "webp")) { path ->
                        if (path == null) return@pickOpenFile
                        runCatching { state.repo.storeFile(c.id, "imagenes", state.platform.displayName(path), state.platform.readBytes(path)) }
                            .onSuccess { attach(AttachmentKind.IMAGE, it) }
                            .onFailure { state.notify("No se pudo copiar la imagen: ${it.message}") }
                    }
                })
            }
        }
    }
    val notes = s.quickNotes
    val quickNotesCard: @Composable () -> Unit = {
        if (notes.isNotEmpty()) SessionCard("Notas rápidas (${notes.count { !it.processed }} sin procesar)") {
            notes.forEach { n -> YText((if (n.processed) "✓ " else "• ") + n.text, color = if (n.processed) colors.muted else colors.text) }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            Modifier.fillMaxWidth().background(colors.surface, YShape).border(1.dp, colors.line, YShape).padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showLeftToggle && LocalWidePanes.current) {
                YIconButton(Icons.Outlined.ChevronRight, "Mostrar sesiones", onOpenLeft)
            }
            Column(Modifier.weight(1f)) {
                YText("SESIÓN ${s.number}", style = Yg.type.title, maxLines = 1)
                YText(
                    listOf(s.status.label(), s.realDate, s.worldDate, c.name).filter { it.isNotBlank() }.joinToString(" · "),
                    style = Yg.type.small,
                    color = colors.muted,
                    maxLines = 1,
                )
            }
            YIconButton(Icons.Outlined.Delete, "Eliminar sesión", onClick = { deleting = true })
            if (s.status != SessionStatus.PLAYED) YButton("Cerrar sesión", { ui.closingId = s.id })
            YButton("Entrar a Mesa", { ui.startSession(s.id) }, kind = YButtonKind.FILLED, icon = Icons.Outlined.PlayArrow)
        }

        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 680.dp) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.weight(1.35f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        planCard()
                        diaryCard()
                        YButton("Preparar la siguiente sesión", { nextOpen = true })
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        pendingCard()
                        quickNotesCard()
                        attachmentsCard()
                    }
                }
            } else {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    planCard()
                    pendingCard()
                    quickNotesCard()
                    attachmentsCard()
                    diaryCard()
                    YButton("Preparar la siguiente sesión", { nextOpen = true })
                }
            }
        }
    }
    if (nextOpen) NewSessionDialog(ui, s.id) { nextOpen = false }
    if (deleting) ConfirmDeleteDialog(state, "Eliminar sesión ${s.number}", "la sesión ${s.number}", {
        state.update { cc -> cc.copy(sessions = cc.sessions.filter { it.id != s.id }, pages = cc.pages.map { if (it.sessionId == s.id) it.copy(sessionId = null, sessionRole = null) else it }) }
        ui.selectedId = null
    }, { deleting = false })
}

/** Lo que quedó sin jugar de la sesión anterior; marcar la casilla lo da por resuelto en esta sesión. */
@Composable
private fun Pending(state: AppState, c: Campaign, s: SessionLog, prev: SessionLog?) {
    val ids = (s.carriedFrom + prev?.let { p -> SessionFlow.pending(c, p.id).mapNotNull { it.blockId } }.orEmpty()).distinct()
    val notes = prev?.let { p -> SessionFlow.pending(c, p.id).filter { it.noteId != null } }.orEmpty()
    if (ids.isEmpty() && notes.isEmpty()) return YText("Nada pendiente.", color = Yg.c.muted)
    val labels = c.pages.flatMap { p -> Blocks.parse(p.body).filterIsInstance<app.odin.core.notebook.Block.Callout>().filter { it.id != null } }
        .associate { it.id!! to pendingLabel(it) }
    ids.forEach { id ->
        val done = id in s.blockState
        YCheckbox(done, { on -> state.sessionUi.editSession(s) { it.copy(blockState = if (on) it.blockState + (id to BlockMark(BlockState.RESOLVED)) else it.blockState - id) } }, labels[id] ?: "Bloque borrado")
    }
    notes.forEach { YText("• Nota: ${it.label}", color = Yg.c.muted) }
}

/** Título del bloque; sin título, su tipo y el inicio del texto ("Secreto: El farero es el cultista…"). */
private fun pendingLabel(b: app.odin.core.notebook.Block.Callout): String {
    b.title.trim().takeIf { it.isNotEmpty() }?.let { return it }
    val kind = when (b.kind) {
        app.odin.core.notebook.CalloutKind.READ -> "Leer"
        app.odin.core.notebook.CalloutKind.CHECK -> "Tirada"
        app.odin.core.notebook.CalloutKind.SECRET -> "Secreto"
        app.odin.core.notebook.CalloutKind.ENCOUNTER -> "Encuentro"
        else -> b.tag.replaceFirstChar { it.uppercase() }
    }
    val text = b.content.replace(Regex("@\\[([^\\]]+)]\\([^)]*\\)"), "$1").lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: return kind
    return "$kind: " + if (text.length > 50) text.take(50).trimEnd() + "…" else text
}

@Composable
private fun AttachmentRow(state: AppState, c: Campaign, s: SessionLog, a: Attachment) {
    val colors = Yg.c
    val (kind, name, action) = when (a.kind) {
        AttachmentKind.LIBRARY -> Triple("Biblioteca", c.library.firstOrNull { it.id == a.refId }?.title, "Abrir" to { state.tab = Tab.LIBRARY })
        AttachmentKind.CREATURE -> Triple("Criatura", c.entries.firstOrNull { it.id == a.refId }?.name, "Ver en bestiario" to { state.tab = Tab.BESTIARY; state.openEntryId = a.refId })
        AttachmentKind.IMAGE -> Triple("Imagen", a.refId.substringAfterLast('/'), null)
        AttachmentKind.PAGE -> Triple("Página", c.pages.firstOrNull { it.id == a.refId }?.title, "Abrir" to { state.tab = Tab.NOTEBOOK; state.notebook.open(a.refId) })
    }
    Row(Modifier.fillMaxWidth().border(1.dp, colors.line, YShape).padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        YText(kind, style = Yg.type.small, color = colors.muted, modifier = Modifier.width(84.dp))
        YText(name ?: "Ya no existe", Modifier.weight(1f), maxLines = 1)
        if (action != null && name != null) YButton(action.first, action.second)
        if (a.kind == AttachmentKind.IMAGE) app.odin.ui.combat.ShowToPlayers(state, a.refId, "Enseñar")
        YIconButton(Icons.Outlined.Close, "Quitar adjunto", onClick = { state.sessionUi.editSession(s) { it.copy(attachments = it.attachments - a) } })
    }
}

@Composable
private fun Diary(state: AppState, c: Campaign, s: SessionLog) {
    val ui = state.sessionUi
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            YTextField(s.realDate, { v -> ui.editSession(s) { it.copy(realDate = v) } }, Modifier.weight(1f), label = "Fecha real", placeholder = "17/12/2026")
            YTextField(s.worldDate, { v -> ui.editSession(s) { it.copy(worldDate = v) } }, Modifier.weight(1f), label = "Fecha del mundo")
            YPicker("Estado", s.status.label(), SessionStatus.entries, { it.label() }, { st -> ui.editSession(s) { it.copy(status = st) } })
        }
        YTextField(s.summary, { v -> ui.editSession(s) { it.copy(summary = v) } }, label = "Resumen", placeholder = "Qué pasó en la sesión…", singleLine = false)
        YTextField(s.openThreads, { v -> ui.editSession(s) { it.copy(openThreads = v) } }, label = "Hilos abiertos", singleLine = false)
        YTextField(s.closedThreads, { v -> ui.editSession(s) { it.copy(closedThreads = v) } }, label = "Hilos resueltos", singleLine = false)
        YText("Aparecen", style = Yg.type.small, color = Yg.c.muted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            c.entries.filter { it.id in s.entryIds }.forEach { e ->
                Row(Modifier.border(1.dp, Yg.c.line, YShape).padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    YText(e.name, Modifier.clickable(role = Role.Button) { state.openEntryId = e.id }, maxLines = 1)
                    YIconButton(Icons.Outlined.Close, "Quitar a ${e.name}", onClick = { ui.editSession(s) { it.copy(entryIds = it.entryIds - e.id) } })
                }
            }
            val candidates = c.entries.filter { it.category in APPEAR && it.id !in s.entryIds }.sortedBy { it.name.lowercase() }
            if (candidates.isNotEmpty()) YPicker(null, "Agregar", candidates, { it.name }, { e -> ui.editSession(s) { it.copy(entryIds = it.entryIds + e.id) } })
        }
    }
}
