# Ygdrasil: diseño de la producción por etapas

Fecha: 26-11-2026. **Aprobado por Matsuki el 26-11-2026.** Autor: Matsuki
Plan original: `PLAN.md` de este repo.

## 1. Por qué

La v0.0.1/0.0.2 fue el boceto del concepto, hecho en una noche: funciona, pero tiene huecos por todos lados. El primer DM que la usó la probó (v0.0.2) y salieron muchos comentarios: las ventanas casi no se leen, las relaciones no se entienden, el corcho se ve mal y faltan piezas clave (jugadores, inventario, bestiario, generadores).

Ese DM **tiene dificultades visuales**: necesita letra grande y buen contraste. La app va a tomar tiempo, pero tiene que quedar **muy pulida**. Por eso se trabaja **por etapas, una función completa por etapa**, refinada antes de abrir la siguiente.

**Se ve bien cuando:** un DM arma su campaña real en la app, la usa en una sesión en vivo sin pedir ayuda, y todo se lee a la primera.

## 2. Metas, no-metas y anti-metas

**Metas**
- Todo legible: contraste mínimo 4.5:1 en cualquier texto y un modo de accesibilidad que agranda la app completa.
- Casi todo con arrastrar y soltar: relaciones, objetos del inventario, fichas al tablero y orden del ranking.
- Una sola apariencia en Windows, Linux y Android: ventanas, menús y botones propios.
- Jugadores (PJ) separados de los NPC, con inventario y con importación de Nivel 20 o de un archivo del jugador.
- Tablero con cuatro vistas: Copo (por defecto), Constelación, Corcho y Manual.

**No-metas (por ahora)**
- Temas con texturas antes de la etapa 8.
- Cuentas, sincronización entre dispositivos o servidor.
- iOS.
- Ventana de sesión de Nivel 20 (QuickJS + KCEF): solo se importa el `.json` que guarda el usuario.
- Una interfaz propia para celular: hasta que se decida (ver sección 9), Android usa la de PC escalada en horizontal.

**Anti-metas (fallaría aunque "funcione")**
- Texto oscuro sobre fondo oscuro, o claro sobre claro, en cualquier lado.
- Que se vea de caricatura: nada de íconos rellenos tipo emoji. Las marcas son sellos de línea.
- Ventanas o menús con los estilos de fábrica de Material o del sistema.
- Leer Nivel 20 de forma automática, o en masa, sin permiso de TwinCoders.
- Código GPL o AGPL (Sumizuri, Sanctum) copiado en el repo.
- Archivos de más de 700-800 líneas.

## 3. Restricciones

- Kotlin 2.4.20 + Compose Multiplatform 1.12.1. Módulos actuales: `app/shared` (todo), `app/desktop` y `app/android`.
- Datos: **cada campaña es una carpeta**, como una bóveda de Obsidian (ver 6.12). Todo en JSON con `version`; cada cambio de modelo lleva migración y prueba.
- Repo privado y trabajo pagado: solo dependencias con licencia permisiva, anotadas en `THIRD_PARTY.md`.
- En español de México. Notas de release en español, sin `@algo` suelto y sin emojis.
- Commits y releases solo cuando Matsuki lo pida. Cada etapa sale como pre-release en GitHub con su notas en `notas/vX.Y.Z.md`.

## 4. Enfoques considerados

| Enfoque | Qué es | Contra |
|---|---|---|
| **A. Por funciones completas (elegido)** | Una etapa de base (estilo, componentes, modelo de datos) y después una función por etapa, terminada de punta a punta. Cada etapa es una versión que Odin prueba | Al principio avanza más lento que B |
| B. Por capas | Primero todos los datos, luego toda la interfaz, luego el pulido | Nadie puede probar nada usable hasta el final; los huecos salen todos juntos |
| C. Empezar de cero | Tirar la v0.0.2 | El modelo, el guardado y las 16 pruebas sí sirven; lo que se rehace es la interfaz |

Matsuki eligió **A** porque quiere refinar función por función. Esto concilia su regla de "un plan, una versión completa": cada etapa es una versión completa de su función, no un parche.

## 5. Cómo trabaja cada etapa

1. Al empezar, se hace el **plan detallado** de esa etapa (con su lista de tareas), y Matsuki lo aprueba.
2. Se construye con pruebas para la lógica (modelo, migraciones, acomodo del copo, ranking, importadores).
3. Se revisan las pantallas con `./gradlew :app:desktop:snapshots`, en negro y en blanco, y en tamaño normal y grande. Se agregan capturas nuevas para cada ventana de la etapa: hoy faltan las ventanas emergentes.
4. Matsuki prueba a mano en Linux y en Windows.
5. Sale como pre-release con notas en español. Se prueba y los comentarios entran en la etapa siguiente o en un ajuste de la misma.

## 6. Decisiones de diseño tomadas

### 6.1 Estilo visual (aprobado con bocetos el 25-11)

- **Inspirado en Nivel 20**, que era la referencia de los primeros usuarios: plano, sin texturas y con botones de contorno. Hay dos fondos, **negro plano** y **blanco plano**, y los dos se ofrecen.
- **4 colores base por fondo:** fondo, superficie, acento y texto. Valores de los bocetos:
  - negro: `#141414`, `#232323`, acento coral `#da8466`, texto `#e9e9e9`;
  - blanco: `#f5f7fa`, `#ffffff`, acento rojo `#c33838`, texto `#212529`;
  - barra superior con el degradado rojo de Nivel 20 (`#c33838` a `#8e2a2a`).
- **Colores de categoría aparte de los 4 base**, uno por categoría y personalizables (como en la v0.0.2).
- **Esquinas de 0 a 6 px.** Títulos en mayúsculas con Montserrat y texto con Open Sans (las dos OFL; revisar y anotar en `THIRD_PARTY.md`).
- **Íconos de línea** (estilo Material Symbols Outlined, peso fino). Nada relleno ni de caricatura.
- Los bocetos aprobados están en `.superpowers/brainstorm/` (fuera de git; el aprobado es `estilo-v3.html`).

### 6.2 Componentes propios

- Ventanas, menús desplegables, selectores, campos de texto, casillas, botones (de contorno y llenos), pestañas, descripción al pasar el mouse y avisos: todos se hacen con Compose `foundation` y los colores del tema.
- **Las pantallas no usan componentes de Material 3**, para que nada salga con colores de fábrica. El error de texto ilegible de la v0.0.2 venía de ahí: `onSurfaceVariant = Palette.ink` café oscuro, dentro de un `AlertDialog` con fondo oscuro de fábrica.
- Cada color de fondo trae su color de texto, para que no se puedan cruzar.

### 6.3 Accesibilidad

- Un interruptor en Configuración con **3 tamaños** (normal, grande y muy grande). Agranda toda la app: letra, botones, fichas del tablero y grosor de los hilos.
- Quien tenga dificultades visuales usará el grande; el resto, el normal.

### 6.4 Teclas rápidas

- Un **registro central de atajos** desde la etapa 0, para poder cambiarlos en la etapa 7.
- Básicos desde el inicio: **Esc** cierra la ficha o la ventana abierta, Ctrl+K busca, Ctrl+Z / Ctrl+Shift+Z deshacen y rehacen, y 1 a 4 cambian de vista del tablero.
- El resto se define al refinar cada función.

### 6.5 Personajes (PJ) y NPC

- **PJ:** uno por jugador. Guarda nombre del jugador, personaje, raza, clase y nivel, PG, CA y los 6 atributos (lo que trae el `.json` de Nivel 20), notas del DM e inventario. Va en su propia pestaña.
- **NPC:** todo lo no jugable (encuentros al azar, herrero, tendero, alcalde, aventurero de paso). Es la ficha actual de "Personaje", que se refina en la etapa 4. También lleva inventario.
- **Inventario** (en PJ, NPC y criaturas): renglones con nombre, cantidad y nota, más monedas. Un renglón puede enlazarse a una ficha de la categoría Objeto (para objetos importantes, como "La reliquia"); los comunes ("Poción ×3") son solo el renglón. Los objetos se arrastran de una ficha a otra. Al volver a importar se comparan por nombre.
- **Los PJ son fichas del tablero** como cualquier otra: tienen relaciones, ranking y salen en las vistas (en el copo, colgados de la campaña en su propia rama "Jugadores").
- **Inventario "de ambos lados":** el DM lo edita en Ygdrasil, y al volver a importar (de Nivel 20 o del archivo del jugador) la app enseña qué cambió y el DM elige qué conservar.

### 6.6 Relaciones

- **Se crean arrastrando** de una ficha a otra (en el tablero o en la lista de la ficha). Sale un menú de botones de color con los tipos. La nota, el rol y "solo DM" quedan opcionales.
- **Escalera de tipos, cada uno con nivel de 1 a 5:**

  | Lado bueno | Lado malo |
  |---|---|
  | Conocido | Le cae mal |
  | Amigo | Enemigo |
  | Romance | Enemigo mortal |

  Además hay tipos que no son de cariño, como Familia, Socio, Deuda u Otra. El constructor define sus sellos.
- **Sello:** un sello redondo de línea con el símbolo del tipo (pulgar arriba, estrella, corazón, pulgar abajo, llama, calavera), más **rombos** para el nivel. Al pasar el mouse sale el nombre del tipo.
- **Ranking por personaje:** cada ficha muestra sus relaciones con un número romano (I, II, III…) a la izquierda, en un orden que el DM fija **arrastrando**, como la prioridad de Deadlock. El orden no depende del nivel.
- **Cada lado tiene lo suyo:** A puede tener a B como "Amigo, 5" y en el lugar I, mientras B tiene a A como "Conocido, 1" y en el lugar IV.
- **Se quita la barra de actitud** (−100 a 100).
- **Una relación es un solo registro con dos lados** (decisión de Claude, tras la revisión): cada lado tiene su tipo, nivel, lugar en el ranking y rol. Al arrastrar de A a B se llena el lado de A y el de B queda "sin definir" hasta que el DM lo llene. En la migración, `role` pasa al lado de A y `reciprocalRole` al de B. La actitud y los tipos viejos se traducen a la escalera; si Odin ya tiene datos reales, él aprueba esa traducción.
- **Un solo hilo por relación.** Si los dos lados no coinciden, cada mitad del hilo lleva el color del lado más cercano a su ficha, así se ve que es "amigo de un lado y enemigo del otro". El grosor lo marca el nivel más alto de los dos.
- **En el tablero:** el hilo lleva el color del tipo, y el nombre del tipo se ve al pasar el mouse o con el zoom cercano. Los niveles altos dibujan el hilo más grueso. Los hilos de pertenencia (lugar, facción) se ven claramente distintos: grises y punteados.

### 6.7 Tablero

- **Cuatro vistas**, con un interruptor arriba a la derecha:
  - **Copo (por defecto):** fijo y por niveles. La campaña va al centro, como un menú de inicio; luego pueblos y lugares; luego lo que hay en cada uno (lugares dentro de lugares, NPC, criaturas). Sale de los datos que ya existen (`placeId`, `parentId`, `factionId`) y no se mueve solo. La referencia es el mapa de un cártel de un videojuego, y solo se toma la idea del acomodo.
  - **Constelación:** la actual, que se acomoda sola.
  - **Corcho:** tarjetas, ahora con **fondo de color plano** en lugar de corcho.
  - **Manual:** el DM coloca las fichas y une los puntos a mano. Las posiciones se guardan aparte de las otras vistas. **Las líneas que une son relaciones de verdad:** salen en la ficha, en el ranking y en las demás vistas.
- **Fichas tipo tablero 2D** en todas las vistas que usan puntos:
  - retrato redondo con aro del color de su categoría;
  - nombre arriba en mayúsculas;
  - la ficha seleccionada lleva esquinas;
  - sin retrato, el ícono de su categoría.
- **Muerto:** nombre tachado en rojo. **Desconocido para los jugadores:** silueta con "???", lo que requiere un dato nuevo, "conocido por los jugadores", en la ficha.
- **(+) para agregar:** uno fijo junto a la campaña del centro. En las demás ramas aparece al pasar el mouse.
- **Al pasar el mouse sobre una ficha**, sale abajo una descripción corta (el resumen de la ficha).

### 6.8 Generadores

- **Una sección propia (pestaña).** También se pueden usar desde la ficha.
- Tipos: NPC (ya existe), tabernas y tiendas, nombres de lugares, botín, encuentros, rumores y ganchos de aventura. Los mapas van más adelante.
- Todos usan el sistema del de NPC: chincheta para fijar un campo, dado para volver a tirarlo, y una semilla por campo. El resultado se puede guardar como ficha.
- Las listas son propias: Nocte-Diem NPCGEN (de Matsuki) y SRD 5.1 (CC-BY-4.0, con atribución). No se copian listas de Sanctum.

### 6.9 Bestiario

- Una pestaña propia con las criaturas: mini hoja 5e, nivel de peligro (VD), imagen e inventario o botín.
- **Nivel 20 no da `.json` de criaturas** (responde 406; solo los personajes lo tienen). Aprobado por Matsuki (26-11): criaturas del SRD 5.1 de fábrica, más **pegar el texto** del bloque de una criatura de Nivel 20, que la app separa por sus etiquetas fijas (Clase de armadura, Iniciativa, Sentidos…). También se crean a mano.

### 6.9b Tiradas, dados 3D y distancias (pedido de Matsuki, 26-11)

- **Tiradas que se tocan:** en cualquier ficha (PJ, NPC, criatura), los modificadores y daños son tocables: clic en "+2" de Iniciativa tira 1d20+2; clic en "2d6" tira el daño. Idea tomada de Nivel 20, que marca cada tirada con su fórmula y su nombre.
- **Dados 3D propios** en el Canvas de Compose: dados de pocas caras (d4, d6, d8, d10, d12, d20), giro, luz plana y física sencilla (caen, rebotan, chocan y se detienen). Con muchos dados (por ejemplo 8d6) salen todos rodando a la vez, como en Nivel 20. **El resultado lo decide primero un sorteo justo** y la animación hace caer el dado en esa cara. El color de los dados se personaliza. Sin dependencias nuevas.
  - Descartado: un motor web (three.js, que usa Nivel 20) dentro de una ventana web, porque pesaría unos 260 MB.
- **Distancias en pies, metros o casillas**, según prefiera el DM (se elige en Configuración). Se guarda en pies y se convierte al mostrar (1 casilla = 5 pies; 1 pie = 0.3 m, como Nivel 20).

### 6.10 Importar jugadores

- **De Nivel 20:** el jugador o el DM abre `<personaje>.json` con su sesión, guarda el archivo y lo arrastra a Ygdrasil. Ya existe un lector (`Nivel20Import.kt`).
- **Del celular del jugador:** la **app del jugador** (la misma Ygdrasil abierta en ese modo) enseña solo su ficha. El archivo de personaje va y viene: la primera vez el DM se lo exporta al jugador (o el jugador lo crea desde cero), el jugador lo actualiza y se lo regresa. El formato es un JSON con versión, igual que las campañas.
- No confundir con la **vista para la mesa** de la etapa 7, que es la app del DM proyectada, con lo de solo DM oculto.
- En los dos casos, antes de guardar se enseña qué cambió.

### 6.12 Guardado: una carpeta por campaña (decidido 26-11)

Un solo JSON por campaña se vuelve un problema en campañas grandes y largas: cada guardado reescribe todo y los retratos se guardan como rutas a archivos de la PC, así que se pierden al cambiar de computadora. Por eso:

- **Cada campaña es una carpeta**, como una bóveda de Obsidian, por ejemplo:
  ```
  Bruma sobre Puerto Gris/
    campana.json        nombre, sistema, tema, calendario, versión
    fichas/<id>.json    una ficha por archivo (PJ, NPC, lugares, criaturas…)
    relaciones.json     relaciones y ranking
    tablero.json        posiciones por vista
    diario/             sesiones
    imagenes/           retratos y fichas del tablero, copiados adentro
    biblioteca/         PDFs y archivos copiados adentro
  ```
- **Al guardar se reescribe solo lo que cambió**, cada archivo de forma atómica (escribir aparte y renombrar). Si al abrir una relación apunta a una ficha que no existe, se ignora y se avisa; no se pierde la campaña.
- **Exportar = un archivo `.ygd`** (la carpeta comprimida en zip, con todo adentro). Sirve para compartir y como **respaldo**: los respaldos automáticos de la etapa 7 son `.ygd` con fecha. Importar un `.ygd` crea la carpeta.
- **Migración:** al abrir una campaña de la v0.0.2 (un solo JSON), se convierte a carpeta y se copian adentro los retratos que se encuentren; el archivo viejo se conserva.
- Lo que queda al constructor: los nombres exactos de archivos y carpetas, y si el diario va en uno o en varios archivos.

### 6.13 Temas con texturas (al final)

- Un tema es un juego de colores, más tipografías y texturas opcionales: medieval, cyberpunk, steampunk, etc.
- **Cada campaña puede tener su tema.** Las texturas de la v0.0.2 (`assets/generadas`) se guardan para esto.

## 7. Etapas

| Etapa | Versión | Qué entra | Lista cuando |
|---|---|---|---|
| 0. Base | 0.1.0 | Tema negro y blanco, componentes propios (6.2), accesibilidad (6.3), registro de atajos con los básicos (6.4), pestañas nuevas (Tablero, Personajes, NPC, Lugares, Fichas, Bestiario, Generadores, Calendario, Biblioteca; en **Fichas** quedan Facciones, Familias, Tramas, Objetos, Misiones y Notas con su filtro, como en la v0.0.2), modelo de datos v2, **guardado en carpeta y exportar/importar `.ygd`** (6.12), con migración desde v1. Las pantallas actuales pasan al estilo nuevo, sin texturas | Ninguna pantalla ni ventana usa colores de fábrica; las capturas en negro y blanco y en los 3 tamaños se leen bien; una campaña v1 abre igual en v2 (prueba) |
| 1. Personajes e inventario | 0.2.0 | Pestaña de PJ, ficha de PJ, inventario en PJ, NPC y criaturas, arrastrar objetos entre fichas | Odin captura a sus 6 jugadores con su inventario |
| 2. Relaciones | 0.3.0 | Crear arrastrando, menú de tipos, escalera con nivel, sellos y rombos, ranking por personaje, lista en la ficha, se quita la actitud | Odin arma las relaciones de 10 personajes sin ayuda y entiende cada una a la primera |
| 3. Tablero | 0.4.0 | Copo por defecto, Constelación, Corcho con fondo plano, Manual, fichas tipo 2D, (+), descripción al pasar el mouse, "conocido por los jugadores", hilos legibles | Con 200 fichas, el copo se lee y la app va fluida (60 fps en PC) |
| 4. NPC y generadores | 0.5.0 | Ficha de NPC refinada y sección de generadores con todos los tipos de 6.8 | Cada generador llena y guarda una ficha; las chinchetas se respetan |
| 5. Bestiario y tiradas | 0.6.0 | Pestaña y ficha de criatura; tiradas que se tocan en todas las fichas; dados 3D; distancias en pies, metros o casillas; importar criaturas (ver 6.9) | Odin tira 8d6 desde una ficha y ve rodar los dados; una criatura de Nivel 20 entra a la app |
| 6. Importar jugadores | 0.7.0 | Nivel 20 para PJ, app del jugador con el archivo de ida y vuelta, comparación de cambios | Un jugador exporta desde su celular y el DM lo importa sin perder su inventario |
| 7. Configuración | 0.8.0 | Pantalla de Configuración: fondo, acento, colores por categoría, tamaños, atajos configurables, vista para la mesa (oculta lo de solo DM y enseña "???" en lo desconocido), carpeta de datos (migrar `OdinApp` a `Ygdrasil`) y respaldos | Odin deja la app a su gusto y no se pierde nada al actualizar |
| 8. Temas con texturas | 0.9.0 | Sistema de temas y tema por campaña | Dos campañas con temas distintos |
| 9. Tiempo y biblioteca | 0.10.0 | Pulir calendario, líneas de tiempo, diario de sesiones y biblioteca, que hasta aquí solo cambiaron de estilo | Lo pide Odin tras usarlo |

Después: generador de mapas, interfaz de celular (concepto 05), firma del APK, iOS, ventana de sesión de Nivel 20 (con permiso).

## 8. Lo que queda al constructor

- Los valores finales de color (los del boceto son el punto de partida) y la escala exacta de los 3 tamaños, siempre que se cumpla el 4.5:1.
- El acomodo exacto del copo (ángulos, separación entre anillos y qué pasa con fichas sin lugar ni padre).
- Los sellos de los tipos que no son de cariño.
- Cómo se guardan los datos nuevos (perfil de PJ, inventario, relaciones por lado, posiciones por vista), siempre que se migre la v1 con prueba.
- El nombre de la categoría "Temas" (tramas y misterios): se recomienda renombrarla a **"Tramas"**, para que no se confunda con los temas visuales.
- Qué atajos van además de los básicos.

## 9. Abierto (lo decide Matsuki)

1. ¿La app se usa más en la PC o en el celular durante la sesión? Define cuándo se hace la interfaz de celular.
2. ¿Sistemas además de 5e 2014? Hoy la mini hoja es solo 5e.
3. Importar de Nivel 20: TwinCoders dijo que no (08-12-2026); solo se lee el `.json` que guarda el usuario.

## 10. Reparto entre agentes (26-11-2026)

| Agente | Trabajo |
|---|---|
| Claude Code | Etapa 0 (base), plan detallado de cada etapa y revisión final antes de cada versión |
| Antigravity (Gemini) | Etapas de interfaz, en serie: Personajes e inventario, Relaciones, Tablero |
| opencode (DeepSeek) | Lógica sin interfaz, en paralelo: generadores, acomodo del copo, lectores de Nivel 20 y pruebas de migración |
| ChatGPT Go (chat) | Revisión sin contexto y conceptos visuales |

Codex no entra: Matsuki tiene ChatGPT Go, que solo da el chat. Las reglas de trabajo (worktree y rama por agente, la interfaz en serie, revisión cruzada, máximo de líneas) están en `AGENTS.md`.
