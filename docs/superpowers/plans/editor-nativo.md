# Plan de implementación — Editor nativo en Compose (Ygdrasil)

Rama: `v040-editor-nativo` · Worktree: `~/Proyectos/Ygdrasil-editor-nativo` · Base: `v0.3.5` (Kotlin 2.4.20, Compose Multiplatform 1.12.1).
Fuente del encargo: `Ygdrasil - Plan del editor nativo (20-12-2026).md`.

## Decisiones de diseño

### 1. Modelo de documento y parser Markdown
- **Decisión:** Parser y serializador propios *lossless* en `commonMain` (`app.odin.core.editor`) en lugar de agregar `org.jetbrains:markdown`.
- **Por qué:**
  - Garantiza ida y vuelta exacta (`serialize(parse(md)) == md`) conservando saltos de línea, espacios, alineaciones de tabla e ids de bloque `^b-xxxx`.
  - Cero dependencias nuevas (mantiene `app/shared/build.gradle.kts` limpio y compatible con GPL-3.0 sin riesgo en `THIRD_PARTY.md`).
  - Integración directa con el formato de callouts de Ygdrasil (`> [!cd] 15 Percepción` y `^b-xxxx`) y menciones `@[Nombre](id)`.
- **Segmentos:** `EditorDocument(markdown, segments)` donde `Segment` es:
  - `Segment.Prose(range, text)`
  - `Segment.Table(range, headers, alignments, rows, raw)`
  - `Segment.Callout(range, kind, tag, title, body, blockId, raw)`
  - `Segment.Image(range, alt, path, widthPx, raw)`
  - `Segment.CodeBlock(range, fence, lang, code, raw)`

### 2. Transacciones e historial (inspirado en CodeMirror 6, MIT)
- `TextChange(from, to, insert)` y `ChangeSet(changes, oldLength, newLength)` con:
  - `apply(doc)`
  - `mapPos(pos, assoc)`
  - `invert(originalDoc)`
  - `compose(other)`
  - `ChangeSet.diff(old, new)` para sincronización silenciosa cuando `Blocks.ensureIds` agrega `^b-xxxx`.
- `EditorHistory` con pilas `undo` / `redo`, agrupación (*coalescing*) de escritura seguida (500 ms) y preservación atómica en operaciones estructurales o multi-pieza.

### 3. Prosa con `BasicTextField(TextFieldState)` en Compose 1.12.1
- Cada `Segment.Prose` vive en **un solo** `BasicTextField` respaldado por `TextFieldState`.
- `InlineMarkdown` detecta rangos exactos de delimitadores (`**`, `*`, `_`, `~~`, `` ` ``, `# `, `[texto](url)`, `@[Nombre](id)`, `- [ ]`/`- [x]`, `> `).
- Símbolos ocultos **por elemento**: si el cursor está fuera del elemento, los delimitadores se ocultan y se aplica estilo del tema (`Yg.type`, `Yg.c`). Si el cursor entra al elemento, se muestran sus delimitadores para editar.
- Durante composición IME (`composition != null`), no se alteran offsets para respetar teclas muertas (`´+a`, `¨+u`, `´+E`) en Linux/Hyprland y composición en Android.

### 4. Arquitectura de archivos
- `app/shared/src/commonMain/kotlin/app/odin/core/editor/`
  - `EditorModel.kt`: `EditorDocument`, `Segment`, `TableAlign`.
  - `MarkdownCodec.kt`: `parse`, `serialize`, helpers por segmento.
  - `EditorTransaction.kt`: `TextChange`, `ChangeSet`, `EditorSelection`, `Transaction`.
  - `InlineMarkdown.kt`: parser inline y de líneas (listas, casillas, citas, encabezados, menciones).
  - `ProseEditing.kt`: toggle de formato, continuación con `Enter`, indentación `Tab`/`Shift+Tab`, toggle de casilla.
  - `EditorNavigation.kt`: navegación entre segmentos (`↑`/`↓`/`←`/`→`, `Backspace`, `Delete`, unión de párrafos).
  - `PageSelectionOps.kt`: selección cruzada entre piezas, copiar/cortar/borrar/formato sobre rango global de Markdown.
  - `EditorHistory.kt`: historial `undo`/`redo` con agrupación.
- `app/shared/src/commonMain/kotlin/app/odin/ui/editor/`
  - `NativeFreeEditor.kt`: contenedor principal, puente con `PageEditor` y `NotebookState`, contador de palabras, sincronización sin mover cursor.
  - `ProsePiece.kt`: `BasicTextField(TextFieldState)` con formato por elemento y casillas interactivas.
  - `TablePiece.kt`: cuadrícula editable, navegación `Tab`, menú de filas/columnas.
  - `CalloutPiece.kt`: tarjeta con color del tema, título y cuerpo editables, id `^b-` oculto, botón «Tirar» en `cd`.
  - `ImagePiece.kt`: imagen local con ajuste de ancho.
  - `MentionSupport.kt`: autocompletado `@` con flechas/Enter y vista previa al pasar el mouse.
  - `EditorContextMenu.kt`: menú contextual estilo Obsidian (Formato, Párrafo, Insertar, Portapapeles, Pasar a ficha nueva).
  - `PageSelectionLayer.kt`: capa de selección visual multi-pieza.

### 5. Riesgos y mitigaciones
- **Offsets en `OutputTransformation` con IME activo:** desactivar ocultamiento durante `composition != null`.
- **Recarga al inyectar `^b-` al guardar:** usar `ChangeSet.diff(old, new)` y mapear cursor/selección con `mapPos` sin reiniciar el `TextFieldState`.
- **Foco perdido al pulsar barra/menús:** aplicar `focusProperties { canFocus = false }` en menús y barras.
- **Tamaños de archivo:** mantener cada `.kt` por debajo de 700 líneas.

## Checklist de paridad con el editor web (`web/editor`)

- [x] Formato inline: negrita (`**` / `__`), cursiva (`*` / `_`), tachado (`~~`), código en línea (`` ` ``).
- [x] Atajos centrales: `Ctrl+B` (negrita), `Ctrl+I` (cursiva), `Ctrl+Shift+X` (tachado), `Ctrl+Z` / `Ctrl+Shift+Z` (deshacer/rehacer).
- [x] Párrafos y encabezados: H1–H6, cuerpo, cita (`>`).
- [x] Listas: viñetas (`-`), numeradas (`1.`), tareas (`- [ ]` / `- [x]`) con clic (incluso indentadas).
- [x] Continuación con `Enter` y fin en elemento vacío; `Tab` / `Shift+Tab` para niveles.
- [x] Cajas de rol (`leer`, `cd`, `secreto`, `encuentro`, `pregunta`, `nota`, `recorte`).
- [x] Formato estricto `> [!cd] 15 Percepción` y preservación oculta de `^b-xxxx`.
- [x] Botón «Tirar» en cajas `cd`.
- [x] Tablas editables: celdas editables en una línea, agregar/quitar filas y columnas normalizando alineaciones.
- [x] Menciones `@[Nombre](id)`: autocompletado con `@` filtrando fichas archivadas. (Vista previa al pasar el mouse pendiente de pulido visual.)
- [x] Imágenes: tarjeta con ruta y ajuste de tamaño (`−`, `+`, `Auto`). (Carga visual inline de bytes y pegado `Ctrl+V` pendientes de pulido.)
- [x] Bloques de código cercados (`` ``` `` / `~~~`).
- [x] Barra compacta de formato, párrafo e inserción sin Material 3 ni robo de foco. (Submenú de clic derecho posicionado pendiente de pulido.)
- [x] Composición IME y teclas muertas respetadas (sin mutar offsets durante composición).
- [x] Contador de palabras y caracteres.
- [x] Sincronización sin mover cursor ni scroll cuando llegan cambios externos (`^b-`).
- [x] Fondo transparente sobre textura del tema (sin Chromium, recuperando desenfoque de Hyprland).
- [x] Interruptor en Ajustes: `Editor de la Libreta: Nativo (Compose) / Web (respaldo)`.

## Etapas
1. **Etapa 0:** Estudio, plan propio, `pruebas/documento-maestro.md`, bitácora.
2. **Etapa 1:** Modelo de documento, codec Markdown lossless, transacciones e `InlineMarkdown` + pruebas (roundtrip, fuzz, callouts, transacciones).
3. **Etapa 2:** Prosa en `BasicTextField(TextFieldState)`, ocultamiento por elemento, atajos, Enter/Tab, casillas + pruebas (UI, IME/teclas muertas, rendimiento 20k palabras).
4. **Etapa 3:** Tablas, callouts, menciones, imágenes, bloques de código, menú contextual + pruebas.
5. **Etapa 4:** Navegación entre piezas (`↑`/`↓`/`←`/`→`, `Backspace`, `Delete`, unión de párrafos) + matriz de pruebas.
6. **Etapa 5:** Selección que cruza piezas + copiar/cortar/pegar Markdown + pruebas.
7. **Etapa 6:** Historial `undo`/`redo`, puente con la Libreta, Android, interruptor en Ajustes + pruebas (200 ediciones + guardado silencioso).
8. **Etapa 7:** Checklist de paridad, `THIRD_PARTY.md`, conteo de líneas, capturas oscuro/claro, resumen en la bóveda.
