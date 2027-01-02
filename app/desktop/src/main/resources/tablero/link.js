// Une el tablero con el combate abierto en Ygdrasil (BoardServer.kt). Rutas relativas: la dirección ya trae la llave.
import { $, state, addToken, dropToken, load, save, saved, look, redraw, say, showCue, view, q, fit, mark, touch, backdrop } from './scene.js'
import { link, pick, sync, takeFile, forget, options, setOption, cellAt, preview } from './tools.js'
import { footprint } from './rules.js'

state.linked = true
const players = q.has('jugadores') // su ventana solo mira
if (players) { view.as = 'grupo'; view.ro = true; for (const id of ['tools', 'as', 'night', 'next', 'undo', 'pull', 'info']) $(id).hidden = true } else $('pull').hidden = false
if (q.has('panel')) for (const id of ['top', 'tools', 'info']) $(id).style.display = 'none' // los botones los pone la app
let last = '', seen = 0, lost = false, rev = null, cue = 0, ready = false, shown = '', told = '', skin = null
const waiting = new Map() // lo que se soltó en el mapa y todavía no llega del combate: id → casilla
const post = (path, body) => fetch(path, { method: 'POST', body }).then(r => { if (!r.ok) throw new Error(r.status); return r })
link.act = a => post('accion', JSON.stringify(a)).then(pull).catch(() => say('Ygdrasil no recibió el cambio'))
/** Le cuenta a la app cómo quedaron las opciones, solo si cambiaron. */
function tell() {
  if (players) return; const now = JSON.stringify(options()); if (now === told) return
  told = now; post('accion', JSON.stringify({ kind: 'options', text: now })).catch(() => { told = '' })
}
window.ygdrasil = {
  file: takeFile, pick(t) { pick(t); tell() }, press(id) { $(id).click(); tell() }, set(id, v) { setOption(id, v); tell() },
  over(u, v, size, name) { preview(cellAt(u, v, size), size, name) }, leave() { preview() },
  /** Suelta a alguien en el mapa: si ya está, se mueve ahí; si va entrando a la pelea, aparece ahí. */
  put(id, u, v) {
    const t = state.tokens.find(t => t.id === id); preview(); if (!t) { waiting.set(id, [u, v]); return pull() }
    mark(); [t.x, t.y] = cellAt(u, v, t.size); t.seat(); look()
  },
  theme() { const l = $('theme'), n = l.cloneNode(); n.href = 'tema.css?' + Date.now(); n.onload = () => { l.remove(); backdrop() }; l.after(n) },
}
addEventListener('pagehide', () => { if (!players && saved.at !== seen) navigator.sendBeacon('tablero', save()) })
function seat(t, others = state.tokens) { // lugar libre para todo su tamaño: los PJ a la izquierda, los demás a la derecha
  const used = new Set(others.flatMap(o => footprint(o.x, o.y, o.size, state.cols))), from = t.pc ? 2 : Math.floor(state.cols / 2)
  for (let x = from; x <= state.cols - t.size; x++) for (let y = Math.min(2, state.rows - t.size); y <= state.rows - t.size; y++) if (!footprint(x, y, t.size, state.cols).some(c => used.has(c))) return { x, y }
  return { x: 0, y: 0 }
}
async function pull() {
  const r = await fetch('estado', { cache: 'no-store' }); if (!r.ok) return; const text = await r.text()
  if (text !== last) { last = text; apply(text) }
  const look = r.headers.get('X-Theme'); if (skin !== null && look !== skin) ygdrasil.theme(); skin = look
  if (players) show(r.headers.get('X-Show') || '')
  const now = r.headers.get('X-Rev'); if (players && rev !== null && now !== rev) await open(); rev = now
}
/** Imagen que el DM enseña: tapa el mapa hasta que la quite. */
function show(key) { if (key === shown) return; shown = key; $('shown').hidden = !key; if (key) $('shown').src = 'imagen?' + key; else $('shown').removeAttribute('src') }
function apply(text) {
  const f = JSON.parse(text); link.conditions(f.conditions); state.active = f.active
  for (const t of [...state.tokens]) if (!f.tokens.some(v => v.id === t.id)) { forget(t); dropToken(t) }
  for (const v of f.tokens) {
    const t = state.tokens.find(t => t.id === v.id), { size, ...live } = v, at = waiting.get(v.id)
    if (t) { Object.assign(t, live); t.paint(); continue }
    const n = addToken({ ...v, ...seat(v) }); if (at) { waiting.delete(v.id); [n.x, n.y] = cellAt(...at, n.size); n.seat() }
    if (ready && !players) touch() // su lugar se guarda, para que los jugadores lo vean en el mismo
  }
  state.tokens.sort((a, b) => f.tokens.findIndex(v => v.id === a.id) - f.tokens.findIndex(v => v.id === b.id)); look()
}
async function open() {
  const board = await fetch('tablero', { cache: 'no-store' }); if (!board.ok || board.status === 204) { if (!ready && !players && state.tokens.length) touch(); return redraw() }
  const s = load(await board.text()), c = s.cue, known = new Set(s.tokens.map(t => t.id)), placed = state.tokens.filter(t => known.has(t.id))
  for (const t of state.tokens) if (!known.has(t.id)) { Object.assign(t, seat(t, placed)); placed.push(t); t.seat(); if (!players) touch() } // entraron con el tablero cerrado
  for (const t of state.tokens) { fit(t); t.seat() }
  look(); if (players && c && c.n !== cue) { if (cue || Date.now() - c.n < 5000) showCue(c); cue = c.n }
}
await pull(); await open(); cue ||= 1; ready = true
sync(); tell()
setInterval(() => pull().then(() => { if (lost) { lost = false; say('') } }).catch(() => { lost = true; say('Se perdió la conexión con Ygdrasil') }), 700)
let sending = false
// ponytail: guarda el tablero completo, con imagen; si pesa mucho, separar las imágenes en archivos.
async function push() {
  tell(); if (sending || saved.at === seen || performance.now() - saved.at < 600) return
  sending = true; const at = saved.at
  try { await post('tablero', save()); seen = at } catch { say('No se pudo guardar el tablero. Se volverá a intentar') } finally { sending = false }
}
if (!players) setInterval(push, 300)
