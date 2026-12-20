// Parche a Atomic Editor 0.6.2 (MIT): al escribir en una celda de tabla recortaba el espacio del final en cada tecla,
// así que "dos y tres" quedaba "dosytres". Aquí solo se quitan los espacios del inicio; al guardar la tabla se recorta igual.
import { readFileSync, writeFileSync } from 'node:fs';
const file = new URL('../node_modules/@atomic-editor/editor/dist/table-widget.js', import.meta.url);
const src = readFileSync(file, 'utf8');
const from = "const raw = (source.textContent ?? '').replace(/\\s+/g, ' ').trim();";
const to = "const raw = (source.textContent ?? '').replace(/\\s+/g, ' ').replace(/^\\s+/, '');";
if (src.includes(from)) { writeFileSync(file, src.replace(from, to)); console.log('Atomic: parche de espacios en tablas aplicado'); }
else if (!src.includes(to)) { console.error('Atomic cambió: revisar el parche de espacios en tablas'); process.exit(1); }
