// Reglas del tablero, sin dibujo: se prueban solas con node rules.test.mjs.
// Casilla = [x, y] enteros. Pared = {x1,y1,x2,y2, door?, open?} en esquinas de la cuadrícula.
const cross = (ax, ay, bx, by, cx, cy) => (bx - ax) * (cy - ay) - (by - ay) * (cx - ax)
export function crosses(ax, ay, bx, by, w) {
  const d1 = cross(w.x1, w.y1, w.x2, w.y2, ax, ay), d2 = cross(w.x1, w.y1, w.x2, w.y2, bx, by)
  const d3 = cross(ax, ay, bx, by, w.x1, w.y1), d4 = cross(ax, ay, bx, by, w.x2, w.y2)
  return d1 * d2 < 0 && d3 * d4 <= 0
}
/** ¿Tapa la vista a quien mira desde [x, y]? [oneway] (1 o -1) es el lado desde el que sí se ve. */
const hides = (w, x, y) => !w.window && !(w.door && w.open) && !(w.oneway && Math.sign(cross(w.x1, w.y1, w.x2, w.y2, x, y)) === w.oneway)
/** ¿Hay línea libre de centro a centro? Las puertas abiertas y las ventanas no tapan. */
export const sees = (a, b, walls) => !walls.some(w => hides(w, a[0] + .5, a[1] + .5) && crosses(a[0] + .5, a[1] + .5, b[0] + .5, b[1] + .5, w))
/** Diagonal normal de 5e: cada casilla cuenta 5 pies. */
export const feet = (a, b) => Math.max(Math.abs(a[0] - b[0]), Math.abs(a[1] - b[1])) * 5
export function visible(from, radius, cols, rows, walls, out = new Set()) {
  for (let y = Math.max(0, from[1] - radius); y <= Math.min(rows - 1, from[1] + radius); y++)
    for (let x = Math.max(0, from[0] - radius); x <= Math.min(cols - 1, from[0] + radius); x++)
      if ((x - from[0]) ** 2 + (y - from[1]) ** 2 <= radius * radius + 1 && sees(from, [x, y], walls)) out.add(y * cols + x)
  return out
}
/** Casillas de un área que sale de [from] hacia [to]. El tamaño es la distancia entre ambas. Las paredes la detienen. */
export function area(shape, from, to, cols, rows, walls) {
  const dx = to[0] - from[0], dy = to[1] - from[1], size = Math.max(Math.abs(dx), Math.abs(dy)), len = Math.hypot(dx, dy) || 1, out = new Set()
  for (let y = 0; y < rows; y++) for (let x = 0; x < cols; x++) {
    const vx = x - from[0], vy = y - from[1], along = (vx * dx + vy * dy) / len, side = Math.abs(vx * dy - vy * dx) / len
    const inside = shape === 'esfera' ? Math.hypot(vx, vy) <= size + .3
      : shape === 'cubo' ? Math.max(Math.abs(vx), Math.abs(vy)) <= size
      : shape === 'cono' ? along > .3 && Math.hypot(vx, vy) <= size + .3 && side <= along / 2 + .3
      : along > .3 && along <= len + .3 && side <= .5
    if (inside && sees(from, [x, y], walls)) out.add(y * cols + x)
  }
  return out
}
/** ¿Se puede pasar? La ventana deja ver pero no pasar. */
export const passes = (a, b, walls) => sees(a, b, walls.map(w => ({ ...w, window: false, oneway: 0 })))
/** Contorno de lo que se ve desde el centro de [from]: puntos [x, y] listos para dibujar. */
export function outline(from, radius, walls, rays = 360) {
  const ox = from[0] + .5, oy = from[1] + .5, solid = walls.filter(w => hides(w, ox, oy)), pts = []
  for (let i = 0; i < rays; i++) {
    const a = i / rays * Math.PI * 2, dx = Math.cos(a), dy = Math.sin(a); let best = radius
    for (const w of solid) {
      const ex = w.x2 - w.x1, ey = w.y2 - w.y1, d = dx * ey - dy * ex; if (Math.abs(d) < 1e-9) continue
      const t = ((w.x1 - ox) * ey - (w.y1 - oy) * ex) / d, u = ((w.x1 - ox) * dy - (w.y1 - oy) * dx) / d
      if (t > 0 && t < best && u >= 0 && u <= 1) best = t
    }
    pts.push([ox + dx * best, oy + dy * best])
  }
  return pts
}
/** Camino más barato a pie desde [from]: cuánto cuesta llegar a cada casilla y por dónde. Terreno difícil = doble. */
export function reach(from, cols, rows, walls, rough = new Set()) {
  // ponytail: cola ordenada a mano; alcanza de sobra para 100x100 casillas. No cuenta criaturas estorbando.
  const solid = walls.filter(w => !(w.door && w.open)), cost = new Map([[from[1] * cols + from[0], 0]]), prev = new Map(), done = new Set(), levels = [[from]]
  for (let k = 0; k < levels.length; k++) for (const [x, y] of levels[k] || []) {
    const c = y * cols + x; if (done.has(c)) continue; done.add(c)
    for (let j = -1; j <= 1; j++) for (let i = -1; i <= 1; i++) {
      const nx = x + i, ny = y + j, n = ny * cols + nx
      if (nx < 0 || ny < 0 || nx >= cols || ny >= rows || done.has(n) || solid.some(w => crosses(x + .5, y + .5, nx + .5, ny + .5, w))) continue
      const next = k + (rough.has(n) ? 2 : 1)
      if (next * 5 < (cost.get(n) ?? Infinity)) { cost.set(n, next * 5); prev.set(n, c); (levels[next] ||= []).push([nx, ny]) }
    }
  }
  return { cost, to(c) { if (!cost.has(c)) return null; const path = [c]; while (prev.has(c)) path.unshift(c = prev.get(c)); return path } }
}
/** Pone una pared, puerta o ventana; si cae sobre otra, le abre el hueco en vez de encimarse. */
export function place(walls, add) {
  const out = []; let style = null
  for (const w of walls) {
    const ex = w.x2 - w.x1, ey = w.y2 - w.y1, len = ex * ex + ey * ey
    if (cross(w.x1, w.y1, w.x2, w.y2, add.x1, add.y1) || cross(w.x1, w.y1, w.x2, w.y2, add.x2, add.y2)) { out.push(w); continue }
    const at = (x, y) => ((x - w.x1) * ex + (y - w.y1) * ey) / len, p = at(add.x1, add.y1), q = at(add.x2, add.y2), a = Math.max(0, Math.min(p, q)), b = Math.min(1, Math.max(p, q))
    if (b <= a) { out.push(w); continue }
    style ??= !!w.flat
    const pt = t => [w.x1 + ex * t, w.y1 + ey * t], part = (s, e) => { const [x1, y1] = pt(s), [x2, y2] = pt(e); out.push({ ...w, x1, y1, x2, y2 }) }
    if (a > 0) part(0, a); if (b < 1) part(b, 1)
  }
  const { flat, ...rest } = add
  return [...out, { ...rest, ...((add.door || add.window) && style !== null ? style : flat) && { flat: true } }]
}
/** Casillas que ve una ficha. De noche solo lo alumbrado o lo que alcanza su visión en la oscuridad. Luces = [{ at, r }]. */
export function sight(from, radius, cols, rows, walls, night, dark = 0, lights = []) {
  const all = visible(from, radius, cols, rows, walls); if (!night) return all
  const ok = visible(from, dark, cols, rows, walls); for (const l of lights) visible(l.at, l.r, cols, rows, walls, ok)
  return new Set([...all].filter(c => ok.has(c)))
}
