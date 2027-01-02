// Prueba del tablero en Chromium, con un servidor que imita a BoardServer.kt y una pelea de mentiras. Necesita Playwright:
//   node app/desktop/src/test/js/board.e2e.mjs [carpeta para capturas]
import http from 'node:http'
import zlib from 'node:zlib'
import assert from 'node:assert/strict'
import { readFileSync, existsSync } from 'node:fs'
import { createRequire } from 'node:module'
const { chromium } = createRequire(import.meta.url)('playwright')
const root = new URL('../../main/resources/tablero/', import.meta.url), shots = process.argv[2]

// ---- Archivos de prueba: un PNG de 60x40 con cuadros y un .glb con un triángulo.
function png(w, h) {
  const crc = b => { let c = ~0; for (const x of b) { c ^= x; for (let k = 0; k < 8; k++) c = c & 1 ? c >>> 1 ^ 0xedb88320 : c >>> 1 } return ~c >>> 0 }
  const chunk = (type, data) => { const b = Buffer.concat([Buffer.from(type), data]), n = Buffer.alloc(4), c = Buffer.alloc(4); n.writeUInt32BE(data.length); c.writeUInt32BE(crc(b)); return Buffer.concat([n, b, c]) }
  const head = Buffer.alloc(13); head.writeUInt32BE(w); head.writeUInt32BE(h, 4); head[8] = 8; head[9] = 2
  const rows = Buffer.concat(Array.from({ length: h }, (_, y) => Buffer.from([0, ...Array.from({ length: w }, (_, x) => (x >> 2) + (y >> 2) & 1 ? [120, 150, 110] : [150, 180, 140]).flat()])))
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', zlib.deflateSync(rows)), chunk('IEND', Buffer.alloc(0))])
}
function glb() {
  const bin = Buffer.from(new Float32Array([0, 0, 0, 1, 0, 0, 0, 1, 1]).buffer)
  let json = JSON.stringify({ asset: { version: '2.0' }, scene: 0, scenes: [{ nodes: [0] }], nodes: [{ mesh: 0 }], meshes: [{ primitives: [{ attributes: { POSITION: 0 } }] }], buffers: [{ byteLength: 36 }], bufferViews: [{ buffer: 0, byteLength: 36 }], accessors: [{ bufferView: 0, componentType: 5126, count: 3, type: 'VEC3', min: [0, 0, 0], max: [1, 1, 1] }] })
  while (json.length % 4) json += ' '
  const u = (...n) => Buffer.from(new Uint32Array(n).buffer)
  return Buffer.concat([u(0x46546c67, 2, 12 + 8 + json.length + 8 + 36, json.length, 0x4e4f534a), Buffer.from(json), u(36, 0x004e4942), bin])
}

// ---- Servidor: lo mismo que contesta BoardServer.
const token = (id, name, more) => ({ id, name, pc: false, hp: 10, max: 10, speed: 30, size: 1, hidden: false, marks: [], ...more })
const fight = { name: 'Prueba', active: 'k', conditions: ['Derribado'], tokens: [token('k', 'Kael', { pc: true }), token('n', 'Nyra', { pc: true }), token('o', 'Ogro', { size: 2, speed: 40 }), token('e', 'Espía', { hidden: true })] }
let board = null, rev = 0, file = null, show = '', actions = []
const body = req => new Promise(ok => { const all = []; req.on('data', d => all.push(d)); req.on('end', () => ok(Buffer.concat(all).toString())) })
const server = http.createServer(async (req, res) => {
  const what = req.url.split('?')[0].slice(3), post = req.method === 'POST'
  if (what === 'estado') { res.setHeader('X-Rev', rev); if (show) res.setHeader('X-Show', show); return res.end(JSON.stringify(fight)) }
  if (what === 'accion') { actions.push(JSON.parse(await body(req))); return res.end() }
  if (what === 'tablero') { if (post) { board = await body(req); rev++; return res.end() } res.statusCode = board ? 200 : 204; return res.end(board ?? '') }
  if (what === 'archivo') { if (!file) { res.statusCode = 404; return res.end() } res.setHeader('X-Name', file.name); res.setHeader('Content-Type', file.type); return res.end(file.data) }
  if (what === 'imagen') { res.setHeader('Content-Type', 'image/*'); return res.end(png(60, 40)) }
  if (what === 'tema.css') { res.setHeader('Content-Type', 'text/css'); return res.end(process.env.CLARO ? ':root{--bg:#f4f4f2;--surface:#fff;--text:#1a1a1a;--muted:#555;--line:#ccc;--accent:#8a3324;--on-accent:#fff}' : '') }
  const f = new URL(what, root); if (!existsSync(f)) { res.statusCode = 404; return res.end() }
  res.setHeader('Content-Type', what.endsWith('.html') ? 'text/html' : 'text/javascript'); res.end(readFileSync(f))
}).listen(0, '127.0.0.1'); await new Promise(ok => server.once('listening', ok))
const base = `http://127.0.0.1:${server.address().port}/x/index.html?app`

const browser = await chromium.launch({ args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist'] })
const errors = []
async function open(query) {
  const p = await browser.newPage({ viewport: { width: 800, height: 560 } }); p.on('pageerror', e => errors.push(String(e)))
  await p.goto(base + query); await p.waitForFunction(() => window.ygdrasil); await p.evaluate(async () => { window.S = await import('./scene.js'); S.setQuality(false) })
  await p.waitForFunction(() => S.state.tokens.length >= 4); await p.waitForTimeout(500); return p
}
const dm = await open('&panel')
const at = id => dm.evaluate(id => { const t = S.state.tokens.find(t => t.id === id); return [t.x, t.y] }, id)
const set = (p, id, more) => p.evaluate(([id, more]) => { const t = S.state.tokens.find(t => t.id === id); Object.assign(t, more); t.seat(); t.paint(); S.redraw() }, [id, more])
/** Pixel del centro de una casilla, a [h] casillas de alto. */
const px = (x, y, h = 0) => dm.evaluate(([x, y, h]) => { const v = S.view.controls.target.clone().set(x + .5, h, y + .5).project(S.view.camera); return [(v.x + 1) / 2 * innerWidth, (1 - v.y) / 2 * innerHeight] }, [x, y, h])
const drag = async (a, b, keys) => { await dm.mouse.move(...a); await dm.mouse.down(); await dm.mouse.move((a[0] + b[0]) / 2, (a[1] + b[1]) / 2); await dm.mouse.move(...b); if (keys) await keys(); await dm.mouse.up() }
const note = () => dm.textContent('#note'), shot = async (p, name) => { if (shots) await p.screenshot({ path: `${shots}/${name}.png` }) }
let bad = 0
async function test(name, fn) { try { await fn(); console.log('ok   ' + name) } catch (e) { bad++; console.log('MAL  ' + name + '\n     ' + String(e.message).split('\n').slice(0, 12).join('\n     ')) } }

// Abre la lista con el mouse y pica la opción, como en la app: selectOption cambiaría el valor sin abrir nada.
const choose = async (page, select, value) => { await select.click(); await page.locator(`#list button[data-value="${value}"]`).click() }
await test('nadie entra encimado, tampoco sobre una ficha grande', async () => {
  const all = await dm.evaluate(() => S.state.tokens.flatMap(S.cellsOf)); assert.equal(new Set(all).size, all.length)
})
await test('ficha grande: se agarra de cualquier casilla y no se sale del mapa', async () => {
  await set(dm, 'o', { x: 10, y: 10 }); await drag(await px(11, 11), await px(13, 12)); assert.deepEqual(await at('o'), [12, 11])
  await drag(await px(12, 11), await px(39, 27)); assert.deepEqual(await at('o'), [38, 26])
})
await test('ficha grande: por un hueco de una casilla no hay paso', async () => {
  await set(dm, 'o', { x: 10, y: 10 }); await dm.evaluate(() => { S.state.walls = [{ x1: 13, y1: 0, x2: 13, y2: 11 }, { x1: 13, y1: 12, x2: 13, y2: 28 }]; S.redraw() })
  let said; await drag(await px(10, 10), await px(15, 10), async () => { said = await note(); await shot(dm, 'grande-sin-paso') }); assert.match(said, /no hay paso a pie/)
  await dm.evaluate(() => { S.state.walls = []; S.redraw() })
})
await test('varias juntas: conservan su formación y se detienen en la orilla', async () => {
  await set(dm, 'k', { x: 3, y: 5 }); await set(dm, 'n', { x: 5, y: 6 })
  await dm.keyboard.down('Shift'); for (const c of [[3, 5], [5, 6]]) await dm.mouse.click(...await px(...c)); await dm.keyboard.up('Shift'); assert.match(await note(), /2 se mueven juntos/)
  await drag(await px(3, 5), await px(5, 8), () => shot(dm, 'juntas')); assert.deepEqual([await at('k'), await at('n')], [[5, 8], [7, 9]])
  await drag(await px(7, 9), await px(0, 9)); assert.deepEqual([await at('k'), await at('n')], [[0, 8], [2, 9]])
  await dm.evaluate(() => S.undo()); assert.deepEqual([await at('k'), await at('n')], [[5, 8], [7, 9]])
  await dm.evaluate(() => ygdrasil.pick('medir')); await dm.evaluate(() => ygdrasil.pick('mover')); await drag(await px(5, 8), await px(4, 8)); assert.deepEqual(await at('n'), [7, 9])
})
await test('zona: avisa por cada una que entra', async () => {
  await set(dm, 'k', { x: 5, y: 8 }); await dm.evaluate(() => { S.state.zones = [{ name: 'Trampa', cells: new Set([10 * 40 + 5]) }]; S.redraw() }); await drag(await px(5, 8), await px(5, 11)); assert.match(await dm.textContent('#alert'), /Kael entró en «Trampa»/); await dm.click('#alert'); assert.equal(await dm.isVisible('#alert'), false)
  await dm.evaluate(() => { S.state.zones = []; S.redraw() })
})
await test('altura: se guarda, se dibuja arriba y en 3D no brinca al agarrarla', async () => {
  await set(dm, 'k', { x: 20, y: 14 }); await dm.mouse.click(...await px(20, 14), { button: 'right' }); await shot(dm, 'menu'); await choose(dm, dm.locator('#menu label', { hasText: 'Altura' }).locator('select'), '30'); await dm.keyboard.press('Escape')
  assert.equal(await dm.evaluate(() => S.state.tokens.find(t => t.id === 'k').up), 30); await dm.evaluate(() => ygdrasil.press('view')); await dm.waitForTimeout(300); await shot(dm, 'altura-3d')
  const p = await px(20, 14, 3.6), q = [p[0] + 2, p[1] + 1]; await drag(p, q); assert.deepEqual(await at('k'), [20, 14])
  const a = await px(20, 14), b = await px(23, 14); await drag(p, [p[0] + b[0] - a[0], p[1] + b[1] - a[1]]); assert.deepEqual(await at('k'), [23, 14])
  await dm.evaluate(() => ygdrasil.press('view')); await dm.waitForTimeout(1500); assert.equal(JSON.parse(board).tokens.find(t => t.id === 'k').up, 30)
})
await test('pared de un solo lado desde el menú: cambia lo que ve el grupo y trae flecha', async () => {
  await set(dm, 'k', { x: 10, y: 5, up: 0 }); await set(dm, 'n', { x: 10, y: 7 }); const sees = x => dm.evaluate(x => { S.state.explored.clear(); S.look(); return S.state.explored.has(6 * 40 + x) }, x)
  await dm.evaluate(() => { S.state.walls = [{ x1: 13, y1: 0, x2: 13, y2: 28 }]; S.redraw() }); assert.equal(await sees(16), false)
  const pick = async v => { await dm.mouse.click(...await dm.evaluate(() => { const v = S.view.controls.target.clone().set(13, 0, 9.5).project(S.view.camera); return [(v.x + 1) / 2 * innerWidth, (1 - v.y) / 2 * innerHeight] }), { button: 'right' }); await choose(dm, dm.locator('#menu label', { hasText: 'Tapa la vista' }).locator('select'), v); await dm.keyboard.press('Escape'); await dm.mouse.click(5, 5) }
  await pick('1'); const one = await sees(16); await shot(dm, 'un-lado'); await pick('-1'); const other = await sees(16); assert.notEqual(one, other)
  await dm.evaluate(() => { S.state.walls = []; S.redraw() })
})
await test('elegir imagen: pide el selector, la carga y deja a todos adentro', async () => {
  await dm.evaluate(() => ygdrasil.press('file')); await dm.waitForTimeout(200); assert.ok(actions.some(a => a.kind === 'pick' && a.text === 'file'))
  await set(dm, 'e', { x: 39, y: 27 }); file = { name: 'cueva', type: 'image/*', data: png(60, 40) }; await dm.evaluate(() => ygdrasil.file('file')); await dm.waitForFunction(() => S.state.cols === 30)
  assert.deepEqual(await at('e'), [29, 19]); await dm.evaluate(() => ygdrasil.set('map-width', 24)); assert.deepEqual(await dm.evaluate(() => [S.state.cols, S.state.rows]), [24, 16])
  const o = JSON.parse(actions.filter(a => a.kind === 'options').at(-1).text); assert.equal(o.map, true); assert.equal(o.width, 24); await dm.evaluate(() => S.setView(false)); await dm.waitForTimeout(200); await shot(dm, 'mapa')
})
await test('una imagen que no abre no borra el mapa que ya estaba', async () => {
  file = { name: 'rota', type: 'image/*', data: Buffer.from('no soy imagen') }; await dm.evaluate(() => ygdrasil.file('file')); await dm.waitForFunction(() => /No se pudo abrir/.test(document.getElementById('note').textContent)); assert.equal(await dm.evaluate(() => S.state.map?.width), 24)
})
await test('elegir .glb: entra, se guarda y uno roto avisa', async () => {
  file = { name: 'caja%20grande', type: 'application/octet-stream', data: glb() }; await dm.evaluate(() => ygdrasil.file('model')); await dm.waitForFunction(() => S.state.props.length === 1 && S.state.props[0].mesh.children.length); assert.equal(await dm.evaluate(() => S.state.props[0].name), 'caja grande')
  await dm.waitForTimeout(1500); assert.equal(JSON.parse(board).props.length, 1)
  file = { name: 'roto', type: 'application/octet-stream', data: Buffer.from('nada') }; await dm.evaluate(() => ygdrasil.file('model')); await dm.waitForFunction(() => /No se pudo abrir ese modelo/.test(document.getElementById('note').textContent)); assert.equal(await dm.evaluate(() => S.state.props.length), 1)
})
await test('arrastrar de la lista: marca dónde cae, mueve al que ya está y pone al nuevo en su lugar', async () => {
  const frac = async (x, y) => (await px(x, y)).map((n, i) => n / (i ? 560 : 800))
  const a = await frac(8, 8); await dm.evaluate(([u, v]) => ygdrasil.over(u, v, 2, 'Troll'), a); assert.equal(await note(), 'Troll'); await shot(dm, 'arrastrar')
  await dm.evaluate(([u, v]) => ygdrasil.put('k', u, v), a); assert.deepEqual(await at('k'), [8, 8]); assert.equal(await note(), '')
  const b = await frac(23, 15); await dm.evaluate(([u, v]) => ygdrasil.put('t', u, v), b); fight.tokens.push(token('t', 'Troll', { size: 2 })); await dm.waitForFunction(() => S.state.tokens.some(t => t.id === 't')); assert.deepEqual(await at('t'), [22, 14])
  await dm.waitForTimeout(1500); assert.ok(JSON.parse(board).tokens.some(t => t.id === 't' && t.x === 22))
})
await test('Ctrl+K con el mapa enfocado llega a la app', async () => { await dm.keyboard.press('Control+k'); await dm.waitForTimeout(100); const k = actions.filter(a => a.kind === 'key').at(-1); assert.deepEqual([k?.text, k?.ids], ['k', ['ctrl']]) })

const players = await open('&jugadores')
await test('jugadores: no ven al oculto ni los botones, y cada quien está donde lo puso el DM', async () => {
  assert.equal(await players.evaluate(() => S.state.tokens.find(t => t.id === 'e').mesh.visible), false); assert.equal(await players.isVisible('#tools'), false); assert.equal(await players.isVisible('#options'), false)
  assert.deepEqual(await players.evaluate(() => S.state.tokens.map(t => [t.id, t.x, t.y])), await dm.evaluate(() => S.state.tokens.map(t => [t.id, t.x, t.y]))); await shot(players, 'jugadores')
})
await test('Señalar: el punto les sale a los jugadores', async () => {
  await dm.evaluate(() => ygdrasil.pick('senalar')); await dm.mouse.click(...await px(6, 6)); const t = Date.now()
  await players.waitForFunction(() => S.pulsing(), null, { timeout: 5000 }); console.log(`     tardó ${Date.now() - t} ms`); await dm.evaluate(() => ygdrasil.pick('mover'))
})
await test('Miren aquí: los jugadores ven el mismo lugar y el mismo tamaño, también de 3D a 2D', async () => {
  const look = p => p.evaluate(() => S.cueView())
  await dm.evaluate(() => { const c = S.view.controls, v = S.view.camera; v.position.x += 4 - c.target.x; c.target.x = 4; v.zoom = 2.5; v.updateProjectionMatrix(); c.update(); ygdrasil.press('pull') }); const a = await look(dm)
  await players.waitForFunction(a => Math.abs(S.cueView().span - a.span) < .1 && Math.abs(S.cueView().x - a.x) < .1, a, { timeout: 5000 })
  await dm.evaluate(() => { ygdrasil.press('view'); S.view.controls.target.x = 9; S.view.camera.position.set(9, 8, 16); S.view.controls.update(); ygdrasil.press('pull') }); const b = await look(dm)
  await players.waitForFunction(b => Math.abs(S.cueView().span - b.span) < .1 && Math.abs(S.cueView().x - b.x) < .1, b, { timeout: 5000 })
})
await test('enseñar una imagen tapa el mapa de los jugadores y luego se quita', async () => {
  show = '1'; await players.waitForSelector('#shown:visible'); await players.waitForFunction(() => document.getElementById('shown').naturalWidth === 60); await shot(players, 'imagen'); show = ''; await players.waitForSelector('#shown', { state: 'hidden' })
})
await test('al volver a abrir, todo sigue en su lugar', async () => {
  const before = await dm.evaluate(() => S.state.tokens.map(t => [t.id, t.x, t.y])); await dm.close(); const again = await open('&panel'); assert.deepEqual(await again.evaluate(() => S.state.tokens.map(t => [t.id, t.x, t.y])), before)
})
await test('sin errores en la consola', () => assert.deepEqual(errors, []))
await browser.close(); server.close(); console.log(bad ? `${bad} mal` : 'todo bien'); process.exit(bad ? 1 : 0)
