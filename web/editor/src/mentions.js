// Menciones a fichas: `@[Nombre](id)` se ve como cápsula de color con el nombre actual de la ficha.
// Escribir @ abre la lista de fichas (flechas, rueda y Enter). Clic en la cápsula: la app abre la ficha.
import { RangeSetBuilder } from '@codemirror/state';
import { Decoration, ViewPlugin, WidgetType } from '@codemirror/view';
import { autocompletion } from '@codemirror/autocomplete';
import { send } from './bridge.js';

const MENTION = /@\[([^\]\n]+)\]\(([^)\s]+)\)/g;
let entries = [];
export const setEntries = (list) => { entries = list || []; };
const byId = (id) => entries.find((e) => e.id === id);

class Chip extends WidgetType {
  constructor(id, name) { super(); this.id = id; this.name = name; }
  eq(o) { return o.id === this.id && o.name === this.name; }
  toDOM() {
    const e = byId(this.id);
    const el = document.createElement('span');
    el.className = 'ygd-mention' + (e ? '' : ' ygd-mention-missing');
    el.textContent = '@' + (e?.name ?? this.name);
    if (e?.color) el.style.setProperty('--chip', e.color);
    el.title = e ? 'Abrir la ficha' : 'Esta ficha ya no existe';
    el.onmousedown = (ev) => ev.preventDefault();
    el.onclick = (ev) => { ev.preventDefault(); ev.stopPropagation(); hidePreview(); send({ t: 'open', id: this.id }); };
    el.onmouseenter = () => showPreview(el, this.id);
    el.onmouseleave = () => schedulHide();
    return el;
  }
  ignoreEvent() { return true; }
}

function build(view) {
  const b = new RangeSetBuilder();
  const sel = view.state.selection.main;
  for (const { from, to } of view.visibleRanges) {
    const text = view.state.doc.sliceString(from, to);
    for (const m of text.matchAll(MENTION)) {
      const s = from + m.index, e = s + m[0].length;
      if (sel.from <= e && sel.to >= s) continue; // con el cursor encima se ve el texto, para poder editarlo
      b.add(s, e, Decoration.replace({ widget: new Chip(m[2], m[1]) }));
    }
  }
  return b.finish();
}

export const mentionChips = ViewPlugin.fromClass(
  class {
    constructor(view) { this.decorations = build(view); }
    update(u) { if (u.docChanged || u.selectionSet || u.viewportChanged || u.transactions.some((t) => t.effects.length)) this.decorations = build(u.view); }
  },
  { decorations: (v) => v.decorations },
);

// Vista previa al pasar el mouse, como en Obsidian: nombre, tipo y resumen de la ficha.
let card = null, hideTimer = 0, showTimer = 0;
function hidePreview() { clearTimeout(showTimer); card?.remove(); card = null; }
function schedulHide() { clearTimeout(showTimer); clearTimeout(hideTimer); hideTimer = setTimeout(hidePreview, 250); }
function showPreview(anchor, id) {
  clearTimeout(hideTimer); clearTimeout(showTimer);
  showTimer = setTimeout(() => {
    const e = byId(id);
    if (!e) return;
    hidePreview();
    card = document.createElement('div');
    card.className = 'ygd-preview';
    card.style.setProperty('--chip', e.color || 'var(--ygd-accent)');
    const h = document.createElement('div'); h.className = 'ygd-preview-name'; h.textContent = e.name;
    const k = document.createElement('div'); k.className = 'ygd-preview-kind'; k.textContent = e.kind || '';
    const b = document.createElement('div'); b.className = 'ygd-preview-body'; b.textContent = e.summary || 'Sin descripción todavía.';
    const go = document.createElement('div'); go.className = 'ygd-preview-open'; go.textContent = 'Clic para abrir la ficha';
    card.append(h, k, b, go);
    card.onmouseenter = () => clearTimeout(hideTimer);
    card.onmouseleave = schedulHide;
    document.body.appendChild(card);
    const r = anchor.getBoundingClientRect(), c = card.getBoundingClientRect();
    const below = r.bottom + 6 + c.height < innerHeight;
    card.style.left = Math.max(6, Math.min(r.left, innerWidth - c.width - 6)) + 'px';
    card.style.top = (below ? r.bottom + 6 : r.top - c.height - 6) + 'px';
  }, 350);
}

const fold = (s) => s.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();

function source(ctx) {
  const m = ctx.matchBefore(/@[^\s@[\]()]*/);
  if (!m || (m.from === m.to && !ctx.explicit)) return null;
  const q = fold(m.text.slice(1));
  const found = entries
    .filter((e) => !e.archived && fold(e.name).includes(q))
    .sort((a, b) => fold(a.name).indexOf(q) - fold(b.name).indexOf(q) || a.name.localeCompare(b.name))
    .slice(0, 50);
  return {
    from: m.from,
    filter: false,
    options: found.map((e) => ({
      label: '@' + e.name,
      detail: e.kind || '',
      apply: `@[${e.name}](${e.id})`,
    })),
  };
}

export const mentionComplete = autocompletion({ override: [source], icons: false, activateOnTyping: true, maxRenderedOptions: 50 });
