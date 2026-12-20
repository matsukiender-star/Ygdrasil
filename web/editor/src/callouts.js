// Cajas de rol: `> [!leer] Título`, `> [!cd 15 Percepción]` (o `> [!cd] 15 Percepción`), `> [!secreto]`,
// `> [!encuentro] Nombre`, `> [!pregunta]`. Se ven como tarjetas de color; los `> [!tipo]` y el id `^b-xxxx`
// solo aparecen en el renglón donde está el cursor, como en Obsidian. El texto del archivo no cambia.
import { RangeSetBuilder, EditorState } from '@codemirror/state';
import { Decoration, EditorView, ViewPlugin, WidgetType } from '@codemirror/view';
import { send } from './bridge.js';

const HEAD = /^> ?\[!([^\]]+)\]([+-]?)(.*)$/;
const ID_TAIL = /[ \t]\^(b-[A-Za-z0-9]+)[ \t]*$/;
const KINDS = { leer: 'Leer en voz alta', cd: 'Prueba', secreto: 'Secreto', encuentro: 'Encuentro', pregunta: 'Pregunta', nota: 'Nota', recorte: 'Recorte' };

// "cd 15 Percepción" o "cd" + título "15 Percepción" → { dc, skill }.
function parseCheck(tag, title) {
  const m = /^cd\s+(\d+)\s+(.+)$/i.exec(tag) || /^(?:cd\s*)?(\d+)\s+(.+)$/i.exec(tag.toLowerCase() === 'cd' ? title.trim() : '');
  return m ? { dc: +m[1], skill: m[2].trim() } : null;
}

class LabelWidget extends WidgetType {
  constructor(kind, text, check, id) { super(); this.kind = kind; this.text = text; this.check = check; this.id = id; }
  eq(o) { return o.kind === this.kind && o.text === this.text && o.id === this.id && JSON.stringify(o.check) === JSON.stringify(this.check); }
  toDOM() {
    const el = document.createElement('span');
    el.className = 'ygd-co-label';
    el.textContent = this.text;
    if (this.check) {
      const b = document.createElement('button');
      b.className = 'ygd-co-roll';
      b.textContent = 'Tirar';
      b.onmousedown = (e) => e.preventDefault();
      b.onclick = (e) => { e.preventDefault(); send({ t: 'roll', dc: this.check.dc, skill: this.check.skill, id: this.id }); };
      el.appendChild(b);
    }
    return el;
  }
  ignoreEvent() { return false; }
}

function blocks(doc) {
  const out = [];
  for (let n = 1; n <= doc.lines; n++) {
    const line = doc.line(n);
    const m = HEAD.exec(line.text);
    if (!m) continue;
    let last = n;
    while (last + 1 <= doc.lines && doc.line(last + 1).text.startsWith('>')) last++;
    out.push({ first: n, last, tag: m[1].trim(), title: m[3] });
    n = last;
  }
  return out;
}

const hiddenId = Decoration.replace({});

function build(view) {
  const b = new RangeSetBuilder();
  const { doc } = view.state;
  const sel = view.state.selection.main;
  const cursorLine = doc.lineAt(sel.head).number;
  for (const blk of blocks(doc)) {
    const word = blk.tag.split(/\s+/)[0].toLowerCase();
    const kind = KINDS[word] ? word : 'otra';
    const inside = cursorLine >= blk.first && cursorLine <= blk.last;
    const lastText = doc.line(blk.last).text;
    const id = ID_TAIL.exec(lastText)?.[1] ?? null;
    for (let n = blk.first; n <= blk.last; n++) {
      const line = doc.line(n);
      let cls = `ygd-co ygd-co-${kind}`;
      if (n === blk.first) cls += ' ygd-co-first';
      if (n === blk.last) cls += ' ygd-co-last';
      if (inside) cls += ' ygd-co-active';
      b.add(line.from, line.from, Decoration.line({ class: cls }));
            if (n === blk.first) {
        const head = HEAD.exec(line.text);
        const markerEnd = line.from + line.text.indexOf(']') + 1 + head[2].length;
        const check = word === 'cd' ? parseCheck(blk.tag, blk.title) : null;
        const label = check ? `CD ${check.dc} · ${check.skill}` : KINDS[word] || blk.tag;
        const titleAfter = check && blk.tag.toLowerCase() === 'cd';
        const end = titleAfter ? line.to : markerEnd;
        // Como Obsidian: el marcador `> [!tipo]` solo se ve crudo con el cursor encima de él, no en todo el renglón.
        const onMarker = sel.from <= end && sel.to >= line.from;
        if (!onMarker) b.add(line.from, end, Decoration.replace({ widget: new LabelWidget(kind, label, check, id) }));
      } else if (n > blk.first) {
        // El `> ` de cada renglón nunca se ve: si apareciera al hacer clic, el texto brincaría bajo el ratón.
        // Es atómico, así que Retroceso al inicio lo borra entero y el renglón sale de la caja.
        const pre = /^> ?/.exec(line.text)[0].length;
        if (pre) b.add(line.from, line.from + pre, hiddenId);
      }
      // El id de la caja (^b-xxxx) nunca se ve ni se puede pisar: la app lo usa para saber qué bloque es en la Mesa.
      if (n === blk.last) {
        const t = ID_TAIL.exec(line.text);
        if (t) b.add(line.from + t.index, line.to, hiddenId);
      }
    }
  }
  return b.finish();
}

const calloutView = ViewPlugin.fromClass(
  class {
    constructor(view) { this.decorations = build(view); }
    update(u) { if (u.docChanged || u.selectionSet || u.viewportChanged) this.decorations = build(u.view); }
  },
  {
    decorations: (v) => v.decorations,
    // El cursor salta los ids escondidos en lugar de quedar adentro de ellos.
    provide: (plugin) => EditorView.atomicRanges.of((view) => view.plugin(plugin)?.decorations.update({ filter: (f, t, d) => d === hiddenId }) ?? Decoration.none),
  },
);

// Si se escribe justo después del id (al final del renglón), el texto entra antes del id, para no separarlo de su caja.
const keepIdAtEnd = EditorState.transactionFilter.of((tr) => {
  if (!tr.docChanged || !tr.isUserEvent('input')) return tr;
  let moved = null;
  tr.changes.iterChanges((fromA, toA, fromB, toB, inserted) => {
    if (moved !== null || fromA !== toA || inserted.toString().includes('\n')) return;
    const line = tr.startState.doc.lineAt(fromA);
    if (fromA !== line.to || !line.text.startsWith('>')) return;
    const m = ID_TAIL.exec(line.text);
    if (m) moved = { at: line.from + m.index, text: inserted.toString() };
  });
  if (moved === null) return tr;
  return { changes: { from: moved.at, insert: moved.text }, selection: { anchor: moved.at + moved.text.length }, userEvent: 'input.type' };
});

export const callouts = [calloutView, keepIdAtEnd];

// Textos para insertar desde la barra o el clic derecho. Guardan el formato que ya lee la app.
export const CALLOUT_TEMPLATES = {
  leer: '> [!leer] Leer en voz alta\n> Lo que oyen y ven al llegar.',
  cd: '> [!cd 15 Percepción]\n> Qué encuentran si lo logran.',
  secreto: '> [!secreto]\n> Lo que solo sabe el DM.',
  encuentro: '> [!encuentro] Encuentro\n> 1 × criatura',
  pregunta: '> [!pregunta]\n> ¿Qué quieres que pase aquí?',
};
