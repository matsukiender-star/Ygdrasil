# Etapa 2b: relaciones al estilo StoryCamp

> Sigue a `2026-11-26-etapa-2-relaciones.md`. Matsuki probó la etapa 2 y pidió el sistema de StoryCamp (capturas en la bóveda, nota del proyecto). Rama base: `etapa-2b-claude`.

**Qué cambió (ya hecho por Claude, commit `c961a9f` y siguientes):**
- `Relation(id, sourceId, targetId, kind, label, level, mutual, note, secret)`. Ya no hay lados (`RelationSide` se fue).
- **Mutua** (`mutual = true`): los dos sienten lo mismo; línea **sólida sin flecha**.
- **De una dirección** (`mutual = false`): lo que `sourceId` siente por `targetId`; línea **punteada con flecha**.
- Entre dos fichas caben **3 a lo más**: una mutua, una A→B y una B→A. `RelationOps.save(...)` reemplaza la que ocupe el lugar.
- `label` es el **subtipo** opcional (`relationSuggestions[kind]`, lista de textos). `level` 1-5 es la **intensidad** (rombos) y en el tablero, el **grosor**.
- `RelationOps.find(c, fromId, toId, mutual)`, `RelationOps.ranked(c, id)` da `RankedRelation(relation, other, direction)` con `RelationDirection.MUTUAL/OUTGOING/INCOMING`.
- `BoardEdge` trae `directed`, `level` y `relationId`.
- `AppState.saveRelationDraft(sourceId, targetId, kind, label, level, mutual, note, secret, editId)`.
- Modo "Editar relaciones" (botón de enlace junto a Copo/Constelación/Corcho): clic en una ficha, clic en otra y abre `RelationDialog`.
- "Solo DM" ahora es "Secreto" (recordatorio de lo que los jugadores aún no saben).

## Global Constraints
Las de AGENTS.md: sin Material 3, colores solo de `Yg.c` (los de tipo vienen de `RelationKind.color`), contraste 4.5:1, 3 tamaños, archivos < 700 líneas, Esc por `EscapeEffect`.

## Task 6 (agy): líneas del tablero como StoryCamp
**Files:** `ui/BoardDraw.kt`, `ui/BoardSnow.kt`, `ui/BoardScreen.kt` (y un archivo nuevo si hace falta para no pasar de 700 líneas).
- Mutua: recta y sólida. De una dirección: **curva** punteada con **punta de flecha** en el destino. La curva se dobla hacia la derecha de origen→destino (desplazamiento perpendicular ~18 % del largo, tope 60 px × escala), así A→B y B→A quedan de lados opuestos y no se enciman con la mutua.
- Grosor por `level`: `1.5 + (level - 1) * 0.9` px (× escala como hoy).
- Etiqueta (`label`) en la mitad de la curva, del color del tipo, con fondo para que se lea.
- **Clic en una línea** (a 14 dp de la curva o en su etiqueta) abre `RelationDialog` con `RelationDraft(sourceId, targetId, relationId)`. Pertenencia (`relationId == null`) no abre nada.
- En las tres vistas: Constelación, Corcho y Copo.
- Texto de ayuda de abajo: agrega "Clic en una línea: editarla".

## Task 7 (agy): ventana de relación como StoryCamp
**Files:** `ui/RelationDialog.kt`.
- Bajo el título, "Lord Varn → Skibidi" o "Lord Varn ↔ Skibidi" según la casilla mutua.
- Al abrir sin `editId` (modo Editar relaciones o "Nueva relación") y al marcar/desmarcar "Relación mutua", si ese lugar ya tiene relación (`RelationOps.find`), se cargan sus datos y se edita esa (no se crea otra).
- Botones: "Eliminar esta" (si existe), "Guardar relación" (lleno) y "Cancelar".
- Se quedan: tipo con sellos (Escalera/Otras), subtipo con sugerencias + texto libre, intensidad en rombos, nota y "Secreto" en opcionales.
- Capturas de `11-relacion` en negro y blanco, normal y muy grande, revisadas.

## Probar
`./gradlew :app:shared:jvmTest`, `:app:android:assembleDebug`, `:app:desktop:snapshots`. Un commit por tarea en `etapa-2b-agy`.
