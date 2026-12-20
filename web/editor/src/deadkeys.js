// Acentos con teclas muertas. Chromium dentro de la app avisa "Dead" pero no arma la letra, así que se arma aquí.
// Tecla física (+ Mayús) → marca combinante. Latinoamericano: [ es ´ y ¨. España: ' es ´ y ¨, [ es ` y ^.

const ACUTE = '\u0301', DIAER = '\u0308', GRAVE = '\u0300', CIRC = '\u0302';
const SHOWN = { [ACUTE]: '´', [DIAER]: '¨', [GRAVE]: '`', [CIRC]: '^' };

function markFor(code, shift, spain) {
  if (code === 'Quote') return shift ? DIAER : ACUTE;
  if (code === 'BracketLeft') return spain ? (shift ? CIRC : GRAVE) : (shift ? DIAER : ACUTE);
  return null;
}

// Escucha en todo el documento (también en las celdas de las tablas, que son widgets y CodeMirror no les pasa las teclas).
export function installDeadKeys(getView, getSpain) {
  let dead = null;
  document.addEventListener('keydown', (e) => {
    const view = getView();
    if (!view) return;
      if (e.key === 'Dead') {
        const mark = markFor(e.code, e.shiftKey, getSpain());
        if (mark) { dead = mark; e.preventDefault(); }
        return;
      }
      if (!dead || e.key.length !== 1 || e.ctrlKey || e.altKey || e.metaKey) return;
      const mark = dead;
      dead = null;
      const joined = (e.key + mark).normalize('NFC');
      const text = e.key === ' ' ? SHOWN[mark] : joined.length === 1 ? joined : SHOWN[mark] + e.key;
      e.preventDefault();
      // En una celda de tabla (contenteditable propio) se escribe como si fuera una tecla normal; en el texto, por CodeMirror.
      if (e.target.closest?.('table, [contenteditable="true"]:not(.cm-content)')) document.execCommand('insertText', false, text);
      else view.dispatch(view.state.replaceSelection(text), { scrollIntoView: true, userEvent: 'input.type' });
  }, true);
}
