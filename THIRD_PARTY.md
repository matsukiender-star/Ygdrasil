# Terceros

Lo que usa la app y con qué licencia. La app es software libre bajo la GPL-3.0, así que todo lo que entre tiene que ser compatible con ella.

## Librerías

| Librería | Versión | Licencia | Para qué |
|---|---|---|---|
| Kotlin (stdlib, compilador) | 2.4.20 | Apache 2.0 | Lenguaje |
| Compose Multiplatform (runtime, foundation, ui) | 1.12.1 | Apache 2.0 | Interfaz (sin Material 3 desde la v0.1.0) |
| Compose Material Icons Extended | 1.7.3 | Apache 2.0 | Íconos (solo los vectores `Icons.Outlined.*`) |
| Compose Resources (components-resources) | 1.12.1 | Apache 2.0 | Cargar las fuentes del tema |
| kotlinx.coroutines | 1.11.0 | Apache 2.0 | Tareas en segundo plano y guardado automático |
| kotlinx.serialization | 1.11.0 | Apache 2.0 | Guardar y leer JSON |
| Apache PDFBox (con fontbox, pdfbox-io y commons-logging) | 3.0.5 | Apache 2.0 | Lector de PDF en escritorio (render, búsqueda y recortes) |
| Atomic Editor (`@atomic-editor/editor`) | 0.6.2 | MIT | Base del editor Markdown en modo Libre |
| CodeMirror 6 (`@codemirror/*`) | 6.x | MIT | Motor de edición de texto del modo Libre |
| Lezer (`@lezer/*`) | 1.x | MIT | Analizador sintáctico de Markdown para CodeMirror 6 |
| React (`react`, `react-dom`) | 19.3.1 | MIT | Interfaz interna de Atomic Editor |
| KCEF (`dev.datlag:kcef`) | 2025.03.23 | Apache 2.0 | Arranque e integración de Chromium en escritorio |
| JCEF / CEF (`dev.datlag:jcef`) | 2025.03.23 | BSD 3-Clause | Chromium Embedded Framework para escritorio |
| Skia / Skiko (dentro de Compose Desktop) | la de Compose | BSD 3 / Apache 2.0 | Dibujo |
| MCP Kotlin SDK (`io.modelcontextprotocol:kotlin-sdk-server`) | 0.16.0 | MIT | Servidor MCP local para conectar una IA (solo escritorio) |
| Ktor server (core, CIO, SSE, websockets, content-negotiation) | 3.5.2 | Apache 2.0 | Servidor HTTP del MCP y del tablero en 127.0.0.1, y de las hojas para los celulares en la red local |
| QR Code generator (`io.nayuki:qrcodegen`) | 1.8.0 | MIT, Copyright © Project Nayuki | Códigos QR para abrir la hoja en el celular (solo escritorio) |
| mp3spi, JLayer, Tritonus Share y JOrbis (`com.googlecode.soundlibs`) | 1.9.5.4, 1.0.1.4, 0.3.7.4 y 0.0.17.4 | GNU LGPL 2 o posterior | Leer MP3 y OGG en la mesa de sonido (solo escritorio, sin cambios) |
| kotlin-logging | 8.0.4 | Apache 2.0 | Registro del SDK de MCP |

## Herramientas (no van dentro de la app)

| Herramienta | Licencia |
|---|---|
| Amazon Corretto 21 (JDK) | GPL v2 con Classpath Exception |
| Gradle 9.9.2 | Apache 2.0 |
| esbuild 0.28.2 | MIT (solo compilación del editor web) |

## Gráficos, textos e ideas

- **Texturas:** desde la v0.1.0 la app no usa texturas (estilo plano). Las 30 imágenes generadas con fal.ai usando **FLUX.1 [schnell]** (licencia Apache 2.0) siguen en `assets/generadas/` para los temas con texturas de la etapa 8.
- **Listas del generador de NPC:** escritas para este proyecto (`core/NpcGenerator.kt`).
- **Tipografías (desde la v0.1.0):** **Montserrat** (SemiBold y Bold, títulos) de JulietaUla/Montserrat y **Open Sans** (Regular y SemiBold, texto) de googlefonts/opensans. Las dos con licencia **SIL Open Font License 1.1** (permite empaquetarlas en la app); textos en `licencias/OFL-Montserrat.txt` y `licencias/OFL-OpenSans.txt`. Archivos en `app/shared/src/commonMain/composeResources/font/`.
- **Sumizuri (Akari):** partes de `app/desktop/src/main/kotlin/app/odin/desktop/KcefEditorHost.kt` (arranque de KCEF e integración de Chromium en Compose) se basan en `DesktopBrowserRuntime` y `WebBrowserView` de [Sumizuri](https://github.com/not-akari/sumizuri) (Copyright not-akari, licencia **GPL-3.0**).
- **CodeMirror 6 (`@codemirror/state`, MIT):** el modelo de transacciones `ChangeSet` (`TextChange`, `mapPos`, `invert`, `diff`) del editor nativo (`app/shared/src/commonMain/kotlin/app/odin/core/editor/EditorTransaction.kt`) está inspirado en el diseño de `@codemirror/state` (MIT).
- **Fichas importadas:** la app solo lee un archivo `.json` que el usuario guarda de su propia ficha; no se conecta a ningún sitio. La interfaz no nombra a ninguna plataforma de terceros (TwinCoders/Nivel 20 dijo que no a una integración el 08-12-2026).

## Contenido de reglas: SRD 5.2.1

El presupuesto de PX por encuentro y los PX por valor de desafío (`core/combat/Encounters.kt`), y las reglas, clases y especies de 5e 2024 (`core/system/Dnd5e2024.kt` y `Dnd5e2024Classes.kt`), resumidas y traducidas por nosotros: This work includes material from the System Reference Document 5.2.1 ("SRD 5.2.1") by Wizards of the Coast LLC, available at https://www.dndbeyond.com/srd. The SRD 5.2.1 is licensed under the Creative Commons Attribution 4.0 International License, available at https://creativecommons.org/licenses/by/4.0/legalcode.

## Contenido de reglas: A5ESRD

La dificultad por VD contra niveles (`core/combat/Encounters.kt`, capítulo 13 del A5ESRD, con textos propios): This work includes material taken from the A5E System Reference Document (A5ESRD) by EN Publishing and available at A5ESRD.com, based on Level Up: Advanced 5th Edition, available at www.levelup5e.com. The A5ESRD is licensed under the Creative Commons Attribution 4.0 International License available at https://creativecommons.org/licenses/by/4.0/legalcode.

## Tablero de batalla: Three.js

`app/desktop/src/main/resources/tablero/` incluye [Three.js](https://github.com/mrdoob/three.js) 0.188 (`three.module.js`, `three.core.js`, `MapControls.js`, `OrbitControls.js`, `loaders/GLTFLoader.js` y `utils/`), con licencia MIT, Copyright © 2010-2026 three.js authors. El texto va en `LICENCIA-three.txt`. El resto de esa carpeta es de Ygdrasil.

## Contenido de reglas: Pathfinder 2e Remaster (ORC)

Las cuentas, los nombres de estados y las tablas de dificultad de `core/system/Pf2e.kt`, resumidas y escritas con nuestras palabras. ORC Notice: This product is licensed under the ORC License, located in the Library of Congress under TX 9-307-067 and available online at various locations. All warranties are disclaimed as set forth therein. Attribution: based on Pathfinder Player Core and Pathfinder GM Core (Remaster), © Paizo Inc. Reserved Material: names, lore, art and trademarks of Paizo Inc. are not included nor licensed here. Licensed Material: the mechanics in that file. Pathfinder es marca de Paizo Inc.; Ygdrasil no está hecho ni avalado por Paizo.

## Contenido de reglas: SRD 5.1

Parte del contenido de reglas (catálogo de armas, armaduras y equipo en `app/shared/src/commonMain/kotlin/app/odin/core/SrdItems.kt`; estados y tablas de consulta en `core/system/Dnd5e2014.kt`, resumidos con textos propios; PX por nivel en `core/combat/Rewards.kt`) se basa en el System Reference Document 5.1 de Wizards of the Coast LLC, disponible en https://dnd.wizards.com/resources/systems-reference-document, bajo la licencia Creative Commons Attribution 4.0 International (https://creativecommons.org/licenses/by/4.0/legalcode). La traducción al español es propia de Ygdrasil.
