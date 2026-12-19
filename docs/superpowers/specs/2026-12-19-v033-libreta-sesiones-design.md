# Libreta, sesiones y base de la API (v0.3.3): diseño

Estado: **borrador para revisar con Matsuki** (19-12-2026). Fuentes: bóveda `Proyectos/Rol/Ygdrasil - Plan maestro`
(sección 0.3.3) y `Ygdrasil - Lluvia de ideas 0.3.3 (19-12-2026)` (agy, DeepSeek, ChatGPT y Gemini).
Filosofía: "bases fuertes" (17-12). Lo que se arme aquí (API interna, páginas `.md`, IDs, secretos) lo van a usar
el combate (0.4), el agente de IA y el MCP (0.5), los temas (0.6) y la escritura larga (0.10).

## 1. Qué resuelve y para quién

Hoy el DM tiene fichas cortas, pero ningún lugar donde **escribir largo** (la aventura, el mundo, la historia), ni
dónde **armar una sesión y dirigirla** sin brincar entre 9 pestañas. Las "Sesiones" de hoy son un diario
(`SessionLog`: número, fechas, resumen, hilos abiertos y cerrados, fichas que aparecen).

La 0.3.3 agrega:
- una **Libreta**: páginas `.md` reales dentro de la carpeta de la campaña;
- **Sesiones** que se arman con esas páginas y se dirigen en un **modo Mesa**;
- la **API interna**, la capa por la que pasan todas las operaciones de datos.

Para quién: el DM que prepara y dirige; el DM novato que apenas está escribiendo su historia (plantillas y
preguntas); y, a futuro, quien escribe novelas con su mundo (idea de Matsuki, 19-12). Por eso **la Libreta nace
general**: los bloques de rol son un tipo de bloque más, no la base.

## 2. Metas, no metas y anti-metas

**Metas**
1. Escribir sin que la herramienta estorbe: tres formas de escribir por página (bloques, libre, vista de libro).
2. Dirigir una sesión desde una sola pantalla, con un clic por acción frecuente.
3. Que los `.md` se puedan abrir y editar en Obsidian sin romper nada.
4. Que la API interna quede lista para que el agente y el MCP de la 0.5 la usen sin reescribirla.

**No metas (van en otras versiones)**
- Ventanas sueltas y "siempre encima": 0.4, con el combate (decidido el 19-12).
- Portada de campaña con bloques: 0.6 (decidido el 19-12).
- Rastreador de combate, iniciativa y vista para los jugadores: 0.4.
- Agente de IA, MCP y generar con IA: 0.5. Aquí, "generar sesión" es con plantillas y tablas propias.
- Adornos completos de libro (texturas, temas): 0.6. La vista de libro de la 0.3.3 es tipográfica.
- Sincronizar con el celular: 0.11.

**Anti-metas (si pasa algo de esto, la versión falló aunque funcione)**
- Que el `.md` quede ilegible o lleno de basura en Obsidian.
- **Perder texto del usuario** por un choque entre la app y otro editor, por deshacer o por migrar.
- Que un secreto aparezca donde no debe (búsqueda, exportar, archivos de jugador o la futura API).
- Que el editor corte la escritura: saltos de cursor, lentitud al teclear o pérdida de foco.

## 3. Restricciones (de `AGENTS.md` y del proyecto)

- Kotlin 2.4.20 + Compose Multiplatform 1.12.1, sin Material 3 en pantallas, colores solo del tema, contraste
  de 4.5:1, 3 tamaños de letra, atajos solo por el registro central (`ui/Shortcuts.kt`), Esc cierra.
- Archivos de menos de 700-800 líneas. `ui/AppState.kt` ya tiene 660: lo nuevo va en estados aparte.
- Datos por carpeta, guardado atómico de lo que cambió y migración con prueba que abra una campaña de la
  versión anterior (hoy `version = 5`, la 0.3.3 sube a **6**).
- Dependencias solo con licencia compatible, anotadas en `THIRD_PARTY.md`. PDFBox (Apache 2.0) sí; MuPDF no (AGPL).
- Android compila en cada versión. Su interfaz completa se diseña en la 0.11 (va para el jugador).
- Una versión sale completa, de una sola vez (regla de Matsuki).

## 4. Enfoques considerados (elegido: A)

| | Enfoque | A favor | En contra |
|---|---|---|---|
| **A** | **Editor propio sobre Markdown**: el `.md` es la verdad; bloques, modo libre y vista de libro se construyen encima | `.md` siempre limpio y compatible con Obsidian; sin dependencias; a la medida de los bloques de rol | Lo que más trabajo lleva, sobre todo el modo libre con tablas |
| B | Librería de texto enriquecido (`compose-rich-editor`, Apache 2.0) para el modo libre | El modo libre sale antes y se siente como Word | Convertir a Markdown y de regreso pierde tablas, `@` y bloques; dependes de la librería |
| C | Editor web (Chromium/KCEF) | El más completo | ~260 MB; es la pieza del navegador de la 0.11. Descartado |

**Matsuki eligió A el 19-12.**

## 5. Datos

### 5.1 Páginas de la Libreta

Carpeta `libreta/` dentro de la campaña, con subcarpetas libres (las carpetas del índice son carpetas reales).
Una página = un archivo `.md` con cabecera YAML:

```markdown
---
id: pg-7f3k2q
modo: bloques            # bloques | libre
sesion: ses-4a1b         # opcional: id de la sesión a la que pertenece
rol: sesion              # opcional: sesion | parte  (parte = "parte de la sesión")
plantilla: lazy-dm       # opcional: de qué plantilla salió
privada: false           # true = toda la página es solo para el DM
---
# La llegada a Puerto Gris

Texto normal con un enlace a @[Ilse Montaraz](npc-91kd2).

> [!leer] La niebla
> El puerto huele a sal y a brea… ^b-a81

> [!cd 15 Percepción] Ruido en el muelle
> Si pasan: ven a @[Tadeo Molinero](npc-3k1). ^b-a82

> [!secreto]
> Ilse trabaja para el Gremio de la Ceniza. ^b-a83

> [!encuentro] Emboscada
> - 3 × @[Lobo](cri-lobo)
> - 1 × @[Bandido](cri-bandido) ^b-a84
```

- **El nombre del archivo** es el título, para que se lea bien en Obsidian (`La llegada a Puerto Gris.md`).
  Si el título cambia, el archivo se renombra; **el `id` nunca cambia**.
- **Los bloques de rol son callouts de Obsidian** (`> [!tipo] título`), así se ven bien también fuera de la app.
  Tipos de la 0.3.3: `leer`, `cd`, `secreto`, `encuentro`, `nota` y `pregunta` (pregunta inspiradora de una
  plantilla). Un tipo desconocido se respeta tal cual y se muestra como cita.
- **Cada bloque lleva un id** con la sintaxis de referencia de bloque de Obsidian (`^b-xxxx`) al final. La app lo
  pone sola; si falta (bloque escrito en Obsidian), lo agrega al guardar.
- En el modelo: `Page(id, path, title, mode, sessionId, sessionRole, template, private, body)` en
  `Campaign.pages`. `body` es el Markdown sin la cabecera.

### 5.2 Enlaces `@` con ID

- Formato nuevo: `@[Nombre](id)`. En pantalla se ve `@Nombre`. Sirve para fichas y para páginas.
- Se siguen leyendo los formatos viejos (`@Nombre` y `@[Nombre]`). **La migración a la v6** los convierte a
  `@[Nombre](id)` en el texto de las fichas, cuando el nombre corresponde a una sola ficha; si hay dudas, lo deja como
  está y lo reporta en "Salud de campaña".
- Al abrir la campaña se reconstruye el índice de enlaces. Si una página trae `@[Nombre]` sin id (escrita en
  Obsidian), se resuelve por nombre; si apunta a un id que ya no existe, sale en "Salud de campaña" con
  "Reparar enlaces".

### 5.3 Sesiones

`SessionLog` se queda y crece (los campos nuevos tienen valor por defecto):

| Campo nuevo | Qué guarda |
|---|---|
| `pageIds` | Páginas de la Libreta marcadas como esta sesión o parte de ella (el orden es el de la sesión) |
| `attachments` | Adjuntos: ids de la Biblioteca (PDF, mapa, archivo), criaturas del bestiario e imágenes |
| `blockState` | Estado de los bloques en esta sesión: `leído`, `tirado (resultado)`, `revelado`, `resuelto`; la clave es el id del bloque |
| `quickNotes` | Notas rápidas tomadas durante la sesión, con hora y si ya se procesaron |
| `carriedFrom` | Pendientes que vienen de la sesión anterior (ids de bloque o de página) |
| `status` | `preparando`, `lista`, `jugada` |

- **El estado de los bloques va fuera del `.md`** (en `diario/<id>.json`): editar o restaurar una página no
  reinicia la sesión, y el `.md` no se ensucia.
- Marcar una página como sesión escribe `sesion` y `rol` en su cabecera **y** su id en `pageIds`. La fuente de
  verdad es la cabecera; `pageIds` se reconstruye al abrir si no coincide.

### 5.4 Lo demás que se guarda

- **Historial por página:** al guardar, si pasaron más de 10 minutos desde la última copia, se guarda una copia
  en `libreta/.historial/<id>/<fecha>.md` (como máximo 30 por página; se borran las más viejas). Desde la página:
  "Versiones anteriores" → ver y restaurar. Obsidian ignora las carpetas que empiezan con punto.
- **Marcas y recortes de PDF:** `biblioteca/<id>.marcas.json` (páginas marcadas, y recortes con página y rectángulo).
  La imagen del recorte se guarda en `imagenes/recortes/`. El PDF nunca se modifica.
- **Plantillas:** las que trae la app van como recursos; las del usuario, en `plantillas/` de la campaña
  (mismo formato `.md`, con bloques `pregunta`).
- **Migración v5 → v6:** crea `libreta/` vacía y los campos nuevos con su valor por defecto, convierte los `@` (5.2)
  y **no toca las Notas**. Prueba: abrir una campaña v5 real y comprobar que nada se pierde.

### 5.5 Cuando el `.md` cambia fuera de la app

- Al abrir la campaña y al regresar el foco a la ventana, se revisa la fecha de cada `.md`.
- Si cambió solo afuera: se recarga.
- Si cambió afuera **y** en la app sin guardar: no se pisa nada. Se guarda lo de la app como
  `<título> (conflicto <fecha>).md` y se avisa con las dos versiones a la vista.
- Deshacer (`AppState`, 60 copias de la campaña) cubre las páginas igual que las fichas. Como guarda la campaña
  completa, se mide con 50 páginas largas; si pesa, se pasa a deshacer por página (ver sección 11).

## 6. API interna

**Qué es:** una capa en `core/api/` con las operaciones de dominio de la app. Las pantallas y, después, el agente
y el MCP piden las cosas a esta capa; nadie toca `Campaign` directo para cambiarlo.

- Nace de `CampaignOps` (que ya hace casi todo esto): se mueve y se formaliza, sin reescribir la lógica.
- **Operaciones de la 0.3.3:** fichas (crear, leer, editar, borrar, duplicar), relaciones (crear, editar, invertir),
  búsqueda, páginas (crear, leer, editar, renombrar, mover, marcar como sesión, cortar un párrafo a ficha nueva),
  sesiones (crear, adjuntar, marcar bloques, notas rápidas, "preparar la siguiente") y Biblioteca (agregar, marcar,
  recortar).
- Cada operación recibe la campaña y datos con tipo, y regresa `Resultado` = campaña nueva + **cambios** (qué ids se
  crearon, editaron o borraron) **o** un error claro en español. Sin excepciones sueltas.
- **Audiencia en cada lectura:** `DM` o `MESA`. Con `MESA` (vista para la mesa, exportar para jugadores y, después,
  el MCP con permisos), **la capa** quita las páginas privadas y los bloques `secreto`. Los secretos se filtran en
  la capa de datos, no solo en la pantalla.
- Una **bitácora** en memoria de las últimas operaciones (qué, cuándo y desde dónde: app, agente o MCP) para que la
  0.5 pueda enseñar qué hizo el agente.
- **Alcance de la migración de pantallas:** todo lo nuevo de la 0.3.3 y lo que guarda fichas y relaciones pasa por
  la API. Las pantallas viejas que solo leen se pasan cuando se toquen; esa lista va en el plan.

## 7. Pantallas

Las maquetas de Gemini y ChatGPT (pedidas el 19-12 con capturas reales) se revisan con Matsuki y lo que elija se
agrega aquí. Mientras, esto es lo que tiene que existir.

### 7.1 Dónde vive

- **Libreta**: entrada nueva en el menú **Campaña**. Sesiones sigue en **Herramientas**.
- **Notas (fichas de categoría Nota)** se quedan como están: texto corto con `@`. Cada nota gana un botón
  "Pasar a la Libreta", que crea una página con su texto y deja la ficha con el enlace.

### 7.2 Libreta (3 zonas)

```
┌─ Índice ─────────┬─ Página ─────────────────────────────┬─ Inspección ────────┐
│ Buscar páginas   │ La llegada a Puerto Gris   [Bloques▾]│ Ficha · NPC         │
│ ▸ Aventura       │                         [Preparar|Mesa]│ Ilse Montaraz       │
│   · La llegada ● │ Texto… @Ilse Montaraz…               │ Aliada · Viva       │
│   · El muelle    │ ┌ LEER EN VOZ ALTA ─ La niebla ──────┐│ …                   │
│ ▸ Mundo          │ │ El puerto huele a sal…             ││                     │
│ ▸ Sesiones       │ └────────────────────────────────────┘│ [Ficha|PDF|Nota|Dados]
│ + Página  + Carp.│ ┌ CD 15 · Percepción ────── [Tirar] ┐│                     │
└──────────────────┴──────────────────────────────────────┴─────────────────────┘
```

- **Izquierda:** árbol de carpetas y páginas, buscador, "Página nueva" (vacía o desde plantilla), y un punto en las
  páginas que son de una sesión. Se pliega.
- **Centro:** la página. Arriba, el título, la forma de escribir (Bloques / Libre / Libro) y el modo (Preparar / Mesa).
- **Derecha (panel de inspección):** pestañas Ficha, PDF, Nota rápida y Dados. Un clic en un `@` abre la ficha
  ahí (o la página enlazada en el centro, con "regresar"). Se pliega. Es el mismo componente que usarán Sesiones
  y, después, el combate.
- Android: las 3 zonas son pestañas. Solo tiene que compilar y dejar leer y escribir en modo libre.

### 7.3 Las tres formas de escribir (por página)

1. **Bloques:** la página es una lista de bloques. Cada uno se ve como texto formateado; con un clic se edita
   **ese** bloque (su Markdown). `/` al inicio de un renglón vacío abre el menú de bloques (párrafo, título, lista,
   tabla, leer, CD, secreto, encuentro, pregunta, recorte de PDF). Los bloques se mueven arrastrando o con
   `Alt+↑/↓`. La tabla tiene su propio editor de celdas.
2. **Libre (estilo Obsidian):** un solo campo de texto. El Markdown se ve con formato, y los símbolos (`#`, `**`,
   `>`) solo aparecen en el renglón donde está el cursor. Los callouts se ven como cajas. Las tablas se ven como
   tabla y, al entrar con el cursor, como texto. Escribir `@` abre el autocompletado (el de hoy, con id).
3. **Vista de libro:** solo lectura, a dos columnas, con tipografía de manual (fuentes OFL), títulos con filete y
   los callouts como cajas de manual. Sirve para leer cualquiera de las dos y para el modo Mesa si el DM lo prefiere.

Cambiar entre Bloques y Libre no cambia el archivo: es el mismo Markdown visto de dos formas.

### 7.4 Preparar y Mesa

- **Preparar:** todo editable.
- **Mesa:** el texto no se edita; los **secretos se tapan** (una franja "Secreto · clic para ver", que se vuelve a
  tapar sola). Los bloques son botones: `leer` → "Leído"; `cd` → "Tirar" (con los dados de hoy, el resultado
  se anota); `encuentro` → abre las criaturas en el panel derecho; `pregunta` no aparece. El **bloque actual** va
  resaltado y **los ya jugados se pliegan** a una línea. Arriba: el cronómetro de la sesión y "Nota rápida".
- Atajos (por el registro central): `Ctrl+E` cambia de modo, `Ctrl+Enter` ejecuta el bloque actual y avanza,
  `Alt+↑/↓` bloque anterior o siguiente, `Esc` tapa los secretos o cierra el panel.

### 7.5 Sesiones

- **Lista** de sesiones con número, fecha, estado (preparando, lista, jugada) y la próxima arriba.
- **Una sesión abierta:** sus páginas en orden (se agregan desde la Libreta o con "Página nueva de sesión" desde
  plantilla), sus adjuntos (Biblioteca, mapa, criaturas del bestiario), **"Lo pendiente de la sesión anterior"**
  (bloques `leer`, `secreto` y `encuentro` no jugados, y notas sin procesar) y el botón **"Dirigir"**, que abre sus
  páginas en modo Mesa.
- **"Preparar la siguiente sesión":** crea la sesión n+1 desde una plantilla y copia como pendientes (enlaces, no
  copias de texto) lo que no se jugó.
- **Al terminar ("Cerrar sesión"):** una pantalla corta para procesar las notas rápidas una por una: crear ficha,
  agregar a una ficha existente, pasar al diario o descartar. El diario (resumen, hilos abiertos y cerrados) sigue
  como hoy.

### 7.6 Nota rápida

`Ctrl+Shift+N` desde cualquier pantalla abre un recuadro flotante (capa dentro de la ventana, no ventana suelta).
Una línea y Enter. Si hay una sesión en curso, va a sus `quickNotes`; si no, a la página `Bandeja.md` de la Libreta.

### 7.7 Plantillas y preguntas para novatos

- **Plantillas que trae la app:** sesión Lazy DM (los 8 pasos), sesión en tres actos, mazmorra de 5 salas, página
  de lugar, página de facción y página de capítulo (para quien escribe). Textos propios en español, CC-BY-4.0 como
  las reglas propias.
- Cada plantilla trae **bloques `pregunta`** ("¿Qué quiere el villano?", "¿Qué pasa si los jugadores no hacen
  nada?"). Se ven en Preparar con un estilo tenue y desaparecen en Mesa y en la vista de libro.
- **"Generar sesión":** llena una plantilla con lo que ya hay en la campaña (NPC, lugares y facciones, elegidos al
  azar con los generadores de hoy, que se pueden volver a tirar campo por campo). Sin IA; con el agente, en la 0.5.

### 7.8 Lector de PDF (panel)

- PC: **PDFBox** (Apache 2.0). Android: `PdfRenderer` del sistema.
- Se dibuja página por página en segundo plano; en memoria solo la página actual ±1; miniaturas en caché.
- Buscar texto (PDFBox lo extrae; en Android la búsqueda puede faltar en la 0.3.3), ir a página y marcar páginas.
- **Recortes:** arrastrar un rectángulo → imagen en `imagenes/recortes/` + enlace (PDF, página y rectángulo). El
  recorte se puede insertar en una página (bloque `recorte`) o enlazar a una ficha; un clic en él abre el PDF en esa
  página.
- Probar el empaquetado de PDFBox en el AppImage, el `.exe` y el `.deb` desde el primer día (en Sumizuri los PDF no
  abrían dentro del AppImage).

### 7.9 Enlazar y cortar

- **"Enlazar nombres":** en una página, marca los nombres de fichas escritos sin `@`; un clic (o "todos") los
  convierte en `@[Nombre](id)`.
- **"Cortar a ficha nueva":** selecciona un párrafo → se crea una ficha (eliges la categoría) con ese texto, y en
  la página queda `@[Nueva](id)`.

### 7.10 Actualizador

- Revisa los releases públicos de `matsukiender-star/Ygdrasil` como máximo una vez al día, al abrir. Sin internet
  falla en silencio. Se puede apagar. El canal de pruebas (prereleases) se prende a mano.
- Antes de "Actualizar" muestra las notas en español del release. Nunca interrumpe: si hay una sesión en modo
  Mesa, espera.
- Baja el paquete que corresponde (AppImage, `.exe` o `.apk`), revisa su sha256 contra el `SHA256SUMS` del release
  y guarda la versión anterior. `.deb` y `.tar.gz`: avisa y abre la página del release (descarga a mano).
- El CI publica `SHA256SUMS` en cada release.
- **APK firmado con llave fija** antes de activar el actualizador en Android (si no, el APK nuevo no se instala
  encima). La llave la crea Matsuki con `scripts/crear-llave-android.sh` y la guarda en los secretos de GitHub con un
  respaldo fuera del repo. APK de prueba con `applicationIdSuffix ".debug"`.

### 7.11 Arreglos que quedaron de la 0.3.2

- Copo: después de cerrar la ficha de un NPC, a veces ya no deja abrir otra (faltan los pasos de Matsuki).
- Rasgos duplicados en la hoja del PJ de 3 columnas.

## 8. Lo que decidió Matsuki (19-12)

- Editor propio sobre Markdown (enfoque A).
- Tres formas de escribir por página: bloques, libre y vista de libro, "para no interrumpir la creatividad".
- Libreta y Sesiones apartados, pero la página vive en la Libreta y se marca como sesión o parte de la sesión;
  aparece adjunta en Sesiones sin duplicarse.
- Paneles acoplados ya; ventanas sueltas en la 0.4.
- Portada de campaña con bloques a la 0.6; todo lo demás de la lista se queda.
- Plantillas, "generar sesión" y preguntas inspiradoras para novatos.

## 9. Lo que decidió Claude (para revisar)

- Las Notas se quedan como fichas, con un botón "Pasar a la Libreta" (7.1).
- La Libreta va en el menú Campaña (7.1).
- Bloques como callouts de Obsidian con id `^b-xxxx` (5.1); `@[Nombre](id)` como enlace (5.2).
- El estado de los bloques va en la sesión, no en el `.md` (5.3).
- Historial cada 10 minutos, máximo 30 copias por página (5.4).
- Choques con otro editor: nunca se pisa; se guarda una copia "(conflicto)" (5.5).
- Una página en modo libre también se puede marcar como sesión.
- En Android, la Libreta solo lee y escribe en modo libre.
- El actualizador se queda en la 0.3.3 completo (DeepSeek proponía sacarlo después; va contra la regla de releases
  juntas).

## 10. Lo que se deja a quien construye

- Cómo se dibuja el modo libre (transformación visual sobre `BasicTextField` u otra forma), siempre que cumpla 7.3.
- El parser de Markdown: ampliar `MarkdownLite` o uno nuevo en `core/`; sin dependencias salvo que se justifique.
- Las fuentes OFL de la vista de libro (revisar la licencia de cada una y anotarlas en `THIRD_PARTY.md`).
- El reparto en archivos (`ui/notebook/`, `ui/session/`, `core/api/`, `core/notebook/`) cuidando las 700-800 líneas.
- El orden de construcción, salvo esto: **primero los IDs, la API y las páginas**; luego el editor; luego Sesiones
  y Mesa; luego PDF, plantillas y el actualizador.

## 11. Riesgos

- **Modo libre** es lo más difícil (lo advirtieron las 4 IA): IME, pegar desde Word, deshacer dentro del campo y
  tablas. Si en la construcción se ve que no llega con calidad, se avisa a Matsuki antes de recortar nada.
- **Deshacer con páginas largas:** medir con 50 páginas; si pesa, deshacer por página.
- **PDF grandes** (100 MB o más): render por página en segundo plano y caché.
- **Empaquetado de PDFBox** en AppImage, `.exe` y Android.
- **Choques con Obsidian o Drive:** cubierto en 5.5; probarlo a propósito.
- **Archivos largos:** `AppState.kt` (660) no crece; el estado de la Libreta y de Sesiones va aparte.
- **Migración de `@`:** nombres repetidos o que cambiaron; ante la duda no se toca y se reporta.

## 12. Respuestas a la revisión del constructor (19-12, decididas por Claude; Matsuki dormía)

Un revisor sin contexto leyó este diseño y dejó 9 preguntas. Matsuki dejó a Claude como orquestador con permiso de
decidir; estas son las decisiones, para que las revise:

1. **La audiencia `MESA` filtra todo lo secreto que existe:** `Entry.isPrivate`, los campos privados del NPC,
   `privateNotes` de la campaña, páginas `privada: true` y bloques `secreto`. Hay **un solo filtro**, en la API;
   `PlayerExchange` (archivos de jugador) y la vista para la mesa pasan por él.
2. **Páginas en memoria y deshacer:** el `body` de cada página se carga al abrir la campaña (las campañas son chicas).
   Deshacer sigue guardando la campaña completa, pero como el modelo es inmutable las copias **comparten** los textos
   que no cambiaron, así que una página larga no se copia 60 veces. Lo que se escribe se pasa a la campaña al hacer
   una pausa de 1 s o al salir del campo (no en cada tecla); dentro del campo de texto hay deshacer propio. Se mide
   con 50 páginas largas como prueba.
3. **Ids de bloque únicos:** al leer una página, si dos bloques traen el mismo id (copiado, pegado o partido), el
   segundo recibe uno nuevo; al partir un bloque, la primera parte conserva el id. El estado de un bloque que ya no
   existe se ignora y se limpia al "Cerrar sesión".
4. **Una página pertenece a una sola sesión** (la de su cabecera). Otra sesión puede **enlazarla como adjunto** (tipo
   "página") sin moverla. "Preparar la siguiente" lleva los pendientes como enlaces a bloques; las páginas no se mueven.
5. **Guardado:** se queda el mecanismo de hoy (comparar con lo último guardado y escribir solo lo que cambió), que
   ahora también cubre `libreta/`. La lista de cambios de la API solo alimenta la bitácora y los avisos; no es un
   segundo sistema de guardado.
6. **Actualizador en Android:** el código va completo, pero **apagado en Android** hasta que exista la llave fija del
   APK (la crea Matsuki). En PC funciona desde la 0.3.3.
7. **Vista de libro:** es una forma de **ver**, no de escribir; no se guarda en la cabecera. La app recuerda en la
   sesión de uso qué vista tenía cada página.
8. **Android y PDF:** en la 0.3.3 Android solo compila y abre el PDF con la app del sistema (como hoy). El lector en
   panel con `PdfRenderer` llega con la interfaz del celular (0.11). Hay `expect/actual` desde el inicio.
9. **Pantallas:** mandan las maquetas de Gemini (sección 13) junto con el esquema de 7.2.

## 13. Lo que se toma de las maquetas (Gemini, 19-12)

Maquetas guardadas en la bóveda: `Proyectos/Rol/Ygdrasil - maquetas 0.3.3/`. Se toma:
- **Libreta:** 3 columnas con bordes de 1 px; en el centro, arriba, los dos interruptores `Bloques | Libre | Vista libro`
  y `Preparar | Mesa`. Bloques con agarradera para moverlos; `leer` con borde izquierdo terracota y casilla "Leído";
  `cd` con botón de contorno "Tirar CD 14"; `secreto` con borde punteado rojo oscuro y candado. `@` como píldoras.
  Abajo, "+ Añadir bloque" y una línea con los atajos.
- **En la Libreta y en Mesa se esconde la barra flotante de abajo** (Relación, dado, Sesión): roba altura de lectura.
- **Sesiones en maestro-detalle:** a la izquierda la lista de sesiones (en lugar de repetir la navegación); a la
  derecha el plan enlazado a la Libreta, "Pendiente de la sesión anterior" con casillas, adjuntos (PDF con página,
  mapa, enemigos con "Ver en bestiario") y el "Diario de después" plegable. "Dirigir" es la acción principal, arriba
  a la derecha, terracota.
- **Mesa:** índice de escenas a la izquierda con su estado (Leído, Resuelto, Activo); bloques jugados plegados con
  palomita; bloque activo con borde terracota completo; secretos tapados con "Mantener para ver"; a la derecha,
  **inspección rápida**: tirador de dados y resumen del enemigo (CA, PG, ataques). El aviso blanco flotante de hoy se
  cambia por una **insignia "MODO MESA" en la barra roja**.
- **Contraste:** subir un poco el borde y el fondo de los recuadros `leer` y las líneas divisorias (Gemini nota que
  se pierden en monitores con poco brillo); revisar con el `Contrast.kt` que ya existe.
