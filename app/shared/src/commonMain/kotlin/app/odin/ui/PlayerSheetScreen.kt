@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Upload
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
import app.odin.core.system.isGeneric
import app.odin.core.system.rules
import app.odin.core.Campaign
import app.odin.core.ClassLevel
import app.odin.core.Entry
import app.odin.core.PlayerProfile
import app.odin.core.classText
import app.odin.core.totalLevel
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDivider
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat

private enum class SheetTab(val label: String) {
    COMBAT("Combate"),
    FEATURES("Rasgos"),
    SPELLS(""),
    INVENTORY("Inventario"),
    STORY("Historia"),
    RELATIONS("Relaciones"),
}

/** Hoja completa de un PJ a pantalla entera dentro de la pestaña Personajes. "Volver" y Esc regresan a la lista. */
@Composable
fun PlayerSheetScreen(state: AppState, c: Campaign, e: Entry) {
    val save: (Entry) -> Unit = { state.saveEntry(it) }
    val colors = Yg.c
    val generic = c.rules.isGeneric
    var activeTab by remember(e.id) { mutableStateOf(SheetTab.COMBAT) }
    var confirmDelete by remember(e.id) { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().clip(YShape).background(colors.surface).border(1.dp, colors.line, YShape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            YButton("Volver", onClick = { state.fullPlayerSheetId = null }, icon = Icons.AutoMirrored.Outlined.ArrowBack)
            YText(
                "HOJA DE PERSONAJE",
                style = Yg.type.heading,
                color = colors.muted,
                modifier = Modifier.weight(1f),
            )
            if (state.playerFilePath == null) {
                if (!generic) YButton("Importar desde .json", onClick = { importNivel20(state, e, save) }, icon = Icons.Outlined.Upload)
                YButton("Para el jugador", onClick = { exportForPlayer(state, e) }, icon = Icons.Outlined.Download)
                YButton("Del jugador", onClick = { importFromPlayer(state, e) }, icon = Icons.Outlined.Upload)
                YIconButton(
                    if (e.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                    if (e.archived) "Desarchivar" else "Archivar",
                    onClick = { toggleArchive(state, e.id); state.notify(if (e.archived) "\"${e.name}\" desarchivado" else "\"${e.name}\" archivado. Sigue en la campaña, solo se oculta.") },
                )
                YIconButton(Icons.Outlined.Delete, "Eliminar personaje", onClick = { confirmDelete = true })
            } else {
                YText("Se guarda solo en tu archivo", style = Yg.type.small, color = colors.muted)
            }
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

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val cols = sheetColumns(maxWidth)
        // Con 3 columnas los rasgos ya salen en la hoja de combate: la pestaña aparte los repetiría.
        val tabs = SheetTab.entries.filter { (cols < 3 || generic || it != SheetTab.FEATURES) && !(generic && it == SheetTab.SPELLS) }
        val shown = if (activeTab == SheetTab.FEATURES && cols == 3 && !generic) SheetTab.COMBAT else activeTab
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PlayerSheetHeader(state, c, e, save)

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                tabs.forEach { t ->
                    val on = t == shown
                    Box(
                        Modifier.clip(YShape)
                            .background(if (on) colors.accent else colors.bg)
                            .border(1.dp, if (on) colors.accent else colors.line, YShape)
                            .clickable { activeTab = t }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        YText(
                            (if (t == SheetTab.SPELLS) term("spells") else t.label).uppercase(),
                            style = Yg.type.label,
                            color = if (on) colors.onAccent else colors.text,
                            maxLines = 1,
                        )
                    }
                }
            }

            YDivider()

            when (shown) {
                SheetTab.COMBAT -> if (generic) SystemSheet(state, c, e, save) else PlayerCombatTab(state, c, e, save, cols)
                SheetTab.FEATURES -> PlayerFeaturesTab(e, save)
                SheetTab.SPELLS -> PlayerSpellsTab(state, e, save)
                SheetTab.INVENTORY -> PlayerEquipmentTab(state, c, e, save)
                SheetTab.STORY -> PlayerStoryTab(state, c, e, save)
                SheetTab.RELATIONS -> RelationsSection(state, c, e)
            }
            Spacer(Modifier.height(16.dp))
        }
        }
    }
}

@Composable
private fun PlayerSheetHeader(state: AppState, c: Campaign, e: Entry, save: (Entry) -> Unit) {
    val colors = Yg.c
    val p = e.player ?: PlayerProfile()
    fun setP(np: PlayerProfile) = save(e.copy(player = np))
    val resolvedPortrait = e.portraitPath?.let { state.filePath(it) }
    val image: ImageBitmap? = remember(resolvedPortrait) {
        resolvedPortrait?.let { runCatching { state.platform.loadImage(it) }.getOrNull() }
    }
    var editingClasses by remember(e.id) { mutableStateOf(false) }

    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(width = 124.dp, height = 156.dp).clip(YShape).background(colors.bg)
                .border(2.dp, Yg.cat(e.category), YShape)
                .clickable { state.choosePortrait(e.id) },
            contentAlignment = Alignment.Center,
        ) {
            if (image != null) {
                Image(image, e.name, contentScale = ContentScale.Crop, modifier = Modifier.size(width = 124.dp, height = 156.dp))
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    YIcon(Icons.Outlined.Person, null, tint = colors.muted, size = 32.dp)
                    YText("Elegir\nretrato", style = Yg.type.small, color = colors.muted, textAlign = TextAlign.Center)
                }
            }
        }

        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (image != null) app.odin.ui.combat.ShowToPlayers(state, e.portraitPath, "Enseñar retrato")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                YTextField(e.name, { save(e.copy(name = it)) }, Modifier.width(240.dp), label = "Personaje", placeholder = "Nombre del personaje")
                YTextField(p.playerName, { setP(p.copy(playerName = it)) }, Modifier.width(200.dp), label = "Jugador", placeholder = "Quién lo lleva")
                YTextField(p.race, { setP(p.copy(race = it)) }, Modifier.width(180.dp), label = "Raza", placeholder = "Elfo, humano…")
            }

            if (!c.rules.isGeneric) FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                val cls = p.classText().ifBlank { e.stats?.level?.takeIf { it.isNotBlank() } ?: "Sin clase" }
                val lvl = p.totalLevel()
                val summaryLine = if (lvl > 0) "$cls · Nivel $lvl" else cls
                YText(summaryLine, style = Yg.type.heading, color = colors.accent)
                YButton(if (editingClasses) "Listo" else "Editar clases", onClick = { editingClasses = !editingClasses })
                LevelButtons(state, c, e)
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                YTextField(p.background, { setP(p.copy(background = it)) }, Modifier.width(180.dp), label = "Trasfondo", placeholder = "Acólito, soldado…")
                YTextField(p.alignment, { setP(p.copy(alignment = it)) }, Modifier.width(180.dp), label = "Alineamiento", placeholder = "Caótico bueno…")
                NumberBox(termShort("xp"), p.xp, Modifier.width(104.dp), maxDigits = 7) { setP(p.copy(xp = it)) }
            }
        }
    }

    if (editingClasses) {
        Column(
            Modifier.fillMaxWidth().clip(YShape).background(colors.bg).border(1.dp, colors.line, YShape).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            YText("CLASES Y SUBCLASES", style = Yg.type.small, color = colors.muted)
            p.classes.forEachIndexed { idx, cl ->
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.Bottom,
                ) {
                    YTextField(
                        cl.name,
                        { v -> setP(p.copy(classes = p.classes.replaceAt(idx, cl.copy(name = v)))) },
                        Modifier.width(160.dp),
                        label = "Clase",
                        placeholder = "Guerrero",
                    )
                    // Hasta 30: la mayoría de campañas llega a 20, pero algunas siguen con niveles épicos.
                    NumberStepper("Nivel", cl.level, 1, 30) { v ->
                        setP(p.copy(classes = p.classes.replaceAt(idx, cl.copy(level = v))))
                    }
                    YTextField(
                        cl.subclass,
                        { v -> setP(p.copy(classes = p.classes.replaceAt(idx, cl.copy(subclass = v)))) },
                        Modifier.width(200.dp),
                        label = "Subclase",
                        placeholder = "Maestro de batalla…",
                    )
                    YIconButton(Icons.Outlined.Close, "Quitar clase", onClick = {
                        setP(p.copy(classes = p.classes.filterIndexed { j, _ -> j != idx }))
                    })
                }
            }
            YButton("Clase", onClick = { setP(p.copy(classes = p.classes + ClassLevel(""))) }, icon = Icons.Outlined.Add)
        }
    }
}

internal fun <T> List<T>.replaceAt(index: Int, value: T): List<T> = mapIndexed { i, old -> if (i == index) value else old }
