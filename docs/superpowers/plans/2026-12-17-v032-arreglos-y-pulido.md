# v0.3.2: arreglos y pulido (plan de tareas)

Dirige Claude (rama `v032-claude`, worktree `../Ygdrasil-v032`). Cada agente trabaja en **su** worktree y rama y **no** hace
commit, push, merge ni etiquetas (regla de `AGENTS.md`): deja los cambios sin commit. Claude revisa cada tarea y la junta en `v032-claude`.
Lee `AGENTS.md` completo antes de empezar: estilo sin Material 3, colores solo del tema, contraste 4.5:1, 3 tamaños de
letra, archivos de menos de 700-800 líneas, textos en español de México, commits en inglés sin coautor de IA.

Al terminar cada tarea:
1. `export JAVA_HOME=$(ls -d ~/.gradle/jdks/azul_systems__inc_-21-amd64-linux.2)`
2. `./gradlew :app:shared:jvmTest` en verde y, si tocaste pantallas, `./gradlew :app:desktop:snapshots` y revisa las capturas.
3. `find app -name '*.kt' | xargs wc -l | sort -n | tail -5`
4. Sin commit: escribe un resumen corto: qué hiciste, qué probaste y qué no.
No uses `./gradlew --stop`.

## Tarea C1 (Codex, rama `v032-tarjetas-codex`): lista y tarjetas de NPC

Archivo principal: `app/shared/src/commonMain/kotlin/app/odin/ui/EntryListScreen.kt` (si pasa de ~350 líneas, parte en
`EntryCards.kt` y `EntryTable.kt`). La lógica de filtrar y ordenar va en `core/` como función pura con prueba en
`commonTest`.

1. **Tarjeta:** retrato a la izquierda si `portraitPath` existe (reusa cómo se cargan los retratos en `EntryPanel.kt` /
   `PortraitCropDialog.kt`; no agregues librerías), si no, la inicial en un cuadro del color de la categoría.
   Nombre en hasta 2 renglones (hoy se corta en 1). El papel (`npc.role`) se ve con **ícono y texto**, no solo color.
   El estado de vida (`npc.life`) se ve si no es `UNKNOWN` (por ejemplo "Muerto" con color `danger`).
2. **Filtros:** además de papel, filtro por facción y por lugar (menús con las facciones y lugares que existen en la
   campaña) y por estado de vida. Se combinan entre sí y con el texto.
3. **Orden:** nombre, última modificación (`updatedAt`, más reciente primero) y papel.
4. **Vista de tabla:** botón para cambiar entre tarjetas y tabla. Tabla con columnas Nombre, Papel, Estado, Facción,
   Lugar y Resumen; clic en una fila abre la ficha igual que la tarjeta. Sin `LazyColumn` de Material: usa `foundation`.
5. Lo anterior aplica a todas las categorías que usan esta pantalla; los filtros de papel y estado solo salen si la
   categoría es NPC o criatura.
6. Prueba en `commonTest` del filtro y el orden (combinaciones y lista vacía).

## Tarea A1 (agy, rama `v032-chicos-agy`): contraste de los grises

1. Agrega una prueba (en `KitTest.kt` o nueva) que recorra **todas** las paletas de `ui/kit/Palettes.kt` y compruebe con
   `core/Contrast.kt` que `muted` y `text` tienen al menos 4.5:1 contra `bg` y contra `surface`.
2. Si alguna falla, ajusta solo el valor de `muted` de esa paleta hasta que pase, cambiando lo menos posible el tono.
3. Nada más: no toques pantallas.

## Tarea A2 (agy, misma rama, después de A1): `scripts/check-repo.sh`

1. Script de bash que falle (exit 1) si algún `.kt` de `app/` pasa de 800 líneas, si hay `Color(0x` en `ui/` fuera de
   `ui/kit/`, o si hay `import androidx.compose.material3` en `ui/` fuera de `ui/kit/`. Que imprima cada archivo y la regla.
2. Revisa primero que el repo actual pase; si algo existente falla, **no lo arregles**: anótalo en el resumen y deja esa
   regla como aviso (sin fallar) para ese caso.
3. Agrega un paso en `.github/workflows/compilar.yml` que lo corra antes de compilar.

## Lo que hace Claude (rama `v032-claude`)
- Auditoría de bugs lógicos y el bug del Copo (cerrar una ficha y ya no abrir otra).
- Diseño con Matsuki y construcción del motor de plantilla de sistema (5e 2014), fichas en modo lectura, hoja y
  bestiario desde la plantilla. Las tareas de interfaz que dependan de eso se escriben aquí cuando el diseño esté listo.

## Tarea A3 (agy, misma rama, después de A2): salud de campaña (solo lógica)

1. Nuevo `core/CampaignHealth.kt` con una función pura `campaignHealth(c: Campaign): HealthReport` que liste:
   fichas huérfanas (sin `parentId`, `placeId`, `factionId`, sin relaciones y sin nodo en el tablero), `@` rotos
   (reusa la función de `CampaignOps.kt` que da los nombres mencionados sin ficha, línea ~147) y referencias a ids
   que ya no existen (`parentId`, `placeId`, `factionId`, `familyId`). Ignora las fichas archivadas.
2. Prueba en `commonTest` con una campaña chica que tenga un caso de cada tipo y otra sin problemas.
3. Sin interfaz: la pantalla la hace otro agente después.

## Tarea C2 (Codex, rama `v032-tarjetas-codex`, después de C1): tarjeta flotante, clic derecho y selección múltiple

1. **Tarjeta flotante de ficha:** al pasar el mouse (en Android, al dejar presionado) sobre los sellos de fichas
   mencionadas y "Mencionado en" (`EntryPanel.kt` ~294 y ~306, `TimeScreen.kt` ~540), sale una tarjeta chica con retrato
   o inicial, nombre, categoría, papel y estado si es NPC, facción y lugar, y las 3 primeras líneas del resumen.
   Componente nuevo en `ui/kit/` o `ui/EntryHoverCard.kt`, reusando la forma de `YTooltip` (Overlays.kt). Nada de Material 3.
2. **Menú de clic derecho** en las tarjetas y filas de la lista (`EntryCards.kt`): Abrir, Archivar o Desarchivar,
   Copiar nombre y Eliminar (con confirmación usando `YDialog`). Reusa las funciones de `AppState`/`CampaignOps` que ya
   existen para archivar y borrar; si no existe alguna, agrégala en `core/` con prueba.
3. **Selección múltiple** en la lista: Ctrl+clic agrega o quita, Shift+clic selecciona un rango. Con algo seleccionado
   aparece una barra arriba de la lista con "N seleccionadas", Archivar, Agregar etiqueta, Eliminar (con confirmación)
   y Quitar selección. Esc quita la selección (por el `EscapeEffect` existente). Cada acción es **un solo**
   `state.update { … }` para que deshacer funcione de una vez.
4. Lógica de selección por rango como función pura en `core/` con prueba.

## Tarea C3 (Codex, rama `v032-tarjetas-codex`): navegación (bloque C)

1. **Barra de arriba en un solo renglón**, con tres grupos y separadores visibles:
   Mundo (Tablero, Lugares, Catálogo), Mesa (Personajes, NPC, Bestiario) y Herramientas (Generadores, Calendario,
   Biblioteca). La pestaña "Fichas" pasa a llamarse **"Catálogo"** y la vista "Manual" del tablero, **"Libre"**
   (solo cambian los textos; los nombres internos del enum se quedan). Si no cabe en el ancho, los grupos se vuelven
   menús desplegables (Mundo ▾…) en vez de partir en dos renglones. Probar en los 3 tamaños de letra.
2. **Barra de abajo según la pestaña** (`BottomBar` en `CampaignScreen.kt`): el botón redondo (+) siempre; además,
   Tablero: Nuevo NPC, Trama, Relación, Sesión, Nota · NPC: Nuevo NPC, NPC al azar · Personajes: Nuevo PJ ·
   Lugares: Nuevo lugar · Bestiario: Nueva criatura · Calendario: Sesión · Catálogo: nueva ficha de la categoría
   elegida · Generadores y Biblioteca: solo el (+). Una tabla pestaña → acciones en un solo lugar, no `when` regado.
3. **Ctrl+K con acciones**: además de buscar fichas, el buscador ofrece acciones que coinciden con lo escrito:
   "Nueva <categoría>", "Ir a <pestaña>", "Tirar <fórmula>" (si lo escrito parece dados, por ejemplo `2d6+3`, usando
   `DiceFormula.parse`) y "Nueva sesión". Las acciones salen arriba de las fichas cuando coinciden.
4. **Atajos visibles:** un diálogo "Atajos de teclado" que lista lo que ya está en el registro central
   (`Shortcuts.kt`), abierto con F1 y desde el menú ☰. Nada de atajos sueltos.
5. Revisar capturas: barra de arriba en normal y muy grande, en negro y blanco.

## Tarea C4 (Codex, rama `v032-tarjetas-codex`): acomodo del concepto de Matsuki

Referencia: `~/tmp/claude/menu/concepto-matsuki.png`. **Se copia el acomodo, no la estética**: nada de texturas,
ilustraciones, pergamino ni fuentes con serifa; el estilo sigue plano (contorno, esquinas 0-6 px, colores del tema).
1. **Nombre de la campaña siempre visible** en la barra de arriba, en hasta 2 renglones (nunca se esconde, también
   en Muy grande; si no cabe, se corta con "…").
2. **Barra lateral izquierda** con todas las secciones (Tablero, Personajes, NPC, Lugares, Bestiario, Catálogo,
   Generadores, línea, Calendario, Biblioteca), ícono y texto, la activa resaltada. Se pliega a solo íconos con un
   botón (y queda plegada por defecto si la ventana es angosta). Nuevo archivo `ui/SideNav.kt`.
3. **Menús de arriba** como la imagen, con lo que existe: Campaña (Tablero, Calendario, Biblioteca), Personas
   (Personajes, NPC, Facciones, Bestiario), Mundo (Lugares), Herramientas (Catálogo, Generadores). Nada de opciones
   de cosas que no existen (Regiones, Mapas, Gestor de notas).
4. **Engrane de Configuración** a la derecha junto al ojo, dados y búsqueda (abre `state.settingsOpen`).
5. **Tabla / Tarjetas** como dos botones pegados (segmentado), el activo relleno.
6. **Tarjeta de NPC**: retrato más grande (alto de la tarjeta), ícono de lugar antes de "Facción · Lugar" e ícono
   antes de la ocupación. Sin la etiqueta con la letra en la esquina.
7. Capturas en normal y Muy grande, negro y blanco. No borres escenas de `Snapshots.kt`; si sale el error de RectList,
   repite.
