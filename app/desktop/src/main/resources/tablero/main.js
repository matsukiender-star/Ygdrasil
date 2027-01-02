// Arranque: dentro de la app (?app) usa el combate; suelto, una pelea de muestra.
import { q, state, view, start, setView, save, load, look, redraw, addToken, addProp, setMap } from './scene.js'
import { pick, sync } from './tools.js'
import { place } from './rules.js'
import './select.js'

start(); pick('mover')
if (q.has('app')) await import('./link.js')
else {
  for (let i = 0; i < +(q.get('n') || 20); i++) addToken({ id: 't' + i, name: ['Kael', 'Nyra', 'Sumi', 'Odo', 'Vex'][i] ?? 'Bandido ' + (i - 4), pc: i < 5, hp: 11 - i % 6, max: 11, x: i < 5 ? 3 + i : 14 + (i * 3) % 17, y: i < 5 ? 14 : 5 + (i * 5) % 17 })
  state.active = 't0'; redraw()
}
sync()
if (q.has('mapa')) { // demostración: imagen trazada, cuarto levantado, modelo importado
  const room = (x1, y1, x2, y2, flat) => { for (const [a, b, c, d] of [[x1, y1, x2, y1], [x2, y1, x2, y2], [x2, y2, x1, y2], [x1, y2, x1, y1]]) state.walls = place(state.walls, { x1: a, y1: b, x2: c, y2: d, ...(flat && { flat }) }) }
  room(4, 6, 14, 16, true); room(18, 8, 27, 20)
  for (const w of [{ x1: 14, y1: 10, x2: 14, y2: 12, door: true, open: false }, { x1: 8, y1: 16, x2: 10, y2: 16, window: true }, { x1: 18, y1: 13, x2: 18, y2: 15, door: true, open: false }]) state.walls = place(state.walls, w)
  state.tokens.forEach((t, i) => { if (t.pc) { t.x = 6 + i; t.y = 11; t.seat() } }); state.explored.clear(); setMap({ src: 'mapa-prueba.jpg', width: 40, x: 0, y: 0 }, sync); addProp({ id: 'caja', name: 'Caja', src: 'caja.glb', x: 7, y: 8, size: 2 })
}
