# El resto de la app, de corrido (etapas 3 a 9)

> Pedido de Matsuki (26-11, noche): "vamos muy lento, hay demasiadas revisiones y paros". Desde aquí se trabaja **de corrido**: sin pedir permiso entre tareas, sin revisión por tarea y sin publicar por etapa. Al final, una revisión y **una sola versión** con todo.
> El diseño manda: `docs/superpowers/specs/2026-11-26-ygdrasil-produccion-design.md` (sección 7, etapas; sección 6, el detalle de cada una).

## Cómo se trabaja
- Base: `etapa-2b-claude` (relaciones al estilo StoryCamp, ya juntas). Cada quien en su rama: **`resto-agy`** y **`resto-claude`**.
- Un commit al terminar cada etapa (o antes, si es grande). Antes del commit: `jvmTest`, `assembleDebug` y capturas revisadas. Nada más.
- Claude junta `resto-agy` en `resto-claude` al terminar cada etapa de agy y resuelve los choques.
- Solo se para por algo que no se pueda decidir con el diseño. Lo demás se decide, se anota en el mensaje del commit y se sigue.
- Las reglas de AGENTS.md siguen igual: sin Material 3, colores de `Yg.c`, 4.5:1, 3 tamaños, archivos < 700 líneas.

## Agy (`resto-agy`), en este orden
1. **Etapa 3, Tablero** (diseño 6.7):
   - Vista **Manual**, cuyas líneas son relaciones de verdad.
   - **Fichas tipo 2D**: retrato redondo con aro, nombre arriba y esquinas en la ficha seleccionada.
   - **Muerto:** nombre tachado en rojo.
   - **Desconocido:** silueta con "???". Se usa el dato que ya existe, `isPrivate` ("Secreto: los jugadores aún no lo saben"); **no hay que agregar un dato nuevo**.
   - Botón **(+)** junto a la campaña y en las ramas al pasar el mouse.
   - **Descripción** al pasar el mouse.
   - Que vaya fluido con 200 fichas. Las etiquetas de relación solo se muestran de cerca o al enfocar una ficha.
2. **Etapa 4, NPC y generadores** (6.8):
   - Pestaña **Generadores**.
   - Generadores de tabernas y tiendas, nombres de lugares, botín, encuentros, rumores y ganchos, con chincheta, dado y semilla, como el de NPC. Cada resultado se guarda como ficha.
   - Listas propias o del SRD 5.1.
3. **Etapa 9, Tiempo y biblioteca:** pulir el calendario, las líneas de tiempo, el diario y la biblioteca con el estilo nuevo.

## Claude (`resto-claude`), en este orden
1. **Etapa 5, Bestiario y tiradas** (6.9 y 6.9b):
   - Pestaña Bestiario, con mini hoja de criatura y criaturas del SRD.
   - Pegar el bloque de texto de Nivel 20.
   - Tiradas que se tocan.
   - Dados 3D en el Canvas.
   - Distancias en pies, metros o casillas.
2. **Etapa 7, Configuración:**
   - Fondo, acento, colores por categoría, tamaños y atajos.
   - Vista para la mesa: esconde lo Secreto y enseña "???".
   - Carpeta de datos y respaldos.
3. **Etapa 8, Temas** (6.13): tema por campaña.
4. **Etapa 6, Importar jugadores** (6.10):
   - Nivel 20 para PJ, que ya existe.
   - Archivo de ida y vuelta para el jugador.
   - Enseñar qué cambió antes de guardar.

## Segunda tanda para agy (pendientes que Matsuki dejó en la bóveda), en este orden
Antes de empezar: `git merge resto-claude` en tu rama (trae las etapas 5, 7 y 8; los colores de categoría ahora son `Yg.cat(cat)` y los fondos de pantalla usan `Modifier.ygBackground(...)`).
1. **Filtro del tablero al estilo Obsidian:** panel con secciones plegables (Filtros con búsqueda, Grupos de color, Visualización).
2. **Copo con ramas fijas:** si falta, las fichas sin lugar cuelgan de ramas fijas (`Tramas`, `Facciones`, `Sin lugar`, `Jugadores`) para que del centro salgan 4-5 ramas limpias.
3. **"Corcho" pasa a "Cartas"**, y al alejarse las cartas no se vuelven círculos.
4. **Ventana de PG como la de Nivel 20** en PJ, NPC y criaturas:
   - Daño, curación y PG temporales; actuales sobre máximo.
   - Estados (envenenado, aturdido, etc.) y notas.
   - Datos nuevos con valor por defecto en `StatBlock`: `currentHp`, `tempHp`, `conditions`. Sin subir la versión, con una prueba que abra una ficha vieja.
5. **Tiendas dinámicas:** al generador de tiendas agrégale vendedor por oficio, inventario de cosas de su oficio con precio al azar dentro de un rango (pan: 1 a 4 po) y un objeto secreto, a veces mágico. "Guardar como tienda" crea la ficha con ese inventario.
6. **Intercambio estilo Pokémon:** ventana con dos personajes lado a lado. Cada uno pone objetos y dinero, se confirma y se cambian con `InventoryOps`, en un solo paso de deshacer.
7. **Recortar el retrato al subirlo:** cuadro y zoom antes de guardar.
8. **Compañeros y acciones en la hoja del PJ:** compañeros (fichas de criatura o NPC ligadas al PJ, con su CA y PG a la vista) y una lista de acciones, acciones adicionales y reacciones.
Un commit por punto o por grupo.
