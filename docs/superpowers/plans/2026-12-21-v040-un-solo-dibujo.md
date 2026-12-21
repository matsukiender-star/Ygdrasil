# Plan: un solo dibujo para Libre, Bloques, Libro y Mesa (21-12-2026)

Rama: `v040-editor-nativo` (agy). Matsuki lo aprobó el 21-12-2026. Revisa Claude al final, con prueba a mano.

## Por qué

Hoy hay dos formas de dibujar una página:
- **Libre** (editor nativo) usa las piezas de `ui/editor/`: `ProsePiece`, `TablePiece`, `CalloutPiece`, `ImagePiece` y el bloque de código de `NativeFreeEditor`.
- **Bloques, Libro y Mesa** usan el dibujo viejo: `BlockViews.kt` (`BlockView`) y `MdView.kt` (`MdBody`).

Por eso cada arreglo visual de Libre no llega a los otros, y Matsuki ve tres páginas distintas. La meta es que **las tres se vean igual que Libre** y que quede un solo dibujo que mantener.

Se **recicla** Libre: no se reescribe nada desde cero.

## Reglas

- No se quita nada que Matsuki use hasta que su reemplazo funcione (ver el paso 3).
- El Markdown guardado no cambia: abrir una página y salir sin tocarla deja el archivo idéntico, byte por byte.
- Ningún archivo pasa de 700-800 líneas. Colores solo del tema y sin Material 3.
- Un commit por paso, con pruebas, y `:app:shared:jvmTest` en verde en cada uno. También se compila Android (`:app:android:assembleDebug`).
- Cada paso se anota en `notas/editor-nativo-bitacora.md`. Si algo no queda, se escribe "no se hizo" y el motivo; nunca se da por hecho.

## Paso 1. Las piezas de Libre aprenden a "solo leer"

- Agregar a las piezas un modo de solo lectura (`readOnly`):
  - no se puede escribir;
  - las menciones se abren con un clic;
  - no salen la barra, el menú contextual ni los botones × y −.
- En modo lectura, las piezas tienen que dar todo lo que hoy da `BlockView`:
  - el botón para tirar la CD (`onRoll`);
  - las criaturas del Encuentro como chips que abren su ficha, más las notas (`Blocks.encounterNotes`, que incluye los renglones sin ficha);
  - el Secreto con borde punteado y candado;
  - la Pregunta oculta en el modo libro;
  - las imágenes y los PDF.
- Prueba: para cada tipo de caja, la pieza de lectura muestra lo mismo que `BlockView` (título, cuerpo, CD, criaturas).

## Paso 2. Libro y Mesa usan las piezas de Libre

- `BookView`: conservar el título grande, las dos columnas cuando la ventana es ancha y el reparto por cantidad de texto. Solo cambia qué dibuja cada bloque: la pieza de Libre en `readOnly`, en lugar de `BlockView`.
- `MesaView` (líneas 183, 204 y 225): lo mismo, conservando `playable`, `framed = false` y `held`.
- `SettingsUpdates` (notas de release): la prosa de Libre en `readOnly`, en lugar de `MdBody`.
- Prueba a mano: la misma página en Libre, Libro y Mesa, con capturas en tema negro y en tema blanco.

## Paso 3. Libre gana lo que hoy solo tiene Bloques

- **Menú `/`:** en un renglón vacío, `/` abre la lista de tipos. Copiar las opciones de `slashOptions` en `BlockEditor.kt`, que ya incluyen la lista numerada, la tarea, la cita y el código.
- **Agarraderas por bloque**, visibles solo en modo Bloques: la manita para arrastrar y los botones ↑ ↓ × (Subir, Bajar y Borrar). Reutilizar `BlockParts.movePart` y `BlockParts.deletePart`, que ya tienen prueba. Los botones no toman el foco, para no cerrar la edición.
- El atajo para mover el bloque con el teclado (`ns.moveBlockHandler`) sigue funcionando.
- Prueba: mover, borrar y usar `/` sin perder texto, y deshacer con Ctrl+Z.

## Paso 4. Bloques = Libre con agarraderas, y se borra lo viejo

- `PageEditor.kt`: `PageMode.BLOCKS` abre `NativeFreeEditor` con las agarraderas encendidas. Cambiar entre Bloques y Libre no toca el texto.
- Solo cuando los pasos 1 a 3 pasen la prueba a mano, borrar `BlockEditor.kt`, `TableEditing.kt` y lo que quede sin uso de `BlockViews.kt` y `MdView.kt`, con sus pruebas viejas adaptadas o borradas. Revisar con `grep` que no quede nadie usándolos.
- Las páginas guardadas con el modo Bloques se abren igual. No hay cambio de modelo ni migración: el modo sigue siendo `BLOCKS`.

## Al terminar

Avisar a Matsuki con la lista de commits y con lo que no se hizo. Claude revisa los 4 pasos y hace la prueba a mano de las cuatro vistas.
