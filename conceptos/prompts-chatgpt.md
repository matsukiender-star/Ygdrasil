# Prompts para conceptos de interfaz (ChatGPT, imágenes)

Cómo usarlos:
- Se pega primero el **bloque de estilo** y, en el mismo mensaje, el prompt de la pantalla.
- Una pantalla por mensaje.
- Si sale bien, se pide "misma interfaz, ahora en celular" antes de pasar a otra pantalla.

## Bloque de estilo (va siempre primero)

```
Diseña un concepto de interfaz (UI mockup) para una app de escritorio de un Dungeon Master de rol de mesa. Debe verse como una captura real de una app, vista de frente, sin perspectiva, sin manos ni monitores alrededor. Resolución 16:9.

Estilo visual:
- Temática de taberna medieval: madera oscura de nogal y roble como material principal, con veta visible pero sutil, marcos con biselado suave, clavos y herrajes de latón envejecido en las esquinas, detalles de cuero cosido.
- Luz cálida de vela que viene de arriba; sombras suaves. Paleta: marrones de madera, ámbar, latón, crema pergamino para los textos largos, y acentos de rojo vino y verde bosque.
- Tipografía: títulos con una serif de estilo grabado; textos y botones con una sans serif limpia y muy legible. Todos los textos en español.
- Botones de madera tallada con borde de latón; al estar seleccionados, el borde brilla en ámbar.
- Nada de estética de videojuego recargada: tiene que verse usable y ordenada, como un launcher de juegos moderno hecho de madera.
- Íconos de línea simples, color latón.
```

## 1. Pantalla principal: launcher con el tablero

```
Pantalla principal tipo launcher.

Arriba: una barra de madera de lado a lado. A la izquierda, el escudo de la campaña y su nombre "Bruma sobre Puerto Gris". Al centro, pestañas talladas: "Tablero", "Personajes", "Lugares", "Facciones", "Calendario", "Biblioteca". A la derecha: buscador con el atajo Ctrl+K, botón de ajustes y un avatar del DM.

Centro (casi toda la pantalla): un tablero de corcho enmarcado en madera, como el de un detective. Sobre el corcho hay unas 12 tarjetas de personajes clavadas con chinchetas de colores, cada una con retrato ilustrado, nombre y un sello pequeño de su papel (aliado, antagonista, mentor). Las tarjetas están unidas por hilos: rojos para enemigos, verdes para aliados, dorados para familia y uno punteado para un secreto. Una tarjeta está resaltada (el mouse encima): sus hilos brillan y el resto se ve más tenue. En una esquina, controles de zoom de latón y un minimapa.

Abajo al centro: un botón grande redondo de madera con un emblema de latón (una rosa de los vientos), medio sobresaliendo de una barra inferior delgada. Está abierto y despliega en abanico hacia arriba 6 botones redondos más chicos con ícono y etiqueta: "Nuevo NPC", "NPC al azar", "Nueva relación", "Nueva sesión", "Evento", "Nota rápida".
```

## 1b. Variante "Constelación" (como el grafo de Obsidian)

Se puede adjuntar la captura `referencia-grafo-obsidian.png` junto con este prompt.

```
Misma pantalla principal con la barra de madera arriba y el botón redondo abajo, pero el área central ahora es un grafo de red sobre fondo oscuro, enmarcado en madera.

Los personajes son círculos que forman racimos alrededor de nodos centrales más grandes: las facciones y los lugares ("Gremio de la Ceniza", "Iglesia del Alba", "Puerto Gris"). Cada racimo tiene su color: ámbar, rojo vino, verde bosque y azul acero. El tamaño de cada círculo crece con su número de conexiones. Los hilos son finos y tenues, y los nombres van en letra chica debajo de cada nodo. Un nodo tiene el mouse encima: sus hilos se iluminan y el resto se atenúa.

En una esquina, una leyenda de madera con los colores de cada grupo y un interruptor "Constelación / Corcho".
```

## 2. Ficha de NPC abierta sobre el tablero

```
Misma interfaz de la pantalla principal, pero con un panel lateral derecho abierto encima del tablero, como un cuaderno de cuero con hojas de pergamino.

El panel es la ficha del NPC "Lord Varn": retrato grande arriba, nombre, apodo "El Ceniciento", sellos de "Antagonista", "Vivo" y "Gremio de la Ceniza". Debajo, secciones plegables: "Motivación", "Su mayor miedo", "Secreto que oculta" (con un candado de latón que indica que solo lo ve el DM) y "Relevancia a futuro".

Más abajo, una mini hoja de personaje estilo D&D en una tarjeta de pergamino: CA 16, PG 52, velocidad 30 pies, seis atributos en círculos (FUE, DES, CON, INT, SAB, CAR) con su modificador, y dos ataques. Junto al título del panel hay un botón con un dado de veinte caras que dice "Generar al azar", y cada campo tiene un pequeño candado para bloquearlo.

El tablero de fondo se ve un poco oscurecido.
```

## 3. Inicio: elegir campaña

```
Pantalla de inicio tipo launcher antes de entrar a una campaña.

Arriba, la misma barra de madera con el nombre de la app al centro, grabado. Debajo, una fila de "portadas" de campañas como libros de cuero en una repisa de madera: "Bruma sobre Puerto Gris", "La torre sin puertas", "Ecos del pasado", y un libro vacío con un "+" para crear una campaña nueva. La campaña seleccionada está un poco levantada, con brillo ámbar.

A la derecha, un panel de pergamino con el resumen de la campaña seleccionada: próxima sesión, número de NPCs, último evento del calendario y un botón grande "Entrar a la taberna".

Abajo al centro, el mismo botón redondo de madera con la rosa de los vientos, cerrado.
```

## 4. Versión celular

```
La misma app en un celular vertical (9:19), misma madera y misma paleta.

Arriba, una barra de madera con el nombre de la campaña, el buscador y el menú. Debajo, pestañas deslizables: "Tablero", "Personajes", "Calendario"…

Al centro, el tablero de corcho con las tarjetas y los hilos, alejado; de lejos las tarjetas se ven como chinchetas con el nombre.

Abajo al centro, el botón redondo de madera abierto, desplegando en arco 5 botones: "Nuevo NPC", "NPC al azar", "Relación", "Sesión", "Nota".
```

## Si algo no sale bien

- **"Se ve demasiado de videojuego":** agregar "más sobria, menos ornamentos, como una app de productividad con piel de madera".
- **"Textos ilegibles o inventados":** pedir "corrige los textos para que digan exactamente: …" y pegar las etiquetas.
- **Para comparar:** "haz 3 variantes de la barra de arriba, en una sola imagen".
