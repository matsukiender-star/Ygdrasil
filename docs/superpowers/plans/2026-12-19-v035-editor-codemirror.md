# Plan de la 0.3.5 · Editor CodeMirror y pulido visual

Todo sale junto en una sola versión. Rama `v035-claude`, que parte de `main` (v0.3.4) y retoma la prueba de `v035-spike-cm6`.

## A. Base del navegador (Chromium dentro de la app)
1. Módulo `desktop/web`: arranque de KCEF con los trucos que ya probamos: `--ozone-platform=x11`, crear el navegador con la ventana ya abierta y `compose.layers.type=WINDOW`. El arranque viene de Sumizuri (Akari, GPL-3.0); va con su aviso y anotado en THIRD_PARTY.md.
2. Chromium dentro del instalador (unos 150 MB comprimido), sin descargar nada al abrir. Si no arranca, el modo Libre cae al editor de Bloques y avisa.
3. Android: el WebView del sistema con el mismo editor web. Windows: probar en CI y, si se puede, en una PC real.
4. Esta pieza la reusa después el navegador del pilar 0.10.

## B. Editor Libre (CodeMirror 6 + Atomic Editor)
5. Cajas de rol con su color e ícono, escritura adentro, «Leído» y «Tirar» la CD (con los dados de la app). Se guardan como `> [!cd] 15 Percepción`; la app sigue leyendo también el formato viejo.
6. Menciones como cápsula de color. Lista de `@` que se mueve con flechas, rueda y Enter. Clic: abre la ficha en el panel.
7. Barra de formato (Normal y títulos, B, I, listas) y clic derecho para insertar tabla y cajas. Atajos por el registro central.
8. Acentos armados por el editor, como en la prueba; probar también el teclado de España.
9. Puente con la Libreta: cargar y guardar el `.md`, versiones anteriores, «Cortar a ficha nueva» y conflictos.
10. Comparación lado a lado con Obsidian, con la misma página. Matsuki anota las diferencias y se corrigen.

## C. Arreglos y pedidos del 19-12
11. Índice: arrastrar páginas a carpetas y reordenarlas como los bloques.
12. PDF: agrandar y abrir en grande, con zoom y ajustar al ancho.
13. Pestaña Nota: botón para agregar. La nota rápida de Mesa se guarda y se ve ahí.
14. Dados: botones d4–d100, campo tipo `1d20+5` e historial de tiradas. Física del lanzamiento más natural.
15. Mesa: pegar y mostrar imágenes.

## D. Pulido visual (maquetas de Gemini, colores de bloques de ChatGPT)
16. Barra roja siempre con ícono y texto, y el título en un renglón.
17. Sesiones en maestro-detalle sin franjas vacías. Menú «Más ▾» en la Libreta. Mesa con menos bordes.
18. Actualizador con el Markdown con formato y versión «v0.3.5».

## Cómo se prueba
- Pruebas de ida y vuelta del Markdown (cajas, menciones, tablas) y migración del formato viejo de cajas.
- Capturas en negro y blanco, Android compilado y prueba a mano en Hyprland.
- Revisión de ChatGPT y Gemini **contra las maquetas originales**, no solo de funciones.

## Preguntas abiertas
- El botón del d20 entre Relación y Sesión: ¿ícono por defecto o herramienta de dados?
- ¿KCEF (archivado, el que usa Sumizuri) o jcefmaven (mantenido, con los mismos trucos)? Mi propuesta: KCEF ya, y migrar si truena.
