// Editor Libre de la Libreta: Atomic Editor (CodeMirror 6, MIT) con las piezas de Ygdrasil encima.
// La app le manda la página y el tema; el editor le devuelve el Markdown y lo que pide el usuario.
import { useRef, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { AtomicCodeMirrorEditor } from '@atomic-editor/editor';
import '@atomic-editor/editor/styles.css';
import './styles.css';
import { EditorView, keymap } from '@codemirror/view';
import { Prec } from '@codemirror/state';
import { insertNewlineContinueMarkup, deleteMarkupBackward } from '@codemirror/lang-markdown';
import { acceptCompletion, completionStatus, moveCompletionSelection, closeCompletion } from '@codemirror/autocomplete';
import { send, on } from './bridge.js';
import { installDeadKeys } from './deadkeys.js';
import { callouts } from './callouts.js';
import { mentionChips, mentionComplete, setEntries } from './mentions.js';
import { runCommand, currentStyle } from './format.js';
import { installContextMenu, translateTableMenus } from './contextmenu.js';

let view = null;
let spain = false;
const getView = () => view ?? (view = EditorView.findFromDOM(document.querySelector('.cm-editor')));

// Avisa a la app el estilo del renglón y cuántas palabras hay, sin mandar en cada tecla.
let statusTimer = 0;
const status = EditorView.updateListener.of((u) => {
  if (!u.docChanged && !u.selectionSet) return;
  clearTimeout(statusTimer);
  statusTimer = setTimeout(() => sendStatus(u.state), 150);
});
function sendStatus(state) {
  const text = state.doc.toString();
  const words = (text.match(/[\p{L}\p{N}]+/gu) || []).length;
  const sel = state.selection.main;
  send({ t: 'status', style: currentStyle(state), words, chars: text.length, from: sel.from, to: sel.to });
}

// Pegar una imagen (Ctrl+V): se manda a la app, que la guarda en la carpeta de la campaña y responde con la ruta.
const pasteImages = EditorView.domEventHandlers({
  paste(e) {
    const file = [...(e.clipboardData?.files || [])].find((f) => f.type.startsWith('image/'));
    if (!file) return false;
    e.preventDefault();
    const reader = new FileReader();
    reader.onload = () => send({ t: 'image', type: file.type, data: String(reader.result).split(',')[1] });
    reader.readAsDataURL(file);
    return true;
  },
});

const extensions = [
  Prec.highest(callouts),
  Prec.highest(mentionChips),
  // Con la lista de @ abierta, Enter/Tab eligen y las flechas se mueven en ella (si no, Atomic usa Enter para las listas).
  Prec.highest(keymap.of([
    { key: 'Enter', run: (v) => completionStatus(v.state) === 'active' && acceptCompletion(v) },
    { key: 'Tab', run: (v) => completionStatus(v.state) === 'active' && acceptCompletion(v) },
    { key: 'ArrowDown', run: (v) => completionStatus(v.state) === 'active' && moveCompletionSelection(true)(v) },
    { key: 'ArrowUp', run: (v) => completionStatus(v.state) === 'active' && moveCompletionSelection(false)(v) },
    { key: 'Escape', run: (v) => completionStatus(v.state) === 'active' && closeCompletion(v) },
  ])),
  mentionComplete,
  pasteImages,
  // Listas con Enter (viñetas, numeradas, casillas y citas) como en Obsidian; Retroceso quita la marca.
  Prec.high(keymap.of([{ key: 'Enter', run: insertNewlineContinueMarkup }, { key: 'Backspace', run: deleteMarkupBackward }])),
  status,
  // Los atajos los decide la app (registro central); aquí solo se aceptan los que la app manda por "cmd".
  Prec.high(keymap.of([])),
];

function Editor({ page }) {
  const handle = useRef(null);
  return (
    <AtomicCodeMirrorEditor
      documentId={page.id}
      markdownSource={page.md}
      editorHandleRef={handle}
      extensions={extensions}
      onMarkdownChange={(md) => send({ t: 'md', md })}
      onLinkClick={(url) => send({ t: 'link', url })}
    />
  );
}

function App() {
  const [page, setPage] = useState(null);
  on('load', (msg) => {
    view = null;
    spain = !!msg.spain;
    setEntries(msg.entries);
    if (msg.base) document.querySelector('base')?.setAttribute('href', msg.base);
    applyTheme(msg.theme);
    setPage({ id: msg.id + ':' + (msg.rev ?? 0), md: msg.md });
    // Al abrir la página, el conteo de palabras desde ya, no hasta la primera tecla.
    setTimeout(() => { const v = getView(); if (v) sendStatus(v.state); }, 300);
  });
  // La página cambió por fuera (la app le puso id a una caja, se enlazaron nombres...): se aplica solo la diferencia,
  // sin recargar, para que el cursor y el desplazamiento se queden donde estaban.
  on('set', (msg) => {
    const v = getView();
    if (!v) return;
    const cur = v.state.doc.toString(), next = msg.md;
    if (cur === next) return;
    let a = 0;
    while (a < cur.length && a < next.length && cur[a] === next[a]) a++;
    let b = 0;
    while (b < cur.length - a && b < next.length - a && cur[cur.length - 1 - b] === next[next.length - 1 - b]) b++;
    v.dispatch({ changes: { from: a, to: cur.length - b, insert: next.slice(a, next.length - b) }, annotations: [] });
  });
  on('entries', (msg) => { setEntries(msg.entries); const v = getView(); v?.dispatch({ effects: [] }); });
  on('theme', (msg) => applyTheme(msg.theme));
  on('cmd', (msg) => { const v = getView(); if (v) runCommand(v, msg.name, msg.arg); });
  on('focus', () => getView()?.focus());
  return page ? <Editor key={page.id} page={page} /> : null;
}

// Colores y letra del tema de la app → variables de Atomic Editor y de las piezas propias.
function applyTheme(t) {
  if (!t) return;
  const r = document.documentElement.style;
  const set = (k, v) => v && r.setProperty(k, v);
  set('--atomic-editor-bg', t.bg); set('--atomic-editor-bg-surface', t.surface); set('--atomic-editor-bg-panel', t.surface);
  set('--atomic-editor-fg', t.text); set('--atomic-editor-fg-muted', t.muted); set('--atomic-editor-fg-faint', t.muted);
  set('--atomic-editor-border', t.line); set('--atomic-editor-accent', t.accent); set('--atomic-editor-accent-bright', t.accent);
  set('--atomic-editor-link', t.accent); set('--atomic-editor-link-hover', t.accent); set('--atomic-editor-selection-bg', t.selection);
  set('--atomic-editor-body-size', t.size && t.size + 'px'); set('--atomic-editor-font', t.font);
  for (const [k, v] of Object.entries(t.kinds || {})) set(`--ygd-${k}`, v);
  set('--ygd-bg', t.bg); set('--ygd-surface', t.surface); set('--ygd-text', t.text); set('--ygd-muted', t.muted);
  set('--ygd-line', t.line); set('--ygd-accent', t.accent); set('--ygd-on-accent', t.onAccent);
  document.documentElement.dataset.theme = t.light ? 'light' : 'dark';
  // Misma textura que el fondo de la app, en su mismo lugar, para que el editor no se vea como un hueco.
  const dpr = window.devicePixelRatio || 1;
  r.setProperty('--atomic-editor-bg', t.texture ? 'transparent' : t.bg);
  r.setProperty('--ygd-tex', t.texture ? `url(${t.texture})` : 'none');
  r.setProperty('--ygd-tex-alpha', t.texAlpha ?? 0);
  r.setProperty('--ygd-tex-pos', `${-(t.texX || 0) / dpr}px ${-(t.texY || 0) / dpr}px`);
  if (t.texture) {
    const img = new Image();
    img.onload = () => r.setProperty('--ygd-tex-size', `${img.width / dpr}px ${img.height / dpr}px`);
    img.src = t.texture;
  }
}

// Atajos que el editor no usa (Ctrl+K, Ctrl+E, F1, Esc...): se pasan a la app, que tiene el registro central.
// Los de edición (copiar, pegar, deshacer, seleccionar) se quedan aquí.
const KEEP = new Set(['c', 'v', 'x', 'z', 'y', 'a', 'f']);
document.addEventListener('keydown', (e) => {
  if (e.defaultPrevented || e.isComposing || e.key === 'Dead') return;
  const ctrl = e.ctrlKey || e.metaKey;
  const fKey = /^F([1-9]|1[0-2])$/.test(e.key);
  const forward = (ctrl && !KEEP.has(e.key.toLowerCase())) || e.altKey || fKey || e.key === 'Escape';
  if (!forward || ['Control', 'Shift', 'Alt', 'Meta'].includes(e.key)) return;
  if (e.altKey && !ctrl && !['ArrowUp', 'ArrowDown'].includes(e.key) && !fKey) return; // Alt Gr y Alt+letra escriben símbolos
  e.preventDefault();
  send({ t: 'key', key: e.key, ctrl, shift: e.shiftKey, alt: e.altKey });
});

installDeadKeys(getView, () => spain);
installContextMenu(getView);
translateTableMenus();
createRoot(document.getElementById('root')).render(<App />);
send({ t: 'ready' });
