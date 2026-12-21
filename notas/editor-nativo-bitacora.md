# Bitácora — Editor nativo en Compose (`v040-editor-nativo`)

Worktree: `~/Proyectos/Ygdrasil-editor-nativo`
Rama: `v040-editor-nativo`
Base: sincronizada desde `Ygdrasil-v035` (Kotlin 2.4.20, Compose Multiplatform 1.12.1) sin modificar `main` ni `Ygdrasil-v035`.

## Etapa 0 — Estudio y plan propio (20-12-2026)
- Se revisaron los archivos de `web/editor/src/` (`main.jsx`, `contextmenu.js`, `format.js`, `callouts.js`, `mentions.js`, `deadkeys.js`), `WebEditor.kt`, `WebFreeEditor.kt`, `PageEditor.kt`, `NotebookState.kt`, `Blocks.kt`, `Shortcuts.kt`, `Settings.kt` y `SettingsAppearance.kt`.
- Decisión de parser: parser/serializador propio *lossless* en `commonMain` (sin dependencias externas) para garantizar ida y vuelta exacta del Markdown, preservación de `^b-xxxx` y formato `> [!cd] 15 Percepción`.
- Entregables creados:
  - `docs/superpowers/plans/editor-nativo.md` (plan propio y checklist de paridad)
  - `pruebas/documento-maestro.md` (documento maestro de prueba)
  - `notas/editor-nativo-bitacora.md` (esta bitácora)

## Etapas 1 a 6 — Implementación y pruebas (20-12-2026)
- **Etapa 1 (`core/editor/`):** `EditorModel.kt`, `MarkdownCodec.kt`, `EditorTransaction.kt`, `InlineMarkdown.kt`. Pruebas: `MarkdownCodecTest`, `MarkdownFuzzTest` (300 docs), `CalloutFormatTest`, `TransactionTest`.
- **Etapa 2 (`ProseEditing.kt`, `ProsePiece.kt`):** `BasicTextField(TextFieldState)` con `OutputTransformation` por elemento (sin tocar `composition`, que es `internal` en Compose 1.12.1 y sin mutar offsets del IME). Atajos, continuación con `Enter` y niveles con `Tab`/`Shift+Tab`.
- **Etapa 3 (`TablePiece.kt`, `CalloutPiece.kt`, `ImagePiece.kt`, `MentionSupport.kt`, `EditorContextMenu.kt`):** cuadrícula editable de tablas, tarjetas de callout con `^b-` oculto y botón «Tirar» en `cd`, autocompletado de menciones, control de tamaño de imagen y barra/menú sin Material 3 con `focusProperties { canFocus = false }`.
- **Etapa 4 (`EditorNavigation.kt`):** flechas entre piezas, selección en el primer Backspace/Delete y borrado en el segundo.
- **Etapa 5 (`PageSelectionOps.kt`):** operaciones de copia, corte, formato y pegado sobre rango global de Markdown cruzando múltiples piezas.
- **Etapa 6 (`EditorHistory.kt`, `NativeFreeEditor.kt`, `Settings.kt`, `SettingsAppearance.kt`, `PageEditor.kt`):** historial `undo`/`redo` con agrupación (500 ms), diff silencioso para inyección de `^b-` sin mover cursor, contador de palabras e interruptor `Editor de la Libreta: Nativo (Compose) / Web (respaldo)`.
- **Verificación JVM:** 419/420 en la primera corrida completa; se ajustó el test `navigationTraverseForwardAndBack` para avanzar al final/inicio del segmento multilínea antes de saltar.
- **Pendiente de prueba manual de Matsuki:** escribir en Amanda (Hyprland) y Quinn con teclas muertas y acentos, probar arrastre visual de selección cruzando tablas/callouts, y decidir cuándo retirar el respaldo web.

### Commit Etapa 1 — QA y correcciones
- Se agregó soporte `__negrita__` y `_cursiva_` protegiendo `snake_case`.
- QA adversario detectó y se corrigieron:
  1. `ChangeSet.invert` en `EditorTransaction.kt`: clamping seguro de `oldTo` cuando `ch.from > originalDoc.length`.
  2. `InlineMarkdown.kt`: se detectan primero los rangos de código en línea para ignorar formato literal dentro de backticks.
  3. `MarkdownCodec.kt`: `splitTableCells` conserva `\` final si `escaped` queda en `true`.
- Pruebas añadidas: casos borde, ida y vuelta de todos los `.md` en `notas/` y `docs/`, underscore sin romper `snake_case` y código literal. Todas en verde.

### Commit Etapa 2 — QA y correcciones
- `Shortcuts.kt` y `AppState.kt`: se agregó el atajo central `STRIKETHROUGH` (`Ctrl+Shift+X`).
- `ProsePiece.kt`: ocultamiento real de delimitadores por elemento en `OutputTransformation` (`replace(s, e, "")` fusionando rangos solapados y borrando en orden inverso) y casillas interactivas.
- QA adversario detectó y se corrigieron:
  1. `ProsePiece.kt`: clic en casillas indentadas (`  - [ ] tarea`).
  2. `ProseEditing.kt`: `Shift+Tab` acotado a `start` para no mover el cursor a la línea anterior.
  3. `ProseEditing.kt`: `toggleWrap` normaliza selecciones invertidas (`selStart > selEnd`).
- Pruebas añadidas en `ProseEditorTest.kt` (atajos, escritura letra por letra, acentos NFC, rendimiento 20k palabras y regresiones QA). Todas en verde.

### Commit Etapa 3 — QA y correcciones
- Piezas especiales: `TablePiece.kt`, `CalloutPiece.kt`, `ImagePiece.kt`, `MentionSupport.kt`, `EditorContextMenu.kt` + `SpecialPiecesTest.kt`.
- QA adversario detectó y se corrigieron:
  1. `TablePiece.kt`: `− Columna` usa `it.take(nextCols)` y normaliza `alignments`; celdas con `TextFieldLineLimits.SingleLine`.
  2. `CalloutPiece.kt`: `remember(segment.blockId)` en `titleState`/`bodyState` para evitar arrastrar texto al reutilizar slots.
  3. `ImagePiece.kt`: botón `Auto` para regresar a `widthPx = null` (`![alt](ruta)`).

### Commit Etapa 4 — Navegación y pruebas
- `EditorNavigation.kt` + `EditorNavigationTest.kt`: matriz de navegación con piezas especiales consecutivas (`Tabla → Callout → Imagen → Código`), selección previa al borrado con `Backspace`/`Delete` y recorrido completo de ida y vuelta en `pruebas/documento-maestro.md`. En verde.

### Commit Etapa 5 — Selección multi-pieza y pruebas
- `PageSelectionOps.kt` + `PageSelectionTest.kt`: copiar/pegar entre mitad de párrafo y celda de tabla, cortar tabla y deshacer, selección invertida (`anchor > head`), negrita multi-pieza y pegado de Markdown compuesto. En verde.

### Commit Etapa 6 — Historial, guardado silencioso y Ajustes
- `EditorHistory.kt`: limpieza de warning `prev!!`, agrupación con `timestampMs = nowMillis()`.
- `NativeFreeEditor.kt`: inserción de tabla/callout/código usando el offset global real del cursor y sincronización silenciosa por `ChangeSet.diff` sin mover cursor ni scroll.
- `Settings.kt`, `SettingsAppearance.kt` y `PageEditor.kt`: interruptor `Editor de la Libreta: Nativo (Compose) / Web (respaldo)`.
- Suite completa `:app:shared:jvmTest` en verde.

### Commit Etapa 7 — Cierre y seguimiento de versiones
- Checklist de paridad actualizado en `docs/superpowers/plans/editor-nativo.md`.
- Historial de commits en `v040-editor-nativo`:
  - `cbfe6b5` base v0.3.5
  - `8794806` Etapa 0
  - `499348f` Etapa 1 (+ QA)
  - `b29d2ae` Etapa 2 (+ QA)
  - `2411e5d` Etapa 3 (+ QA)
  - `876bac4` Etapa 4
  - `77dc8ff` Etapa 5
  - `db14228` Etapa 6
- Todos los archivos nuevos del editor están muy por debajo de 700–800 líneas (máximo 284 líneas).
- Compilación de Android (`:app:android:assembleDebug`) en ejecución; pendiente de prueba a mano de Matsuki en Amanda (Hyprland) y Quinn.

### Correcciones tras prueba visual de Matsuki (20-12-2026)
- `ProseBoundary.kt`: blinda los `\n\n` estructurales alrededor de bloques especiales para que escribir antes/después de una tabla o callout nunca lo desarme ni exponga `^b-`, y elimina los espacios gigantes con un separador clickeable de `10.dp`.
- `ProseEditing.kt`: `toggleWrap` envuelve solo el texto del encabezado (`## **Título**`), nunca `**## Título**`; `handleEnter` funciona también en medio de línea.
- `ProsePiece.kt`: viñetas (`• `) y casillas tipográficas planas (`☐ ` / `☑ `, sin emoji azul), encabezados con `# ` oculto salvo si el cursor toca el marcador, `NumPadEnter` y `Ctrl+V` de imágenes (`readClipboardImagePng()`).
- `MentionSupport.kt`: `MentionSearchPopup` anclado al bloque activo, chips de filtro por categoría, soporte `@criatura dragón` y lista scrollable sin límite de 8 resultados.
- `TablePiece.kt`: word-wrap multilínea en celdas (convierte `\n` en espacio) y botón `Eliminar`.
- `CalloutPiece.kt`: sin duplicar título `Leer en voz alta`, placeholder sutil y botón `×` para eliminar.
- `ImagePiece.kt`: carga real de `ImageBitmap` con `LocalImageLoader` y botón `×` para eliminar.
- `EditorContextMenu.kt`: barra en `FlowRow` (sin recortarse y sin emoji azul) con botón `Imagen`.
- `NativeFreeEditor.kt`: `CodeBlockPiece` con cabecera de lenguaje, botón `Copiar` y botón `×` para eliminar.

### Correcciones tras auditoría de Claude (20-12-2026)
- **#1 Página vacía:** se eliminó la rama `if (doc.segments.isEmpty())`; el `ProsePiece` del índice 0 permanece estable desde la primera letra.
- **#2 y #13 Menciones en medio de línea:** `MentionTrigger(start, end, query)` reemplaza solo el rango `@...` antes del cursor (sin `$`) y coloca el cursor justo después de la mención.
- **#3 Botones Lista, Tarea, Cita y H1–H3:** `pendingSelection` aplica la selección calculada por `ProseEditing` para dejar el cursor después del marcador.
- **#4, #14 y #24 Botón `↶` tras `^b-`:** `EditorHistory.rebaseExternal` reajusta `undoStack`/`redoStack` ante cambios externos, `historyVersion` actualiza `canUndo`/`canRedo` de inmediato y se restaura la selección al deshacer/rehacer.
- **#5 Tablas:** `splitTableCells` conserva escapes distintos de `\|` (`\*no cursiva\*`) y `MarkdownCodec.parse` no recorta celdas extra.
- **#6 Insertar desde barra:** `globalAt` suma `ProseBoundary.leadingStripLength`.
- **#7 Tecleo rápido:** `lastEmitted` en `ProsePiece` evita eco entre `LaunchedEffect`.
- **#8, #9, #10, #11, #16, #17, #21:** `focusedIsProse`, `key(...)` en `CalloutPiece`/`CodeBlockPiece`, `fold` en callouts plegables (`[!nota]-`), borrado de segmento sin `.replace("\n\n\n", "\n\n")` global, `restorePreserving` conserva saltos simples, clic en casilla preserva cursor, `Tab` ignora párrafos normales, y listas numeradas muestran sus números (`InlineKind.NUMBERED -> Unit`).
- **Default en `Settings.kt`:** regresado a `useNativeEditor = false` (Web por defecto hasta aprobar la prueba a mano).
- **Pruebas:** `AuditoriaFixTest.kt` añadido; suite completa `:app:shared:jvmTest` en verde.

### Segunda revisión de Claude (20-12-2026)
- Se eliminó `EditorHistory.rebaseExternal` y ahora `NativeFreeEditor` llama `history.clear()` cuando llega un cambio externo (como `^b-` del guardado), evitando al 100% que `↶` aplique ediciones viejas sobre offsets desplazados.
- `AuditoriaFixTest.kt` actualizado para probar 3 ediciones seguidas + `Blocks.ensureIds` + `history.clear()`. En verde.

### Tercera revisión de Claude (20-12-2026)
- `ProseBoundary.remapAfterExternalEdit`: remapea `cursor` y `activeSelection` convirtiendo local -> global -> `ChangeSet.diff` -> nuevo segmento -> local, evitando que los botones de párrafo actúen en otra línea tras un `Ctrl+Z` de la app o la inyección de `^b-`.
- `NativeFreeEditor.focusEndOfDocument`: clic en el espacio vacío debajo del texto (o al final del `Column`) enfoca el último bloque de prosa con el cursor al final (o agrega un párrafo si la página termina en bloque especial).
- Pruebas añadidas en `AuditoriaFixTest.kt` (`thirdReview_*`). Suite completa `:app:shared:jvmTest` en verde.

### 20-12-2026 · Espacio en medio de una línea (Claude)
- Error: al escribir un espacio en medio de una línea el cursor brincaba al final. El contenedor del editor tenía `.clickable(onClick = ::focusEndOfDocument)` y `clickable` también toma la tecla Espacio que sube del campo enfocado.
- Arreglo: el contenedor y la zona de abajo usan `pointerInput { detectTapGestures { … } }`, que solo responde a toques del mouse.
- Probado a mano en Amanda: espacio en medio (`mno x ypqr`), clic en medio del texto, clic en el espacio vacío (cursor al final) y mención en medio de una línea. `:app:shared:jvmTest` 451/451.

### 20-12-2026 · Tablas y tamaño de imagen (Claude)
- Tablas: cada fila toma la altura de su celda más alta (`height(IntrinsicSize.Min)`) y cada celda la llena (`fillMaxHeight`), para que los bordes queden parejos cuando una celda trae más texto que otra.
- Imágenes: al achicarlas con `−` quedan centradas en su tarjeta (`align(Alignment.CenterHorizontally)`), como los PDF.
- Probado a mano en Amanda con la página «prueba 2» de Matsuki (en una copia de sus datos). `:app:shared:jvmTest` 460/460.

## Auditoría y arreglo del modo Bloques (20-12-2026)

Revisión de `BlockEditor.kt`, `BlockViews.kt` y `TableEditing.kt` sobre `v040-editor-nativo` (incluye `61630bd`). No se tocó nada de las casillas del editor nativo.

### Lista de errores encontrados
- **B1 (`BlockEditor.kt`):** `Blocks.parse` solo parte por callouts; párrafos, listas, tablas, imágenes y bloques de código quedaban juntos en un solo bloque gigante, impidiendo editar tablas como cuadrícula o mover párrafos.
- **B2 (`BlockEditor.kt`):** la plantilla de menú `/` para `CD (tirada)` generaba `> [!cd 15 Percepción]` en lugar de `> [!cd] 15 Percepción`.
- **B3 (`BlockEditor.kt`):** faltaban opciones en el menú `/` (`Lista numerada`, `Tarea`, `Cita`, `Bloque de código`).
- **B4 (`BlockEditor.kt`):** no había botones accesibles para subir (`↑`), bajar (`↓`) o borrar (`×`) un bloque; solo arrastrar.
- **B5 (`BlockEditor.kt`):** `rebuilt()` re-adjuntaba `^b-xxxx` aunque el usuario hubiera convertido el callout en párrafo normal.
- **B6 (`BlockEditor.kt`):** `addBlock()` dejaba `\n\n` sobrantes al final si el usuario cancelaba sin escribir.
- **B7 (`BlockEditor.kt`):** no sincronizaba `parts` cuando `body` cambiaba externamente (sin estar editando).
- **B8 (`TableEditing.kt`):** `parseTable` lanzaba `NoSuchElementException` si la tabla no tenía filas válidas, y `writeTable` borraba las alineaciones (`:---`, `:---:`, `---:`).
- **B9 (`BlockEditor.kt` / `TableEditing.kt`):** los botones de `TableEditing` no tenían `focusProperties { canFocus = false }` y `detectDragGestures` podía usar una referencia vieja de `parts`.
- **B10 (`BlockViews.kt`):** en `CalloutKind.ENCOUNTER`, cuando había criaturas detectadas se ocultaba cualquier texto adicional (notas tácticas) del cuerpo de la caja.

### 20-12-2026 · Revisión del modo Bloques (Claude)
- B4 no estaba en pantalla: cada bloque ahora tiene botones Subir, Bajar y Borrar (aparecen al pasar el mouse o al editarlo; no toman el foco, así no cierran la edición).
- Salir de un bloque sin cambiar nada ya no reacomoda el Markdown de toda la página (antes `finish()` hacía `reflow`: quitaba saltos al inicio y al final, juntaba renglones vacíos y separaba texto pegado a cajas y tablas). Ahora solo se quita el bloque si quedó vacío y solo se guarda si el texto cambió.
- Encuentro: un renglón `2 × @[Lobo]` sin ficha en la campaña vuelve a verse como nota (`Blocks.encounterNotes`); antes desaparecía.
- `:app:shared:jvmTest` 465/465. Falta prueba a mano.

## Plan un solo dibujo (21-12-2026)

### Paso 1 — Piezas de Libre en modo solo lectura (`ReadOnlyPieces.kt`)
- Creado `ui/editor/ReadOnlyPieces.kt` con `ReadOnlyDocumentView`, `ReadOnlyProsePiece`, `ReadOnlyTablePiece`, `ReadOnlyCalloutPiece`, `ReadOnlyImagePiece` y `ReadOnlyCodeBlockPiece` (sin barra, sin menú contextual, sin botones `×`/`−`/`+`).
- Incluye: menciones clicables con color de categoría, botón `Tirar` en `CD`, chips de criaturas + `Blocks.encounterNotes` en `Encuentro`, borde punteado y candado en `Secreto`, `Pregunta` oculta en modo libro, imágenes y PDF/recortes.
- Creado `ReadOnlyPiecesTest.kt`.

### Paso 2 — `BookView`, `MesaView` y `SettingsUpdates` usan `ReadOnlyDocumentView`
- `BookView.kt`: conserva título grande, 2 columnas cuando `maxWidth > 760.dp` y reparto por longitud; dibuja cada bloque con `ReadOnlyDocumentView(..., book = true)`.
- `MesaView.kt`: las 3 llamadas a `BlockView` cambiaron a `ReadOnlyDocumentView` conservando `playable`, `framed = false` y `held`.
- `SettingsUpdates.kt`: notas de release con `ReadOnlyDocumentView` en lugar de `MdBody`.
- Capturas a mano en tema negro y blanco: no se hizo (queda para revisión visual de Claude/Matsuki).

### Paso 3 — Menú `/` y `moveBlockHandler` en `NativeFreeEditor`
- Creado `ui/editor/SlashMenu.kt` con todas las opciones de `slashOptions` (incluyendo `Lista numerada`, `Tarea`, `Cita`, `CD (tirada)` como `> [!cd] 15 Percepción\n> ` y `Bloque de código`).
- Agregado `showBlockHandles: Boolean = false` y conectado `ns.moveBlockHandler` en `NativeFreeEditor.kt` usando `BlockParts.movePart`.
- Creado `UnifiedBlocksModeTest.kt` (menú `/`, mover/borrar y deshacer byte por byte).

### Paso 4 — `PageMode.BLOCKS` conectado a `NativeFreeEditor(showBlockHandles = true)`
- `PageEditor.kt`: `PageMode.BLOCKS` abre `NativeFreeEditor` con `showBlockHandles = true`, sin tocar el Markdown al cambiar entre Bloques y Libre.
- Borrado de `BlockEditor.kt`, `TableEditing.kt`, `BlockViews.kt` y `MdView.kt`: **no se hizo** porque el encargo indicó conservarlos hasta que Matsuki apruebe la prueba a mano de los pasos 1 a 3.


## Revisión de Claude sobre `94077d7` (un solo dibujo + menú `/` + manita/botones)

- **Paso 1 (piezas con `readOnly`) — hecho:** se eliminó `ReadOnlyPieces.kt` (que duplicaba el dibujo) y se agregó `readOnly: Boolean = false` a las 5 piezas reales (`ProsePiece`, `TablePiece`, `CalloutPiece`, `ImagePiece` y `CodeBlockPiece`). `DocumentView.kt` (`ReadOnlyDocumentView`) solo delega a esas 5 piezas con `readOnly = true`, y lo usan Libro, Mesa y notas de actualización.
- **Paso 2 (`moveBlockHandler` con offset global) — hecho:** se extrajo `resolveGlobalCursorOffset` + `moveBlockAtOffset` en `BlockHandles.kt` para usar la posición global real del cursor dentro de tramos de prosa multipárrafo en lugar de `activeSeg.start`.
- **Paso 3 (menú `/` y handles en `showBlockHandles = true`) — hecho:** `ProsePiece` detecta `/` en la línea del cursor y enruta flechas/`Enter`/`Tab`/`Escape` a `SlashMenuPopup` desde `NativeFreeEditor`. Con `showBlockHandles = true`, `splitSegmentsForBlocks` divide tramos de prosa multipárrafo y cada bloque se envuelve en `BlockHandleRow` con manita (`DragIndicator` + arrastre) y botones `Subir bloque`, `Bajar bloque` y `Borrar bloque` (`YIconButton` con `focusProperties { canFocus = false }`).
- **Paso 4 (borrar código viejo de Bloques) — no se hizo:** se mantienen `BlockEditor.kt`, `TableEditing.kt`, `BlockViews.kt` y `MdView.kt` hasta que Matsuki apruebe la prueba manual de los pasos 1 a 3.
- **Pruebas UI con `runComposeUiTest` — no se hizo:** el caché local no tiene `org.jetbrains.compose.ui:ui-test:1.12.1`; se agregaron pruebas unitarias en `BlockHandlesAndSlashLogicTest.kt` para `resolveGlobalCursorOffset`, `moveBlockAtOffset`, `splitSegmentsForBlocks` y `detectSlashTrigger`.


## Correcciones de la prueba a mano de Claude sobre `f2c80f6`

- **(1) Duplicación grave en modo Bloques — hecho (lógica y prueba unitaria):** `splitSegmentsForBlocks` ahora crea un bloque vacío final si el tramo termina en `\n\n`. `ProsePiece` tiene `splitOnDoubleNewline` / `onDoubleNewlineSplit` para cortar sincrónicamente el bloque viejo al presionar Enter Enter, y `applyBlocksProseEdit` transfiere el foco al nuevo bloque si entra un `\n\n`. Prueba en `ClaudeManualFixesTest.blocksModeTypingSlashAbcDoesNotDuplicateParagraph`.
- **(2) Menú `/` en Libre con «Leer en voz alta» — hecho (lógica y prueba unitaria):** `applySlashTemplate` envuelve las plantillas de bloque (`> [!...]`, tabla, código) con `\n\n` antes y después y devuelve `insertedBlockOffset` para enfocar dentro de la caja (`bodyFocusRequester` en `CalloutPiece`, `codeFocusRequester` en `CodeBlockPiece`, `focusTrigger` en `TablePiece`). Prueba en `ClaudeManualFixesTest.slashReadBoxInsertsBlankLinesBeforeAndAfterAndFocusesCallout`.
- **(3) Menú `/` en modo Bloques — hecho (lógica y prueba unitaria):** al enfocarse el nuevo bloque vacío tras Enter Enter, `/` queda al final del bloque y dispara `SlashMenuPopup`. Prueba en `ClaudeManualFixesTest.blocksModeSlashMenuTriggersInNewEmptyBlock`.
- **(4) Libro idéntico a Libre (`readOnly = true`) — hecho (lógica y prueba unitaria):** `buildReadOnlyProseAnnotated` en `ProsePiece.kt` oculta `#`, `- `, `- [ ]`, `- [x]`, `**`, enlaces y `(id)` con reemplazos (`• `, `☐ `, `☑ `) y links clicables igual que `OutputTransformation`. `CalloutPiece` usa el mismo marco, etiqueta de color (`LEER EN VOZ ALTA`, `PRUEBA (CD)`, `SECRETO`, `ENCUENTRO`) y botón `Tirar` visible en `CHECK` tanto en Libre como en Libro y Mesa. Prueba en `ClaudeManualFixesTest.readOnlyProseAndCalloutMatchLibreRendering`.
- **(5) Salto de línea final en `reflowParts` — hecho (lógica y prueba unitaria):** `BlockParts.reflowParts` preserva el `\n` final si la lista lo tenía. Prueba en `ClaudeManualFixesTest.movePartPreservesTrailingNewline`.
- **Pendiente de verificación visual:** estas 5 correcciones se cubren con pruebas unitarias; falta la prueba manual en la app y el paso 4 (borrar código viejo de Bloques) sigue sin hacerse hasta aprobación de Matsuki.

### 21-12-2026 · Modo Bloques: párrafos nuevos, fantasmas y menú / (Claude)
- Causa: en Bloques cada párrafo se trataba como si tuviera una caja antes y después (`showBlockHandles ||` en `hasPrevSpecial`/`hasNextSpecial`), así que al guardar se le agregaban `\n\n` de más; y el párrafo nuevo vacío no existía, por eso lo que se escribía caía en el bloque de abajo (`/abc- uno`).
- `splitSegmentsForBlocks`: cada bloque de prosa cubre solo el texto del párrafo, sin sus separadores; los tramos en blanco ya no son bloques (se fueron los fantasmas). Se quitó `applyBlocksProseEdit`.
- Párrafo nuevo: `pendingEmptyAt` muestra un bloque vacío que no está en el Markdown hasta que se escribe (`insertNewParagraph`). Retroceso en ese bloque lo quita y regresa al párrafo de arriba.
- En Bloques, Enter fuera de una lista parte el bloque (Shift+Enter hace salto de línea); en listas sigue agregando renglones.
- Probado a mano en Amanda (copia de datos): párrafo nuevo con texto, `/` y «Leer en voz alta» con texto adentro, Enter a mitad de párrafo, Enter al final de la página, Enter en lista, Retroceso en bloque vacío, sin bloques fantasma, cambiar Bloques/Libre/Libro sin tocar el texto, y Libre sin cambios. `:app:shared:jvmTest` 476/476.
