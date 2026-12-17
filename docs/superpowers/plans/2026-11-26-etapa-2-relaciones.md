# Etapa 2 (Relaciones, v0.3.0): plan de implementación

> **Para agentes:** SUB-SKILL REQUERIDA: usar superpowers:subagent-driven-development (recomendado) o superpowers:executing-plans. Los pasos usan casillas (`- [ ]`).

**Meta:** el DM crea relaciones arrastrando de una ficha a otra, las entiende a la primera (tipo con sello y nivel en rombos, etiqueta como "Hermanos" o "Mentor") y cada personaje ordena las suyas en su propio ranking.

**Arquitectura:** una relación es un registro con **dos lados**: cómo ve el origen al destino y cómo ve el destino al origen, cada uno con su tipo, nivel y etiqueta. Entre la misma pareja puede haber varias relaciones. El orden del ranking vive en cada ficha. Formato de guardado **versión 3**, con migración desde la 1 y la 2. Lógica pura en `core/Relations.kt`, migración aparte en `core/RelationMigration.kt`.

**Tecnología:** Kotlin 2.4.20, Compose Multiplatform 1.12.1 (`foundation`), kotlinx.serialization (`JsonObject` para migrar). Sin dependencias nuevas.

**Diseño:** `docs/superpowers/specs/2026-11-26-ygdrasil-produccion-design.md`, sección 6.6 y la fila "2. Relaciones" de la sección 7. Reglas: `AGENTS.md`.

## Restricciones globales

Las mismas de la etapa 1 (`docs/superpowers/plans/2026-11-26-etapa-1-personajes-inventario.md`): kit propio, colores del tema, 4.5:1, 3 tamaños, un `state.update` por acción, archivos de menos de 700-800 líneas, pruebas y Android al final de cada tarea, nunca `./gradlew --stop`, commits solo con permiso.

## Decisiones de Matsuki (26-11)

- **Varias relaciones por pareja** (por ejemplo, Familia y Enemigos a la vez). En el tablero de la etapa 3 salen como curvas separadas.
- **Subtipos con sugerencias**: al elegir el tipo salen botones con etiquetas comunes y se puede escribir otra. La etiqueta es lo que se lee en la ficha y en el hilo.

## Decisiones de Claude (para revisar)

1. **El tablero no cambia en esta etapa**: solo se adapta para seguir dibujando con el modelo nuevo (color del tipo y etiqueta). Crear relaciones en el tablero, las curvas separadas y los hilos legibles son de la etapa 3.
2. **Arrastrar para crear**: desde la sección Relaciones de la ficha abierta, con un asa "Unir", hasta una tarjeta de la lista. Reutiliza los destinos de soltar de la etapa 1 (`itemDropTarget`). Para quien no arrastre, sigue el botón "Nueva relación" con buscador.
3. **El ranking se guarda en la ficha** (`Entry.relationOrder`, lista de ids). Las relaciones que no están en la lista van al final, en el orden en que se crearon.
4. **"Solo DM" sigue siendo por relación** (no por lado). La nota también.
5. **Botón para invertir** (idea de StoryCamp): cambia origen y destino con sus lados.
6. **Migración**: `role` pasa a la etiqueta del lado del origen y `reciprocalRole` a la del destino. El tipo viejo se traduce (tabla en la tarea 2) y el nivel sale de la actitud: `1 + |actitud| / 25`, entre 1 y 5. Odin todavía no tiene relaciones reales, así que la traducción no necesita su aprobación.

## Reparto propuesto

- **Tarea 1** (modelo y lógica): Claude, rama `etapa-2-claude` (sale de `main` cuando se publique la v0.2.0).
- **Tarea 2** (migración): opencode, rama `etapa-2-migracion-opencode`, en paralelo con la 3, desde `etapa-2-claude`.
- **Tareas 3 y 4** (pantallas): Antigravity, rama `etapa-2-agy`, desde `etapa-2-claude`.
- **Tarea 5** (cierre): Claude.

## Enfoque de revisión

1. **Abrir una campaña de la v0.2.0** (versión 2): las relaciones salen con sus etiquetas, nota y "solo DM"; nada se pierde (tarea 2).
2. **Importar un `.ygd` viejo o un `.json` de la v0.0.2**: también se convierten (tarea 2).
3. **Borrar una ficha**: se van sus relaciones y su id sale del ranking de las demás (tarea 1).
4. **Lado sin definir**: la ficha del otro lo enseña como "Sin definir" con un botón para llenarlo, sin textos vacíos (tareas 1 y 4).
5. **Dos relaciones con la misma pareja**: las dos salen en las dos fichas y en el ranking, cada una por su lado (tarea 1).

---

### Task 1: Relaciones de dos lados y su lógica (Claude)

**Archivos:** `core/Model.kt`; crear `core/Relations.kt`; `core/CampaignOps.kt` (`deleteEntry`, quitar `upsertRelation` y `describe` viejos); `core/SampleCampaign.kt`; lo mínimo para que compilen `board/BoardGraph.kt`, `ui/BoardDraw.kt`, `ui/BoardSnow.kt`, `ui/BoardScreen.kt`, `ui/Dialogs.kt` y `ui/EntryPanel.kt` (sin rediseñarlos: eso es de las tareas 3 y 4). Prueba: `commonTest/.../RelationsTest.kt`.

**Interfaces (produce):**
- `enum class RelationKind(val label: String, val color: Long, val hostile: Boolean, val ladder: Boolean)`:
  - Escalera buena: `ACQUAINTANCE("Conocido", 0xFF7FB3D5)`, `FRIEND("Amigo", 0xFF3498DB)`, `ROMANCE("Romance", 0xFFE91E63)`.
  - Escalera mala (`hostile`): `DISLIKE("Le cae mal", 0xFFE67E22)`, `ENEMY("Enemigo", 0xFFE74C3C)`, `NEMESIS("Enemigo mortal", 0xFFB03A2E)`.
  - Fuera de la escalera: `FAMILY("Familia", 0xFF2ECC71)`, `ALLY("Aliado", 0xFFF39C12)`, `DEBT("Deuda", 0xFFB0703A)`, `OTHER("Otra", 0xFF9B59B6)`.
- `@Serializable data class RelationSide(val kind: RelationKind? = null, val level: Int = 1, val label: String = "")`. `kind == null` es "sin definir".
- `@Serializable data class Relation(val id: String, val sourceId: String, val targetId: String, val source: RelationSide, val target: RelationSide, val note: String = "", val secret: Boolean = false)`. `source` y `target` **sin valor por defecto**: si una relación vieja llegara sin migrar, falla en voz alta en vez de salir vacía. `source` es cómo ve el origen al destino.
- Se borran `RelationType`, `role`, `reciprocalRole` y `attitude`. `Campaign.version` pasa a 3.
- `Entry.relationOrder: List<String> = emptyList()`.
- `val relationSuggestions: Map<RelationKind, List<Pair<String, String>>>` (etiqueta del origen, etiqueta del destino):
  - FRIEND: Mejores amigos, Compañeros, Mentor / Alumno, Cómplices.
  - ROMANCE: Pareja, Esposos, Amantes, Amor no correspondido, Expareja.
  - ENEMY: Rivales, Traición, Odio mutuo. NEMESIS: Némesis.
  - FAMILY: Hermanos, Padre / Hijo, Madre / Hija, Tío / Sobrino, Primos, Familia adoptiva.
  - ALLY: Socios, Pacto de sangre, Lealtad jurada, Contrato, Patrón / Protegido.
  - DEBT: Le debe dinero / Le presta, Le debe un favor / Le hizo un favor, Le debe la vida / Le salvó la vida.
  - Una sugerencia simétrica ("Hermanos") lleva la misma etiqueta en los dos lados.
- `object RelationOps` (puras, `updatedAt = now`):
  - `create(c, sourceId, targetId, kind: RelationKind, now): Pair<Campaign, String>`: llena el lado del origen (nivel 1) y deja el del destino sin definir. Permite otra relación con la misma pareja.
  - `setSide(c, relationId, entryId, side: RelationSide, now)`: `entryId` dice qué lado; nivel limitado a 1..5.
  - `update(c, relationId, note: String, secret: Boolean, now)`.
  - `reverse(c, relationId, now)`: cambia origen y destino con sus lados.
  - `delete(c, relationId, now)`: también la saca del `relationOrder` de las dos fichas.
  - `ranked(c, entryId): List<RankedRelation>`, con `data class RankedRelation(val relation: Relation, val other: Entry, val mine: RelationSide, val theirs: RelationSide)`: primero en el orden de `relationOrder` y luego las demás; salta las que apuntan a fichas que no existen.
  - `move(c, entryId, relationId, toIndex: Int, now)`: reordena el ranking de esa ficha (guarda la lista completa ya ordenada).
  - `fun RelationSide.text(): String`: la etiqueta, o el nombre del tipo, o "Sin definir".
- `CampaignOps.deleteEntry` también quita el id de las relaciones borradas del `relationOrder` de las demás.

- [ ] **Step 1: Pruebas que fallan** (`RelationsTest.kt`):

```kotlin
@Test fun createFillsOnlyTheSourceSide()        // source.kind == FRIEND, nivel 1; target.kind == null; target.text() == "Sin definir"
@Test fun twoRelationsWithTheSamePair()         // Familia y Enemigo entre A y B: ranked(A) y ranked(B) tienen las 2
@Test fun eachSideHasItsOwnKindLevelAndLabel()  // setSide de B a ENEMY nivel 4 "Rival": ranked(A).theirs y ranked(B).mine coinciden
@Test fun levelIsClampedFrom1To5()              // 0 → 1, 9 → 5
@Test fun rankingFollowsTheOrderThenCreation()  // 3 relaciones; move(A, r3, 0) → [r3, r1, r2]; el ranking de B no cambia
@Test fun reverseSwapsEndsAndSides()
@Test fun deletingAnEntryCleansRelationsAndRankings() // borrar B: sin relaciones con B y relationOrder de A sin esos ids
@Test fun selfRelationIsRejected()              // create(A, A) → IllegalArgumentException
@Test fun symmetricSuggestionsUseTheSameLabel() // "Hermanos" a los dos lados; "Padre / Hijo" → "Padre" y "Hijo"
```

- [ ] **Step 2: Verlas fallar.** `./gradlew :app:shared:jvmTest --tests 'app.odin.RelationsTest'` → no compila (`RelationKind` no existe).
- [ ] **Step 3: Implementar** y adaptar lo mínimo de pantallas y tablero: el tablero usa el tipo del lado del origen (o el del destino si el origen no está definido) para el color, y `text()` para la etiqueta; la lista y el diálogo viejos siguen funcionando con un selector de tipo para el lado del origen hasta la tarea 3. La campaña de ejemplo se pasa a lados (por ejemplo, Varn y Varek: Aliado "Jefe" / Aliado "Secuaz"; Elara e Ilse: Amigo "Mentora" / Amigo "Alumna").
- [ ] **Step 4: Todo verde.** Pruebas, `assembleDebug` y `:app:desktop:snapshots` sin errores.
- [ ] **Step 5: Commit** (con permiso): `feat(core): two-sided relations with kinds, levels, labels and per-entry ranking`

---

### Task 2: Migración de relaciones a la versión 3 (opencode)

**Archivos:** crear `core/RelationMigration.kt`; `data/FolderCampaignStore.kt` (donde se leen relaciones de una campaña de versión 1 o 2: carpeta, `.ygd`, `.json` de la v0.0.2 y la migración de arranque); pruebas en `jvmTest/.../MigrationTest.kt` y `commonTest/.../RelationMigrationTest.kt`.

**Interfaces (produce):** `object RelationMigration { fun upgrade(old: JsonObject): JsonObject }`. Convierte una relación con `type`, `role`, `reciprocalRole`, `attitude`, `note` y `secret` en el formato de la tarea 1. El guardado llama a `upgrade` sobre cada elemento de `relations` **antes** de decodificar, solo si la versión es menor a 3, y después escribe la campaña con `version = 3`.

Tabla de tipos viejos: `ALLY → ALLY`, `ENEMY → ENEMY` (con actitud de −70 o menos, `NEMESIS`), `FAMILY → FAMILY`, `ROMANCE → ROMANCE`, `FRIEND → FRIEND`, `DEBT → DEBT`, `SECRET → OTHER` con `secret = true`, `OTHER → OTHER`. Los dos lados llevan el mismo tipo y nivel (`1 + |actitud| / 25`, entre 1 y 5); la etiqueta del origen es `role` y la del destino, `reciprocalRole`. Un `type` desconocido pasa a `OTHER` sin fallar.

- [ ] **Pruebas** (primero, y verlas fallar):
  - `upgradeTranslatesEveryOldType`: una relación por cada tipo viejo, con las salidas de la tabla.
  - `attitudeBecomesLevel`: 0 → 1, 50 → 3, −100 → 5 (y ENEMY con −100 → NEMESIS).
  - `rolesBecomeSideLabels`: `role = "Mentor"`, `reciprocalRole = "Alumna"` → etiquetas de los dos lados.
  - `campaignFromV020OpensWithItsRelations`: una carpeta guardada como la v0.2.0 (versión 2, `relaciones.json` con el formato viejo) abre con las relaciones convertidas, `version == 3` y sin avisos; al guardarse, `relaciones.json` ya está en el formato nuevo.
  - `oldYgdAndLegacyJsonAreUpgradedToo`: un `.ygd` de versión 2 y un `.json` de la v0.0.2 importan con sus relaciones.
  - `aBrokenRelationDoesNotLoseTheCampaign`: una relación vieja que no se pueda convertir (sin `sourceId`) se salta con aviso y lo demás abre.
- [ ] **Commit** (con permiso): `feat(data): migrate relations to two-sided format (v3)`

---

### Task 3: Crear relaciones arrastrando y la ventana de relación (Antigravity)

**Archivos:** `ui/Dialogs.kt` (sale `RelationDialog`) → crear `ui/RelationDialog.kt`; crear `ui/kit/RelationSeal.kt`; `ui/EntryPanel.kt` (asa "Unir"); `ui/AppState.kt` (`RelationDraft` y el soltar).

- **Sello** (`YRelationSeal(kind: RelationKind?, level: Int, size: Dp)` en el kit): círculo de línea del color del tipo con el símbolo (Conocido: pulgar arriba; Amigo: estrella; Romance: corazón; Le cae mal: pulgar abajo; Enemigo: llama; Enemigo mortal: calavera; Familia, Aliado, Deuda y Otra a elección del constructor, de línea) y abajo 1 a 5 **rombos** llenos según el nivel. Sin definir: círculo punteado con "?". Al pasar el mouse, el nombre del tipo (`YTooltip`). La calavera se dibuja como `ImageVector` propio (no hay en Material Icons).
- **Arrastrar para crear:** la sección Relaciones de la ficha abierta tiene un asa "Unir" (24 dp mínimo) que se suelta sobre una tarjeta de la lista, con la misma mecánica de la etapa 1. Al soltar se abre la ventana en el paso de tipo.
- **Ventana de relación** (`YDialog`), en pasos claros:
  1. Tipo: botones grandes de color con su sello y su nombre, en dos grupos ("Escalera" y "Otras").
  2. Etiqueta: botones con las sugerencias del tipo y un campo para escribir otra; una sugerencia doble ("Padre / Hijo") llena los dos lados.
  3. Nivel: 5 rombos que se tocan.
  4. Opcionales, plegados: el lado del otro (tipo, nivel y etiqueta; "Sin definir" por defecto), nota, "Solo DM" e "Invertir".
  - Al editar, entra directo con todo lleno. "Borrar" con confirmación.
- Pruebas en `AppStateTest.kt`: `droppingOnACardOpensTheRelationDialog`, `savingADraftCreatesOneUndoStep`.

### Task 4: Relaciones en la ficha con ranking (Antigravity)

**Archivos:** crear `ui/RelationsSection.kt` (sale de `EntryPanel.kt`).

- Lista de `RelationOps.ranked(c, e.id)`: a la izquierda el lugar en **números romanos** (I, II, III…), luego el sello de **mi lado** con sus rombos, el nombre del otro (abre su ficha) y `mine.text()`; abajo, en chico, cómo me ve el otro ("Varn: Enemigo ◆◆◆◆" o "Sin definir · Definir").
- Reordenar **arrastrando** cada renglón por su asa (`RelationOps.move`). Para quien no arrastre: botones subir/bajar.
- Clic en el renglón abre la ventana de la tarea 3 en modo editar.
- Se quita todo rastro de la barra de actitud.
- Prueba: `movingARelationUpdatesOnlyThatEntrysRanking`.

### Task 5: Cierre (Claude)

Capturas nuevas (ventana en cada paso, ficha con ranking, sellos en negro/blanco y Muy grande), revisión final con un revisor nuevo, `notas/v0.3.0.md`, versión 0.3.0, prueba de aceptación de Matsuki ("arma las relaciones de 10 personajes sin ayuda") y publicar solo con su sí.
