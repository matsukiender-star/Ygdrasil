# Libreta, sesiones y base de la API (v0.3.3): plan de construcción

> **Para agentes:** se ejecuta tarea por tarea con superpowers:subagent-driven-development (o executing-plans). Los
> pasos usan casillas (`- [ ]`). Lee también el diseño: es la fuente de cada decisión.

**Meta:** una Libreta de páginas `.md` con tres formas de escribir, Sesiones que se arman con esas páginas y se dirigen
en modo Mesa, y la API interna por la que pasan los cambios de datos.

**Arquitectura:** la lógica nueva vive en `core/notebook/`, `core/api/` y `core/update/` (pura, probada con
`commonTest`); la lectura y escritura de archivos, en `data/` (`jvmShared`); el PDF y el actualizador entran por la
interfaz `Platform` que ya existe (métodos con valor por defecto, como `pickFolder`). Las pantallas nuevas van en
`ui/notebook/` y `ui/session/`, con su propio estado fuera de `AppState.kt`.

**Tecnología:** Kotlin 2.4.20, Compose Multiplatform 1.12.1 (`foundation`, sin Material 3 en pantallas),
kotlinx.serialization, PDFBox 3.x (solo escritorio, Apache 2.0).

**Diseño:** `docs/superpowers/specs/2026-12-19-v033-libreta-sesiones-design.md` (secciones 5-7 y 12-13 mandan).

## Restricciones globales

- Reglas de `AGENTS.md`: archivos de menos de 700-800 líneas; sin Material 3 en pantallas; colores solo del tema;
  contraste de 4.5:1; 3 tamaños de letra; atajos solo en `ui/Shortcuts.kt`; Esc cierra; textos en español de México.
- `FolderCampaignStore.kt` ya tiene 588 líneas y `AppState.kt` 660: **no crecen más de 30 líneas cada uno**; lo nuevo
  va en archivos aparte.
- `Campaign.version` pasa de 5 a **6**. Migración con prueba que abre una campaña v5.
- Dependencia nueva permitida: `org.apache.pdfbox:pdfbox:3.0.x` en `jvmMain` del módulo `shared` (o en `desktop`),
  anotada en `THIRD_PARTY.md`. Ninguna otra sin avisar a Claude.
- **Un solo Gradle a la vez en la PC (11 GB de RAM).** Antes de compilar: `pgrep -f GradleWrapperMain` y esperar si
  hay otro. Compilar siempre así:
  `export JAVA_HOME=$(ls -d ~/.gradle/jdks/azul_systems__inc_-21-amd64-linux.2); systemd-run --user --scope -q -p MemoryMax=6G ./gradlew --offline <tarea>`.
  Nunca `./gradlew --stop`.
- Cada agente trabaja **solo en su worktree y su rama**; commit local al terminar cada tarea (mensaje en inglés,
  corto, sin `Co-Authored-By`). Nada de push, merge ni etiquetas: eso lo hace Claude.
- Ids nuevos con el generador de `core/Ids.kt`. Prefijos: página `pg-`, bloque `b-`.

## Puntos de revisión (lo que más puede fallar y ninguna prueba ve sola)

1. **Un `.md` escrito a mano en Obsidian** (sin cabecera, con callouts sin id, con `@[Nombre]` sin id, con YAML de
   más): la app lo abre, no pierde ni una línea y solo agrega lo que le falta. Prueba en Tarea 2 y 3.
2. **Renombrar una ficha o una página** con enlaces `@[Nombre](id)` apuntándole: los enlaces siguen funcionando y
   se muestran con el nombre nuevo. Prueba en Tarea 1.
3. **Un secreto** (bloque `secreto`, página privada, `Entry.isPrivate`, campos privados del NPC, `privateNotes`)
   **no sale** en ninguna lectura con audiencia `MESA` ni en los archivos de jugador. Prueba en Tarea 4.
4. **Guardar a mitad de un corte** (ya existe `failAfterWrites`): una página a medio escribir no queda vacía ni
   borrada. Prueba en Tarea 3.
5. **Títulos raros** (`/`, `:`, `?`, emoji, 200 letras, dos páginas con el mismo título): el archivo se crea con un
   nombre válido en Windows y Linux, sin pisar otro. Prueba en Tarea 3.

---

## Ola 1: lógica (sin pantallas; pueden ir en paralelo en worktrees distintos, cada una con sus archivos)

### Tarea 1: Modelo, enlaces con id y migración a v6

**Archivos:**
- Crear: `app/shared/src/commonMain/kotlin/app/odin/core/notebook/Page.kt`
- Modificar: `core/Model.kt` (`Campaign.pages`, `version = 6`, campos nuevos de `SessionLog`), `core/CampaignOps.kt`
  (`Mentions`), `core/CampaignHealth.kt` (enlaces rotos por id)
- Crear: `core/notebook/MigrationV6.kt`
- Prueba: `commonTest/.../core/notebook/PageModelTest.kt`, `MentionsIdTest.kt`, `jvmTest/.../MigrationV6Test.kt`

**Interfaces que produce:**
```kotlin
enum class PageMode { BLOCKS, FREE }                 // cabecera: bloques | libre
enum class SessionRole { SESSION, PART }             // cabecera: sesion | parte
data class Page(val id: String, val path: String /* relativa a libreta/, con .md */, val title: String,
    val mode: PageMode = PageMode.FREE, val sessionId: String? = null, val sessionRole: SessionRole? = null,
    val template: String? = null, val private: Boolean = false, val body: String = "",
    val extraHeader: String = "" /* YAML desconocido, se respeta tal cual */)
enum class BlockState { READ, ROLLED, REVEALED, RESOLVED }
data class BlockMark(val state: BlockState, val result: String = "")
data class QuickNote(val id: String, val at: Long, val text: String, val processed: Boolean = false)
enum class SessionStatus { PREPARING, READY, PLAYED }
// SessionLog gana (con valor por defecto): pageIds: List<String>, attachments: List<Attachment>,
//   blockState: Map<String, BlockMark>, quickNotes: List<QuickNote>, carriedFrom: List<String>, status: SessionStatus
data class Attachment(val kind: AttachmentKind, val refId: String, val note: String = "")
enum class AttachmentKind { LIBRARY, CREATURE, IMAGE, PAGE }
// Campaign gana: pages: List<Page> = emptyList(); version = 6
object Mentions { /* lo de hoy, más: */
    fun link(name: String, id: String): String            // "@[name](id)"
    fun resolve(text: String, c: Campaign): List<MentionRef>  // ids y nombres, en orden
    fun display(text: String, c: Campaign): String        // "@[Viejo](id)" -> "@NombreActual"
}
data class MentionRef(val start: Int, val end: Int, val id: String?, val name: String)
fun Campaign.upgradedToV6(): Pair<Campaign, List<String>>  // campaña y avisos
```
`Page` y los campos nuevos son `@Serializable` salvo `Page.body` y `Page.path`, que **no** van en ningún JSON (los
guarda la Tarea 3 en el `.md`).

- [ ] **Paso 1: pruebas que fallan.** `MentionsIdTest`: `resolve("Hola @[Ilse](npc-1)", c)` da id `npc-1`;
  `display` muestra `@Ilse Montaraz` si la ficha `npc-1` se renombró; `@[Ilse]` sin id se resuelve por nombre;
  `@[X](no-existe)` sale en `CampaignHealth` como enlace roto. `MigrationV6Test`: una campaña v5 con `@Lord Varn` y
  `@[Ilse Montaraz]` en `Entry.body` sube a v6 con `@[Lord Varn](id)`; si hay dos fichas con el mismo nombre, el texto
  no cambia y hay un aviso; las Notas (`Category.NOTE`) no se tocan salvo sus `@`; `pages` vacía.
- [ ] **Paso 2:** correr `:app:shared:jvmTest --tests '*MentionsId*' --tests '*MigrationV6*'` → FALLAN.
- [ ] **Paso 3:** implementar. `upgradedToV6` se llama en `FolderCampaignStore.readFrom` después de `upgradedToV5`
  (una línea) y en `decodeLegacy`. El autocompletado (`Mentions.complete`) ahora escribe `@[Nombre](id)`.
- [ ] **Paso 4:** correr todas las pruebas → PASAN (las viejas también).
- [ ] **Paso 5:** commit `Model: pages, session fields and id mentions (v6)`.

### Tarea 2: Archivo de página y bloques

**Archivos:** crear `core/notebook/PageFile.kt` y `core/notebook/Blocks.kt`; prueba `commonTest/.../core/notebook/PageFileTest.kt` y `BlocksTest.kt`.

**Interfaces que produce:**
```kotlin
object PageFile {
    fun parse(path: String, text: String, newId: () -> String): Page   // sin cabecera -> id nuevo, modo FREE
    fun write(page: Page): String                                       // cabecera YAML + body; orden fijo de llaves
}
sealed interface Block { val id: String?; val start: Int; val end: Int /* rango en body */ }
// Tipos: Text (párrafos, títulos, listas, tablas: Markdown normal), Callout(kind, title, content, id)
enum class CalloutKind { READ /*leer*/, CHECK /*cd*/, SECRET /*secreto*/, ENCOUNTER /*encuentro*/, NOTE /*nota*/,
    QUESTION /*pregunta*/, CLIP /*recorte*/, OTHER }
data class Check(val dc: Int, val skill: String)                       // de "> [!cd 15 Percepción] título"
object Blocks {
    fun parse(body: String): List<Block>
    fun ensureIds(body: String, newId: () -> String): String            // pone ^b-xxxx a callouts sin id y a ids repetidos (el 2.º)
    fun check(b: Block): Check?
    fun encounterCreatures(b: Block, c: Campaign): List<Pair<Int, String>>  // "3 × @[Lobo](id)" -> (3, id)
}
```
Cabecera YAML: solo llaves planas `llave: valor` (las de la sección 5.1 del diseño). Lo que no se reconozca se guarda en
`extraHeader` y se vuelve a escribir igual. Un callout de tipo desconocido es `OTHER` y se escribe sin cambios.

- [ ] **Paso 1: pruebas que fallan.** Ida y vuelta: `write(parse(x)) == x` para el ejemplo de la sección 5.1 del
  diseño copiado tal cual; un `.md` sin cabecera de 3 párrafos vuelve igual con cabecera agregada y el cuerpo intacto;
  YAML con `aliases: [a, b]` se conserva; `ensureIds` en dos callouts con `^b-a81` cambia solo el segundo; un callout
  `> [!warning]` sigue igual; `check` de `> [!cd 15 Percepción] Ruido` da `Check(15, "Percepción")`; texto con
  `\r\n` (Windows) se lee igual.
- [ ] **Paso 2:** correr esas pruebas → FALLAN.
- [ ] **Paso 3:** implementar (Kotlin puro, sin librerías).
- [ ] **Paso 4:** pruebas → PASAN.
- [ ] **Paso 5:** commit `Notebook: page file format and block parser`.

### Tarea 3: Libreta en la carpeta (leer, guardar, conflictos, historial)

**Archivos:** crear `app/shared/src/jvmShared/kotlin/app/odin/data/NotebookFolder.kt`; modificar
`FolderCampaignStore.kt` (máximo 30 líneas: llamar a `NotebookFolder` en `readFrom`, `writeCampaign`, `metaOf` sin
`pages`, y en `exportYgd`/`importYgd` la carpeta `libreta/` viaja sola porque ya se zipea la carpeta completa); prueba
`jvmTest/.../NotebookFolderTest.kt`.

**Interfaces:**
- Consume: `PageFile`, `Blocks.ensureIds`, `Page` (Tareas 1 y 2).
- Produce:
```kotlin
class NotebookFolder(private val campaignDir: File) {
    fun readAll(newId: () -> String): NotebookRead                  // recorre libreta/ (subcarpetas), ignora .historial y carpetas con punto
    fun write(before: List<Page>, after: List<Page>, now: Long): List<String>   // rutas escritas; renombra, borra a la papelera interna libreta/.borradas/
    fun changedOnDisk(pages: List<Page>): List<String>              // ids cuyo .md cambió fuera (fecha y tamaño)
    fun history(pageId: String): List<Pair<Long, String>>           // (fecha, ruta relativa)
    fun restore(pageId: String, at: Long): String                   // texto de esa copia
    fun templates(): Map<String, String>                            // plantillas/*.md de la campaña (nombre -> texto), para Templates.fromCampaign
}
data class NotebookRead(val pages: List<Page>, val warnings: List<String>)
fun fileNameFor(title: String, taken: Set<String>): String          // nombre válido en Windows y Linux, sin choques
```
- Reglas: escribir solo lo que cambió (comparar con `before`); atómico (temporal y mover, como `writeAtomic`); al
  cambiar el título, renombrar el archivo (si el nombre está ocupado, `Título (2).md`); al borrar una página, moverla
  a `libreta/.borradas/` (nunca borrar); historial en `libreta/.historial/<id>/<fecha>.md` si pasaron más de 10 min desde
  la última copia, máximo 30; si una página cambió en disco **y** en memoria, escribir la de memoria como
  `<título> (conflicto <aaaa-mm-dd hhmm>).md` y devolver el aviso (no pisar).

- [ ] **Paso 1: pruebas que fallan.** Campaña nueva con 2 páginas: se crean 2 `.md`; guardar sin cambios no escribe
  nada; cambiar el título renombra; dos páginas "Muelle" → `Muelle.md` y `Muelle (2).md`; título `Sesión 1: ¿y/o?`
  da un nombre sin `/ : ?`; un `.md` puesto a mano en `libreta/Mundo/` aparece con id nuevo y su texto intacto;
  editar el archivo en disco y en memoria crea la copia "(conflicto …)" y ambos textos existen; con
  `failAfterWrites = 1` el archivo viejo sigue completo; abrir una campaña v5 (sin `libreta/`) funciona y da
  `pages` vacía; exportar e importar `.ygd` conserva las páginas.
- [ ] **Paso 2:** correr → FALLAN.
- [ ] **Paso 3:** implementar.
- [ ] **Paso 4:** pruebas → PASAN (todas las de `jvmTest`).
- [ ] **Paso 5:** commit `Store: notebook folder with history and conflict copies`.

### Tarea 4: API interna y audiencias

**Archivos:** crear `core/api/CampaignApi.kt`, `core/api/Audience.kt`, `core/api/ApiLog.kt`; modificar
`core/PlayerExchange.kt` para filtrar con `Audience.MESA`; prueba `commonTest/.../core/api/CampaignApiTest.kt` y
`AudienceTest.kt`.

**Interfaces que produce:**
```kotlin
enum class Audience { DM, MESA }
enum class Source { APP, AGENT, MCP }
data class Change(val kind: String /* "entry"|"page"|"session"|"relation"|"library" */, val id: String,
    val op: String /* "create"|"update"|"delete" */)
sealed interface ApiResult { data class Ok(val campaign: Campaign, val changes: List<Change>) : ApiResult
                             data class Fail(val message: String) : ApiResult /* en español */ }
object CampaignApi {
    // Fichas y relaciones: envuelven CampaignOps sin reescribir su lógica
    fun upsertEntry(c: Campaign, e: Entry, now: Long): ApiResult
    fun deleteEntry(c: Campaign, id: String, now: Long): ApiResult
    fun duplicateEntry(c: Campaign, id: String, now: Long): ApiResult
    fun upsertRelation(c: Campaign, r: Relation, now: Long): ApiResult
    // Páginas
    fun createPage(c: Campaign, title: String, folder: String, mode: PageMode, body: String, now: Long): ApiResult
    fun updatePage(c: Campaign, p: Page, now: Long): ApiResult           // pone ids a los bloques (Blocks.ensureIds)
    fun renamePage(c: Campaign, id: String, title: String, now: Long): ApiResult
    fun movePage(c: Campaign, id: String, folder: String, now: Long): ApiResult
    fun deletePage(c: Campaign, id: String, now: Long): ApiResult
    fun cutToEntry(c: Campaign, pageId: String, range: IntRange, category: Category, name: String, now: Long): ApiResult
    fun linkNames(c: Campaign, pageId: String, names: List<String>? /* null = todos */, now: Long): ApiResult
    fun noteToPage(c: Campaign, entryId: String, now: Long): ApiResult    // "Pasar a la Libreta"
    // Lectura
    fun search(c: Campaign, query: String, audience: Audience, limit: Int = 30): List<SearchHit>
    fun view(c: Campaign, audience: Audience): Campaign                   // la campaña filtrada
}
data class SearchHit(val kind: String, val id: String, val title: String, val snippet: String)
object ApiLog { fun record(source: Source, changes: List<Change>, at: Long); val recent: List<LogLine> /* últimas 200 */ }
```
`view(c, MESA)` quita: páginas `private`, bloques `SECRET` del `body`, fichas `isPrivate`, campos privados del NPC
(los que hoy limpia `PlayerExchange`) y `privateNotes`. Es el único filtro; `PlayerExchange` lo usa.

- [ ] **Paso 1: pruebas que fallan.** `AudienceTest`: una campaña con un bloque `secreto`, una página privada, una
  ficha privada y un secreto de NPC; `view(MESA)` no contiene ninguno de esos textos (buscar la frase exacta en el
  JSON de la campaña filtrada) y `search(..., MESA)` tampoco los encuentra; con `DM` sí. `CampaignApiTest`:
  `createPage` con título vacío da `Fail("La página necesita un título.")`; `cutToEntry` crea la ficha y deja
  `@[Nombre](id)` en el lugar del párrafo; `linkNames` cambia "Ilse Montaraz" por `@[Ilse Montaraz](npc-1)` solo
  donde no tenga ya `@`; `renamePage` no cambia el id; cada operación devuelve sus `Change`.
- [ ] **Paso 2:** correr → FALLAN.
- [ ] **Paso 3:** implementar. Las pantallas que guardan fichas y relaciones se pasan a la API en la Tarea 9.
- [ ] **Paso 4:** pruebas → PASAN, incluida `PlayerExchangeTest`.
- [ ] **Paso 5:** commit `API: internal campaign API with audience filter`.

### Tarea 5: Lógica de sesiones

**Archivos:** crear `core/notebook/SessionFlow.kt`; prueba `commonTest/.../core/notebook/SessionFlowTest.kt`.

**Interfaces que produce** (todas devuelven `ApiResult` y se agregan a `CampaignApi` como funciones de extensión
o delegando a `SessionFlow`):
```kotlin
object SessionFlow {
    fun markPage(c: Campaign, pageId: String, sessionId: String?, role: SessionRole?, now: Long): ApiResult
    fun attach(c: Campaign, sessionId: String, a: Attachment, now: Long): ApiResult
    fun mark(c: Campaign, sessionId: String, blockId: String, m: BlockMark?, now: Long): ApiResult  // null = quitar
    fun pending(c: Campaign, sessionId: String): List<PendingItem>  // bloques READ/SECRET/ENCOUNTER sin estado + notas sin procesar
    fun prepareNext(c: Campaign, fromSessionId: String, templateId: String?, now: Long): ApiResult  // sesión n+1 con carriedFrom
    fun addQuickNote(c: Campaign, sessionId: String?, text: String, now: Long): ApiResult  // sin sesión -> página "Bandeja"
    fun processNote(c: Campaign, sessionId: String, noteId: String, action: NoteAction, now: Long): ApiResult
    fun close(c: Campaign, sessionId: String, now: Long): ApiResult  // status PLAYED, limpia estados de bloques que ya no existen
}
data class PendingItem(val blockId: String?, val noteId: String?, val pageId: String?, val label: String)
sealed interface NoteAction { data class NewEntry(val category: Category, val name: String) : NoteAction
    data class AppendTo(val entryId: String) : NoteAction; data object ToDiary : NoteAction; data object Discard : NoteAction }
```
- [ ] **Paso 1: pruebas que fallan.** Marcar una página como sesión escribe `sessionId` y `sessionRole` y la agrega
  a `pageIds`; marcarla en otra sesión la quita de la primera; `pending` da los `leer` sin "Leído" y no da las
  `pregunta`; `prepareNext` crea la sesión n+1 con `carriedFrom` = esos ids y la página de la plantilla; nota sin
  sesión crea o reusa `Bandeja.md`; `close` quita del `blockState` los ids que ya no existen; `NewEntry` crea la ficha
  y marca la nota como procesada.
- [ ] **Pasos 2-5:** correr (fallan) → implementar → correr (pasan) → commit `Sessions: pages, block state, pending and quick notes`.

### Tarea 6: Plantillas, preguntas y "generar sesión"

**Archivos:** crear `app/shared/src/commonMain/composeResources/files/plantillas/*.md` (6 plantillas) y
`core/notebook/Templates.kt`; prueba `commonTest/.../core/notebook/TemplatesTest.kt`.

**Interfaces:**
```kotlin
data class Template(val id: String, val title: String, val forSession: Boolean, val text: String)
object Templates {
    val builtIn: List<Template>   // ids: lazy-dm, tres-actos, cinco-salas, lugar, faccion, capitulo
    fun fromCampaign(files: Map<String, String>): List<Template>    // plantillas/ de la campaña
    fun fill(t: Template, c: Campaign, rng: Random, now: Long): String  // reemplaza {npc}, {lugar}, {faccion}, {fecha}
}
```
Para que `commonTest` las lea sin recursos asíncronos, el texto de las 6 va también como constante en
`Templates.kt` (mismo patrón que `Dnd5e2014.kt`); el `.md` de recursos no hace falta si eso basta: decidirlo leyendo
`Dnd5e2014.kt`. Cada plantilla: textos **propios** en español de México (nada copiado de libros ni de "The Lazy DM";
solo la idea de los pasos, que no tiene derechos), con 3 a 6 bloques `> [!pregunta]` como "¿Qué quiere el villano?",
"¿Qué pasa si los jugadores no hacen nada?", "¿Qué secretos pueden descubrir hoy?". `capitulo` es para escribir
novela: sin bloques de rol. Los marcadores `{npc}` etc. se llenan con fichas al azar de la campaña o se quitan si no
hay.
- [ ] **Paso 1: pruebas que fallan.** Son 6 y cada una pasa `PageFile.parse` sin avisos; `lazy-dm` tiene al menos 3
  bloques `QUESTION`; `fill` con una campaña con un NPC lo pone como `@[Nombre](id)`; con una campaña vacía no
  quedan `{` en el texto; misma semilla = mismo texto.
- [ ] **Pasos 2-5:** fallan → implementar → pasan → commit `Notebook: built-in templates and session generator`.

### Tarea 7: PDF en el escritorio

**Archivos:** modificar `core/Platform.kt` (método con valor por defecto), crear `core/notebook/PdfMarks.kt`,
crear `app/desktop/src/main/kotlin/app/odin/desktop/PdfBoxEngine.kt`, modificar `DesktopPlatform.kt` (2-3 líneas),
`app/desktop/build.gradle.kts` (dependencia), `THIRD_PARTY.md`; prueba `commonTest/.../PdfMarksTest.kt` y
`app/desktop/src/test/kotlin/.../PdfBoxEngineTest.kt` (si el módulo desktop no tiene pruebas, crear el sourceset
mínimo o poner la prueba en `shared/jvmTest` con PDFBox como `testImplementation`).

**Interfaces que produce:**
```kotlin
interface PdfEngine {
    suspend fun pageCount(path: String): Int
    suspend fun render(path: String, page: Int /* desde 0 */, widthPx: Int): ImageBitmap
    suspend fun search(path: String, query: String, limit: Int = 50): List<PdfHit>
    suspend fun crop(path: String, page: Int, rect: PdfRect /* fracciones 0..1 */, widthPx: Int): ByteArray /* PNG */
}
data class PdfHit(val page: Int, val snippet: String)
@Serializable data class PdfRect(val x: Float, val y: Float, val w: Float, val h: Float)
// Platform gana: fun pdf(): PdfEngine? = null   (Android devuelve null: se abre con la app del sistema)
@Serializable data class PdfMarks(val pages: List<Int> = emptyList(), val clips: List<PdfClip> = emptyList())
@Serializable data class PdfClip(val id: String, val page: Int, val rect: PdfRect, val image: String /* imagenes/recortes/… */, val label: String = "")
object PdfMarksFile { fun parse(text: String): PdfMarks; fun write(m: PdfMarks): String }  // biblioteca/<id>.marcas.json
```
Render en `Dispatchers.IO`, un documento abierto a la vez, caché de 3 páginas renderizadas (la actual ±1).
- [ ] **Paso 1: pruebas que fallan.** Crear en la prueba un PDF de 3 páginas con PDFBox ("Hola Puerto Gris" en la
  página 2); `pageCount` = 3; `search("puerto")` da la página 1 (índice desde 0); `render` da una imagen del ancho
  pedido; `crop` con `PdfRect(0f,0f,0.5f,0.5f)` da un PNG; `PdfMarks` ida y vuelta.
- [ ] **Pasos 2-5:** fallan → implementar → pasan → además `./gradlew --offline :app:desktop:packageAppImage`
  (o el `package…` que exista para Linux) y abrir un PDF desde el AppImage armado; commit `PDF: PDFBox engine on desktop`.

### Tarea 8: Actualizador

**Archivos:** crear `core/update/Updater.kt` y `core/update/Release.kt`; modificar `core/Platform.kt` (método con
valor por defecto), `core/Settings.kt` (ajustes), `DesktopPlatform.kt`; `.github/workflows/compilar.yml` (publicar
`SHA256SUMS`); prueba `commonTest/.../core/update/UpdaterTest.kt`.

**Interfaces:**
```kotlin
@Serializable data class Release(val tag: String, val prerelease: Boolean, val body: String, val assets: List<Asset>)
@Serializable data class Asset(val name: String, val url: String, val size: Long)
enum class PackageKind { APPIMAGE, EXE, APK, DEB, TARGZ, UNKNOWN }
object Updater {
    const val REPO = "matsukiender-star/Ygdrasil"
    fun parseReleases(json: String): List<Release>        // JSON de la API pública de GitHub releases
    fun newer(current: String, releases: List<Release>, includePre: Boolean): Release?   // compara 0.3.3 < 0.3.10
    fun pick(r: Release, kind: PackageKind): Asset?       // DEB y TARGZ -> null (descarga a mano)
    fun sha256Of(sums: String, fileName: String): String? // línea "<hash>  <nombre>"
    fun shouldCheck(lastCheck: Long, now: Long): Boolean  // como máximo una vez cada 24 h
}
// Platform gana: fun packageKind(): PackageKind = UNKNOWN; suspend fun httpGet(url: String): ByteArray? = null;
//                fun installUpdate(file: String, kind: PackageKind): Boolean = false
// Settings gana: updateCheck: Boolean = true, updatePre: Boolean = false, updateLastCheck: Long = 0
```
Escritorio: baja a `Ygdrasil/actualizaciones/`, revisa el sha256, guarda la versión instalada anterior en
`actualizaciones/anterior/` y aplica (AppImage: reemplazar el archivo que corre y pedir reiniciar; `.exe`: abrir el
instalador y cerrar la app). **Android: `packageKind()` devuelve `UNKNOWN` en la 0.3.3** (apagado hasta la llave
fija del APK; decisión 12.6 del diseño). Sin internet: `httpGet` devuelve null y no se avisa nada.
- [ ] **Paso 1: pruebas que fallan.** `newer("0.3.3", [0.3.10, 0.3.4-pre], false)` da 0.3.10; con `includePre` y
  solo `0.3.4-pre` da esa; `pick` de un release con `Ygdrasil-0.3.4-x86_64.AppImage` y `APPIMAGE` lo encuentra;
  `pick(…, DEB)` = null; `sha256Of` encuentra la línea exacta y no una parecida; `shouldCheck` a las 23 h = false.
- [ ] **Pasos 2-5:** fallan → implementar → pasan → commit `Updater: GitHub releases check with sha256`.

---

## Ola 2: pantallas (en serie, un solo agente a la vez, sobre la Ola 1 ya juntada)

Antes de cada tarea de pantallas: Claude junta la Ola 1 en `v033-claude`. Cada tarea termina con
`./gradlew --offline :app:desktop:snapshots` y las capturas nuevas en negro y blanco, tamaño Normal y Muy grande.
Escenas nuevas en `Snapshots.kt` (si pasa de 400 líneas, partirlo en `Snapshots033.kt`).

### Tarea 9: Estructura: panel de 3 zonas, Libreta en el menú y API en las pantallas

**Archivos:** crear `ui/kit/ThreePane.kt`, `ui/notebook/NotebookState.kt`, `ui/notebook/NotebookScreen.kt`,
`ui/notebook/PageTree.kt`, `ui/notebook/InspectPanel.kt`; modificar `ui/AppState.kt` (`Tab.NOTEBOOK`, un
`val notebook = NotebookState(this)`; máximo 30 líneas), `ui/NavigationModel.kt` (entrada "Libreta" en Campaña),
`ui/CampaignScreen.kt` (ruta a la pantalla; esconder la barra flotante de abajo en Libreta y Mesa), las pantallas que
guardan fichas y relaciones (`EntryPanel.kt`, `RelationDialog.kt`, `Dialogs.kt` o donde se llame a
`CampaignOps.upsertEntry/deleteEntry/duplicate` y relaciones) para pasar por `CampaignApi` y registrar en `ApiLog`.

**Interfaces que produce:**
```kotlin
@Composable fun ThreePane(left: (@Composable () -> Unit)?, center: @Composable () -> Unit, right: (@Composable () -> Unit)?,
    leftOpen: Boolean, rightOpen: Boolean, onToggleLeft: () -> Unit, onToggleRight: () -> Unit)   // bordes de 1 px; en ancho < 900 dp, pestañas
enum class InspectTab { ENTRY, PDF, NOTE, DICE }
class NotebookState(app: AppState) { var openPageId: String?; var inspect: InspectTab; var inspectEntryId: String?;
    var view: Map<String, PageView> /* por página, no se guarda */; var mesa: Boolean; fun open(pageId: String); fun openEntry(id: String) }
enum class PageView { EDIT, BOOK }
```
- [ ] Árbol de páginas con carpetas reales, buscador, "Página nueva" (vacía o desde plantilla, con `Templates`) y
  "Carpeta nueva"; punto en las páginas de sesión.
- [ ] Panel derecho con pestañas Ficha (reusa `EntryReadView`), PDF (vacío hasta la Tarea 12), Nota y Dados (reusa
  `DiceTray`).
- [ ] Prueba `jvmTest/.../NotebookStateTest.kt`: abrir página, abrir ficha desde `@`, cerrar con Esc; prueba de que
  guardar una ficha desde `EntryPanel` deja una línea en `ApiLog`.
- [ ] Capturas `30-libreta-vacia`, `31-libreta-arbol`. Commit `UI: notebook screen, three-pane layout, API in entry saves`.

### Tarea 10: Editor: bloques, libre y vista de libro

**Archivos:** crear `ui/notebook/BlockEditor.kt`, `ui/notebook/BlockViews.kt` (cómo se ve cada tipo de bloque),
`ui/notebook/FreeEditor.kt`, `ui/notebook/LivePreview.kt` (transformación visual), `ui/notebook/BookView.kt`,
`ui/notebook/MentionPopup.kt` (si el autocompletado de hoy no se puede reusar tal cual); fuentes OFL nuevas para la
vista de libro en `composeResources/font/` + `THIRD_PARTY.md`.

- **Bloques:** lista de `Blocks.parse(body)`; cada bloque se ve con su estilo (sección 13 del diseño: `leer` con borde
  izquierdo terracota y casilla "Leído"; `cd` con "Tirar CD 15"; `secreto` con borde punteado y candado; `pregunta`
  tenue; `@` como píldora); un clic edita solo ese bloque (`BasicTextField` con su Markdown); `/` en un renglón vacío
  abre el menú de tipos; agarradera y `Alt+↑/↓` para mover; "+ Añadir bloque" abajo; tabla con editor de celdas.
- **Libre:** un solo `BasicTextField` sobre el `body` con `VisualTransformation`/`AnnotatedString` que estiliza
  títulos, negritas, cursivas, listas, callouts y `@`, y esconde los símbolos salvo en el renglón del cursor. El texto
  pasa a la campaña tras 1 s sin teclear o al salir (decisión 12.2). Pegar desde Word = texto plano.
- **Libro:** solo lectura, dos columnas si el ancho alcanza (una en ventanas angostas), fuentes OFL de manual,
  títulos con filete terracota, callouts como cajas.
- [ ] Pruebas `commonTest/.../LivePreviewTest.kt`: la transformación conserva el mapeo de posiciones (cursor) al
  esconder `**` y `#`; un callout se marca como caja; texto con 5000 renglones se transforma en menos de 50 ms.
- [ ] Probar a mano en la app (Claude lo hace en la auditoría): escribir con acentos y ñ, pegar, deshacer, moverse con
  flechas por un `**negrita**`.
- [ ] Capturas `32-libreta-bloques`, `33-libreta-libre`, `34-libreta-libro`. Commit `UI: block editor, live preview and book view`.

### Tarea 11: Sesiones, modo Mesa y nota rápida

**Archivos:** crear `ui/session/SessionsScreen.kt` (maestro-detalle), `ui/session/SessionDetail.kt`,
`ui/session/MesaView.kt`, `ui/session/QuickNoteOverlay.kt`, `ui/session/CloseSessionDialog.kt`; modificar
`ui/TimeScreen.kt` (la vista `SESSIONS` pasa a la pantalla nueva; quitar el código viejo de sesiones de ahí),
`ui/Shortcuts.kt` (acciones `QUICK_NOTE` Ctrl+Shift+N, `TOGGLE_MESA` Ctrl+E, `RUN_BLOCK` Ctrl+Enter,
`PREV_BLOCK` Alt+↑, `NEXT_BLOCK` Alt+↓), la barra de arriba (insignia "MODO MESA").

- **Sesiones:** lista a la izquierda (número, fecha, estado, la próxima arriba, "+ Nueva sesión" desde plantilla);
  a la derecha la sesión: páginas, "Pendiente de la sesión anterior" con casillas, adjuntos (Biblioteca con página,
  imagen, criaturas con "Ver en bestiario", páginas enlazadas), "Diario de después" plegable (los campos de hoy:
  resumen, hilos abiertos y cerrados) y **"Dirigir"** arriba a la derecha.
- **Mesa:** sección 7.4 y 13 del diseño: escenas a la izquierda con estado; bloques jugados plegados con palomita;
  bloque actual con borde terracota; secretos tapados con "Mantener para ver"; a la derecha, dados y resumen del
  enemigo (CA, PG, ataques); cronómetro; sin edición; insignia en la barra roja; Esc sale de Mesa.
- **Nota rápida:** capa flotante dentro de la ventana; una línea y Enter; va a la sesión en curso o a `Bandeja.md`.
- **Cerrar sesión:** las notas una por una con Crear ficha / Agregar a ficha / Al diario / Descartar.
- [ ] Prueba `jvmTest/.../MesaTest.kt`: en Mesa, `RUN_BLOCK` sobre un `leer` lo marca leído y avanza; sobre un `cd`
  guarda el resultado; un secreto no se muestra sin mantener presionado; Esc sale.
- [ ] Capturas `35-sesiones`, `36-sesion-abierta`, `37-mesa`, `38-nota-rapida`. Commit `UI: sessions, table mode and quick notes`.

### Tarea 12: PDF en panel, recortes, enlazar, historial, conflictos y ajustes

**Archivos:** crear `ui/notebook/PdfPanel.kt`, `ui/notebook/PageHistoryDialog.kt`, `ui/notebook/ConflictNotice.kt`,
`ui/settings/SettingsUpdates.kt`; modificar `ui/LibraryScreen.kt` ("Abrir en panel" si `platform.pdf()` existe; si
no, como hoy), `ui/CampaignHealthSection.kt` ("Reparar enlaces"), la vista de una Nota ("Pasar a la Libreta").

- PDF en el panel derecho: páginas, ir a página, buscar, marcar; arrastrar un rectángulo = recorte (guarda imagen y
  `PdfClip`, ofrece "Insertar en la página" como bloque `> [!recorte]` y "Enlazar a ficha").
- En la página: "Enlazar nombres" (resalta y convierte), "Cortar a ficha nueva" (en el menú de clic derecho de una
  selección), "Versiones anteriores", y el aviso de conflicto con las dos versiones.
- Ajustes: "Buscar actualizaciones" (encendido), "Versiones de prueba" (apagado), "Buscar ahora"; diálogo con las
  notas del release, "Actualizar" y "Ahora no". En Android, la sección dice "Las actualizaciones en el celular
  llegan en una versión próxima."
- [ ] Al abrir la app (escritorio) y si `Updater.shouldCheck`, revisar en segundo plano; nunca durante Mesa.
- [ ] Capturas `39-pdf-panel`, `40-historial`, `41-actualizacion`. Commit `UI: PDF panel, clips, link names, history, updates`.

### Tarea 13: Arreglos que quedaron de la 0.3.2

**Archivos:** buscar la causa; probablemente `ui/BoardSnow.kt`/`BoardScreen.kt` y `ui/PlayerSheet*.kt`.
- [ ] **Copo:** "después de cerrar la ficha de un NPC, a veces ya no deja abrir otra". Reproducir con una prueba de
  `AppState` (abrir ficha desde el Copo, cerrar con la X y con Esc, abrir otra) y arreglar la causa en el estado
  compartido; si no se reproduce, dejar la prueba y anotarlo en el informe.
- [ ] **Rasgos duplicados** en la hoja del PJ de 3 columnas: que salgan una sola vez; prueba o captura `18-hoja-pj`
  antes y después.
- [ ] Commit `Fix: snowflake reopen and duplicated traits in 3-column sheet`.

### Tarea 14: Cierre de versión (lo hace Claude)

- [ ] `app.version=0.3.3` en `gradle.properties`; `notas/v0.3.3.md` en español, sin emojis y sin `@` suelto.
- [ ] `docs/wiki/` actualizada (Libreta, Sesiones, Mesa, atajos nuevos); `THIRD_PARTY.md` (PDFBox, fuentes).
- [ ] `scripts/check-repo.sh`, todas las pruebas, `:app:android:assembleDebug`, capturas completas.
- [ ] Revisión de las capturas con ChatGPT y Gemini y auditoría final de Claude; lo que encuentren se arregla.
- [ ] Merge a `main`, etiqueta `v0.3.3`, el CI publica el release.
