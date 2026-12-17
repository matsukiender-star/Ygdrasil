# Inventario y monedas

[Inicio](Home.md)

PJ, NPC y criaturas tienen inventario. El botón **?** junto al título "Inventario" explica cada control.

## Renglones

Cada renglón es un objeto con **nombre**, **cantidad** (×3) y **nota**.

- **+ Objeto** agrega un renglón vacío.
- **Pegar lista** acepta el inventario como venga: `Mochila, cuerda, 3 pociones`, `Daga x2`, `Flecha (20)` o uno por renglón, con o sin viñetas. Antes de agregar enseña qué va a entrar. Los repetidos se suman.
- **Equipado / Otros:** cada objeto se puede marcar como equipado.
- Al desplegar un objeto se ve su detalle: tipo, categoría, alcance, para golpear, daño y crítico, precio, peso y etiquetas.
- **Otras posesiones:** un texto libre para lo que no vale la pena volver renglón.

## Objetos base

Al crear o editar un objeto puedes partir de un **objeto base**: el catálogo del SRD 5.1 (armas, armaduras, equipo de aventurero) o cualquier objeto que ya exista en la campaña. Eliges, por ejemplo, "Arco largo", y solo le cambias el nombre ("Arco básico") y la descripción; el daño, alcance, precio y peso se copian.

## Enlazar a una ficha de Objeto

Para objetos importantes (una reliquia), el botón de enlace del renglón ofrece **Crear ficha de objeto** o **Enlazar a…** una ficha que ya exista. El renglón toma el nombre y los datos de la ficha, y la ficha del objeto enseña **Lo tienen**. Si borras la ficha, el renglón se queda con su nombre.

## Pasar objetos

- **Dar a…** en el renglón: eliges a quién y cuántos.
- **Arrastrar:** toma el renglón por su asa (los puntitos) y suéltalo sobre la tarjeta de otro personaje en la lista. Si hay más de uno, pregunta cuántos.
- Si quien recibe ya tiene ese objeto, se suma a su renglón. No se puede dar a una ficha sin inventario (un Lugar) ni más de lo que hay.
- **Ctrl+Z** regresa el objeto a los dos lados de un solo golpe.

## Monedas

Cada campaña tiene sus monedas. De fábrica son **Oro, Plata y Cobre**. En **Monedas…** se agregan (coronas, créditos, gemas), se renombran o se quitan. Al renombrar, el dinero de todos se mueve solo. No se puede quitar una moneda que alguien tenga.

## Calculadora y registro de dinero

Toca una moneda y se abre su calculadora:

1. Pon cuánto **Gastar** o **Recibir** y, si quieres, el **concepto** ("Cuerda en la tienda de Rogan").
2. **Guardar.** No te deja gastar más de lo que hay.
3. Abajo queda el **registro**: fecha, sesión, cantidad y concepto.
4. **Fijar cantidad** pone un número exacto y lo anota como "Ajuste".
