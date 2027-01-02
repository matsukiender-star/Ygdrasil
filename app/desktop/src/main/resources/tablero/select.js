// Las listas de los <select>, dibujadas en la página. Chromium las abre en una ventana aparte que dentro de la app no aparece.
const list = document.createElement('div'); list.id = 'list'; list.hidden = true; list.setAttribute('role', 'listbox'); document.body.append(list)
let owner = null
const close = () => { if (!owner) return; const s = owner; owner = null; list.hidden = true; if (s.isConnected) s.focus() }
function open(select) {
  owner = select
  list.replaceChildren(...[...select.options].map(o => {
    const b = document.createElement('button'); b.textContent = o.text; b.dataset.value = o.value; b.setAttribute('role', 'option'); b.setAttribute('aria-selected', o.selected); b.classList.toggle('on', o.selected)
    b.onclick = () => { const changed = select.value !== o.value; select.value = o.value; close(); if (changed) for (const type of ['input', 'change']) select.dispatchEvent(new Event(type, { bubbles: true })) }
    return b
  }))
  const r = select.getBoundingClientRect(); list.hidden = false; list.style.minWidth = r.width + 'px'
  const below = innerHeight - r.bottom, h = list.offsetHeight
  list.style.left = Math.max(8, Math.min(r.left, innerWidth - list.offsetWidth - 8)) + 'px'
  list.style.top = Math.max(8, h + 8 <= below ? r.bottom + 2 : r.top - h - 2) + 'px'
  ;(list.querySelector('.on') ?? list.firstChild)?.focus()
}
addEventListener('pointerdown', e => { if (owner && !list.contains(e.target) && e.target !== owner) close() }, true)
addEventListener('mousedown', e => { const s = e.target.closest?.('select'); if (!s || s.disabled || e.button) return; e.preventDefault(); if (owner === s) close(); else open(s) }, true)
// En captura: con la lista abierta las teclas son suyas, no atajos del tablero.
addEventListener('keydown', e => {
  if (!owner) { if (e.target.matches?.('select') && !e.target.disabled && ['Enter', ' ', 'ArrowDown', 'ArrowUp'].includes(e.key)) { e.preventDefault(); e.stopPropagation(); open(e.target) } return }
  const all = [...list.children], i = all.indexOf(document.activeElement), go = { ArrowDown: i + 1, ArrowUp: i - 1, Home: 0, End: all.length - 1 }[e.key]
  e.stopPropagation()
  if (go != null) { e.preventDefault(); all[Math.max(0, Math.min(go, all.length - 1))].focus() } else if (e.key === 'Escape' || e.key === 'Tab') { e.preventDefault(); close() }
}, true)
