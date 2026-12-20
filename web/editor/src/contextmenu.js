// Menú de clic derecho al estilo Obsidian: Formato, Párrafo e Insertar con submenús, y cortar, copiar y pegar.
// Va dentro de la página porque los menús de la app no pueden quedar encima del navegador.
import { runCommand, insertBlock } from './format.js';
import { CALLOUT_TEMPLATES } from './callouts.js';
import { send } from './bridge.js';
import { currentStyle } from './format.js';

const TABLE = '| Columna | Columna |\n| --- | --- |\n|  |  |';

const P = {
  bold: 'M5 3h5a3 3 0 0 1 0 6H5zM5 9h6a3 3 0 0 1 0 6H5z', italic: 'M10 3h4M6 15h4M11 3 9 15', strike: 'M3 9h12M12 5a3 3 0 0 0-6 0c0 3 6 2 6 5a3 3 0 0 1-6 0',
  para: 'M9 3v12M12 3v12M14 3H8a3 3 0 0 0 0 6h1', insert: 'M3 4h8M3 8h8M3 12h5M13 10v6M10 13h6',
  list: 'M7 4h8M7 9h8M7 14h8M3 4h.01M3 9h.01M3 14h.01', olist: 'M8 4h7M8 9h7M8 14h7M3 3v3M2 6h2M2 11l2-2v3', task: 'M3 3h12v12H3zM6 9l2 2 4-4',
  quote: 'M4 6h3v4H5a1 1 0 0 0-1 1v2M11 6h3v4h-2a1 1 0 0 0-1 1v2', body: 'M3 5h12M3 9h12M3 13h8',
  table: 'M3 3h12v12H3zM3 7h12M3 11h12M8 3v12', callout: 'M4 3v12M7 5h8M7 9h8M7 13h5', hr: 'M3 9h12', code: 'M6 5 2 9l4 4M12 5l4 4-4 4', note: 'M5 3v8a3 3 0 0 0 6 0M8 15h.01',
  at: 'M12 9a3 3 0 1 1-6 0 3 3 0 0 1 6 0zm0 0v1a2 2 0 0 0 4 0V9a7 7 0 1 0-3 5.7', cut: 'M5 5l8 8M13 5l-8 8M4 4a1.5 1.5 0 1 0 0 .1M4 14a1.5 1.5 0 1 0 0 .1',
  copy: 'M6 6h9v9H6zM3 12V3h9', paste: 'M6 3h6v3H6zM4 4H3v11h12V4h-1', all: 'M3 3h12v12H3z', image: 'M3 3h12v12H3zM3 12l4-4 4 4 2-2 2 2M11 6h.01', card: 'M4 3h8l3 3v9H4zM7 9h5M7 12h3',
};
const icon = (k) => k ? `<svg viewBox="0 0 18 18" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" stroke-linejoin="round"><path d="${P[k]}"/></svg>` : '<span style="width:16px"></span>';


function items(view, at, style) {
  const hasSel = !view.state.selection.main.empty;
  const cmd = (name) => () => runCommand(view, name);
  const block = (text) => () => insertBlock(view, text, at);
  const head = (n) => ({ label: `Título ${n}`, icon: null, tag: 'H' + n, check: style === 'h' + n, run: cmd('h' + n) });
  return [
    { label: 'Formato', icon: 'bold', sub: [
      { label: 'Negrita', icon: 'bold', key: 'Ctrl+B', run: cmd('bold') },
      { label: 'Cursiva', icon: 'italic', key: 'Ctrl+I', run: cmd('italic') },
      { label: 'Tachado', icon: 'strike', run: cmd('strike') },
    ] },
    { label: 'Párrafo', icon: 'para', sub: [
      { label: 'Lista con viñetas', icon: 'list', check: style === 'ul', run: cmd('ul') },
      { label: 'Lista numerada', icon: 'olist', check: style === 'ol', run: cmd('ol') },
      { label: 'Lista de tareas', icon: 'task', check: style === 'task', run: cmd('task') },
      null,
      head(1), head(2), head(3), head(4), head(5), head(6),
      { label: 'Cuerpo', icon: 'body', check: style === 'p', run: cmd('p') },
      null,
      { label: 'Cita', icon: 'quote', run: cmd('quote') },
    ] },
    { label: 'Insertar', icon: 'insert', sub: [
      { label: 'Tabla', icon: 'table', run: block(TABLE) },
      { label: 'Imagen…', icon: 'image', run: () => send({ t: 'pickImage' }) },
      { label: 'Mención a una ficha', icon: 'at', run: () => { view.dispatch(view.state.replaceSelection('@')); view.focus(); } },
      null,
      { label: 'Leer en voz alta', icon: 'callout', run: block(CALLOUT_TEMPLATES.leer) },
      { label: 'Prueba (CD)', icon: 'callout', run: block(CALLOUT_TEMPLATES.cd) },
      { label: 'Secreto', icon: 'callout', run: block(CALLOUT_TEMPLATES.secreto) },
      { label: 'Encuentro', icon: 'callout', run: block(CALLOUT_TEMPLATES.encuentro) },
      { label: 'Pregunta', icon: 'callout', run: block(CALLOUT_TEMPLATES.pregunta) },
      null,
      { label: 'Regla horizontal', icon: 'hr', run: block('---') },
      { label: 'Bloque de código', icon: 'code', run: block('```\n\n```') },
    ] },
    null,
    { label: 'Cortar', icon: 'cut', key: 'Ctrl+X', disabled: !hasSel, run: () => { send({ t: 'copy', text: selected(view) }); view.dispatch(view.state.replaceSelection('')); } },
    { label: 'Copiar', icon: 'copy', key: 'Ctrl+C', disabled: !hasSel, run: () => send({ t: 'copy', text: selected(view) }) },
    { label: 'Pegar', icon: 'paste', key: 'Ctrl+V', run: () => send({ t: 'paste' }) },
    { label: 'Seleccionar todo', icon: 'all', key: 'Ctrl+A', run: () => { view.dispatch({ selection: { anchor: 0, head: view.state.doc.length } }); view.focus(); } },
    null,
    { label: 'Pasar a ficha nueva…', icon: 'card', disabled: !hasSel, run: () => send({ t: 'cut', text: selected(view) }) },
  ];
}

// Nota al pie: [^n] en el cursor y su texto al final de la página.
function footnote(view) {
  const doc = view.state.doc.toString();
  let n = 1;
  while (doc.includes(`[^${n}]`)) n++;
  const end = view.state.doc.length;
  const tail = `${doc.endsWith('\n') ? '' : '\n'}\n[^${n}]: `;
  const at = view.state.selection.main.head;
  view.dispatch({ changes: [{ from: at, insert: `[^${n}]` }, { from: end, insert: tail }], selection: { anchor: end + `[^${n}]`.length + tail.length } , scrollIntoView: true });
  view.focus();
}

const selected = (view) => view.state.selection.ranges.map((r) => view.state.sliceDoc(r.from, r.to)).join('\n');

function close() { document.querySelectorAll('.ygd-menu').forEach((m) => m.remove()); }

function render(list, x, y, level) {
  const m = document.createElement('div');
  m.className = 'ygd-menu';
  m.dataset.level = level;
  for (const it of list) {
    if (!it) { m.appendChild(Object.assign(document.createElement('div'), { className: 'ygd-menu-sep' })); continue; }
    const row = document.createElement('div');
    row.className = 'ygd-menu-item' + (it.disabled ? ' ygd-disabled' : '');
    row.innerHTML = `<span class="ygd-menu-icon">${it.tag ? `<b>${it.tag}</b>` : icon(it.icon)}</span><span class="ygd-menu-label"></span><span class="ygd-menu-key"></span>`;
    row.children[1].textContent = it.label;
    row.lastChild.textContent = it.sub ? '›' : it.check ? '✓' : it.key || '';
    row.onmouseenter = () => {
      document.querySelectorAll(`.ygd-menu`).forEach((o) => { if (+o.dataset.level > level) o.remove(); });
      if (it.sub) { const r = row.getBoundingClientRect(); render(it.sub, r.right - 2, r.top - 4, level + 1); }
    };
    row.onmousedown = (e) => e.preventDefault();
    row.onclick = () => { if (it.disabled || it.sub) return; close(); it.run(); };
    m.appendChild(row);
  }
  document.body.appendChild(m);
  // Que no se salga de la ventana.
  const r = m.getBoundingClientRect();
  m.style.left = Math.max(4, Math.min(x, innerWidth - r.width - 4)) + 'px';
  m.style.top = Math.max(4, Math.min(y, innerHeight - r.height - 4)) + 'px';
}

export function installContextMenu(getView) {
  document.addEventListener('contextmenu', (e) => {
    const view = getView();
    if (!view || e.target.closest('.cm-table-widget, table')) return; // las tablas traen su propio menú
    e.preventDefault();
    close();
    const at = view.posAtCoords({ x: e.clientX, y: e.clientY }) ?? view.state.selection.main.head;
    const sel = view.state.selection.main;
    if (sel.empty || at < sel.from || at > sel.to) view.dispatch({ selection: { anchor: at } });
    render(items(view, at, currentStyle(view.state)), e.clientX, e.clientY, 0);
  });
  document.addEventListener('mousedown', (e) => { if (!e.target.closest('.ygd-menu')) close(); });
  document.addEventListener('keydown', (e) => { if (e.key === 'Escape') close(); }, true);
}

// El menú de las tablas viene en inglés dentro de Atomic Editor; se traduce cuando aparece.
const ES = {
  'Insert row above': 'Insertar fila arriba', 'Insert row below': 'Insertar fila abajo', 'Delete row': 'Borrar fila',
  'Insert column left': 'Insertar columna a la izquierda', 'Insert column right': 'Insertar columna a la derecha',
  'Delete column': 'Borrar columna', 'Delete table': 'Borrar tabla', 'Align left': 'Alinear a la izquierda',
  'Align center': 'Centrar', 'Align right': 'Alinear a la derecha',
};
export function translateTableMenus() {
  new MutationObserver((list) => {
    for (const rec of list) for (const node of rec.addedNodes) {
      if (node.nodeType !== 1) continue;
      const walk = document.createTreeWalker(node, NodeFilter.SHOW_TEXT);
      for (let t = walk.nextNode(); t; t = walk.nextNode()) {
        const es = ES[t.nodeValue.trim()];
        if (es) t.nodeValue = es;
      }
      if (node.classList?.contains('cm-atomic-table-menu')) fixTableMenu(node);
    }
  }).observe(document.body, { childList: true, subtree: true });
}

// Atomic deja el menú anterior abierto y no lo acomoda en la orilla: se queda uno solo y siempre dentro de la vista.
function fixTableMenu(m) {
  for (const old of document.querySelectorAll('.cm-atomic-table-menu')) if (old !== m) old.remove();
  requestAnimationFrame(() => {
    const r = m.getBoundingClientRect();
    m.style.left = Math.max(4, Math.min(r.left, innerWidth - r.width - 4)) + 'px';
    m.style.top = Math.max(4, Math.min(r.top, innerHeight - r.height - 4)) + 'px';
  });
}
