// Herramientas, menús y atajos del tablero.
import * as T from 'three'
import { passes, feet, area, reach, place, footprint } from './rules.js'
import { q, $, state, view, say, isDm, cellsOf, fit, renderer, setMap, wallGroup, paintCells, look, redraw, hits, guide, addProp, dropProp, addToken, touch, showCue, cueView, save, load, mark, undo, setView, setQuality } from './scene.js'

const TOOLS = { mover: ['Mover', 'v'], medir: ['Medir', 'm'], area: ['Área', 'a'], pared: ['Pared', 'w'], puerta: ['Puerta', 'p'], ventana: ['Ventana', 'e'], cuarto: ['Cuarto', 'r'], terreno: ['Terreno', 't'], zona: ['Zona', 'z'], niebla: ['Niebla', 'n'], mapa: ['Mapa', 'g'], senalar: ['Señalar', 's'] }
const DRAWS = ['pared', 'puerta', 'ventana', 'cuarto'], BOXES = ['terreno', 'zona']
let MARKS = ['Agarrado', 'Asustado', 'Aturdido', 'Cegado', 'Derribado', 'Envenenado', 'Hechizado', 'Inconsciente', 'Invisible', 'Paralizado', 'Apresado', 'Concentrado']
/** Dentro de la app, daño, estados, ocultar y turno se le piden al combate. */
export const link = { act: null, conditions(list) { MARKS = list } }
const picked = new Set(), panel = q.has('panel') // fichas que se mueven juntas; con panel, los botones y opciones los pone la app
export const forget = t => { picked.delete(t) }
let tool = 'mover', drag = null, painting = false, zoneCells = new Set()
const el = renderer.domElement, ray = new T.Raycaster(), floor = new T.Plane(new T.Vector3(0, 1, 0), 0), hit = new T.Vector3
const aim = e => ray.setFromCamera(new T.Vector2(e.clientX / innerWidth * 2 - 1, 1 - e.clientY / innerHeight * 2), view.camera)
const key = (x, y) => y * state.cols + x, mid = (c, size = 1) => [c % state.cols + size / 2, Math.floor(c / state.cols) + size / 2], spread = (cells, size) => new Set([...cells].flatMap(c => footprint(c % state.cols, Math.floor(c / state.cols), size, state.cols)))
function cell(e) { aim(e); ray.ray.intersectPlane(floor, hit); return [T.MathUtils.clamp(Math.floor(hit.x), 0, state.cols - 1), T.MathUtils.clamp(Math.floor(hit.z), 0, state.rows - 1)] }
const corner = e => { cell(e); return [T.MathUtils.clamp(Math.round(hit.x), 0, state.cols), T.MathUtils.clamp(Math.round(hit.z), 0, state.rows)] }
const shown = o => { while (o) { if (!o.visible) return false; o = o.parent } return true }
const under = e => { aim(e); return ray.intersectObjects(hits, false).find(h => shown(h.object))?.object.userData.t }
const wallAt = e => { aim(e); const m = ray.intersectObjects(wallGroup.children).find(h => h.object.visible); if (m) return m.object.userData.w; cell(e) // las trazadas son delgadas: se busca cerca
  return state.walls.find(w => { const ex = w.x2 - w.x1, ey = w.y2 - w.y1, t = T.MathUtils.clamp(((hit.x - w.x1) * ex + (hit.z - w.y1) * ey) / (ex * ex + ey * ey), 0, 1); return (isDm() || !w.flat) && Math.hypot(hit.x - w.x1 - ex * t, hit.z - w.y1 - ey * t) < .25 }) }
const rect = (a, b) => { const out = new Set(); for (let y = Math.min(a[1], b[1]); y <= Math.max(a[1], b[1]); y++) for (let x = Math.min(a[0], b[0]); x <= Math.max(a[0], b[0]); x++) out.add(key(x, y)); return out }
const inZone = () => state.tokens.filter(t => t.hp > 0 && t.mesh.visible && cellsOf(t).some(c => zoneCells.has(c)))

export function pick(t) {
  tool = t; zoneCells = new Set(); picked.clear(); guide(); paintCells([]); closeMenu()
  for (const b of document.querySelectorAll('[data-t]')) b.classList.toggle('on', b.dataset.t === t)
  for (const o of document.querySelectorAll('[data-for]')) o.hidden = !o.dataset.for.split(' ').includes(t)
  $('dmg').hidden = true; $('options').hidden = panel || ['mover', 'medir', 'senalar'].includes(t)
}
el.addEventListener('pointerdown', e => {
  closeMenu(); if (!e.isPrimary || view.ro) return
  if (e.button === 2) { drag = { menu: [e.clientX, e.clientY] }; return }
  if (e.button) return
  if (tool === 'mover') {
    const t = under(e)
    if (t && e.shiftKey && !t.prop) { if (!picked.delete(t)) picked.add(t); view.controls.enabled = false; painting = true; showPicked(); return say(picked.size ? `${picked.size} se mueven juntos` : '') }
    if (!t && picked.size) { picked.clear(); showPicked() }
    if (t && !t.prop && link.act) link.act({ kind: 'select', ids: [t.id] })
    if (t) { // se agarra de donde está el puntero: una grande no brinca a su esquina, ni una que vuela a la casilla de atrás
      const team = (picked.has(t) ? [t, ...[...picked].filter(o => o !== t)] : [t]).map(t => ({ t, from: [t.x, t.y], ways: t.prop ? null : reach([t.x, t.y], state.cols, state.rows, state.walls, state.rough, t.size) }))
      drag = { t, from: cell(e), team }; view.controls.enabled = false; const { ways } = team[0]
      if (ways) paintCells([{ cells: spread([...ways.cost].filter(([, c]) => c <= t.speed).map(([c]) => c), t.size), color: 0x3f7fbf }]); return }
    const w = wallAt(e); if (!w?.door || w.secret && !w.open && !isDm()) return
    view.controls.enabled = false; painting = true; if (w.locked) return say('Está cerrada con llave')
    mark(); w.open = !w.open; redraw(); say(w.open ? 'Puerta abierta' : 'Puerta cerrada'); return
  }
  view.controls.enabled = tool === 'mapa'; if (tool === 'mapa') return
  if (tool === 'senalar') { cell(e); state.cue = { kind: 'punto', x: hit.x, y: hit.z, n: Date.now() }; touch(); showCue(state.cue); painting = true; return }
  if (tool === 'niebla') { mark(); painting = true; brush(e) } else drag = { from: DRAWS.includes(tool) ? corner(e) : cell(e) }
}, true)
const showPicked = () => paintCells([{ cells: [...picked].flatMap(cellsOf), color: 0xffc46b }])
function brush(e) { const [x, y] = cell(e), show = $('fogmode').value === 'revelar'; for (let j = -1; j <= 1; j++) for (let i = -1; i <= 1; i++) if (x + i >= 0 && x + i < state.cols && y + j >= 0 && y + j < state.rows) state.explored[show ? 'add' : 'delete'](key(x + i, y + j)); look() }
addEventListener('pointermove', e => {
  if (painting && tool === 'niebla') return brush(e)
  if (!drag?.from) return
  if (DRAWS.includes(tool)) { const [a, b] = drag.from, [c, d] = drag.to = corner(e); return guide(tool === 'cuarto' ? [[a, b], [c, b], [c, d], [a, d], [a, b]] : [[a, b], [c, d]]) }
  const to = drag.to = cell(e), say2 = ft => `${ft} pies (${(ft * .3).toFixed(1)} m)`
  if (BOXES.includes(tool)) { const cells = rect(drag.from, to); return paintCells([{ cells, color: tool === 'zona' ? 0xa855c7 : 0x8a6f2a }]) }
  if (tool === 'area') { zoneCells = area($('shape').value, drag.from, to, state.cols, state.rows, state.walls); paintCells([{ cells: zoneCells, color: 0xdc7f5f }]); $('dmg').hidden = false; const n = inZone(); return say(`${$('shape').value} de ${say2(feet(drag.from, to))}: ${n.map(t => t.name).join(', ') || 'nadie'}`) }
  if (tool === 'medir') { const wall = !passes(drag.from, to, state.walls); guide([mid(key(...drag.from)), mid(key(...to))], wall); return say(say2(feet(drag.from, to)) + (wall ? ' · hay pared en medio' : '')) }
  // Las que van juntas guardan su formación: si una topa con la orilla, se detienen todas.
  const { t, team } = drag, slide = (d, axis, max) => T.MathUtils.clamp(d, Math.max(...team.map(m => -m.from[axis])), Math.min(...team.map(m => max - m.t.size - m.from[axis])))
  const dx = slide(to[0] - drag.from[0], 0, state.cols), dy = slide(to[1] - drag.from[1], 1, state.rows); drag.by = [dx, dy]
  for (const m of team) { m.to = [m.from[0] + dx, m.from[1] + dy]; m.t.seat(...m.to, .25); if (m.ways) { m.path = m.ways.to(key(...m.to)); m.cost = m.ways.cost.get(key(...m.to)) } }
  if (t.prop) return say(t.name)
  const [{ path, cost, from, to: end }, ...rest] = team, far = cost > t.speed, short = rest.filter(m => !m.path || m.cost > m.t.speed).map(m => m.t.name)
  guide(path ? path.map(c => mid(c, t.size)) : [mid(key(...from), t.size), mid(key(...end), t.size)], !path || far)
  say(`${t.name}: ${path ? say2(cost) + (far ? ' · pasa su velocidad' : '') : 'no hay paso a pie'}${short.length ? ` · no alcanzan: ${short.join(', ')}` : ''}`)
})
function drop(e) {
  const d = drag; drag = null; view.controls.enabled = true
  if (d?.menu) { if (e.type === 'pointerup' && Math.hypot(e.clientX - d.menu[0], e.clientY - d.menu[1]) < 6) openMenu(e); return }
  if (painting) { painting = false; return }
  if (!d?.from) return
  if (d.t) {
    const ok = e.type === 'pointerup' && d.by && (d.by[0] || d.by[1]); if (ok) { mark(); for (const m of d.team) [m.t.x, m.t.y] = m.to }
    for (const m of d.team) m.t.seat(); guide(); showPicked(); if (!ok) return
    look(); if (d.t.prop) return
    const news = []; for (const { t, path, from } of d.team) { // por dónde pasó, sin contar donde ya estaba
      const old = new Set(footprint(...from, t.size, state.cols)), steps = [...spread(path ?? [key(t.x, t.y)], t.size)].filter(c => !old.has(c)), zones = state.zones.filter(z => steps.some(c => z.cells.has(c)))
      if (zones.length) news.push(`${t.name} entró en ${zones.map(z => '«' + z.name + '»').join(', ')}`)
    }
    if (news.length) alertDm(news.join(' · '))
    return
  }
  if (d.to && DRAWS.includes(tool) && String(d.from) !== String(d.to)) {
    const [a, b] = d.from, [c, f] = d.to, flat = $('style').value === 'trazo' && { flat: true }, sides = tool === 'cuarto' ? [[a, b, c, b], [c, b, c, f], [c, f, a, f], [a, f, a, b]].filter(s => s[0] !== s[2] || s[1] !== s[3]) : [[a, b, c, f]]
    mark(); for (const [x1, y1, x2, y2] of sides) state.walls = place(state.walls, { x1, y1, x2, y2, ...flat, ...(tool === 'puerta' && { door: true, open: false }), ...(tool === 'ventana' && { window: true }) })
    redraw()
  }
  if (BOXES.includes(tool)) {
    mark(); const cells = rect(d.from, d.to ?? d.from), erase = $('boxmode').value === 'quitar'
    if (tool === 'terreno') for (const c of cells) state.rough[erase ? 'delete' : 'add'](c)
    else if (erase) state.zones = state.zones.filter(z => ![...cells].some(c => z.cells.has(c)))
    else state.zones.push({ name: $('zonename').value.trim() || 'Zona ' + (state.zones.length + 1), cells })
    paintCells([]); redraw()
  }
  if (tool !== 'medir' && tool !== 'area') guide()
}
addEventListener('pointerup', drop); addEventListener('pointercancel', drop)
function alertDm(text) { if (isDm()) { $('alert').textContent = text; $('alert').hidden = false } }
$('alert').onclick = () => { $('alert').hidden = true }

// ---- Menú de la ficha, la pared o el objeto
function closeMenu() { $('menu').hidden = true }
function openMenu(e) {
  if (!isDm()) return
  const t = under(e), w = t ? null : wallAt(e), box = $('menu'); if (!t && !w) return
  const act = fn => () => { if (fn.app && link.act) return link.act(fn.app()); mark(); fn(); if (t) { fit(t); t.seat(); t.paint?.() } redraw() }
  const button = (text, fn, on) => { const b = document.createElement('button'); b.textContent = text; b.classList.toggle('on', !!on); b.onclick = () => { act(fn)(); closeMenu() }; return b }
  const choose = (text, options, value, set) => { const l = document.createElement('label'), s = document.createElement('select'); l.append(text, s); for (const [v, name] of options) s.add(new Option(name, v, false, String(v) === String(value))); s.onchange = () => act(() => set(s.value))(); return l }
  const row = (...x) => { const d = document.createElement('div'); d.className = 'row'; d.append(...x); return d }, title = s => { const h = document.createElement('b'); h.textContent = s; return h }, sizes = [[1, 'Mediana (1)'], [2, 'Grande (2)'], [3, 'Enorme (3)'], [4, 'Gargantuesca (4)']]
  if (t && !t.prop) {
    const n = Object.assign(document.createElement('input'), { type: 'number', min: 0, value: 5 }), amount = () => Math.max(0, Math.floor(n.valueAsNumber || 0)), hp = k => Object.assign(() => { t.hp = T.MathUtils.clamp(t.hp + k * amount(), 0, t.max) }, { app: () => ({ kind: 'hp', ids: [t.id], amount: k * amount() }) })
    const marks = row(...MARKS.map(m => { const b = document.createElement('button'); b.textContent = m; b.classList.toggle('on', t.marks.includes(m)); b.onclick = () => { b.classList.toggle('on'); act(Object.assign(() => { t.marks = t.marks.includes(m) ? t.marks.filter(x => x !== m) : [...t.marks, m] }, { app: () => ({ kind: 'mark', ids: [t.id], text: m }) }))() }; return b })); marks.classList.add('small')
    box.replaceChildren(title(`${t.name} · ${t.hp}/${t.max} PG`), row(n, button('Daño', hp(-1)), button('Curar', hp(1))), row(button(t.hidden ? 'Mostrar a jugadores' : 'Ocultar a jugadores', Object.assign(() => { t.hidden = !t.hidden }, { app: () => ({ kind: 'hidden', ids: [t.id] }) }), t.hidden)),
      choose('Luz', [[0, 'Ninguna'], [5, 'Vela (5 pies)'], [20, 'Antorcha (20 pies)'], [30, 'Linterna (30 pies)']], t.light, v => { t.light = +v }), choose('Visión en la oscuridad', [[0, 'No tiene'], [60, '60 pies'], [120, '120 pies']], t.dark, v => { t.dark = +v }),
      choose('Altura', [0, 5, 10, 20, 30, 60, 90, 120].map(v => [v, v ? v + ' pies' : 'En el piso']), t.up, v => { t.up = +v }), choose('Tamaño', sizes, t.size, v => { t.size = +v }), title('Estados'), marks)
  } else if (t) {
    box.replaceChildren(title(t.name), choose('Tamaño', sizes.map(([n]) => [n, n + (n > 1 ? ' casillas' : ' casilla')]), t.size, v => { t.size = +v }), row(button('Girar', () => { t.turn = (t.turn + 1) % 8 }), button('Duplicar', () => { const { id, name, src, x, y, size, turn } = t; addProp({ id: crypto.randomUUID(), name, src, x: Math.min(x + size, state.cols - 1), y, size, turn }) }), button('Quitar', () => dropProp(t))))
  } else {
    const kind = w.door ? 'puerta' : w.window ? 'ventana' : 'pared', set = v => { delete w.door; delete w.window; delete w.open; delete w.locked; delete w.secret; delete w.oneway; if (v === 'puerta') Object.assign(w, { door: true, open: false }); if (v === 'ventana') w.window = true }
    box.replaceChildren(title(kind[0].toUpperCase() + kind.slice(1)), choose('Es', [['pared', 'Pared'], ['puerta', 'Puerta'], ['ventana', 'Ventana']], kind, v => { set(v); setTimeout(closeMenu) }), choose('Se ve', [['', 'Levantada'], ['1', 'Trazo sobre el mapa']], w.flat ? '1' : '', v => { if (v) w.flat = true; else delete w.flat }),
      ...(kind === 'pared' ? [choose('Tapa la vista', [[0, 'De los dos lados'], [1, 'De uno: se ve hacia la flecha'], [-1, 'Del otro: flecha al revés']], w.oneway || 0, v => { if (+v) w.oneway = +v; else delete w.oneway })] : []), ...(w.door ? [row(button(w.locked ? 'Quitar llave' : 'Cerrar con llave', () => { w.locked = !w.locked; if (w.locked) w.open = false }, w.locked), button(w.secret ? 'Ya no es secreta' : 'Hacer secreta', () => { w.secret = !w.secret }, w.secret))] : []), row(button('Borrar', () => { state.walls = state.walls.filter(x => x !== w) })))
  }
  box.hidden = false; box.style.left = Math.min(e.clientX, innerWidth - box.offsetWidth - 8) + 'px'; box.style.top = Math.max(8, Math.min(e.clientY, innerHeight - box.offsetHeight - 8)) + 'px'
}
el.addEventListener('contextmenu', e => { e.preventDefault(); if (e.pointerType === 'touch') openMenu(e) })

// ---- Barras
for (const [id, [name, k]] of Object.entries(TOOLS)) { const b = document.createElement('button'); b.dataset.t = id; b.textContent = name; b.title = `${name} (${k.toUpperCase()})`; b.onclick = () => pick(id); $('tools').append(b) }
function hurt(half) {
  const n = Math.floor(($('n').valueAsNumber || 0) / (half ? 2 : 1)), who = inZone(); if (n <= 0 || !who.length) return
  if (link.act) link.act({ kind: 'hp', ids: who.map(t => t.id), amount: -($('n').valueAsNumber || 0), half }); else { mark(); for (const t of who) { t.hp = Math.max(0, t.hp - n); t.paint() } }
  look(); say(`-${n} a ${who.map(t => t.name).join(', ')}`); zoneCells = new Set(); paintCells([]); $('dmg').hidden = true
}
$('full').onclick = () => hurt(false); $('half').onclick = () => hurt(true)
export function sync() { $('as').replaceChildren(new Option('Vista del DM', 'dm'), new Option('Vista del grupo', 'grupo'), ...state.tokens.filter(t => t.pc).map(t => new Option('Ve ' + t.name, t.id))); $('as').value = view.as; $('night').classList.toggle('on', state.night); $('sight').value = state.sight; $('grid').checked = state.grid; for (const k of ['width', 'x', 'y']) { $('map-' + k).disabled = !state.map; $('map-' + k).value = state.map?.[k] ?? '' } }
$('as').onchange = e => { view.as = e.target.value; pick('mover'); $('tools').hidden = !isDm(); for (const t of state.tokens) t.paint(); redraw(); e.target.blur() }
$('night').onclick = () => { mark(); state.night = !state.night; look(); sync() }
$('sight').onchange = e => { mark(); state.sight = T.MathUtils.clamp(e.target.valueAsNumber || 12, 1, 60); look(); sync() }
$('grid').onchange = e => { state.grid = e.target.checked; touch(); look() }
for (const k of ['width', 'x', 'y']) $('map-' + k).oninput = e => { const v = e.target.valueAsNumber; if (state.map && Number.isFinite(v) && (k !== 'width' || v >= 2)) touch(), setMap({ ...state.map, [k]: T.MathUtils.clamp(v, k === 'width' ? 2 : -20, 120) }) }
$('pull').onclick = () => { state.cue = cueView(); touch(); say('Los jugadores ven lo mismo que tú') }; $('undo').onclick = () => { undo(); sync() }; $('view').onclick = () => setView(!view.is3d); $('quality').onchange = e => setQuality(e.target.value === 'alta')
$('fogall').onclick = () => { mark(); for (let c = 0; c < state.cols * state.rows; c++) state.explored.add(c); look() }; $('fognone').onclick = () => { mark(); state.explored.clear(); look() }
$('next').onclick = () => {
  if (link.act) return link.act({ kind: 'next' }); const l = state.tokens, i = l.findIndex(t => t.id === state.active), t = l.map((_, k) => l[(i + 1 + k) % l.length]).find(t => t.hp); if (!t) return
  mark(); state.active = t.id; look(); say(t.mesh.visible ? 'Turno de ' + t.name : 'Turno de alguien oculto')
}
// Los archivos entran como data URL para que se guarden dentro del tablero.
const loaders = {}
/** Trae lo que se eligió con el selector de Ygdrasil; el del navegador no siempre abre dentro de la app. */
export async function takeFile(id) {
  const res = await fetch('archivo', { cache: 'no-store' }); if (!res.ok) return say(res.status === 413 ? 'Ese archivo pesa más de 40 MB' : 'No se pudo leer ese archivo')
  const r = new FileReader; r.onload = () => loaders[id](r.result, decodeURIComponent(res.headers.get('X-Name') || '')); r.readAsDataURL(await res.blob())
}
const pickFile = (id, fn) => { loaders[id] = fn; $(id).onclick = e => { if (link.act) { e.preventDefault(); link.act({ kind: 'pick', text: id }) } }; $(id).onchange = e => { const f = e.target.files[0]; e.target.value = ''; if (!f) return; const r = new FileReader; r.onload = () => fn(r.result, f.name.replace(/\.[^.]+$/, '')); r.onerror = () => say('No se pudo leer ese archivo'); r.readAsDataURL(f) } }
pickFile('file', src => { mark(); setMap({ src, width: 30, x: 0, y: 0 }, ok => { sync(); if (ok === false) return; setView(view.is3d); say('Ajusta cuántas casillas mide de ancho hasta que la cuadrícula coincida') }) })
pickFile('model', (src, name) => { mark(); addProp({ id: crypto.randomUUID(), name, src, x: Math.floor(view.controls.target.x), y: Math.floor(view.controls.target.z) }) })
addEventListener('keydown', e => {
  if (view.ro) return
  if (e.ctrlKey && e.key.toLowerCase() === 'z') { e.preventDefault(); undo(); return sync() }
  // Los demás atajos son de la app (Ctrl+K, Alt+↓…); con el mapa enfocado las teclas no le llegan solas.
  if (link.act && (e.ctrlKey || e.altKey || /^F\d+$/.test(e.key)) && !['Control', 'Alt', 'Shift', 'AltGraph'].includes(e.key) && !(e.target.closest('input') && /^[acvxy]$/i.test(e.key))) { e.preventDefault(); return link.act({ kind: 'key', text: e.key, ids: ['ctrl', 'shift', 'alt'].filter(k => e[k + 'Key']) }) }
  if (e.key === 'Escape' && !$('menu').hidden) { closeMenu(); document.activeElement?.blur(); return }
  if (e.target.closest('input,select') || e.ctrlKey || e.altKey || e.metaKey) return
  if (e.key === 'Escape') { picked.clear(); return pick('mover') }
  const t = isDm() && Object.keys(TOOLS).find(k => TOOLS[k][1] === e.key.toLowerCase()); if (t) pick(t)
})

// ---- Lo que usa la app: sus propios controles en lugar de las barras, y lo que se arrastra desde su lista.
/** Cómo están las opciones; la app las dibuja con su estilo y las cambia con [setOption]. */
export const options = () => ({ tool, view3d: view.is3d, night: state.night, grid: state.grid, sight: state.sight, map: !!state.map, width: state.map?.width ?? 0, x: state.map?.x ?? 0, y: state.map?.y ?? 0,
  shape: $('shape').value, style: $('style').value, boxmode: $('boxmode').value, zonename: $('zonename').value, fogmode: $('fogmode').value })
export function setOption(id, value) { const o = $(id); if (o.type === 'checkbox') o.checked = value; else o.value = value; o.dispatchEvent(new Event('input')); o.dispatchEvent(new Event('change')) }
/** Casilla bajo un punto del mapa dado en fracciones (0 a 1), para que dé igual la escala de la pantalla. */
export const cellAt = (u, v, size = 1) => { const [x, y] = cell({ clientX: u * innerWidth, clientY: v * innerHeight }); return [Math.max(0, Math.min(x, state.cols - size)), Math.max(0, Math.min(y, state.rows - size))] }
/** Dónde caería lo que se trae de la lista; sin lugar, se quita la marca. */
export function preview(at, size = 1, name = '') { paintCells(at ? [{ cells: footprint(...at, size, state.cols), color: 0xffc46b }] : []); say(name) }
