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

## Hallazgos de la prueba de Matsuki (17-12)
- Copo: mover de rama con mantener presionado no funcionaba con mouse (ganaba el arrastre del fondo). Arreglado: arrastrar una ficha la cambia de rama.
- "Generar al azar" en una ficha de Criatura usa el generador de NPC (nombre de persona y campos de NPC). Debe sacar una criatura del bestiario o un enemigo; va con la tarea "bestiario sin campos de NPC".

---

# Fase 2: veredicto de Matsuki (17-12, noche)

Fuente: nota de la bóveda "Ygdrasil - Mapa de botones (17-12-2026)", secciones "Veredicto de Matsuki" y
"Respuestas de Matsuki". Mismas reglas de arriba (sin commit, AGENTS.md, capturas, no borrar escenas).
Orden: D1 → D2 → D3 (Codex, una tras otra, tocan los mismos archivos). D4 y D5 en paralelo en otras ramas.

## Tarea D1 (Codex): barras de arriba y lateral
1. **Una sola fila arriba**: [≡] título · línea vertical · Campaña ▾ Personas ▾ Mundo ▾ Herramientas ▾ · íconos.
   Los menús a media altura del título, no en otra fila. Si falta espacio, **el título** pasa a 2 renglones
   (y luego "…"); los menús nunca bajan de renglón. En Muy grande, si de plano no cabe, los menús se vuelven
   solo íconos con tooltip.
2. **Menús nuevos** (cada tipo con lista propia, ver D3):
   - Campaña: Tablero, Tramas, Misiones.
   - Personas: Personajes, NPC, Facciones, Familias, Bestiario.
   - Mundo: Lugares, Tiendas, Objetos, Facciones.
   - Herramientas: Calendario, Línea de tiempo, Sesiones, Notas, Biblioteca, Generadores, Catálogo (ver todo).
3. **Barra lateral por sección**: en el Tablero **no sale**. En las demás pantallas muestra "Tablero" arriba y
   luego solo las entradas del menú de la sección actual (las mismas del punto 2, misma fuente de datos: una sola
   lista en el código para menús y barra).
4. Calendario se parte en 3 pestañas propias (`TIME` → Calendario, Línea de tiempo, Sesiones); `TimeScreen`
   deja sus subpestañas y cada una abre directo.

## Tarea D2 (Codex, después de D1): d20 por sección y botones rápidos
1. **d20 por sección** (`YFab` + `ui/kit/Fan.kt`): en el Tablero, todos los puntos como hoy. En Personas: PJ, NPC,
   Facción, Familia, Criatura + "Generar" (generador de la sección). En Mundo: Lugar, Tienda, Objeto, Facción +
   "Generar". En Herramientas: Sesión, Nota, Tirar dados. En Campaña (Tramas/Misiones): Trama, Misión.
2. Se quitan de la barra de abajo **Nuevo NPC, Trama, Nota** y los "Nuevo PJ / Nuevo lugar" de las listas.
3. **Botones rápidos personalizables**: 2 espacios a cada lado del d20 (d20 siempre al centro). De fábrica:
   Relación (izq.) y Sesión (der.). En Configuración, sección "Botones rápidos", se elige qué va en cada espacio
   de una lista fija de acciones existentes (Relación, Sesión, Tirar dados, Calendario, Línea de tiempo,
   Generadores, Buscar, Notas…) o "vacío". Se guarda en `AppSettings` (con valor por defecto si falta).
4. **Nuevo PJ siempre abre la hoja completa**, venga de donde venga (d20, (+) del Copo, Ctrl+K).

## Tarea D3 (Codex, después de D2): listas propias y Sesión
1. **Listas propias** con `EntryListScreen` (tarjetas/tabla, filtros, orden): Tramas, Misiones, Facciones,
   Familias, Tiendas, Objetos, Notas. Catálogo queda como "ver todo junto" con chips y **no** abre en Facciones.
2. **Rework de Sesión**: el botón Sesión abre una **ventana** para crear/editar (`SessionLog`): número, fecha real,
   fecha del mundo (ya puesta con la del calendario), resumen, hilos abiertos/resueltos y "Aparecen" (fichas:
   lugares, PJ, NPC, tramas). Al guardar, la lista de Sesiones la muestra. Una sola función crea sesiones
   (hoy hay dos que se comportan distinto).
3. **Sesión en el tablero**: en el filtro del tablero, opción "Sesión N" que resalta solo las fichas que
   aparecen en esa sesión (lo demás atenuado). Nada de nodos nuevos.

## Tarea D4 (subagente Sonnet, rama `v032-respaldos-sonnet`): lo escondido y las palabras
1. Sacar a la vista: **Archivar** como botón en el panel de la ficha; pista "Ctrl/Mayús+clic para elegir varias"
   en las listas; **Centrar** y **Reacomodar** junto a Copo/Cartas/Libre; **engrane de Configuración** en la repisa.
2. Vocabulario: "Configuración" (nunca "Ajustes"); "Eliminar" siempre con confirmación y deshacer (fuera
   Borrar/Quitar/Mandar a la papelera en botones de borrar fichas, sesiones, eras y hechos); "Personajes" en
   títulos, "PJ" solo en botones cortos.
3. Deshacer apagado en la vista para la mesa.
4. Limpieza: borrar `YTopBarTab` y `PlayerSection` si ya no se usan; los menús leen el atajo del registro de
   atajos en vez de "Ctrl+Z" escrito a mano.

## Tarea D5 (Claude, `v032-claude`): Copo, Criatura y motor de reglas
1. Compilar y probar el arreglo del Copo (arrastrar ficha = cambiar de rama) y hacer commit.
2. **Criatura**: "Generar al azar" en una Criatura saca un monstruo/enemigo (del bestiario o generador de
   criaturas), no un NPC; el panel de Criatura sin campos de NPC.
3. Motor de la plantilla: `Campaign.systemId` + migración 4→5 con prueba, `Entry.sheet` para otros sistemas,
   vocabulario del sistema en la interfaz.

## Fuera de la 0.3.2 (anotado)
- Lluvia de ideas: jerarquía de los "puntos" del d20 (qué falta, qué se une), **mazmorras** incluidas.
- Copo: límites personalizables (separación de las bolitas, tamaño del texto).
- Versiones con ventanas: Nuevo PJ en ventana aparte con la hoja, y el tablero en otra.
- Rework de las opciones de cada menú de arriba (Matsuki: "por ahora funciona").

## Al final
Auditoría de Claude, revisión ciega con ChatGPT, prueba de Matsuki, notas de la versión en español.

## D4b (después de D3, en los archivos de Codex): lo que D4 no pudo tocar
Ya existen `ConfirmDeleteDialog`, `AppState.undoKey()` y `toggleArchive` en `ui/ConfirmDelete.kt`: úsalos.
1. `EntryListScreen.kt`: pista "Ctrl/Mayús+clic para elegir varias"; "Archivar" masivo con confirmación; "Ctrl+Z" → `undoKey()`.
2. `TimeScreen.kt`: "Ajustes" → "Configuración"; Borrar evento / Borrar línea / Quitar hecho / Quitar era / Borrar sesión
   → "Eliminar …" con `ConfirmDeleteDialog`; avisos con `undoKey()`.
3. `AppState.kt`: aviso "borrado. Ctrl+Z" → "eliminado" con `undoKey()`; `undoLast`/`redoLast` no hacen nada con `tableView`.
4. `CampaignScreen.kt`: Deshacer, Rehacer, F1 y Ctrl+K leen el atajo del registro (`Shortcuts.describe(...)`).
5. Repisa: engrane de Configuración; `SettingsDialog` acepta campaña nula (sin tema ni respaldos de campaña).
6. `kit/Bar.kt`: borrar `YTopBarTab`. 7. Repaso "Personajes" en títulos y "PJ" solo en botones cortos.

## Tarea D6 (Codex, después de D4b y vocabulario): Configuración como pantalla completa
Referencia: la pantalla de ajustes de Sumizuri (categorías a la izquierda, contenido a la derecha). Estilo de Ygdrasil.
1. **Pantalla completa** (no diálogo) que se abre con el engrane de la campaña **y** de la repisa. Esc o "‹ Volver"
   regresa a donde estaba. En ventana angosta o celular: primero la lista de categorías y al tocar una, su contenido.
2. **Categorías** (solo con lo que ya existe, acomodado): General (sistema por defecto para campañas nuevas, si existe;
   si no, se omite la categoría), Apariencia (negro/blanco, tamaño de letra, colores por categoría), Tablero (lo que ya
   haya de vista y relaciones), Barra y botones (botones rápidos), Dados (distancias, bandeja 3D), Atajos de teclado,
   Vista para la mesa, Datos y respaldos (`BackupSettings`), **Acerca de** (versión, licencia GPL-3.0 y créditos:
   SRD 5.1 de Wizards of the Coast bajo CC-BY-4.0, lo de `THIRD_PARTY.md`).
3. **Buscador** arriba: filtra opciones por nombre y salta a su categoría.
4. **El tema de la campaña sale de Configuración** y pasa a la Ficha de la campaña (núcleo del Copo,
   `CampaignInfoPanel`). Configuración queda solo para cosas de toda la app.
5. Archivos de menos de 400 líneas: una carpeta `ui/settings/` con un archivo por categoría si hace falta.
6. Capturas nuevas de la pantalla (normal y Muy grande, negro y blanco); no borres escenas.

## Para la 0.5 (anotado)
- Configuración: límites del Copo (separación, tamaño del texto), días de la papelera, qué se abre al iniciar.

---

# Fase 3: lo que falta de la lista original de la 0.3.2 (hoja de ruta del 16-12)

Codex queda en reserva (límite mensual). Reparto: agy (Gemini), dos subagentes Sonnet y Claude. Cada quien en su
worktree y rama, sin commit (Claude revisa y hace commit). **Compilar:** una a la vez; antes de compilar espera con
`until ! pgrep -f 'gradle-wrapper.jar.*(Test|snapshots|assemble|compile)' >/dev/null; do sleep 20; done`
(la app abierta de Matsuki no cuenta) y compila con `systemd-run --user --scope -q -p MemoryMax=4G -- ./gradlew -q …`.

## E1 (agy, `Ygdrasil-agy`): bestiario
1. La criatura guarda VD, tamaño, tipo y fuente (`SRD` o `Propia`): campos nuevos con valor por defecto en
   `StatBlock` (formato v5 sin cambio de versión: la v5 aún no sale), llenados por `SrdCreatures.toEntry`, el lector de
   bloques pegados y `SrdCreatures.reroll`.
2. Lista del Bestiario (tarjetas y tabla) con VD, PG, tamaño y tipo; filtros por VD, tipo y fuente; orden por VD.
3. "Variante": duplica la criatura con nombre "<nombre> (variante)" y abre su ficha.
Archivos: `BestiaryScreen.kt`, `core/SrdCreatures.kt`, `core/CreatureTextParser.kt` (o donde viva), `core/Model.kt`
(solo `StatBlock`), pruebas en `BestiaryTest.kt`. No toques `EntryPanel.kt` ni `EntryCards.kt`.

## E2 (Sonnet A, `Ygdrasil-sonnet`): fichas en modo lectura
1. El panel de ficha abre **en modo lectura** (texto, no campos) con botón **Editar**; Editar pasa a los campos de hoy
   y "Listo" vuelve. Ficha nueva abre en edición.
2. Criatura: bloque de estadísticas arriba con **ataques y acciones primero**; sin Apodo, "En el copo cuelga de" ni
   "Hoja de personaje".
Archivos: `EntryPanel.kt`, `StatBlockSection.kt` (y uno nuevo para la vista de lectura). No toques `EntryCards.kt`.

## E3 (Sonnet B, `Ygdrasil-pjcol`): hoja del PJ en columnas
La hoja completa en 2 columnas (ventana ancha) o 3 (muy ancha): combate y características a la izquierda, salvaciones y
habilidades al centro, rasgos/notas a la derecha. Angosta o Muy grande: una columna como hoy.
Archivos: `PlayerSheet*.kt` solamente.

## E4 (Claude, `v032-claude`): Copo y relaciones
1. Copo: (+) solo al pasar el mouse; centro con el nombre de la campaña; ajustar a pantalla al abrir; colapsar una
   rama (clic en su punta); ayuda plegable; tipo e intensidad en las líneas.
2. Relaciones: botón para invertir el sentido.
3. Bug "cerrar ficha no deja abrir otra" (con los pasos de Matsuki).

## E5 (Claude, después de E2): fichas
1. Duplicar ficha (clic derecho y panel). 2. Salud de la campaña en la Ficha de la campaña (huérfanas, `@` rotos, con
   botón para ir a cada una). 3. NPC: importancia (principal/secundario/de fondo) y "última aparición" (de Sesiones).

## Fuera de la 0.3.2 (anotado)
- Plantillas de campos por tipo de ficha (Lugar, Facción…): a la lluvia de ideas de los puntos.
- Física del Copo editable y ramas fijas: con los límites del Copo en la 0.5.
- Varios mapas de relaciones por facción o arco: a la 0.4.
