# Plan original (historia)

Organizador de campañas de rol para el DM, en español, con un tablero de relaciones estilo corcho de detective
que se mueve como el grafo de Obsidian. Lo programa Matsuki.

Este es el primer plan, de noviembre de 2026. Se queda como historia: lo que manda hoy es el diseño en
`docs/superpowers/specs/`. Varias decisiones de aquí cambiaron después (por ejemplo, la app ahora es software libre
bajo la GPL-3.0 y no se conecta a Nivel 20).

## 1. Decisiones tomadas

| Tema | Decisión | Por qué |
|---|---|---|
| Lenguaje | Kotlin + Compose Multiplatform | Matsuki conoce Sumizuri y su modelo de extensiones; sale para Android y PC con un solo código |
| Plataformas | Android y escritorio (Windows y Linux) primero; iOS después | iOS sale sin firmar, como Sumizuri |
| Datos | En el dispositivo (SQLite), sin cuentas | Simple, sin servidor, funciona sin internet |
| Tablero | Propio, en el Canvas de Compose, con física de resortes inspirada en d3-force y force-graph | force-graph es de JS y no corre en Compose |
| Ideas | StoryCamp (fichas), Kanka (categorías, calendario, líneas de tiempo, relaciones), Sanctum (generador), fadenbrett (corcho) | Solo inspiración, sin copiar código |
| Nivel 20 | Extensión en JS, estilo Sumizuri: el usuario inicia sesión en una ventana interna e importa **una ficha por clic** | Sin API pública; nada en masa |
| Idiomas | Español primero, inglés después; textos en `strings.xml` desde el día uno | |
| Código de terceros | Solo ideas de Sumizuri y Sanctum; dependencias con licencias permisivas | Decisión de entonces; desde que la app es GPL-3.0 se puede reusar código GPL-3.0 |

## 2. Stack

Mismas versiones que Sumizuri para no pelear con el tooling (revisar al iniciar):

- Kotlin 2.4.20, Compose Multiplatform 1.12.1, Material 3.
- Room 3 (KMP) + SQLite bundled, KSP.
- kotlinx.serialization (exportar, importar y leer el JSON de Nivel 20), kotlinx.coroutines.
- Coil 3 (retratos), Ktor (descargas), okio (archivos).
- QuickJS 1.0.15 (el binding que usa Sumizuri) para correr extensiones.
- Sesión web: `androidx.webkit` en Android y KCEF en escritorio.
- Lector de PDF para la Biblioteca: PdfRenderer en Android y abrir en el visor del sistema en PC (v1).
- Calidad: ktlint con Spotless, como Sumizuri.

**Requisitos en la PC:** JDK 21, Android SDK (API 37) y Android Studio o IntelliJ. Hoy no hay nada instalado.

## 3. Arquitectura

Por capas y funciones, como Sumizuri ("Domain Dive Layout"):

```
app/
  android/        punto de entrada Android
  desktop/        punto de entrada escritorio
  shared/
    core/         modelos, ids, resultado, utilidades, aleatoriedad con semilla
    data/         Room (entidades, DAOs, migraciones), repositorios, exportar/importar
    feature/
      campaigns/  lista y ajustes de campañas y mundos
      entries/    categorías y fichas (NPC, lugar, facción, objeto, criatura, misión, nota)
      sheet/      mini hoja de personaje
      generator/  generador de NPC
      relations/  relaciones y tablero
      calendar/   calendario propio
      timeline/   líneas de tiempo
      library/    biblioteca de PDFs, libros y enlaces
      search/     búsqueda global y panel de referencia
      extensions/ motor QuickJS, sesión web, extensión de Nivel 20
    navigation/
    ui/           tema "taberna", componentes comunes
```

Regla del proyecto: ningún archivo de más de 700-800 líneas; la lógica nueva va en su propio archivo.

## 4. Modelo de datos

Los enlaces entre cosas van en **tablas de enlace**, no en listas JSON dentro de una columna (el error de Sanctum).

| Tabla | Campos clave |
|---|---|
| `world` | nombre, descripción. Varias campañas pueden compartir un mundo (las "sagas" de StoryCamp) |
| `campaign` | mundo, nombre, sistema (5e 2014, 5e 2024, PF2, otro), estado, calendario activo |
| `category` | nombre singular y plural, ícono, fija o propia. Fijas: personajes, lugares, facciones, familias, criaturas, razas, objetos, misiones, notas |
| `entry` | categoría, nombre, apodos, retrato, resumen, texto con menciones, etiquetas, padre (anidar), **privada** (solo DM), archivada |
| `npc_profile` | entry, raza, edad, género, papel (aliado, antagonista, mentor, rival, secuaz, neutral…), estado (vivo, muerto, desaparecido, no muerto) y causa, bando o lealtad, arco, motivación, miedo, **secreto**, forma de hablar, personalidad, **relevancia a futuro** |
| `stat_block` | entry, CA, PG, velocidad, 6 atributos, salvaciones, habilidades, VD o nivel, ataques y rasgos (JSON corto), origen (manual o Nivel 20) y fecha de importación |
| `relation` | origen, destino, tipo (aliado, enemigo, familia, romance, amistad, deuda, secreto, otro), rol y rol recíproco, **actitud -100 a 100**, color, descripción, secreta |
| `mention` | entrada que menciona, entrada mencionada (se llena al guardar el texto con `@`) |
| `board_node` | campaña, entry, x, y, clavada (chincheta) |
| `calendar` | nombre, eras, meses (nombre y días), días de la semana, lunas, estaciones, año actual, sufijo |
| `calendar_event` | calendario, fecha, entrada enlazada, tipo, visible para jugadores |
| `timeline` / `timeline_era` / `timeline_item` | eras con elementos enlazados a entradas o texto libre |
| `session_log` | campaña, número, fecha real y del mundo, resumen, hilos abiertos y resueltos |
| `library_item` | tipo (PDF, libro, enlace), título, archivo o URL, etiquetas, entradas relacionadas |
| `external_link` | entry, fuente (`nivel20`), URL, última importación |

## 5. Versión 1.0 (todo junto)

Según la regla de Matsuki, las funciones salen juntas en una versión, no en muchas actualizaciones chicas.

1. **Campañas y mundos:** crear, cambiar y archivar. Varias campañas en un mismo mundo.
2. **Categorías al estilo Kanka:** las fijas y categorías propias. Lista con filtros por categoría, etiqueta y papel.
3. **Ficha de NPC:**
   - Los campos de StoryCamp adaptados a DM, con **relevancia a futuro** y **secreto**.
   - Los campos privados se marcan con un candado.
   - Línea de eventos propia del NPC.
4. **Mini hoja** (5e primero): CA, PG, velocidad, atributos con modificador calculado, salvaciones, habilidades, ataques y rasgos. Plantilla por sistema para agregar PF2 después.
5. **Botón "Generar NPC aleatorio" dentro de la ficha:**
   - Llena solo los campos vacíos.
   - Cada campo tiene un candado y un dado para volver a tirarlo.
   - Funciona con una semilla por campo (idea de Sanctum, código propio).
   - Las listas de nombres y rasgos salen de Nocte-Diem NPCGEN, que es de Matsuki.
6. **Relaciones:**
   - Crearlas desde la ficha o desde el tablero.
   - Al crear una, se crea también la de vuelta con su rol recíproco ("mentor" ↔ "alumno").
   - Llevan actitud, color, nota y opción de secreta.
7. **Tablero:**
   - De lejos, puntos que se acomodan solos; de cerca, tarjetas con retrato estilo corcho.
   - Hilos de colores: rojo enemigos, verde aliados, punteado secretos.
   - Se arrastra y se clava con chincheta; al pasar el mouse se resaltan los vecinos.
   - Filtros por tipo de relación, categoría y facción. Exporta a imagen.
   - Doble clic abre la ficha en un panel lateral.
8. **Menciones con `@`** en cualquier texto. Si la entrada no existe, se ofrece crearla. Cada ficha muestra quién la menciona.
9. **Búsqueda global (Ctrl+K) y panel de referencia:** abrir cualquier ficha a un lado sin salir de lo que estás haciendo (pensado para la sesión en vivo).
10. **Calendario propio** con meses, semanas, lunas y estaciones con nombre, y eventos enlazados a fichas. El "hoy" de la campaña se avanza a mano.
11. **Líneas de tiempo** por eras, con elementos enlazados.
12. **Diario de sesiones:** resumen, hilos abiertos y resueltos, NPCs y lugares que aparecieron.
13. **Biblioteca:** PDFs, libros y enlaces de referencia con etiquetas, y enlazados a fichas ("las reglas de esta criatura están en…").
14. **Extensión de Nivel 20** (detalle en la sección 7).
15. **Exportar e importar** la campaña completa en JSON, y exportar una ficha a Markdown.
16. **Tema visual de taberna** (claro y oscuro), en español.

### Después (2.0)

- Mapas con pines y lugares anidados.
- Árbol genealógico.
- Tarjetas de NPC como imagen para mandar por Discord.
- Sincronización entre dispositivos.
- Vista para jugadores (solo lo no secreto).
- iOS.
- Otras extensiones, como D&D Beyond (si sus términos lo permiten).

## 5b. Interfaz (conceptos del 25-11-2026, carpeta `conceptos/`)

**Lo que se queda:**
- **Barra superior de madera:** menú, escudo de la campaña, pestañas con ícono (Tablero, Temas, Personajes, Lugares, Calendario, Biblioteca) y buscador.
- **Tablero enmarcado en madera** con sus dos pieles: Corcho (papeles rotos, fotos, chinchetas e hilo rojo) y Constelación (fondo oscuro, leyenda de colores e interruptor arriba a la derecha).
- **Botón central abajo** con rosa de los vientos y "+":
  - en PC, barra horizontal fija de acciones a los lados;
  - en celular, abanico en arco que se abre al tocarlo.
- **Ficha de NPC como cuaderno de cuero** que se abre a la derecha sobre el tablero oscurecido.
- **Inicio con libros en repisa**, panel de resumen y botón "Entrar a la taberna".

**Nueva categoría "Temas"** (la sugirió el concepto, viene de StoryCamp): tramas, misterios y objetos clave ("El eclipse", "La reliquia", "El pacto"). Son nodos del tablero y hubs azules en Constelación. Se agrega `theme` a las categorías fijas.

**Ajustes sobre los conceptos:**
1. **El candado significa dos cosas:** en la ficha aparece en todos los campos y también marca "Solo DM". Se separan:
   - candado = secreto (solo DM);
   - chincheta = bloquear el campo al generar al azar.
2. **Acciones iguales en PC y celular:**
   - en PC falta "Nuevo NPC" y "NPC al azar";
   - en el celular falta "Tema".
   - Acciones finales: Nuevo NPC, NPC al azar, Tema, Relación, Sesión y Nota. En PC van 3 a cada lado del botón; en celular, en el abanico.
3. **Colores de Constelación:** por defecto, por categoría, como en el concepto (personajes ámbar, facciones rojo, lugares verde, temas azul). Los grupos por facción de la sección 6 quedan como opción.
4. **En Corcho, cada tarjeta debe decir qué es:** sello o color de borde por categoría. Hoy no se distingue una nota de un lugar.
5. **Accesibilidad:** el texto sobre pergamino y madera necesita contraste suficiente. El tamaño mínimo de letra se revisa en celular.

**Recursos gráficos:**
- Los conceptos de ChatGPT son solo referencia.
- Las texturas (madera, corcho, pergamino, papel roto) se hacen como imágenes 9-slice propias, generadas o compradas con licencia comercial, y se anotan en `THIRD_PARTY.md`.
- Tipografías con licencia OFL. Candidatas: una serif tipo grabado para títulos (Cinzel, Alegreya SC) y una sans legible para el resto (Alegreya Sans, Source Sans 3).

## 6. El tablero, por dentro

**Referencia de Matsuki (25-11-2026):** la vista de grafo de su Obsidian (captura en `conceptos/referencia-grafo-obsidian.png`):
- Fondo oscuro.
- Nodos agrupados en **racimos alrededor de nodos centrales** (hubs).
- **Colores por grupo**: un color por familia de nodos.
- El tamaño del nodo crece con sus conexiones.
- Hilos finos y tenues; nombres chicos debajo de cada nodo.

Eso es lo que llamamos "árbol". Cómo se traduce:
- **Facciones, lugares y familias también son nodos** (hubs). Un NPC se une solo a su facción y a su lugar con un hilo de "pertenencia" (tenue, distinto de las relaciones). Así se forman los racimos sin acomodar nada a mano.
- **Grupos de color configurables**, como los "Groups" de Obsidian: una regla (facción = Gremio de la Ceniza, categoría = criatura, etiqueta = muerto…) y un color. Los colores se ven en el punto, en el borde de la tarjeta y en la leyenda.
- **Tamaño por número de conexiones**, con un mínimo y un máximo para que los hubs no tapen todo.
- **Etiquetas según el zoom:** de lejos solo los hubs llevan nombre; al acercarse aparecen todos.
- **Dos pieles del mismo tablero:** "Constelación" (oscuro, como Obsidian) y "Corcho" (madera y tarjetas). El zoom semántico funciona en las dos.

- **Simulación:** cada nodo tiene posición y velocidad. En cada fotograma se aplican estas fuerzas y se amortigua; la simulación se apaga sola cuando todo está quieto:
  - resorte en cada relación;
  - repulsión entre nodos (Barnes-Hut si pasan de unos 300);
  - atracción al centro;
  - choque para que las tarjetas no se encimen.
- **Zoom semántico:**
  - Por debajo de cierta escala se dibujan puntos con nombre, cuyo tamaño crece con el número de relaciones.
  - Por encima, la tarjeta completa con retrato, papel y facción.
- **Chinchetas:** un nodo arrastrado queda fijo (`board_node.pinned`). Se suelta con doble clic en la chincheta.
- **Rendimiento:** dibujar todo en un solo `Canvas`, con las imágenes ya reducidas por Coil. Meta: 60 fps con 200 NPCs en una laptop modesta y en un celular de gama media.

## 7. Extensión de Nivel 20

1. En Ajustes, "Fuentes" → "Nivel 20" → **Iniciar sesión**. Se abre una ventana web interna en `nivel20.com`, donde el usuario inicia sesión. La app no ve ni guarda la contraseña; solo conserva las cookies de esa ventana.
2. En la ficha, **"Importar de Nivel 20"**: se pega el link del personaje, la extensión pide el mismo link con `.json` usando esa sesión y devuelve un `StatBlock`.
3. La app muestra qué campos cambian antes de guardar. Guarda el link y la fecha en `external_link`.
4. Una ficha por clic, con un límite de una petición cada pocos segundos. No recorre listas ni escribe nada en Nivel 20.

- **La extensión es un `index.js`** con el mismo formato que las fuentes de Sumizuri. Si Nivel 20 cambia su JSON, se actualiza ese archivo.
- **Riesgo:** su aviso legal pide autorización para el uso de scripts. Antes de publicar la app, mandarle un mensaje a TwinCoders. El borrador se escribe primero en español para que Matsuki lo apruebe.

## 8. Fases de trabajo

| Fase | Qué | Listo cuando |
|---|---|---|
| 0. Preparar | Instalar JDK 21, Android SDK y Android Studio; crear el proyecto KMP con Android y escritorio; Spotless; repo en GitHub; `THIRD_PARTY.md` con las licencias | La app vacía abre en PC y en el celular |
| 1. Datos | Room con todas las tablas de la sección 4, repositorios, exportar e importar JSON | Pruebas de los repositorios pasan; una campaña de ejemplo se exporta y se vuelve a importar igual |
| 2. Fichas | Campañas, categorías, ficha de NPC, mini hoja, menciones, búsqueda y panel de referencia | Se puede armar una campaña completa a mano |
| 3. Generador | Semillas por campo, candados y listas de Nocte-Diem en español | El botón llena una ficha vacía y respeta los candados |
| 4. Relaciones y tablero | Relaciones recíprocas, simulación, zoom semántico, chinchetas y filtros | 200 NPCs de prueba a 60 fps en PC |
| 5. Tiempo | Calendario, líneas de tiempo y diario de sesiones | Un evento del calendario aparece en la ficha del NPC |
| 6. Biblioteca y Nivel 20 | Biblioteca, motor QuickJS, sesión web y extensión | Se importa una ficha real y llena la mini hoja |
| 7. Pulido y entrega | Tema de taberna, textos, accesibilidad, instaladores (APK, MSI y deb) y notas de release en español | Un DM la usa en una sesión real y reporta |

## 9. Riesgos y trampas conocidas

- **SQLite bundled en Linux:** Sumizuri crashea si otra SQLite entra al proceso, como la que trae JCEF. Probar en Linux desde la fase 1 y, si pasa, usar el mismo arreglo (`-Wl,-Bsymbolic` o `LD_BIND_NOW=1`).
- **KCEF pesa unos 260 MB** y en Linux falló la primera vez que arrancó. Descargarlo solo cuando el usuario active Nivel 20, no al instalar.
- **`LC_NUMERIC`:** cualquier librería nativa con locale `es_MX` puede fallar por la coma decimal, como pasó con mpv en Sumizuri.
- **Contenido de D&D:** solo el SRD (CC-BY-4.0, con atribución). No se copian textos de Nivel 20, Sanctum ni libros.
- **Licencias:**
  - En la fase 0 se revisa la licencia de cada dependencia (el binding de QuickJS, KCEF, Room, etc.) y se anota en `THIRD_PARTY.md`.
  - Las listas de nombres de Nocte-Diem son de Matsuki; confirmar que no traigan nada ajeno.
- **Nivel 20:** sin permiso de TwinCoders no hay extensión; queda solo importar el `.json` y el enlace a la ficha.
- **Alcance:** la 1.0 es grande. Si hay prisa, lo primero que se recorta es la biblioteca y luego la línea de tiempo (el calendario se queda).

## 9b. Cambios hechos al construir la v1 (noche del 25 al 26-11-2026)

Para que la v1 saliera en una noche, sin intervención de Matsuki, se ajustó esto respecto al plan:

| Plan | Lo que se hizo | Por qué | Pendiente |
|---|---|---|---|
| Room 3 + SQLite | **Un archivo JSON por campaña** (`CampaignStore`), escritura atómica y copia `.bak` | Más simple, exportar e importar son el mismo formato, y evita el crash de SQLite en Linux que tuvo Sumizuri | Pasar a SQLite solo si una campaña llega a miles de fichas |
| Android y escritorio | **Solo escritorio** (target `jvm`) | El SDK de Android obliga a aceptar sus licencias, y eso le toca a Matsuki | Instalar el SDK, aceptar licencias y agregar el target `android` |
| Extensión de Nivel 20 con ventana de sesión (QuickJS + KCEF) | **Importar el `.json` que guarda el usuario** desde su ficha | Sin descargar KCEF (260 MB) y sin que la app entre a Nivel 20 | Ventana de sesión y motor de extensiones; permiso de TwinCoders |
| Texturas propias | **Madera, corcho y emblema generados con fal (FLUX schnell)**; el pergamino, dibujado con código | La primera llave estaba revocada; Matsuki dio una temporal. El pergamino salió con esquinas dobladas y no sirve para repetir | Probar las otras 27 variantes de `assets/generadas` |
| Instaladores MSI y deb | No se generaron | `packageMsi` necesita WiX Toolset, que no está instalado | Instalar WiX o empaquetar en la laptop de otro |
| Calendario con lunas y estaciones dibujadas | Las lunas y estaciones se guardan, pero no se dibujan en el mes | Tiempo | Mostrarlas en la vista del mes |

**Estado de la v1 (26-11-2026, madrugada):**
- Compila sin errores ni advertencias del código.
- Pasan las 16 pruebas: física del tablero, generador, menciones, búsqueda, relaciones, lector de Nivel 20 y guardado.
- La ventana abre. Las pantallas se revisaron renderizándolas a PNG con `gradle :app:desktop:snapshots` (salen en `app/desktop/build/snapshots`).
- **No probado a mano:** arrastrar y clavar fichas, el zoom con la rueda, los diálogos de archivos (retrato, importar o exportar campaña, importar de Nivel 20 con un archivo real) y abrir PDFs o enlaces de la biblioteca. Eso lo prueba Matsuki.
