# Plantilla de sistema (v0.3.2): diseño

Estado: **borrador para revisar con Matsuki** (17-12-2026). Decisión de base: "bases fuertes" (orden de Matsuki del
17-12): la base se diseña para todos los sistemas que vienen, aunque en la 0.3.2 solo venga D&D 5e 2014.

## 1. Qué resuelve

Hoy la app sabe D&D 5e "de memoria": los atributos, habilidades, PG, CA, dados y fórmulas están escritos en el código
(`PlayerSheet.kt`, `StatBlock`, `SrdCreatures.kt`, pantallas). Para otro juego habría que tocar código en todos lados.

Con la plantilla, **un sistema es un archivo JSON**. El código es un motor que lee ese archivo. Agregar Pathfinder,
d100 o un sistema propio de la comunidad = agregar un archivo, sin tocar el motor.

## 2. Qué entra en la 0.3.2 y qué no

Entra:
- El formato del archivo de sistema completo (todas las secciones de abajo), con D&D 5e 2014 (SRD 5.1) escrito.
- El motor: leer y validar plantillas, evaluar fórmulas, resolver tiradas, nombres (vocabulario) para toda la app.
- La hoja del PJ y el bloque de criatura se dibujan desde la plantilla.
- Toda la app pide sus nombres de reglas al vocabulario (PG, CA, VD, Conjuros, atributos…).
- La campaña guarda qué sistema usa por id (`"dnd5e-2014"`), con migración desde el `GameSystem` de hoy.
- Una plantilla de prueba distinta (d100 estilo BRP) **solo en las pruebas**, que demuestra que otro sistema funciona
  sin cambiar código.

No entra (pilar 0.4, que leerá estas mismas secciones):
- Pantallas de combate, iniciativa y descansos funcionando. Las reglas quedan escritas en el archivo y validadas.
- Plantilla universal (campos libres), 5e 2024, PF2e y d100: cada una es un archivo nuevo en su versión.

## 3. El archivo de sistema

Los que vienen con la app van como texto JSON dentro de `core/system/` (por ejemplo `Dnd5e2014.kt`): así la app y
las pruebas los leen igual, sin la lectura asíncrona de recursos. Una campaña
puede traer los suyos en `sistemas/<id>.json` dentro de su carpeta (mismo formato; así se comparten como paquete).
Si un id existe en los dos lados, gana el de la campaña.

Secciones (todas con valor por defecto, para que un sistema simple sea un archivo corto):

| Sección | Qué define | Ejemplo en 5e |
|---|---|---|
| `id`, `nombre`, `version`, `fuente`, `licencia`, `autor` | Identidad y atribución (regla de `docs/LICENCIAS.md`) | `"SRD 5.1"`, `"CC-BY-4.0"` |
| `vocabulario` | Nombre largo y corto de cada concepto que la app muestra | `hp: {nombre:"Puntos de golpe", corto:"PG"}` |
| `atributos` | Lista con id, nombre, corto, valor inicial y fórmula del modificador | `fue`, `floor((valor-10)/2)` |
| `entrenamiento` | Grados de competencia y cuánto suma cada uno | ninguno 0, competente `bc`, pericia `2*bc` |
| `habilidades`, `salvaciones` | Lista con id, nombre y atributo; fórmula del total | `sigilo` usa `des` |
| `derivados` | Valores calculados con nombre | `bc = 2 + floor((nivel-1)/4)`, `percepcion_pasiva` |
| `dados` | Dado principal, ventaja/desventaja, crítico, cómo se lee el resultado | `1d20`, crítico en 20, "superar CD" |
| `defensas` | Qué va en la franja de arriba de la hoja | CA, iniciativa, velocidad, pasivas |
| `recursos` | Contadores con máximo (fórmula) y cuándo se recargan | ranuras 1-9, dados de golpe, inspiración |
| `descansos` | Cada descanso y qué devuelve | corto: dados de golpe; largo: PG y ranuras |
| `combate` | Fórmula de iniciativa, economía de acciones, estados (con o sin nivel) | `1d20+mod(des)`; acción, adicional, reacción |
| `hoja_pj`, `bloque_criatura` | Secciones y campos en orden, y qué tipo es cada campo | Atributos, Habilidades, Combate, Conjuros… |

Tipos de campo: `numero`, `texto`, `texto_largo`, `atributo`, `habilidad`, `contador` (actual/máximo), `lista`
(ataques, rasgos, conjuros), `tirada` (botón que tira una fórmula), `derivado` (solo lectura).

## 4. Fórmulas

Lenguaje chico y propio (sin dependencias), en `core/system/Formula.kt`:
- Números, `+ - * /`, paréntesis, `floor`, `ceil`, `min`, `max`, `si(cond, a, b)` y comparaciones.
- Referencias por id: `valor`, `nivel`, `mod(fue)`, `bc`, `entrenamiento(sigilo)`, otros derivados.
- Dados dentro de la fórmula (`1d20 + mod(des)`) reusando `DiceFormula` de `Dice.kt`.
- Se compilan una vez al cargar la plantilla; un error dice archivo, campo y posición. Ciclos entre derivados se
  detectan al cargar.

## 5. Dónde se guardan los valores de cada ficha

- **5e sigue usando el modelo de hoy** (`StatBlock`, `PlayerProfile`): cada campo de la plantilla 5e dice a qué
  propiedad existente apunta (`"guardar": "stats.abilities.str"`). Cero migración de fichas 5e.
- **Otros sistemas** guardan en un mapa nuevo y genérico de la ficha: `Entry.sheet: Map<String, SheetValue>`
  (número, texto, lista o contador). Campo nuevo con valor por defecto: no rompe fichas viejas.
- El motor lee y escribe por una sola puerta (`SheetAccess`), que decide si va a la propiedad tipada o al mapa. Las
  pantallas nunca saben dónde está guardado.

## 6. Nombres en toda la app

- `LocalSystem` (CompositionLocal) con la plantilla de la campaña abierta; `term("hp")` y `termShort("hp")`.
- Se reemplazan los textos de reglas escritos a mano ("PG", "CA", "VD", "Conjuros", "FUE"…) por el vocabulario.
- Sin campaña abierta (repisa) se usa la de 5e.

## 7. Datos y migración

- `Campaign.system: GameSystem` (enum) pasa a `Campaign.systemId: String`. Migración: `DND5E_2014 → "dnd5e-2014"`,
  los demás a `"dnd5e-2014"` con aviso (hoy no hay otros sistemas de verdad). `version` sube de 4 a 5, con prueba que
  abre una campaña v4.
- El selector de sistema al crear campaña lista las plantillas disponibles.

## 8. Archivos nuevos (todos de menos de 400 líneas)

- `core/system/SystemTemplate.kt`: el modelo del archivo (`@Serializable`).
- `core/system/Formula.kt`: lector y evaluador de fórmulas.
- `core/system/SystemRegistry.kt`: carga, valida y combina plantillas de la app y de la campaña.
- `core/system/SheetAccess.kt`: leer y escribir valores de una ficha según la plantilla.
- `core/system/Dnd5e2014.kt` (el JSON de 5e) y `core/system/SheetAccess.kt`.
- Cualquier valor calculado que venga dado (total escrito a mano o importado) se respeta y no se recalcula.
- Pruebas: fórmulas, carga y validación, 5e da los mismos números que hoy (habilidades, salvaciones, BC, pasivas),
  plantilla d100 de prueba, migración v4 a v5.

## 9. Reparto

- Claude: secciones 3, 4, 5, 7 y 8 (el motor y los datos), con pruebas.
- Codex, cuando el motor esté: sección 6 (vocabulario en toda la app) y dibujar la hoja y el bloque desde la plantilla.

## 10. Riesgos

- Que la hoja dibujada desde plantilla se vea peor que la de hoy: se compara con las capturas actuales antes de juntar.
- Rendimiento: las fórmulas se compilan una vez y se calculan solo al cambiar un valor.
- Plantillas de la comunidad mal hechas: se validan al cargar y, si fallan, la campaña abre con 5e y un aviso claro.
