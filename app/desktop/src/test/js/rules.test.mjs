// Reglas del tablero. Se corren con: node --test app/desktop/src/test/js/*.test.mjs
import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
const src = readFileSync(new URL('../../main/resources/tablero/rules.js', import.meta.url), 'utf8')
const { reach, sees, passes, footprint } = await import('data:text/javascript,' + encodeURIComponent(src))
const C = 12, R = 8, at = (x, y) => y * C + x
// Pared vertical en x=5 con un hueco de [gap] casillas desde y=3.
const wall = gap => [{ x1: 5, y1: 0, x2: 5, y2: 3 }, { x1: 5, y1: 3 + gap, x2: 5, y2: R }]

test('una casilla: rodea la pared y el terreno difícil cuesta doble', () => {
  const r = reach([4, 3], C, R, wall(1)); assert.equal(r.cost.get(at(5, 3)), 5)
  assert.ok(r.cost.get(at(5, 0)) > 15)
  assert.equal(reach([0, 0], C, R, [], new Set([at(1, 0), at(1, 1), at(0, 1)])).cost.get(at(1, 0)), 10)
})
test('una ficha grande no cabe por un hueco de una casilla', () => {
  assert.equal(reach([1, 3], C, R, wall(1), new Set(), 2).to(at(7, 3)), null)
  assert.ok(reach([1, 3], C, R, wall(1), new Set(), 1).to(at(7, 3)))
  assert.equal(reach([1, 2], C, R, wall(2), new Set(), 3).to(at(7, 3)), null)
})
test('por un hueco de su tamaño sí pasa, y solo por ahí', () => {
  const r = reach([1, 3], C, R, wall(2), new Set(), 2), path = r.to(at(7, 3)); assert.equal(r.cost.get(at(7, 3)), 30)
  assert.ok(path.includes(at(4, 3)) && path.includes(at(5, 3)))
  assert.ok(!r.cost.has(at(4, 1))) // quedaría con la pared en medio
  assert.ok(reach([0, 2], C, R, wall(3), new Set(), 3).to(at(6, 3)))
})
test('entre caminos iguales va derecho', () => {
  assert.deepEqual(reach([5, 1], C, R, []).to(at(5, 5)), [1, 2, 3, 4, 5].map(y => at(5, y))); assert.deepEqual(reach([8, 3], C, R, []).to(at(4, 3)), [8, 7, 6, 5, 4].map(x => at(x, 3)))
})
test('no se sale del mapa', () => {
  const r = reach([0, 0], C, R, [], new Set(), 3)
  assert.ok(r.cost.has(at(C - 3, R - 3))); assert.ok(!r.cost.has(at(C - 2, 0))); assert.ok(!r.cost.has(at(0, R - 2)))
})
test('el terreno difícil cuenta si cualquier casilla nueva lo pisa, no la que ya pisaba', () => {
  const mud = new Set([at(2, 1)]), r = reach([0, 0], C, R, [], mud, 2)
  assert.equal(r.cost.get(at(1, 0)), 10)
  assert.equal(reach([1, 0], C, R, [], mud, 2).cost.get(at(2, 0)), 5)
})
test('puerta cerrada estorba y abierta no, también a las grandes', () => {
  const door = open => [...wall(2), { x1: 5, y1: 3, x2: 5, y2: 5, door: true, open }]
  assert.equal(reach([1, 3], C, R, door(false), new Set(), 2).to(at(7, 3)), null)
  assert.ok(reach([1, 3], C, R, door(true), new Set(), 2).to(at(7, 3)))
})
test('pared de un solo lado: se ve desde uno, no desde el otro, y nadie la cruza', () => {
  for (const oneway of [1, -1]) {
    const w = [{ x1: 5, y1: 0, x2: 5, y2: R, oneway }], left = sees([3, 3], [7, 3], w), right = sees([7, 3], [3, 3], w)
    assert.notEqual(left, right); assert.equal(passes([3, 3], [7, 3], w), false); assert.equal(passes([7, 3], [3, 3], w), false)
    assert.equal(reach([3, 3], C, R, w).to(at(7, 3)), null)
  }
})
test('el mapa más grande con muchas paredes responde a tiempo', () => {
  const many = Array.from({ length: 200 }, (_, i) => ({ x1: i % 110, y1: (i * 7) % 110, x2: i % 110 + 4, y2: (i * 7) % 110 }))
  const t = performance.now(); reach([0, 0], 120, 120, many, new Set(), 4); const ms = performance.now() - t
  console.log(`120x120, 200 paredes, ficha de 4: ${ms.toFixed(0)} ms`); assert.ok(ms < 3000)
})
test('casillas que ocupa', () => assert.deepEqual(footprint(1, 1, 2, C), [13, 14, 25, 26]))
