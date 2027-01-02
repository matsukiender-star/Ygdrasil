// Estado y dibujo del tablero. Las reglas están en rules.js; los clics y menús, en tools.js.
import * as T from 'three'
import { MapControls } from './MapControls.js'
import { GLTFLoader } from './loaders/GLTFLoader.js'
import { footprint, outline, sight } from './rules.js'

export const q = new URLSearchParams(location.search), $ = id => document.getElementById(id)
// Las fichas llevan los campos de Combatant; lo demás es lo que agrega el tablero. Distancias en pies, posiciones en casillas.
export const state = {
  cols: 40, rows: 28, night: false, sight: 12, grid: true, map: null, // map = { src, width, x, y } en casillas
  tokens: [], active: null, linked: false, // linked: dentro de la app, el combate manda en PG, estados, ocultos y turno
  cue: null, walls: [], rough: new Set(), zones: [], explored: new Set(), props: [],
}
export const view = { is3d: false, high: true, as: 'dm', camera: null, controls: null } // as: 'dm', 'grupo' o el id de un personaje
export const say = s => { $('note').textContent = s }
export const isDm = () => view.as === 'dm'
export const cellsOf = t => footprint(t.x, t.y, t.size, state.cols)
/** Deja la ficha u objeto entero dentro del mapa. */
export const fit = t => { t.x = Math.max(0, Math.min(t.x, state.cols - t.size)); t.y = Math.max(0, Math.min(t.y, state.rows - t.size)) }

/** Sin WebGL no hay mapa: se dice, en vez de dejar botones que no responden. */
const startWebGL = () => {
  try { return new T.WebGLRenderer({ antialias: true }) } catch (e) {
    const p = document.createElement('p'); p.style.padding = '16px'; p.textContent = 'Esta computadora no puede dibujar el mapa: le falta WebGL 2. Suele arreglarse al actualizar los controladores de la tarjeta gráfica. La pelea se puede llevar igual con los paneles.'
    document.body.replaceChildren(p); throw e
  }
}
export const renderer = startWebGL()
renderer.setPixelRatio(Math.min(devicePixelRatio, 2)); renderer.shadowMap.enabled = true; document.body.prepend(renderer.domElement)
const scene = new T.Scene()
/** Alrededor del mapa va el fondo del tema de la app (tema.css). */
export const backdrop = () => { scene.background = new T.Color(getComputedStyle(document.documentElement).getPropertyValue('--bg').trim() || '#141414') }; backdrop()
const sky = new T.HemisphereLight(0xffffff, 0x665544, 1.8), sun = new T.DirectionalLight(0xffe2c0, 2); sun.shadow.mapSize.set(2048, 2048); scene.add(sky, sun, sun.target)
function canvasTexture(w, h, draw) {
  const c = document.createElement('canvas'); c.width = w; c.height = h; draw(c.getContext('2d'), w, h)
  const t = new T.CanvasTexture(c); t.colorSpace = T.SRGBColorSpace; t.anisotropy = 8; return t
}
const flatPlane = (w, h, mat, order, y) => { const m = new T.Mesh(new T.PlaneGeometry(w, h), mat); m.rotation.x = -Math.PI / 2; m.position.set(w / 2, y, h / 2); m.renderOrder = order; scene.add(m); return m }

// ---- Piso, imagen del mapa, cuadrícula y niebla: se rehacen si cambia el tamaño del tablero.
const FP = 16, fogC = document.createElement('canvas'), fg = fogC.getContext('2d'), litC = document.createElement('canvas'), lg = litC.getContext('2d')
let ground, picture, grid, fog, fogTex, marks
function sizeBoard() {
  for (const m of [ground, grid, fog, marks]) if (m) { scene.remove(m); m.geometry.dispose(); m.material.map?.dispose(); m.material.dispose() }
  const { cols: C, rows: R } = state
  ground = flatPlane(C, R, new T.MeshStandardMaterial({ color: 0x4a4640 }), 0, 0); ground.receiveShadow = true
  const pts = []; for (let x = 0; x <= C; x++) pts.push(x, 0, 0, x, 0, R); for (let y = 0; y <= R; y++) pts.push(0, 0, y, C, 0, y)
  grid = new T.LineSegments(new T.BufferGeometry().setAttribute('position', new T.Float32BufferAttribute(pts, 3)), new T.LineBasicMaterial({ color: 0, transparent: true, opacity: .35 })); grid.position.y = .015; scene.add(grid)
  fogC.width = litC.width = C * FP; fogC.height = litC.height = R * FP; fogTex = new T.CanvasTexture(fogC); fogTex.colorSpace = T.SRGBColorSpace
  fog = flatPlane(C, R, new T.MeshBasicMaterial({ map: fogTex, transparent: true, depthTest: false }), 5, .02)
  marks = new T.InstancedMesh(new T.PlaneGeometry(.94, .94).rotateX(-Math.PI / 2), new T.MeshBasicMaterial({ transparent: true, opacity: .42, depthTest: false }), C * R * 2); marks.renderOrder = 5.5; marks.frustumCulled = false; scene.add(marks)
  const s = Math.max(C, R) * .7; sun.position.set(C * .3, 30, R * .15); sun.target.position.set(C / 2, 0, R / 2); Object.assign(sun.shadow.camera, { left: -s, right: s, top: s, bottom: -s, far: 60 + s }); sun.shadow.camera.updateProjectionMatrix()
}
/** Cambia el tamaño sin perder lo pintado por casilla. */
function resizeBoard(cols, rows) {
  const old = state.cols, move = set => new Set([...set].map(c => [c % old, Math.floor(c / old)]).filter(([x, y]) => x < cols && y < rows).map(([x, y]) => y * cols + x))
  state.explored = move(state.explored); state.rough = move(state.rough); for (const z of state.zones) z.cells = move(z.cells)
  state.cols = cols; state.rows = rows; sizeBoard(); for (const t of [...state.tokens, ...state.props]) { fit(t); t.seat() } // un mapa más chico no deja a nadie afuera
  if (view.camera) setView(view.is3d)
}
let pictureSrc = null, pictureRatio = 1
/** La imagen ocupa [width] casillas de ancho y se recorre [x, y] hasta que su cuadrícula coincida con la nuestra. */
export function setMap(map, done) {
  const before = state.map; state.map = map
  const show = () => {
    picture.visible = true; const w = state.map.width, h = w * pictureRatio; picture.scale.set(w, h, 1); picture.position.set(state.map.x + w / 2, .01, state.map.y + h / 2)
    const C = Math.min(120, Math.max(5, Math.ceil(w + state.map.x - .01))), R = Math.min(120, Math.max(5, Math.ceil(h + state.map.y - .01))); if (C !== state.cols || R !== state.rows) resizeBoard(C, R)
    redraw(); done?.()
  }
  if (!map) { if (picture) picture.visible = false; return }
  picture ??= flatPlane(1, 1, new T.MeshStandardMaterial(), 0, .01); picture.receiveShadow = true
  if (map.src === pictureSrc) return show()
  new T.TextureLoader().load(map.src, t => { t.colorSpace = T.SRGBColorSpace; t.anisotropy = 8; picture.material.map?.dispose(); picture.material.map = t; picture.material.needsUpdate = true; pictureSrc = map.src; pictureRatio = t.image.height / t.image.width; show() }, undefined, () => { state.map = before?.src === pictureSrc ? before : null; done?.(false); say('No se pudo abrir esa imagen') })
}

// ---- Paredes
export const wallGroup = new T.Group(); scene.add(wallGroup)
const mat = (color, more) => new T.MeshStandardMaterial({ color, ...more }), ghost = m => { const g = m.clone(); g.transparent = true; g.opacity = .22; g.depthWrite = false; return g }
const mats = { wall: mat(0x8a7d70), door: mat(0xb06a2c), locked: mat(0x8f3f3a), secret: mat(0x8e6bb0), oneway: mat(0x5f9a5a), window: mat(0x58c4dd, { transparent: true, opacity: .55 }) }, ghosts = Object.fromEntries(Object.entries(mats).map(([k, m]) => [k, ghost(m)]))
const signs = new T.Group(), arrows = new T.Group(); scene.add(signs, arrows)
const arrowShape = new T.BufferGeometry().setAttribute('position', new T.Float32BufferAttribute([0, 0, .55, .32, 0, 0, -.32, 0, 0], 3)), arrowMat = new T.MeshBasicMaterial({ color: 0x9be38f, side: T.DoubleSide, depthTest: false })
function drawSigns() { // nombre de cada zona, solo para el DM
  for (const s of signs.children) { s.material.map.dispose(); s.material.dispose() } signs.clear(); if (!isDm()) return
  for (const z of state.zones) { const all = [...z.cells], s = new T.Sprite(new T.SpriteMaterial({ depthTest: false, map: canvasTexture(256, 48, c => { c.font = '600 26px system-ui'; c.textAlign = 'center'; c.lineWidth = 6; c.strokeText(z.name, 128, 32, 250); c.fillStyle = '#e3b8ff'; c.fillText(z.name, 128, 32, 250) }) })); if (!all.length) continue
    s.scale.set(3, .56, 1); s.renderOrder = 7; s.position.set(all.reduce((n, c) => n + c % state.cols + .5, 0) / all.length, .3, all.reduce((n, c) => n + Math.floor(c / state.cols) + .5, 0) / all.length); signs.add(s) }
}
export function drawWalls() {
  drawSigns()
  for (const m of wallGroup.children) m.geometry.dispose()
  wallGroup.clear(); arrows.clear()
  for (const w of state.walls) {
    const secret = w.door && w.secret && !w.open, kind = secret ? (isDm() ? 'secret' : 'wall') : w.door ? (w.locked && isDm() ? 'locked' : 'door') : w.window ? 'window' : w.oneway && isDm() ? 'oneway' : 'wall'
    const len = Math.hypot(w.x2 - w.x1, w.y2 - w.y1), h = w.flat ? .02 : w.open ? .12 : 1.6, thin = !w.door || kind === 'wall'
    const m = new T.Mesh(new T.BoxGeometry(len + (thin ? .2 : 0), h, thin ? .2 : .28), mats[kind])
    m.position.set((w.x1 + w.x2) / 2, h / 2 + .01, (w.y1 + w.y2) / 2); m.rotation.y = -Math.atan2(w.y2 - w.y1, w.x2 - w.x1)
    m.castShadow = m.receiveShadow = !w.flat; m.visible = !w.flat || isDm(); m.userData = { w, kind }; wallGroup.add(m)
    if (w.oneway && isDm()) { // la flecha apunta hacia donde sí se ve
      const a = new T.Mesh(arrowShape, arrowMat), nx = (w.y2 - w.y1) / len * w.oneway, ny = -(w.x2 - w.x1) / len * w.oneway
      a.position.set((w.x1 + w.x2) / 2, h + .05, (w.y1 + w.y2) / 2); a.rotation.y = Math.atan2(nx, ny); a.renderOrder = 8; arrows.add(a)
    }
  }
}
/** En 3D, la pared que tapa una ficha se vuelve transparente. */
const look3 = new T.Raycaster()
function fadeWalls() {
  const hide = new Set()
  if (view.is3d) for (const t of state.tokens) if (t.mesh.visible) {
    const to = new T.Vector3(t.mesh.position.x, .5, t.mesh.position.z), d = to.clone().sub(view.camera.position); look3.set(view.camera.position, d.clone().normalize()); look3.far = d.length()
    for (const h of look3.intersectObjects(wallGroup.children)) if (!h.object.userData.w.flat) hide.add(h.object)
  }
  for (const m of wallGroup.children) m.material = (hide.has(m) ? ghosts : mats)[m.userData.kind]
}

// ---- Qué se ve
const tmp = new T.Matrix4, tint = new T.Color
let extra = [] // casillas pintadas por la herramienta en uso: [{ cells, color }]
export function paintCells(list = extra) {
  extra = list; let i = 0
  const put = (cells, color) => { tint.set(color); for (const c of cells) if (i < marks.instanceMatrix.count) { marks.setMatrixAt(i, tmp.setPosition(c % state.cols + .5, .04, Math.floor(c / state.cols) + .5)); marks.setColorAt(i++, tint) } }
  for (const e of extra) put(e.cells, e.color)
  put(isDm() ? state.rough : [...state.rough].filter(c => state.explored.has(c)), 0x8a6f2a); if (isDm()) for (const z of state.zones) put(z.cells, 0xa855c7)
  marks.count = i; marks.instanceMatrix.needsUpdate = true; if (marks.instanceColor) marks.instanceColor.needsUpdate = true
}
const lamps = Array.from({ length: 6 }, () => { const l = new T.PointLight(0xffa95c, 0, 0, 1.6); scene.add(l); return l })
export function look() {
  const { cols: C, rows: R, walls, tokens } = state, alive = tokens.filter(t => t.pc && t.hp > 0), who = isDm() || view.as === 'grupo' ? alive : alive.filter(t => t.id === view.as)
  const mid = t => [t.x + (t.size - 1) / 2, t.y + (t.size - 1) / 2], lit = tokens.filter(t => t.light > 0), lights = lit.map(t => ({ at: [t.x, t.y], r: t.light * 2 / 5 })), now = new Set()
  for (const t of who) for (const c of sight([t.x, t.y], state.sight, C, R, walls, state.night, t.dark / 5, lights)) now.add(c)
  for (const c of now) state.explored.add(c)
  const trace = (g, at, r) => { g.beginPath(); for (const [x, y] of outline(at, r, walls)) g.lineTo(x * FP, y * FP); g.closePath() }
  lg.clearRect(0, 0, litC.width, litC.height); lg.fillStyle = '#fff'
  for (const t of who) {
    lg.save(); trace(lg, mid(t), state.sight + .5); lg.clip(); lg.globalAlpha = 1
    if (!state.night) lg.fillRect(0, 0, litC.width, litC.height)
    else { // luz tenue al doble de la brillante, como en el SRD
      if (t.dark) { lg.globalAlpha = .7; trace(lg, mid(t), t.dark / 5 + .5); lg.fill() }
      for (const l of lit) { lg.globalAlpha = .7; trace(lg, mid(l), l.light * 2 / 5 + .5); lg.fill(); lg.globalAlpha = 1; trace(lg, mid(l), l.light / 5 + .5); lg.fill() }
    }
    lg.restore()
  }
  fg.globalCompositeOperation = 'source-over'; fg.filter = 'none'; fg.globalAlpha = 1; fg.fillStyle = '#0a0a0c'; fg.fillRect(0, 0, fogC.width, fogC.height); fg.globalCompositeOperation = 'destination-out'
  fg.filter = `blur(${FP * .4}px)`; fg.globalAlpha = state.night ? .25 : .4; fg.beginPath(); for (const c of state.explored) fg.rect(c % C * FP, Math.floor(c / C) * FP, FP, FP); fg.fill()
  fg.filter = `blur(${FP * .25}px)`; fg.globalAlpha = 1; fg.drawImage(litC, 0, 0)
  fogTex.needsUpdate = true; fog.material.opacity = isDm() ? .5 : 1 // el DM ve todo; lo oscuro es lo que no ven los jugadores
  for (const t of tokens) { t.mesh.visible = isDm() || !t.hidden && (t.pc || cellsOf(t).some(c => now.has(c))); t.fade(isDm() && t.hidden ? .4 : 1) }
  const turn = tokens.find(t => t.id === state.active); $('turn').textContent = turn?.mesh.visible ? 'Turno: ' + turn.name : ''
  for (const p of state.props) p.mesh.visible = isDm() || state.explored.has(p.y * C + p.x)
  grid.visible = state.grid; sky.intensity = state.night ? 1.1 : 1.8; sky.color.set(state.night ? 0x7f95c8 : 0xffffff); sun.intensity = state.night ? .25 : 2
  paintCells(); lamps.forEach((l, i) => { const t = view.high && state.night && lit[i]; l.intensity = t ? 40 : 0; if (t) { l.distance = t.light * 2 / 5 + 2; l.position.set(t.x + t.size / 2, 1.3, t.y + t.size / 2) } })
}
export function redraw() { drawWalls(); look() }

// ---- Fichas
export const hits = [] // lo que se puede agarrar
export function addToken(data) {
  const t = { hp: 1, max: 1, speed: 30, size: 1, hidden: false, light: 0, dark: 0, up: 0, marks: [], x: 0, y: 0, ...data }; state.tokens.push(t)
  const color = t.pc ? 0x3f8f7a : 0xa8453f, g = t.mesh = new T.Group(), short = t.name.slice(0, 2).trim() + (t.name.match(/\d+$/)?.[0] ?? ''), all = m => Object.assign(m, { transparent: true })
  const letters = (w, h, px, edge) => canvasTexture(w, h, c => { c.fillStyle = t.pc ? '#3f8f7a' : '#a8453f'; c.fillRect(0, 0, w, h); c.fillStyle = '#20201f'; c.fillRect(edge, edge, w - 2 * edge, h - 2 * edge); c.fillStyle = '#fff'; c.font = `700 ${px}px system-ui`; c.textAlign = 'center'; c.textBaseline = 'middle'; c.fillText(short, w / 2, h / 2 + 2) })
  const base = new T.Mesh(new T.CylinderGeometry(.44, .46, .14, 28), all(new T.MeshStandardMaterial({ color }))); base.position.y = .07
  const face = new T.Mesh(new T.CircleGeometry(.36, 28), all(new T.MeshBasicMaterial({ map: letters(96, 96, 38, 0) }))); face.rotation.x = -Math.PI / 2; face.position.y = .15
  const body = new T.Mesh(new T.BoxGeometry(.66, .92, .06), all(new T.MeshStandardMaterial({ map: letters(132, 184, 54, 8), emissive: 0xffffff, emissiveIntensity: .3 }))); body.material.emissiveMap = body.material.map; body.position.y = .6 // aquí va el retrato
  const label = new T.Sprite(new T.SpriteMaterial({ depthTest: false, map: canvasTexture(256, 84, c => { t.ctx = c }) })); label.scale.set(1.7, .558, 1); label.renderOrder = 7
  t.paint = () => {
    const c = t.ctx; c.clearRect(0, 0, 256, 84); c.textAlign = 'center'; c.lineWidth = 6; c.strokeStyle = '#000'
    if (t.marks.length) { c.font = '600 18px system-ui'; c.strokeText(t.marks.join(' · '), 128, 16, 250); c.fillStyle = '#ffc46b'; c.fillText(t.marks.join(' · '), 128, 16, 250) }
    c.font = '600 30px system-ui'; const name = t.name + (t.up ? ` ↑${t.up}` : ''); c.strokeText(name, 128, 48, 250); c.fillStyle = '#fff'; c.fillText(name, 128, 48, 250)
    if (isDm() || t.pc) { c.fillStyle = '#000'; c.fillRect(48, 64, 160, 12); c.fillStyle = '#dc7f5f'; c.fillRect(50, 66, 156 * Math.min(1, t.hp / Math.max(1, t.max)), 8) } // los jugadores no ven los PG enemigos
    label.material.map.needsUpdate = true; base.material.color.set(t.hp ? color : 0x555555)
  }
  t.fade = o => { for (const m of [base, face, body, label]) m.material.opacity = o * (t.hp || m === label ? 1 : .4) }
  t.seat = (x = t.x, y = t.y, h = 0) => { g.scale.setScalar(t.size); g.position.set(x + t.size / 2, h + Math.min(t.up / 10, 6), y + t.size / 2) }
  t.pose = () => { body.visible = view.is3d; face.visible = !view.is3d; label.position.set(0, view.is3d ? 1.5 : .3, view.is3d ? 0 : .62) }
  base.castShadow = body.castShadow = true; for (const m of [base, body, face]) { m.renderOrder = 6; m.userData.t = t; hits.push(m) }
  t.body = body; g.add(base, face, body, label); t.seat(); t.pose(); t.paint(); scene.add(g)
  if (t.portrait) { const img = new Image; img.src = t.portrait; img.onload = () => { for (const m of [face, body]) { const c = m.material.map.image, g = c.getContext('2d'), e = m === body ? 8 : 0, w = c.width - 2 * e, h = c.height - 2 * e, k = Math.max(w / img.width, h / img.height); g.save(); g.beginPath(); g.rect(e, e, w, h); g.clip(); g.drawImage(img, e + (w - img.width * k) / 2, e + (h - img.height * k) / 2, img.width * k, img.height * k); g.restore(); m.material.map.needsUpdate = true } } }
  return t
}
export function dropToken(t) { state.tokens = state.tokens.filter(x => x !== t); scene.remove(t.mesh); t.mesh.traverse(o => { const i = hits.indexOf(o); if (i >= 0) hits.splice(i, 1); o.geometry?.dispose(); o.material?.map?.dispose(); o.material?.dispose() }) }
const ring = new T.Mesh(new T.RingGeometry(.48, .6, 36), new T.MeshBasicMaterial({ color: 0xffc46b })); ring.rotation.x = -Math.PI / 2; ring.position.y = .03; scene.add(ring)
const rule = new T.Line(new T.BufferGeometry(), new T.LineBasicMaterial({ color: 0xffc46b, depthTest: false })); rule.visible = false; rule.renderOrder = 8; rule.frustumCulled = false; scene.add(rule)
/** Línea guía por puntos [x, y]; sin puntos, se quita. */
export function guide(pts, bad) { rule.visible = !!pts; if (pts) { rule.geometry.dispose(); rule.geometry = new T.BufferGeometry().setFromPoints(pts.map(([x, y]) => new T.Vector3(x, .1, y))); rule.material.color.set(bad ? 0xff4d4d : 0xffc46b) } }

// ---- Modelos importados: cualquier tamaño se ajusta a su casilla y se apoya en el piso.
export function addProp(data) {
  const g = new T.Group(), p = { turn: 0, size: 1, ...data, prop: true, mesh: g }; state.props.push(p); scene.add(g)
  p.seat = (x = p.x, y = p.y, h = 0) => { g.scale.setScalar(p.size); g.rotation.y = p.turn * Math.PI / 4; g.position.set(x + p.size / 2, h, y + p.size / 2) }; p.seat()
  new GLTFLoader().load(p.src, ({ scene: m }) => {
    const box = new T.Box3().setFromObject(m), size = box.getSize(new T.Vector3), mid = box.getCenter(new T.Vector3), k = .9 / Math.max(size.x, size.z)
    if (!Number.isFinite(k)) { dropProp(p); return say('Ese modelo viene vacío') }
    m.position.set(-mid.x * k, -box.min.y * k, -mid.z * k); m.scale.multiplyScalar(k); g.add(m)
    m.traverse(o => { if (o.isMesh) { o.castShadow = o.receiveShadow = true; o.userData.t = p; if (state.props.includes(p)) hits.push(o) } })
  }, undefined, () => { dropProp(p); say('No se pudo abrir ese modelo. Tiene que ser .glb') })
  return p
}
export function dropProp(p) {
  state.props = state.props.filter(x => x !== p); scene.remove(p.mesh)
  p.mesh.traverse(o => { const i = hits.indexOf(o); if (i >= 0) hits.splice(i, 1); o.geometry?.dispose() })
}

// ---- Guardar, abrir y deshacer
const KEEP = ['id', 'x', 'y', 'hp', 'size', 'hidden', 'light', 'dark', 'up'], OWNED = ['hp', 'hidden', 'marks']
export const saved = { at: 0 } // cuándo cambió algo por última vez; la app guarda poco después
export const touch = () => { saved.at = performance.now() }
const snap = () => ({ version: 1, cols: state.cols, rows: state.rows, active: state.active, night: state.night, sight: state.sight, grid: state.grid, map: state.map && { ...state.map },
  tokens: state.tokens.map(t => ({ ...Object.fromEntries(KEEP.map(k => [k, t[k]])), marks: [...t.marks] })), walls: state.walls.map(w => ({ ...w })), rough: [...state.rough], explored: [...state.explored],
  zones: state.zones.map(z => ({ name: z.name, cells: [...z.cells] })), props: state.props.map(({ id, name, src, x, y, size, turn }) => ({ id, name, src, x, y, size, turn })) })
export const save = () => JSON.stringify({ ...snap(), cue: state.cue })
function restore(s) {
  if (s.cols !== state.cols || s.rows !== state.rows) { state.cols = s.cols; state.rows = s.rows; sizeBoard() }
  Object.assign(state, { ...(!state.linked && { active: s.active }), night: s.night, sight: s.sight, grid: s.grid, walls: s.walls.map(w => ({ ...w })), rough: new Set(s.rough), explored: new Set(s.explored), zones: s.zones.map(z => ({ name: z.name, cells: new Set(z.cells) })) })
  for (const v of s.tokens) { const t = state.tokens.find(t => t.id === v.id); if (t) { const o = { ...v, marks: [...v.marks] }; if (state.linked) for (const k of OWNED) delete o[k]; Object.assign(t, o); t.seat(); t.paint() } }
  for (const p of [...state.props]) if (!s.props.some(v => v.id === p.id)) dropProp(p)
  for (const v of s.props) { const p = state.props.find(p => p.id === v.id); if (p) { Object.assign(p, v); p.seat() } else addProp(v) }
  setMap(s.map && { ...s.map }); redraw()
}
/** Abre lo guardado; lo regresa por si alguien quiere ver qué traía. */
export const load = json => { const s = JSON.parse(json); restore(s); return s }
const past = []
export const mark = () => { touch(); past.push(snap()); if (past.length > 100) past.shift() }
export function undo() { const s = past.pop(); if (s) { touch(); restore(s); say('Deshecho') } return !!s }

// ---- Cámaras: la misma escena desde arriba o en perspectiva
const top = new T.OrthographicCamera(), deep = new T.PerspectiveCamera(45, 1, .1, 400)
export function setView(on) {
  view.is3d = on; const cam = view.camera = on ? deep : top, { cols: C, rows: R } = state; view.controls?.dispose()
  const c = view.controls = new MapControls(cam, renderer.domElement); c.target.set(C / 2, 0, R / 2); top.zoom = 1
  cam.position.set(C / 2, on ? R * .72 : 50, on ? R * 1.32 : R / 2 + .001); c.enableRotate = on; c.maxPolarAngle = on ? 1.35 : 0; c.zoomToCursor = true
  sun.castShadow = on && view.high; for (const t of state.tokens) t.pose(); $('view').textContent = on ? 'Ver en 2D' : 'Ver en 3D'; resize()
}
/** Señal del DM: un punto en el mapa o «miren aquí», que mueve la cámara de los jugadores. */
const pulse = new T.Mesh(new T.RingGeometry(.7, .85, 40), new T.MeshBasicMaterial({ color: 0xffe08a, depthTest: false, transparent: true })); pulse.rotation.x = -Math.PI / 2; pulse.renderOrder = 9; pulse.visible = false; scene.add(pulse)
let pulseAt = 0
const LENS = 2 * Math.tan(45 / 2 * Math.PI / 180) // casillas de alto que ve la cámara 3D por cada casilla de distancia
export const pulsing = () => pulse.visible
export function showCue(c) {
  if (c.kind === 'punto') { pulse.position.set(c.x, .1, c.y); pulseAt = performance.now(); pulse.visible = true; return }
  const k = view.controls, cam = view.camera, d = new T.Vector3(c.x, 0, c.y).sub(k.target); cam.position.add(d); k.target.add(d)
  // Se iguala cuánto mapa se alcanza a ver, aunque uno esté en 2D y el otro en 3D.
  if (c.span > 0) { if (view.is3d) cam.position.sub(k.target).setLength(c.span / LENS).add(k.target); else { cam.zoom = (cam.top - cam.bottom) / c.span; cam.updateProjectionMatrix() } }
  k.update()
}
export const cueView = () => { const c = view.camera, k = view.controls; return { kind: 'vista', x: k.target.x, y: k.target.z, span: view.is3d ? c.position.distanceTo(k.target) * LENS : (c.top - c.bottom) / c.zoom, n: Date.now() } }
export function setQuality(high) { view.high = high; renderer.setPixelRatio(high ? Math.min(devicePixelRatio, 2) : 1); sun.castShadow = high && view.is3d; resize(); look() }
function resize() {
  const a = innerWidth / innerHeight, h = Math.max(state.rows / 2 + 2, (state.cols / 2 + 1) / a); Object.assign(top, { left: -h * a, right: h * a, top: h, bottom: -h, near: .1, far: 100 }); deep.aspect = a
  top.updateProjectionMatrix(); deep.updateProjectionMatrix(); renderer.setSize(innerWidth, innerHeight); view.controls.update()
}
addEventListener('resize', resize)
export function start() {
  sizeBoard(); setView(q.has('3d')); redraw(); let last = performance.now(), times = [], n = 0, work = 0
  renderer.setAnimationLoop(now => {
    times.push(now - last); last = now; const began = performance.now()
    if (times.length === 60) { const avg = times.reduce((a, b) => a + b) / 60; $('info').textContent = `${(1000 / avg).toFixed(0)} cuadros/s · peor ${Math.max(...times).toFixed(0)} ms · ${renderer.info.render.calls} dibujos · ${(work / 60).toFixed(1)} ms de cálculo`; times = []; work = 0 }
    const cam = view.camera; if (view.is3d) for (const t of state.tokens) t.body.rotation.y = Math.atan2(cam.position.x - t.mesh.position.x, cam.position.z - t.mesh.position.z)
    if (n++ % 12 === 0) fadeWalls()
    const t = state.tokens.find(t => t.id === state.active); ring.visible = !!t?.mesh.visible; if (t) { ring.scale.setScalar(t.size); ring.position.x = t.mesh.position.x; ring.position.z = t.mesh.position.z }
    if (pulse.visible) { const a = (performance.now() - pulseAt) / 3500; pulse.visible = a < 1; pulse.scale.setScalar(1 + (a * 4 % 1) * 1.5); pulse.material.opacity = 1 - a * 4 % 1 }
    view.controls.update(); renderer.render(scene, cam); work += performance.now() - began
  })
}
