// Une el tablero con el combate abierto en Ygdrasil (BoardServer.kt). Rutas relativas: la dirección ya trae la llave.
import { state, addToken, dropToken, load, save, saved, look, redraw, say, showCue, view, q } from './scene.js'
import { link, pick, sync, takeFile } from './tools.js'

state.linked = true
const players = q.has('jugadores') // su ventana solo mira
if (players) { view.as = 'grupo'; view.ro = true; for (const id of ['tools', 'as', 'night', 'next', 'undo', 'pull', 'info']) document.getElementById(id).hidden = true } else document.getElementById('pull').hidden = false
if (q.has('panel')) for (const id of ['top', 'tools', 'info']) document.getElementById(id).style.display = 'none' // los botones los pone la app
window.ygdrasil = { pick, file: takeFile, press: id => document.getElementById(id).click() }
addEventListener('pagehide', () => { if (!players && saved.at !== seen) navigator.sendBeacon('tablero', save()) })
let last = '', seen = 0, lost = false, rev = null, cue = 0
const post = (path, body) => fetch(path, { method: 'POST', body }).then(r => { if (!r.ok) throw new Error(r.status); return r })
link.act = a => post('accion', JSON.stringify(a)).then(pull).catch(() => say('Ygdrasil no recibió el cambio'))
function seat(t) { // lugar libre: los PJ a la izquierda, los demás a la derecha
  const used = new Set(state.tokens.map(o => o.x + ',' + o.y)), from = t.pc ? 2 : Math.floor(state.cols / 2)
  for (let x = from; x < state.cols; x += t.size) for (let y = 2; y <= state.rows - t.size - 1; y += t.size) if (!used.has(x + ',' + y)) return { x, y }
  return { x: 0, y: 0 }
}
async function pull() {
  const r = await fetch('estado', { cache: 'no-store' }); if (!r.ok) return; const text = await r.text()
  if (text !== last) { last = text; apply(text) }
  const now = r.headers.get('X-Rev'); if (players && rev !== null && now !== rev) await open(); rev = now
}
function apply(text) {
  const f = JSON.parse(text); link.conditions(f.conditions); state.active = f.active
  for (const t of [...state.tokens]) if (!f.tokens.some(v => v.id === t.id)) dropToken(t)
  for (const v of f.tokens) {
    const t = state.tokens.find(t => t.id === v.id), { size, ...live } = v
    if (!t) addToken({ ...v, ...seat(v) }); else { Object.assign(t, live); t.paint() }
  }
  state.tokens.sort((a, b) => f.tokens.findIndex(v => v.id === a.id) - f.tokens.findIndex(v => v.id === b.id)); look()
}
async function open() {
  const board = await fetch('tablero', { cache: 'no-store' }); if (!board.ok || board.status === 204) return redraw()
  const c = load(await board.text()); if (players && c && c.n !== cue) { if (cue || Date.now() - c.n < 5000) showCue(c); cue = c.n }
}
await pull(); await open(); cue ||= 1
sync()
setInterval(() => pull().then(() => { if (lost) { lost = false; say('') } }).catch(() => { lost = true; say('Se perdió la conexión con Ygdrasil') }), 700)
let sending = false
// ponytail: guarda el tablero completo, con imagen; si pesa mucho, separar las imágenes en archivos.
async function push() {
  if (sending || saved.at === seen || performance.now() - saved.at < 600) return
  sending = true; const at = saved.at
  try { await post('tablero', save()); seen = at } catch { say('No se pudo guardar el tablero. Se volverá a intentar') } finally { sending = false }
}
if (!players) setInterval(push, 300)
