// Órdenes de formato que usan la barra de la app, los atajos y el clic derecho.
import { EditorSelection } from '@codemirror/state';

// Pone o quita [mark] alrededor de cada selección (negrita **, cursiva *, tachado ~~).
function wrap(view, mark) {
  const { state } = view;
  view.dispatch(state.changeByRange((r) => {
    const before = state.sliceDoc(r.from - mark.length, r.from);
    const after = state.sliceDoc(r.to, r.to + mark.length);
    if (before === mark && after === mark) {
      return {
        changes: [{ from: r.from - mark.length, to: r.from }, { from: r.to, to: r.to + mark.length }],
        range: EditorSelection.range(r.from - mark.length, r.to - mark.length),
      };
    }
    return {
      changes: [{ from: r.from, insert: mark }, { from: r.to, insert: mark }],
      range: EditorSelection.range(r.from + mark.length, r.to + mark.length),
    };
  }), { userEvent: 'input.format' });
  view.focus();
}

// Cambia el inicio de cada renglón seleccionado: títulos, listas, casilla o cita. Si ya lo tiene, lo quita.
const PREFIX = /^(#{1,6} |[-*+] \[[ xX]\] |[-*+] |\d+[.)] |> )/;
function linePrefix(view, prefix) {
  const { state } = view;
  const changes = [];
  const seen = new Set();
  for (const r of state.selection.ranges) {
    for (let n = state.doc.lineAt(r.from).number; n <= state.doc.lineAt(r.to).number; n++) {
      if (seen.has(n)) continue;
      seen.add(n);
      const line = state.doc.line(n);
      const old = PREFIX.exec(line.text)?.[0] ?? '';
      const next = old === prefix ? '' : prefix;
      changes.push({ from: line.from, to: line.from + old.length, insert: next });
    }
  }
  // El cursor que estaba al inicio del renglón se queda después de la viñeta, no antes.
  const set = state.changes(changes);
  view.dispatch({ changes: set, selection: state.selection.map(set, 1), userEvent: 'input.format' });
  view.focus();
}

// Inserta un bloque (tabla, caja) en su propio renglón, donde está el cursor o en [at].
export function insertBlock(view, text, at) {
  const pos = at ?? view.state.selection.main.head;
  const line = view.state.doc.lineAt(pos);
  const where = line.text.trim() ? line.to : line.from;
  const before = where > 0 && line.text.trim() ? '\n\n' : '';
  const insert = before + text + '\n';
  view.dispatch({ changes: { from: where, insert }, selection: { anchor: where + insert.length }, scrollIntoView: true, userEvent: 'input' });
  view.focus();
}

export function runCommand(view, name, arg) {
  switch (name) {
    case 'bold': return wrap(view, '**');
    case 'italic': return wrap(view, '*');
    case 'strike': return wrap(view, '~~');
    case 'h1': return linePrefix(view, '# ');
    case 'h2': return linePrefix(view, '## ');
    case 'h3': return linePrefix(view, '### ');
    case 'h4': return linePrefix(view, '#### ');
    case 'h5': return linePrefix(view, '##### ');
    case 'h6': return linePrefix(view, '###### ');
    case 'p': return linePrefix(view, '');
    case 'ul': return linePrefix(view, '- ');
    case 'ol': return linePrefix(view, '1. ');
    case 'task': return linePrefix(view, '- [ ] ');
    case 'quote': return linePrefix(view, '> ');
    case 'insert': return insertBlock(view, arg);
    case 'text': view.dispatch(view.state.replaceSelection(arg)); return view.focus();
    case 'undo': case 'redo': return null; // los maneja el editor con su propio historial (Atomic)
    default: return null;
  }
}

// Cómo está el renglón del cursor, para que la barra de la app marque el estilo actual.
export function currentStyle(state) {
  const text = state.doc.lineAt(state.selection.main.head).text;
  const h = /^(#{1,6}) /.exec(text);
  return h ? 'h' + h[1].length : /^[-*+] \[/.test(text) ? 'task' : /^[-*+] /.test(text) ? 'ul' : /^\d+[.)] /.test(text) ? 'ol' : 'p';
}
