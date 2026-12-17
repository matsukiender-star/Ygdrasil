# Etapa 1 (Personajes e inventario, v0.2.0): plan de implementación

> **Para agentes:** SUB-SKILL REQUERIDA: usar superpowers:subagent-driven-development (recomendado) o superpowers:executing-plans para hacer este plan tarea por tarea. Los pasos usan casillas (`- [ ]`).

**Meta:** el DM captura a sus jugadores (PJ) en su propia pestaña, con hoja e inventario, y pasa objetos de una ficha a otra arrastrando.

**Arquitectura:** el PJ es una ficha más (`Entry`) con la categoría nueva `PLAYER`, así entra solo a relaciones, búsqueda y tablero. El inventario es un campo nuevo de `Entry` que usan PJ, NPC y criaturas. Toda la lógica vive en funciones puras (`core/Inventory.kt`) que la interfaz llama con `state.update`, así deshacer y guardar salen gratis. El arrastre es propio: la fila se arrastra de un asa y se suelta sobre una tarjeta de la lista.

**Tecnología:** Kotlin 2.4.20, Compose Multiplatform 1.12.1 (`foundation`), kotlinx.serialization. Sin dependencias nuevas.

**Diseño:** `docs/superpowers/specs/2026-11-26-ygdrasil-produccion-design.md`, sección 6.5 y la fila "1. Personajes e inventario" de la sección 7. Reglas del repo: `AGENTS.md`.

## Restricciones globales

- Ningún archivo de más de 700-800 líneas (`find app -name '*.kt' | xargs wc -l | sort -n | tail -5`).
- Solo componentes del kit (`ui/kit/`); nada de Material 3 ni `Color(0x…)` suelto en pantallas (los colores de categoría salen de `Category.color`, como ya se hace). Contraste mínimo 4.5:1.
- Todo se ve bien en negro y blanco y en los 3 tamaños (Normal ×1.0, Grande ×1.25, Muy grande ×1.5).
- Textos de interfaz en español de México, sin emojis.
- Todo cambio de la campaña pasa por `state.update(...)` (un solo `update` por acción del usuario, para que Ctrl+Z la deshaga entera).
- Java: `export JAVA_HOME=$(ls -d ~/.gradle/jdks/azul_systems__inc_-21-amd64-linux.2)`; Android: `export ANDROID_HOME=~/Android/Sdk`. Toda tarea que toque `app/shared` termina con `./gradlew :app:shared:jvmTest` y `./gradlew :app:android:assembleDebug`. Nunca `./gradlew --stop`.
- Commits solo si Matsuki lo pide; cada agente en su worktree y su rama (ver `AGENTS.md`).

## Decisiones de esta etapa (de Claude, para revisar)

1. **Formato sin cambio de versión.** Todo lo nuevo son campos con valor por defecto y una categoría nueva: una campaña de la v0.1.0 abre sin migrar (`version` sigue en 2; la 3 es la de relaciones, etapa 2). Al revés no: la v0.1.0 no lee una ficha de PJ (la marca como ilegible, sin borrarla). No se da soporte para volver atrás.
2. **Datos del PJ.** `PlayerProfile` solo guarda lo que no existe ya: nombre del jugador y raza. PG, CA, atributos y nivel van en la `StatBlock` de siempre (el nivel como texto, "Explorador 2, Druida 5", igual que Nivel 20). Las notas del DM son el campo `body` de siempre.
3. **Inventario.** Renglones con nombre, cantidad y nota, más las 5 monedas de 5e. Un renglón puede enlazarse a una ficha de Objeto; entonces muestra el nombre de esa ficha. Sin peso, sin "equipado" ni contenedores: no lo pide el diseño.
4. **Arrastrar.** Se arrastra el renglón por su asa y se suelta sobre una **tarjeta de la lista** (pestañas Personajes, NPC y Fichas). Soltar sobre el tablero llega en la etapa 3. Para quien no pueda arrastrar con precisión (Odin) y en Android, cada renglón tiene además el botón **"Dar a…"**. Si el renglón tiene más de 1, sale una ventana para elegir cuántos; con 1 pasa directo.
5. **Nivel 20 en esta etapa:** la importación que ya existe llena también jugador, raza e inventario del PJ, **solo si el inventario está vacío**. Volver a importar con comparación de cambios es la etapa 6.
6. **Monedas** no se arrastran ni se dan: se editan a mano. Se agrega cuando haga falta.

## Reparto propuesto

- **Tarea 1** (modelo y lógica): la necesita todo lo demás. Propuesta: la hace Claude ya, en `etapa-1-claude`, para que Antigravity empiece hoy.
- **Tarea 2** (Nivel 20): opencode, rama `etapa-1-nivel20-opencode`, en paralelo, sale de la rama de la tarea 1 cuando esté lista. Solo toca `core/Nivel20Import.kt` y su prueba.
- **Tareas 3-5** (pantallas): Antigravity, rama `etapa-1-agy`, en serie, sale de la rama de la tarea 1.
- **Tarea 6** (cierre): Claude, después de revisar y juntar 2-5.

## Enfoque de revisión

Casos que más le pueden fallar al DM y que ninguna pantalla prueba sola; cada uno tiene su prueba en la tarea indicada:

1. **Dar más de lo que hay, 0 o negativo** → se limita a lo que hay (mínimo 1); nunca quedan cantidades negativas ni se duplican objetos (tarea 1).
2. **Soltar sobre la misma ficha o sobre una ficha sin inventario** (un Lugar) → no cambia nada y sale un aviso; el objeto no se pierde (tarea 1, `require`, y tarea 5, aviso).
3. **Borrar la ficha de Objeto enlazada** → los renglones se quedan con su nombre, sin enlace (tarea 1).
4. **Cambiar un PJ a NPC y de vuelta a PJ** → no se pierden hoja, inventario ni datos del jugador (tarea 1).
5. **Ctrl+Z después de dar un objeto** → vuelve a las dos fichas a como estaban, en un solo paso (tarea 5).

---

### Task 1: Modelo de PJ e inventario y su lógica

**Archivos:**
- Modificar: `app/shared/src/commonMain/kotlin/app/odin/core/Model.kt`
- Crear: `app/shared/src/commonMain/kotlin/app/odin/core/Inventory.kt`
- Modificar: `app/shared/src/commonMain/kotlin/app/odin/core/CampaignOps.kt` (`deleteEntry`)
- Probar: `app/shared/src/commonTest/kotlin/app/odin/InventoryTest.kt` (nuevo), `app/shared/src/jvmTest/kotlin/app/odin/MigrationTest.kt`

**Interfaces:**
- Produce (en `Model.kt`):
  - `Category.PLAYER("PJ", "Personajes", 0xFF2FA4A8, false)`, **primero** en el enum (sale primero en el abanico de crear).
  - `val Category.hasInventory: Boolean` → true para `PLAYER`, `CHARACTER`, `CREATURE`. La hoja (`StatBlock`) se muestra para las mismas tres.
  - `@Serializable data class PlayerProfile(val playerName: String = "", val race: String = "")`
  - `@Serializable data class Coins(val copper: Int = 0, val silver: Int = 0, val electrum: Int = 0, val gold: Int = 0, val platinum: Int = 0)`
  - `@Serializable data class InventoryItem(val id: String, val name: String, val quantity: Int = 1, val note: String = "", val itemEntryId: String? = null)`
  - `@Serializable data class Inventory(val items: List<InventoryItem> = emptyList(), val coins: Coins = Coins())`
  - En `Entry`: `val player: PlayerProfile? = null` y `val inventory: Inventory = Inventory()`.
  - `fun Entry.withCategory(cat: Category): Entry`: cambia la categoría y asegura lo que esa categoría necesita, **sin borrar nada**: `npc ?: NpcProfile()` para `CHARACTER`/`CREATURE`; `player ?: PlayerProfile()` y `stats ?: StatBlock()` para `PLAYER`.
- Produce (en `Inventory.kt`, `object InventoryOps`, todas puras y con `updatedAt = now` en la campaña y la ficha que cambian):
  - `addItem(c: Campaign, entryId: String, item: InventoryItem, now: Long): Campaign`
  - `updateItem(c: Campaign, entryId: String, item: InventoryItem, now: Long): Campaign` (cantidad limitada a `0..9999`)
  - `removeItem(c: Campaign, entryId: String, itemId: String, now: Long): Campaign`
  - `setCoins(c: Campaign, entryId: String, coins: Coins, now: Long): Campaign` (cada moneda limitada a `0..9_999_999`)
  - `give(c: Campaign, fromId: String, itemId: String, toId: String, quantity: Int, now: Long): Campaign`
  - `holdersOf(c: Campaign, itemEntryId: String): List<Pair<Entry, InventoryItem>>`
  - `createItemEntry(c: Campaign, ownerId: String, itemId: String, now: Long): Pair<Campaign, String>`: crea una ficha de Objeto con el nombre del renglón, enlaza el renglón y devuelve el id nuevo.
  - `fun InventoryItem.label(c: Campaign): String`: el nombre de la ficha enlazada si existe; si no, `name`.

Reglas de `give` (lo que no deciden la firma ni las pruebas):
- `require` con mensaje en español si `fromId == toId` ("No se puede dar a la misma ficha"), si falta alguna ficha o el renglón, o si el destino no tiene inventario ("Un Lugar no lleva inventario", con `singular` de la categoría). `state.update` ya convierte esos `IllegalArgumentException` en aviso.
- `quantity` se limita a `1..renglón.quantity`. Si se da todo, el renglón sale del origen; si no, baja su cantidad.
- En el destino se junta con un renglón igual: mismo `itemEntryId` si el que llega está enlazado; si no, mismo nombre sin enlace (sin distinguir mayúsculas ni espacios de los lados). Al juntar se queda la nota del destino. Si no hay igual, se agrega un renglón con id nuevo (`newId("inv")`), la misma nota y el mismo enlace.

- [ ] **Step 1: Escribir las pruebas que fallan** en `InventoryTest.kt`

```kotlin
// Campaña de prueba: Lyra (PJ) con "Poción" ×3 y "La reliquia" enlazada a la ficha de Objeto "rel";
// Varn (NPC) con "poción " ×1 (nombre con otra forma); Puerto (Lugar); "rel" (Objeto).
@Test fun givePartOfAStackMergesByName() {
    val c = InventoryOps.give(base, "lyra", "pocion", "varn", 2, 10)
    assertEquals(1, c.inv("lyra").single { it.id == "pocion" }.quantity)
    assertEquals(3, c.inv("varn").single().quantity)      // 1 + 2, en el renglón que ya tenía
    assertEquals(1, c.inv("varn").size)
}
@Test fun giveMoreThanThereIsGivesEverythingAndRemovesTheRow() {
    val c = InventoryOps.give(base, "lyra", "pocion", "varn", 99, 10)
    assertTrue(c.inv("lyra").none { it.id == "pocion" })
    assertEquals(4, c.inv("varn").single().quantity)
}
@Test fun giveZeroOrNegativeGivesOne() {
    val c = InventoryOps.give(base, "lyra", "pocion", "varn", 0, 10)
    assertEquals(2, c.inv("lyra").single { it.id == "pocion" }.quantity)
    assertEquals(2, c.inv("varn").single().quantity)
}
@Test fun linkedItemKeepsItsLinkWhenGiven() {
    val c = InventoryOps.give(base, "lyra", "reliquia", "varn", 1, 10)
    assertEquals("rel", c.inv("varn").single { it.itemEntryId != null }.itemEntryId)
    assertEquals(listOf("varn"), InventoryOps.holdersOf(c, "rel").map { it.first.id })
}
@Test fun cannotGiveToSelfOrToAPlace() {
    assertFailsWith<IllegalArgumentException> { InventoryOps.give(base, "lyra", "pocion", "lyra", 1, 10) }
    assertFailsWith<IllegalArgumentException> { InventoryOps.give(base, "lyra", "pocion", "puerto", 1, 10) }
}
@Test fun deletingTheItemEntryKeepsTheRowsByName() {
    val c = CampaignOps.deleteEntry(base, "rel", 10)
    val row = c.inv("lyra").single { it.id == "reliquia" }
    assertNull(row.itemEntryId)
    assertEquals("La reliquia", row.label(c))
}
@Test fun createItemEntryLinksTheRow() {
    val (c, id) = InventoryOps.createItemEntry(base, "lyra", "pocion", 10)
    assertEquals(Category.ITEM, c.entries.single { it.id == id }.category)
    assertEquals(id, c.inv("lyra").single { it.id == "pocion" }.itemEntryId)
}
@Test fun coinsAndQuantitiesNeverGoNegative() {
    val c = InventoryOps.setCoins(base, "lyra", Coins(gold = -5, silver = 3), 10)
    assertEquals(Coins(gold = 0, silver = 3), c.entries.single { it.id == "lyra" }.inventory.coins)
}
@Test fun playerToNpcAndBackKeepsEverything() {
    val pj = base.entries.single { it.id == "lyra" }
    val back = pj.withCategory(Category.CHARACTER).withCategory(Category.PLAYER)
    assertEquals(pj.player, back.player); assertEquals(pj.stats, back.stats); assertEquals(pj.inventory, back.inventory)
    assertNotNull(back.npc)   // ganó el perfil de NPC al pasar por NPC y lo conserva
}
// Ayuda local: fun Campaign.inv(id: String) = entries.single { it.id == id }.inventory.items
```

- [ ] **Step 2: Correr las pruebas y ver que fallan**

Run: `./gradlew :app:shared:jvmTest --tests 'app.odin.InventoryTest' --console=plain -q`
Expected: FALLA de compilación (`Unresolved reference: InventoryOps`).

- [ ] **Step 3: Implementar** los tipos en `Model.kt`, `InventoryOps` en `Inventory.kt` y, en `CampaignOps.deleteEntry`, quitar `itemEntryId == id` de los renglones de todas las fichas (dejando el nombre).

- [ ] **Step 4: Prueba de migración** en `MigrationTest.kt`: `campaignFromV010OpensWithEmptyInventories`. Escribe a mano una carpeta como la guarda la v0.1.0 (`campana.json` con `"version": 2` y una ficha en `fichas/` **sin** `player` ni `inventory`), la abre con `FolderCampaignStore` y comprueba `inventory == Inventory()`, `player == null` y que `lastWarnings` está vacío.

- [ ] **Step 5: Correr todo**

Run: `./gradlew :app:shared:jvmTest --console=plain -q && ./gradlew :app:android:assembleDebug --console=plain -q`
Expected: sin errores (las 70 pruebas de antes más las nuevas).

- [ ] **Step 6: Commit** (si Matsuki lo autoriza): `feat(core): player profile, inventory and item give/merge logic`

---

### Task 2: Nivel 20 llena el PJ y su inventario

**Archivos:**
- Modificar: `app/shared/src/commonMain/kotlin/app/odin/core/Nivel20Import.kt`
- Probar: `app/shared/src/commonTest/kotlin/app/odin/Nivel20Test.kt` (nuevo)

**Interfaces:**
- Consume: `PlayerProfile`, `InventoryItem`, `Coins`, `Inventory`, `Category.PLAYER` (tarea 1).
- Produce: `Nivel20Import.Result` gana `val player: String` (de `info.player`), `val items: List<String>` y `val gold: Int?`. `Entry.withNivel20(r, url, now)` mantiene su firma.

De dónde sale cada cosa (formato visto en una ficha real; la muestra **no** se sube al repo):
- `items`: objeto de grupos (`"armas": [...]`, etc.), cada elemento con `"name"`. Se toman todos los nombres.
- `equipment`: texto libre. Cada línea que empieza con `*` o `-` es un objeto (sin la viñeta, recortado). Una línea `oro: 610` o `po: 610` (sin distinguir mayúsculas) es el oro.
- Nombres repetidos (sin distinguir mayúsculas) se juntan en un renglón con la cantidad sumada.

Reglas de `withNivel20`:
- Si la ficha es `PLAYER`: `player.race` y `player.playerName` se llenan si están vacíos; la raza **no** va a `npc.fields`. Si `inventory.items` está vacío, se llena con los objetos (`newId("inv")`, cantidad 1 o la sumada); si `coins.gold == 0` y hay oro, se pone. Si el inventario ya tenía algo, no se toca.
- Otras categorías: como hoy.
- La pantalla (`importNivel20From` en `StatBlockSection.kt`) agrega al aviso " El inventario ya tenía cosas y no se cambió." cuando aplique. Es la única línea de interfaz de esta tarea.

- [ ] **Step 1: Pruebas que fallan** en `Nivel20Test.kt`, con un JSON mínimo escrito en la prueba (`info` con `name`, `race_name`, `player`, `hit_points`; `items` con un grupo de 2 armas; `equipment` = `"oro: 610\r\n\r\n---\r\n\r\n* Mochila\r\n* mochila\r\n- Cuerda de seda\r\n"`):

```kotlin
@Test fun readsPlayerItemsAndGold() {
    val r = Nivel20Import.parse(sample)
    assertEquals("MatsukaDM", r.player)
    assertEquals(610, r.gold)
    // items del JSON de prueba: "Arco básico" y "Espada familiar"; luego las líneas de equipment, tal cual
    assertEquals(listOf("Arco básico", "Espada familiar", "Mochila", "mochila", "Cuerda de seda"), r.items)
}
@Test fun fillsAnEmptyPlayerInventory() {
    val pj = Entry("pj", Category.PLAYER, "").withCategory(Category.PLAYER)
    val e = pj.withNivel20(Nivel20Import.parse(sample), "", 10)
    assertEquals("MatsukaDM", e.player!!.playerName)
    assertEquals("Elfo", e.player!!.race)
    assertEquals(2, e.inventory.items.single { it.name == "Mochila" }.quantity)
    assertEquals(610, e.inventory.coins.gold)
    assertNull(e.npc?.fields?.get(NpcField.RACE.key))
}
@Test fun neverOverwritesAnInventoryThatHasItems() {
    val pj = Entry("pj", Category.PLAYER, "", inventory = Inventory(listOf(InventoryItem("i", "Poción", 3))))
        .withCategory(Category.PLAYER)
    val e = pj.withNivel20(Nivel20Import.parse(sample), "", 10)
    assertEquals(listOf("Poción"), e.inventory.items.map { it.name })
}
@Test fun npcImportStillWritesRaceToNpcFields() { /* ficha CHARACTER: race en npc.fields, inventario intacto */ }
```

- [ ] **Step 2: Ver que fallan** — Run: `./gradlew :app:shared:jvmTest --tests 'app.odin.Nivel20Test' --console=plain -q` → FALLA (`Unresolved reference: player`).
- [ ] **Step 3: Implementar** según las reglas de arriba.
- [ ] **Step 4: Correr todo** — `./gradlew :app:shared:jvmTest --console=plain -q && ./gradlew :app:android:assembleDebug --console=plain -q` → sin errores.
- [ ] **Step 5: Commit** (si Matsuki lo autoriza): `feat(nivel20): fill player name, race and empty inventory on import`

---

### Task 3: Pestaña Personajes y ficha de PJ

**Archivos:**
- Modificar: `ui/AppState.kt` (`Tab`, `newEntry`), `ui/CampaignScreen.kt` (íconos, pestaña), `ui/EntryListScreen.kt`, `ui/EntryPanel.kt`, `ui/BoardScreen.kt` (ícono del copo), `ui/ShelfScreen.kt` (conteo)
- Crear: `ui/PlayerSection.kt`
- Probar: `app/shared/src/jvmTest/kotlin/app/odin/AppStateTest.kt`

(Rutas de `ui/` bajo `app/shared/src/commonMain/kotlin/app/odin/`.)

**Interfaces:**
- Consume: `Category.PLAYER`, `PlayerProfile`, `Entry.withCategory`, `Category.hasInventory` (tarea 1).
- Produce: `Tab.PLAYERS("Personajes")`, segunda pestaña (después de Tablero); `@Composable fun PlayerSection(e: Entry, save: (Entry) -> Unit)`.

- [ ] **Step 1: Prueba que falla** en `AppStateTest.kt`:

```kotlin
@Test fun newPlayerHasProfileAndSheet() {
    val e = state.newEntry(Category.PLAYER)
    assertNotNull(e.player); assertNotNull(e.stats); assertNull(e.npc)
    assertEquals("PJ sin nombre", e.name)
}
```

- [ ] **Step 2: Ver que falla** — `./gradlew :app:shared:jvmTest --tests 'app.odin.AppStateTest' --console=plain -q` → FALLA (`player` es null).
- [ ] **Step 3: Implementar:**
  - `newEntry` arma la ficha con `Entry(...).withCategory(category)` (la regla vive en un solo lugar); el picker de Categoría de `EntryPanel` también usa `withCategory`.
  - Íconos: `Category.PLAYER to Icons.Outlined.Face` en `categoryIcons` **ya lo agregó la tarea 1** (sin él truenan el abanico y el copo); `Tab.PLAYERS to Icons.Outlined.Groups` en `tabIcons`.
  - `Tab.PLAYERS -> EntryListScreen(state, c, listOf(Category.PLAYER))`. En el selector de la pestaña Fichas se excluye también `PLAYER`.
  - Tarjeta de PJ en `EntryCard`: subtítulo `"Jugador: <playerName> · <race> · <stats.level>"` (lo vacío se omite) y una línea `"PG <hitPoints> · CA <armorClass>"`.
  - `PlayerSection` (título "Jugador"): campos "Nombre del jugador" y "Raza". En `EntryPanel` va antes de la hoja para `PLAYER`; la hoja (`StatBlockSection`) se muestra cuando `e.category.hasInventory`.
  - Repisa: `InfoRow("Personajes", …)` antes de "NPC".
- [ ] **Step 4: Correr todo** — pruebas + `./gradlew :app:android:assembleDebug` → sin errores. Abrir con `./gradlew :app:desktop:run`: crear un PJ desde la pestaña y desde el abanico, cambiarlo a NPC y de vuelta.
- [ ] **Step 5: Commit** (si Matsuki lo autoriza): `feat(ui): Personajes tab and player sheet`

---

### Task 4: Sección de inventario en la ficha

**Archivos:**
- Crear: `ui/InventorySection.kt`
- Modificar: `ui/EntryPanel.kt` (llamarla; "Lo tienen" en fichas de Objeto), `ui/StatBlockSection.kt` (`NumberBox` pasa de `private` a `internal` para reutilizarla)

**Interfaces:**
- Consume: `InventoryOps.addItem/updateItem/removeItem/setCoins/createItemEntry/holdersOf`, `InventoryItem.label` (tarea 1).
- Produce: `@Composable fun InventorySection(state: AppState, c: Campaign, e: Entry)` y `@Composable fun HoldersSection(state: AppState, c: Campaign, item: Entry)`. La tarea 5 agrega el asa y "Dar a…" a cada renglón: deja un parámetro `rowActions: @Composable (InventoryItem) -> Unit = {}` en `InventorySection`.

Lo que se ve (título "Inventario", va después de la hoja en las fichas con `hasInventory`):
- **Monedas:** una fila de 5 `NumberBox` con etiqueta completa: "Cobre", "Plata", "Electro", "Oro", "Platino".
- **Renglón:** `[rowActions] [Nombre] [Cant.] [Nota] [enlace] [quitar]`. Si está enlazado, en lugar del campo de nombre sale un `Seal` con `label(c)` y el color de Objeto, que abre esa ficha. El botón de enlace abre un `YMenu` con "Crear ficha de objeto" (`createItemEntry` y abre la ficha nueva), "Enlazar a…" (un `YPicker` con las fichas de Objeto, con buscador) y "Quitar enlace".
- Escribir en un campo usa `state.update("inv:${e.id}:${item.id}") { … }` para que cada campo cuente como un solo cambio al deshacer.
- Botón "Objeto" (+) al final para agregar un renglón vacío (`newId("inv")`, cantidad 1) y poner el foco en su nombre.
- Sin renglones: "Sin objetos todavía." en `muted`.
- En Muy grande la fila no se corta: usar `FlowRow` o dejar que la nota baje a otra línea.
- **"Lo tienen"** en las fichas de Objeto: lista de `holdersOf` como `Seal` "<ficha> ×<cantidad>" que abre la ficha; sin dueños, "Nadie lo tiene."

- [ ] **Step 1: Prueba que falla** en `AppStateTest.kt`: `typingInAnItemIsOneUndoStep`: agregar un renglón, cambiar su nombre 3 veces seguidas con `state.update("inv:…")`, `undoLast()` una vez → el renglón queda con el nombre vacío del inicio (no a medias).
- [ ] **Step 2: Ver que falla.**
- [ ] **Step 3: Implementar** `InventorySection` y `HoldersSection`.
- [ ] **Step 4: Correr todo** — pruebas, Android, y revisar a mano en negro, blanco y Muy grande.
- [ ] **Step 5: Commit** (si Matsuki lo autoriza): `feat(ui): inventory section with coins, links and holders`

---

### Task 5: Arrastrar objetos entre fichas y "Dar a…"

**Archivos:**
- Crear: `ui/ItemDrag.kt` (estado del arrastre, `Modifier.itemDropTarget`, fantasma) y `ui/GiveDialog.kt`
- Modificar: `ui/AppState.kt`, `ui/InventorySection.kt` (`rowActions`), `ui/EntryListScreen.kt` (tarjetas como destino), `ui/CampaignScreen.kt` (pintar fantasma y ventana)

**Interfaces:**
- Consume: `InventoryOps.give` (tarea 1), `InventorySection(rowActions)` (tarea 4).
- Produce en `AppState`:
  - `data class GiveDraft(val fromId: String, val itemId: String, val toId: String?)` y `var giveDraft by mutableStateOf<GiveDraft?>(null)`; Esc la cierra (agregarla a `closeTop`, después de `relationDraft`).
  - `fun dropItem(fromId: String, itemId: String, toId: String)`: si el renglón tiene cantidad 1, llama a `give` de una vez y avisa "<objeto> pasó a <ficha>"; si tiene más, abre `giveDraft` con `toId` lleno. Si el destino no tiene inventario o es la misma ficha, solo avisa (el `require` de la tarea 1 da el texto).
  - `fun giveItem(fromId: String, itemId: String, toId: String, quantity: Int)`: un solo `update { InventoryOps.give(...) }` y el aviso.

Cómo funciona el arrastre (sin dependencias):
- Cada renglón tiene un asa (`Icons.Outlined.DragIndicator`, 24 dp mínimo) con `pointerInput { detectDragGestures(...) }`. Al empezar guarda en `ItemDrag` el origen, el renglón y la posición del puntero en coordenadas de la ventana (`boundsInWindow` del asa + desplazamiento).
- `Modifier.itemDropTarget(state, entryId)` registra el rectángulo de cada tarjeta (`onGloballyPositioned { boundsInWindow() }`) en un `mutableStateMapOf<String, Rect>` y la resalta con borde de acento cuando el puntero está encima; se quita del mapa al salir de la composición (`DisposableEffect`).
- Al soltar: la tarjeta que contiene el punto recibe `dropItem`; fuera de cualquier tarjeta no pasa nada.
- El fantasma es un `Seal` con el nombre del objeto que sigue al puntero, pintado en `CampaignScreen` encima de todo.
- Botón **"Dar a…"** en cada renglón: abre `giveDraft` con `toId = null`; la ventana pide destino con un `YPicker` (solo fichas con `hasInventory`, sin la de origen, con buscador).

`GiveDialog` (con `YDialog`): título "Dar <objeto>"; destino (si falta); cantidad con `-`/`+` y número, de 1 al total, empezando en el total; botones "Dar" y "Cancelar".

- [ ] **Step 1: Pruebas que fallan** en `AppStateTest.kt`:

```kotlin
@Test fun droppingASingleItemGivesItAtOnce()      // cantidad 1: pasa directo, giveDraft sigue null
@Test fun droppingAStackAsksHowMany()             // cantidad 3: giveDraft == GiveDraft(from, item, to), nada se movió
@Test fun droppingOnAPlaceOnlyWarns()             // destino Lugar: campaña igual, toast con "no lleva inventario"
@Test fun undoAfterGivingRestoresBothEntries() {  // giveItem(…, 2) y un undoLast(): las dos fichas como antes
}
@Test fun escapeClosesTheGiveDialog()             // giveDraft lleno, onKey(Key.Escape) → null
```

- [ ] **Step 2: Ver que fallan.**
- [ ] **Step 3: Implementar.**
- [ ] **Step 4: Correr todo** y probar a mano en escritorio: arrastrar "Poción ×3" de un PJ a otro en la pestaña Personajes (con el panel abierto), elegir 1, Ctrl+Z. En Android basta con "Dar a…" (compilar `assembleDebug`).
- [ ] **Step 5: Commit** (si Matsuki lo autoriza): `feat(ui): drag items onto entry cards and give dialog`

---

### Task 6: Cierre de la etapa (Claude)

**Archivos:**
- Modificar: `core/SampleCampaign.kt`, `app/desktop/src/main/kotlin/app/odin/desktop/Snapshots.kt`, la versión de la app (donde está `0.1.0` en los `build.gradle.kts`)
- Crear: `notas/v0.2.0.md`

- [ ] **Step 1:** La campaña de ejemplo trae 2 PJ con nombres inventados (nada de la ficha real de Nivel 20) con jugador, hoja e inventario (uno con "Poción de curación ×3" y monedas, otro con un renglón enlazado a "La reliquia"), para que las capturas y Odin vean la función al abrirla.
- [ ] **Step 2:** Escenas nuevas en `Snapshots.kt`: pestaña Personajes; ficha de PJ abierta con inventario; ventana "Dar"; ficha de Objeto con "Lo tienen". Run: `./gradlew :app:desktop:snapshots` → revisar todas en negro/blanco y normal/Muy grande.
- [ ] **Step 3:** Revisión final de toda la rama con un revisor nuevo (lista de `AGENTS.md`, más el Enfoque de revisión de este plan); arreglar lo crítico e importante con su prueba.
- [ ] **Step 4:** Versión `0.2.0` y `notas/v0.2.0.md` en español, sin emojis ni `@` sueltos.
- [ ] **Step 5:** Prueba de aceptación con Matsuki: capturar 6 PJ con su inventario (la meta de la etapa) y pasar objetos entre ellos.
- [ ] **Step 6:** Merge a `main`, tag y pre-release solo con su sí.

---

## Agregado tras la prueba de Matsuki (26-11)

Matsuki probó las tareas 1-5 y pidió cuatro cambios. Decidió: **monedas por campaña** y **ficha de Objeto con detalle en esta misma versión (v0.2.0)**. La tarea 6 (cierre) queda al final, después de estas.

Reemplaza la decisión 3 (monedas fijas de 5e) y la 6 sigue igual (las monedas no se dan ni se arrastran).

### Task 7: Monedas por campaña y perfil de Objeto (Claude)

**Archivos:** `core/Model.kt`, `core/Inventory.kt`, `core/CampaignOps.kt`, `core/Nivel20Import.kt` (solo el oro), `core/SampleCampaign.kt`; pruebas en `InventoryTest.kt` y `Nivel20Test.kt`.

**Interfaces (produce):**
- `Campaign.currencies: List<String> = listOf("Oro", "Plata", "Cobre")`.
- `Inventory.money: Map<String, Int> = emptyMap()` (llave = nombre de la moneda) **reemplaza** a `coins: Coins`; `Coins` desaparece. Sin migración: la v0.2.0 no se ha publicado.
- `InventoryOps.setMoney(c, entryId, currency: String, amount: Int, now): Campaign` (limitado a `0..9_999_999`).
- `object CurrencyOps` en `Inventory.kt`: `add(c, name, now)`, `rename(c, old, new, now)` (renombra la llave en todas las fichas), `remove(c, name, now)` (falla con "Todavía hay quien tiene <moneda>" si alguna ficha tiene más de 0). Nombres sin espacios a los lados, no vacíos y sin repetir (sin distinguir mayúsculas).
- `fun Inventory.moneyRows(c: Campaign): List<Pair<String, Int>>`: las monedas de la campaña en su orden y, después, las que la ficha tenga con más de 0 aunque ya no estén en la campaña (así nada se esconde).
- Nivel 20 pone su oro en `money["Oro"]`, solo si estaba en 0. Su lector de oro acepta también "oro: 610 po".
- `ItemProfile(type: ItemType = ItemType.OTHER, rarity: Rarity = Rarity.COMMON, attunement: Boolean = false, properties: String = "", attackBonus: String = "", damage: String = "")` en `Entry.item: ItemProfile? = null`. `withCategory(ITEM)` asegura `item ?: ItemProfile()`; `createItemEntry` también.
- `ItemType`: Arma, Armadura, Poción, Pergamino, Anillo, Varita, Bastón, Objeto maravilloso, Herramienta, Equipo, Tesoro, Otro. `Rarity`: Común, Poco común, Raro, Muy raro, Legendario, Artefacto (términos del SRD 5.1). Cada uno con `label`.

Pruebas: renombrar mueve el dinero de todas las fichas; quitar una moneda con dinero falla y sin dinero funciona; nombre repetido ("oro" contra "Oro") falla; `moneyRows` enseña una moneda quitada que todavía tiene dinero; Nivel 20 llena `money["Oro"] = 610`; una ficha de Objeto nueva trae `ItemProfile()`.

### Task 8: Pegar una lista de objetos (opencode)

**Archivos:** crear `core/ItemListParser.kt` y `commonTest/.../ItemListParserTest.kt`; en `core/Inventory.kt` agregar `InventoryOps.addFromText`; en `core/Nivel20Import.kt` usar el lector para el texto de `equipment`.

**Interfaces (produce):**
- `object ItemListParser { fun parse(text: String): List<Pair<String, Int>> }` (nombre, cantidad).
- `InventoryOps.addFromText(c, entryId, text, now): Campaign`: suma cada objeto al renglón sin enlace del mismo nombre (sin distinguir mayúsculas) o crea uno nuevo.

Reglas del lector: parte por saltos de línea, comas y punto y coma, **pero no** dentro de paréntesis; quita viñetas (`*`, `-`, `•`) y espacios; entiende la cantidad como "3 pociones", "3x Poción", "Poción x3", "Poción ×3" y "Poción (3)"; un número que no va al principio ni con x se queda en el nombre ("raciones para 5 días"); junta repetidos sumando; ignora pedazos sin letras (`---`) y las líneas de oro ("oro: 610", "po: 610"), que lee Nivel 20 por su cuenta.

```kotlin
@Test fun parsesCommasLinesAndQuantities() = assertEquals(
    listOf("Mochila" to 1, "cuerda" to 1, "pociones" to 3, "Daga" to 2, "Flecha" to 20),
    ItemListParser.parse("Mochila, cuerda, 3 pociones\n* Daga x2\nFlecha (20)"))
@Test fun keepsCommasInsideParentheses() = assertEquals(listOf("Nota (ubicación, otra librería)" to 1), ItemListParser.parse("Nota (ubicación, otra librería)"))
@Test fun numberInsideTheNameStays() = assertEquals(listOf("raciones para 5 días" to 1), ItemListParser.parse("raciones para 5 días"))
@Test fun mergesRepeatsAndSkipsJunk() = assertEquals(listOf("Poción" to 3), ItemListParser.parse("Poción ×2\n---\npoción\noro: 610"))
@Test fun addFromTextMergesIntoExistingRows() // Poción ×3 existente + "poción, Cuerda" → Poción ×4 y Cuerda ×1
```
La prueba de Nivel 20 de la tarea 2 sigue pasando; agregar una con `equipment` sin viñetas ("Mochila, cuerda").

### Task 9: Botones desactivados legibles (Claude)

`ui/kit/Buttons.kt`: un botón desactivado ya no usa transparencia. Va con texto e ícono en `muted` y borde `line`, que ya cumplen 4.5:1 en `bg` y `surface` (`KitTest.palettesAreReadable`). Prueba: `disabledButtonColorsAreReadable` sobre una función pura `buttonColors(p, kind, enabled)`.

### Task 10: Pantallas de monedas, lista pegada y objeto (Antigravity)

**Archivos:** `ui/InventorySection.kt`, `ui/EntryPanel.kt`; crear `ui/ItemSection.kt`, `ui/CurrencyDialog.kt` y `ui/PasteListDialog.kt`.

- **Monedas:** casillas de `inventory.moneyRows(c)` con `setMoney`, y un botón "Monedas…" que abre `CurrencyDialog`: lista de las monedas de la campaña con renombrar, quitar (el aviso de `CurrencyOps` si tiene dinero) y "+ Moneda". Un cambio de nombre se guarda al salir del campo o con Enter, no letra por letra.
- **Pegar lista:** botón junto a "+ Objeto" que abre `PasteListDialog`: cuadro de texto de varias líneas, una vista previa ("Se agregan 5 objetos: …") con `ItemListParser.parse` y botón "Agregar" que llama a `addFromText`.
- **Ficha de Objeto** (`ItemSection`, después del encabezado y antes de "Lo tienen"): Tipo y Rareza (`YPicker`), "Requiere sintonización" (`YCheckbox`), "Propiedades y efectos" (texto de varias líneas), y "Ataque" y "Daño" (texto, por ejemplo "+5" y "1d8+3 cortante"). En el renglón enlazado del inventario, el sello enseña también la rareza si no es Común.
- "Lo tienen" no enseña renglones con cantidad 0.
- Pruebas en `AppStateTest.kt`: `renamingACurrencyKeepsEveryonesMoney` y `pastedListAddsRowsInOneUndoStep`.

**Orden y ramas:** Claude hace la 7 y la 9 en `etapa-1-claude`. En cuanto la 7 esté, opencode (8) y Antigravity (10) salen de esa rama al mismo tiempo. Antigravity usa `ItemListParser` desde el principio: si la 8 todavía no está junta, prueba la pantalla con su propia rama de opencode o espera a que Claude la junte.

### Task 11: Registro de dinero (Claude)

Pedido de Matsuki tras probar (26-11): al tocar una moneda se abre una calculadora como la de PG de Nivel 20 y cada gasto o ingreso queda registrado. La de PG va en la etapa 5.

**Interfaces (produce):**
- `@Serializable data class MoneyEntry(val id: String, val currency: String, val delta: Int, val note: String = "", val at: Long, val session: Int? = null)` y `Inventory.ledger: List<MoneyEntry> = emptyList()`.
- `InventoryOps.moveMoney(c, entryId, currency, delta: Int, note: String, now): Campaign`: suma o resta, anota el movimiento con la sesión más reciente (`c.sessions` con el número mayor, o null). Gastar más de lo que hay falla con "<ficha> solo tiene <n> <moneda>". `delta == 0` no cambia nada.
- `InventoryOps.setMoneyExact(c, entryId, currency, amount, now)`: fija la cantidad y anota la diferencia con la nota "Ajuste".
- `fun Inventory.history(currency: String): List<MoneyEntry>`: lo de esa moneda, lo más nuevo primero.
- `CurrencyOps.rename` también renombra la moneda en los registros. Nivel 20 anota su oro como "Importado de Nivel 20".

### Task 12: Calculadora de dinero (Antigravity)

**Archivos:** crear `ui/MoneyDialog.kt`; `ui/InventorySection.kt` (la casilla de cada moneda ya no se escribe: es un botón con la cantidad que abre la ventana).

Ventana (`YDialog`, título "<Moneda> de <ficha>"): la cantidad actual en grande; dos casillas **Gastar** (`danger`) y **Recibir** (acento) con − y +; **Concepto** opcional; botón "Guardar" que llama a `moveMoney` (una sola acción de deshacer); "Fijar cantidad" plegado que llama a `setMoneyExact`; abajo el **registro** de `history(moneda)` (fecha corta, "Sesión N" si hay, `+12`/`−15` en color y el concepto), los 20 más nuevos con "Ver todo". Esc cierra. Si falla (gastar de más), el aviso sale y la ventana sigue abierta.

Prueba en `AppStateTest.kt`: `spendingFromTheDialogLogsOneUndoableMove`.

### Task 13: Menciones con autocompletado (lógica, Claude)

Pedido de Matsuki (26-11): escribir `@Nombre` a mano era poco intuitivo. En `Mentions` (`core/CampaignOps.kt`): `activeQuery(text, cursor): String?` (lo escrito tras la última `@` hasta el cursor; null si no hay mención en curso, si la `@` va pegada a una letra o si ya se cerró), `complete(text, cursor, name): Pair<String, Int>` (pone `@[name] ` y devuelve el cursor) y `suggest(entries, query, limit = 8)` (primero las que empiezan con lo escrito).

### Task 14: Autocompletado de @ y embudo de filtros (Antigravity)

- **Notas y Resumen:** al escribir `@` sale debajo del campo una lista (como un `YMenu`) con `Mentions.suggest` de las demás fichas, con el punto de color de su categoría. Flechas arriba/abajo para moverse, Enter o clic para insertar (`Mentions.complete`), Esc la cierra sin cerrar la ficha. El campo necesita el cursor: usar `TextFieldValue` en un componente nuevo del kit (`YMentionField` en `ui/kit/`), sin cambiar `YTextField`. El texto de ayuda pasa a "Notas del DM… (escribe @ para enlazar otra ficha)".
- **Tablero:** el panel de leyenda y filtros (Por categoría / Por facción, "Ver todas las relaciones", "Mostrar secretos", "Centrar") pasa a un **botón de embudo** (`Icons.Outlined.FilterAlt`) arriba a la derecha, junto al selector de vistas. Se despliega encima del tablero al tocarlo y se **pliega solo al abrir una ficha**. El filtro completo estilo Obsidian (búsqueda, grupos de color, visualización) es de la etapa 3.
- Prueba en `AppStateTest.kt` si cambia `AppState` (por ejemplo, `openingAnEntryCollapsesTheBoardFilters`).

## Hoja completa del PJ y etiquetas (Matsuki, 26-11, tras probar)

Matsuki: la pestaña Personajes enseñaba lo mismo que la ficha del tablero. El tablero y la ficha lateral se quedan como **resumen**; la pestaña Personajes abre la **hoja completa**. Decidió: hoja a pantalla entera con "Volver", con conjuros y espacios de conjuro, y etiquetas en cuadritos, todo en la v0.2.0. El intercambio estilo Pokémon va para después y las tiendas dinámicas, a la etapa 4.

### Task 15: Modelo de la hoja completa y etiquetas (Claude, hecha)

`core/PlayerSheet.kt`: `PlayerProfile` crece (clases con nivel y subclase, trasfondo y su texto, alineamiento, XP, edad, idiomas, apariencia, historia, bono de competencia, competencias por habilidad, totales importados, rasgos y `Spellcasting` con espacios, gastados y conjuros). `Skill` con las 18 habilidades y su atributo; `totalLevel()`, `classText()`, `proficiency()`, `Entry.skillTotal(skill)`; `PlayerOps.useSlot/restoreSlot/longRest`; `Tags.all/suggest/add`. Prueba: `PlayerSheetTest.kt`.

### Task 16: Nivel 20 llena la hoja completa (opencode)

En `core/Nivel20Import.kt` (y su prueba, con JSON escrito en la prueba; se puede **mirar** `muestras/nivel20/` para ver la forma, sin copiarla):
- `professions[]` → `classes` (`name`, `level`, `archetype_name` como subclase). Si no hay, se queda `level_desc` como hasta ahora.
- `background.name` y `background.description`; `fields.alineamiento`, `edad`, `idiomas`, `apariencia`, `historia`, `puntos_de_experiencia` → los campos de `PlayerProfile` (y ya no a `body`, salvo `notas`).
- `proficiency.proficient` → `proficiencyBonus`; `skill.<llave>.proficiency` (`proficient`/`expertise`) → `skills`, y `skill.<llave>.total` → `skillOverrides`.
- `race_feats[]`, `feats[]` y los `feats` de cada profesión → `features` (con `source`: "Raza", el nombre de la clase o "Dote").
- `spell_books[]`: cada conjuro de `spells` (pares nivel → lista) → `Spell` (`name`, `level`, `description` → `text`, `profession_name` → `source`, `prepared`, `short_casting_time`, `range`, `duration`); `spell_save_dc` y `spell_attack_bonus` del primero; `resources.spell_slots` → `slots`.
- Se aplica a fichas PJ. Volver a importar **reemplaza** la hoja (clases, habilidades, rasgos, conjuros) pero **conserva** los espacios gastados y nunca toca inventario con cosas.
- Pruebas: una por cada bloque de arriba, más `reimportKeepsSpentSlotsAndInventory`.

### Task 17: Hoja completa a pantalla entera (Antigravity)

- En la pestaña Personajes, tocar una tarjeta abre `PlayerSheetScreen` (archivo nuevo, partido en varios si pasa de 700 líneas): ocupa toda la pestaña; "Volver" y Esc regresan a la lista.
- **Encabezado:** retrato grande, nombre, jugador, raza, `classText()`, nivel total, trasfondo, alineamiento, XP.
- **Secciones** (pestañas internas o bloques con título, legibles en Muy grande): **Combate** (CA, PG, velocidad, iniciativa, competencia, atributos con salvaciones, las 18 habilidades con `skillTotal` y su marca de competencia/pericia que se cambia tocándola, ataques), **Rasgos** (lista plegable por origen), **Conjuros** (CD, ataque, espacios por nivel como círculos que se tocan para gastar/recuperar con `PlayerOps`, botón "Descanso largo", conjuros por nivel plegables con su texto y marca de preparado), **Inventario** (la sección que ya existe), **Historia** (trasfondo con su texto, edad, idiomas, apariencia, historia y notas del DM), **Relaciones**.
- Todo editable (a mano o tras importar), y un botón "Importar de Nivel 20" arriba.
- En la ficha lateral (tablero y demás pestañas) un PJ enseña solo el resumen y un botón **"Abrir hoja completa"** que lleva a la pestaña Personajes con su hoja.
- Pruebas en `AppStateTest.kt`: `openingTheFullSheetAndEscGoesBackToTheList`, `spendingASlotFromTheSheetIsOneUndoStep`.

### Task 18: Etiquetas en cuadritos (Antigravity)

`YTagField` nuevo en el kit: cada etiqueta es un cuadrito con ×; al escribir, Espacio, coma o Enter la vuelven cuadrito con `Tags.add` (Backspace en vacío borra la última); debajo, sugerencias de `Tags.suggest` (flechas + Enter o clic). Reemplaza al campo "Etiquetas" en todas las fichas. Una etiqueta de varias palabras se escribe con guion o se elige de las sugerencias.

## Hoja al nivel de Nivel 20 (Matsuki, 26-11, con capturas de Nivel 20)

Entra en la v0.2.0: **Equipo completo con catálogo SRD**, **Información, Trasfondo y Rasgos** y **Conjuros completos**. Compañeros y Acciones van a la etapa 5. Se toman ideas de Nivel 20, nunca sus textos ni sus listas: el catálogo sale del SRD 5.1, traducido por nosotros.

### Task 19: Modelo de equipo, salvaciones, conjuros y formato (Claude)

- `ItemProfile` crece (sirve a fichas de Objeto y a renglones): `category`, `slot`, `range`, `damageType`, `versatile`, `armorClass`, `price`, `weight`, `description`, `tags`.
- `InventoryItem`: `equipped`, `profile: ItemProfile?`, `baseName` ("Basado en Arco largo"). `Inventory.otherPossessions` (texto libre).
- `fun criticalOf(damage: String): String` (duplica los dados: "1d8 + 4" → "2d8 + 4"). `fun InventoryItem.profile(c)`: el de la ficha enlazada o el propio. `InventoryOps.addFromBase(c, entryId, name, profile, now)`. `ItemBases.forCampaign(c, srd)`: los del catálogo, las fichas de Objeto y los renglones con perfil de la campaña, sin repetir nombre.
- `PlayerProfile.saveOverrides`, `otherProficiencies`; `Entry.saveTotal(ability)`.
- `Spell`: `school`, `components`, `ritual`, `favorite`. `Spellcasting.classes: List<ClassCasting(name, ability, saveDc, attackBonus, known, prepared)>`.
- `MarkdownLite.blocks(text)`: títulos (`#`, y un renglón que es todo `**negrita**`), párrafos, viñetas (`*`, `-`) y negritas/cursivas dentro, para la historia y los textos largos.

### Task 20: Catálogo SRD y Nivel 20 completo (Claude, opencode sin tokens)

- `core/SrdItems.kt`: armas sencillas y marciales, armaduras y escudo, y equipo de aventurero común del SRD 5.1, con precio, peso, daño, tipo de daño, alcance y propiedades, en español propio. Atribución CC-BY-4.0 en `THIRD_PARTY.md`.
- Nivel 20: `items` → renglones con `profile` (grupo, ranura, alcance, para golpear, daño, tipo, CA, etiquetas, descripción) y `equipped` según `location`; `equipment` → también `otherPossessions` tal cual; `saving_throw.<x>.total` → `saveOverrides`; `proficiencies.items` e `item_groups` → `otherProficiencies`; por conjuro `spell_school_name`, `short_components`, `ritual`; por libro de conjuros → `ClassCasting`.

### Task 21: Equipo (Antigravity)

Sección Inventario de la hoja completa: grupos **Equipado** y **Otros** (interruptor por renglón), cada renglón se despliega con su detalle (tipo, categoría, alcance, para golpear, tabla Daño/Crítico con `criticalOf`, precio, peso, etiquetas como cuadritos), filtro por etiquetas arriba (con su conteo), y a la derecha **Otras posesiones** (texto libre con formato). "Añadir" y "Editar" abren una ventana con **Objeto base** (buscador sobre `ItemBases.forCampaign`): al elegir uno se copian sus datos y solo se cambian nombre y descripción. La ficha lateral sigue con la lista simple, pero **legible** (pedido de Matsuki con captura, 26-11): encabezado de columnas arriba de los renglones ("Objeto", "Cant.", "Nota"), la cantidad se ve como "×3", el botón de enlace lleva texto o descripción al pasar el mouse ("Enlazar a una ficha de Objeto"; enlazado: "Ver ficha"), "Dar a…" y quitar también con descripción, y un botón **?** junto al título "Inventario" que abre una explicación corta de cada control (asa para arrastrar, Dar a…, cantidad, enlazar, nota, Pegar lista, Monedas). Lo mismo en la hoja completa.

### Task 22: Información, Trasfondo, Rasgos y Conjuros (Antigravity)

- **Combate/Información:** tabla de salvaciones con `saveTotal` y su marca; habilidades con "(Des)" y total; "Otras competencias".
- **Historia:** el texto con formato (`MarkdownLite`): títulos, negritas, viñetas. Editar sigue siendo texto plano con un botón "Editar"/"Ver".
- **Rasgos:** agrupados por origen (raza, cada clase con su nivel), con título y descripción.
- **Conjuros:** espacios en tabla por nivel (1 a 9); un bloque por clase (característica, CD, ataque, conocidos/preparados); pestañas **Favoritos / Preparados / Todos**; cada conjuro con nivel, escuela, tiempo, duración, componentes y descripción, y una estrella para favorito.
