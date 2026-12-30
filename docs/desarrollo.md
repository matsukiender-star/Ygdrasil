# Desarrollo

Cómo está hecho Ygdrasil, para quien lo programa. La guía de uso está en la [wiki](wiki/Home.md). Las reglas de trabajo (ramas, revisiones, límites) están en [AGENTS.md](../AGENTS.md) y el diseño aprobado, en [la especificación por etapas](superpowers/specs/2026-11-26-ygdrasil-produccion-design.md).

## Tecnología

- Kotlin 2.4.20 y Compose Multiplatform 1.12.1 (solo `foundation` y `ui`: **sin Material 3** en pantallas).
- kotlinx.serialization para el guardado. Sin base de datos: archivos JSON.
- Módulos: `app/shared` (todo el código), `app/desktop` (ventana, íconos, capturas) y `app/android`.

## Estructura

```text
app/shared/src/commonMain/kotlin/app/odin/
  core/       modelo y lógica pura (sin interfaz)
    Model.kt          campaña, fichas, categorías, inventario, objetos
    PlayerSheet.kt    hoja completa del PJ, habilidades, conjuros, etiquetas
    Inventory.kt      dar objetos, monedas, registro de dinero, pegar listas
    Equipment.kt      crítico, perfil de un renglón, objetos base
    SrdItems.kt       catálogo del SRD 5.1 (CC-BY-4.0)
    ItemListParser.kt lector de listas pegadas
    MarkdownLite.kt   formato mínimo para historias
    Nivel20Import.kt  lector del .json de Nivel 20
    CampaignOps.kt    cambios a la campaña, menciones con @, búsqueda
  board/      acomodo del Copo y física de Constelación
  ui/         pantallas
  ui/kit/     componentes propios (botones, campos, menús, ventanas, etiquetas)
app/shared/src/jvmShared/   guardado en carpetas, migraciones y .ygd (escritorio y Android)
app/desktop/                ventana, atajos de la ventana, capturas (Snapshots.kt)
app/android/                actividad e ícono
```

Regla de oro: **la lógica va en `core/` como funciones puras** (reciben la campaña y devuelven otra) y las pantallas las llaman con un solo `state.update { … }` por acción. Así deshacer y guardar salen solos, y la lógica se prueba sin interfaz.

## Guardado

- Cada campaña es una carpeta: `campana.json` (datos generales y orden), `fichas/<id>.json` (una por ficha), `relaciones.json`, `tablero.json`, `diario/<id>.json`, `imagenes/` y `biblioteca/`.
- Se escribe solo lo que cambió, cada archivo de forma atómica (temporal y luego mover).
- Una ficha que no se puede leer **nunca se borra**: se conserva y se avisa.
- `Campaign.version`: 1 = un JSON (v0.0.2), 2 = carpeta (v0.1.0). La 3 llega con las relaciones de dos lados (v0.3.0). Los campos nuevos con valor por defecto no suben la versión.
- Si cambias el modelo de forma que rompe lo guardado: sube `version`, escribe la migración y una prueba que abra una campaña de la versión anterior.
- `.ygd` = la carpeta en zip, con lista blanca de nombres y límites de tamaño.

## Probar

```bash
export JAVA_HOME=$(ls -d ~/.gradle/jdks/azul_systems__inc_-21-amd64-linux.2)   # Linux (Nobara)
export ANDROID_HOME=~/Android/Sdk
./gradlew :app:shared:jvmTest          # pruebas
./gradlew :app:android:assembleDebug   # Android también tiene que compilar
./gradlew :app:desktop:snapshots       # capturas en app/desktop/build/snapshots
./gradlew :app:desktop:run             # abrir la app
```

- Las capturas salen en negro y blanco, en tamaño Normal y Muy grande. Revísalas cuando cambies pantallas.
- Si las capturas fallan con `LayoutNode … not found in RectList`, es un error intermitente de Compose: repite.
- No uses `./gradlew --stop`: el demonio es compartido entre agentes.
- No compiles en la carpeta desde la que corre una app abierta: se cambian sus clases y truena.

## Interfaz

- Colores solo del tema (`Yg.c`), contraste mínimo 4.5:1, todo legible en los 3 tamaños.
- Atajos solo por el registro central (`ui/Shortcuts.kt`). Esc cierra lo de hasta arriba (`EscapeStack`).
- Archivos de menos de 700-800 líneas.

## Publicar una versión

`.github/workflows/compilar.yml` corre las pruebas y arma los instaladores (Windows, Linux y Android) al subir una etiqueta `v*`:

1. `app.version` en `gradle.properties`.
2. Notas en español en `notas/vX.Y.Z.md`, sin emojis y sin `@algo` suelto (GitHub lo toma como mención).
3. Versión recomendada y badge en el `README.md` (en la v0.3.5 se quedó en la 0.3.2).
4. Merge a `main`, `git tag vX.Y.Z` y `git push origin vX.Y.Z`. Solo con permiso de Matsuki.

## Contenido de terceros

Solo licencias permisivas, anotadas en [THIRD_PARTY.md](../THIRD_PARTY.md). El contenido de reglas sale del SRD 5.1 (CC-BY-4.0) con traducción propia; nada de textos ni listas de Nivel 20, Sanctum o libros.
