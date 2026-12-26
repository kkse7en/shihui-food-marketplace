import test from 'node:test'
import assert from 'node:assert/strict'
import { quote, termsChanged, pickupGroups, pickupPhase, matchesPickup, total, usableMinutes } from '../src/utils/checkout.ts'
import { bag, switchBag } from '../src/store/cart.ts'

const offer = {
  id: 'a', storeId: 'store1', storeName: '面包房', address: '中山路 10 号',
  name: '面包', price: 9.9, unit: '1 份', stock: 4,
  pickupDate: '2026-10-22', pickupStart: '18:00', pickupEnd: '20:00',
}
const cartLine = { offerId: offer.id, quantity: 1, selected: true, ...quote(offer) }

test('取货时段按上海时间计算，含开始时刻，不含截止时刻', () => {
  assert.equal(pickupPhase(offer, Date.parse('2026-10-22T09:59Z')), 'early')
  assert.equal(pickupPhase(offer, Date.parse('2026-10-22T10:00Z')), 'open')
  assert.equal(pickupPhase(offer, Date.parse('2026-10-22T12:00Z')), 'past')
  assert.equal(pickupPhase({ ...offer, pickupEnd: '23:59' }, Date.parse('2026-10-22T15:59Z')), 'past')
})

test('跨午夜及 19 点后筛选只保留符合时段的商品', () => {
  assert.ok(matchesPickup(offer, 'tomorrow', Date.parse('2026-10-21T15:59Z')))
  assert.ok(matchesPickup(offer, 'today', Date.parse('2026-10-21T16:00Z')))
  const now = Date.parse('2026-10-22T11:00Z')
  assert.ok(matchesPickup(offer, 'now', now))
  assert.ok(matchesPickup(offer, 'after19', now))
  assert.ok(!matchesPickup(offer, 'before19', now))
  assert.ok(!matchesPickup(offer, 'after21', now))
})

test('加袋后商品条件改变需确认，其他顾客购买不改变报价', () => {
  for (const change of [{ name: '新品' }, { price: 10 }, { unit: '半份' },
    { pickupDate: '2026-10-23' }, { pickupStart: '19:00' }, { pickupEnd: '21:00' }]) {
    assert.ok(termsChanged(cartLine, { ...offer, ...change }))
  }
  assert.ok(!termsChanged(cartLine, { ...offer, stock: 2, version: 3 }))
})

test('拆单预览按门店及重叠时段合并，相邻时段分开，金额按分累加', () => {
  const lines = [
    { offer: { ...offer, id: 'b', pickupStart: '19:00', pickupEnd: '21:00' }, quantity: 2 },
    { offer: { ...offer, id: 'c', pickupStart: '20:00', pickupEnd: '21:00' }, quantity: 1 },
    { offer: { ...offer, id: 'd', storeId: 'store2' }, quantity: 1 },
    { offer, quantity: 1 },
  ]
  const groups = pickupGroups(lines)
  assert.equal(groups.length, 3)
  assert.deepEqual(groups[0], {
    storeId: offer.storeId, storeName: offer.storeName, address: offer.address, pickupDate: offer.pickupDate,
    items: [{ name: offer.name, quantity: 1 }, { name: offer.name, quantity: 2 }],
    pickupStart: '19:00', pickupEnd: '20:00', quantity: 3, cents: 2970,
  })
  assert.equal(total([{ price: 0.1, quantity: 3 }]), 0.3)
})

test('游客登录保留勾选，刷新保留待核对的原请求，账号间购物袋隔离', t => {
  const storage = new Map()
  Object.defineProperty(globalThis, 'sessionStorage', { configurable: true, value: {
    getItem: key => storage.get(key), setItem: (key, value) => storage.set(key, value), removeItem: key => storage.delete(key),
  } })
  t.after(() => { switchBag(null); delete globalThis.sessionStorage })
  switchBag('buyer')
  bag.lines.push({ ...cartLine, offerId: 'old' })
  switchBag('guest')
  bag.lines.push(cartLine, { ...cartLine, offerId: 'b', selected: false })
  bag.guestFavorites.push('a')
  switchBag('guest')
  assert.deepEqual(bag.guestFavorites, ['a'])
  switchBag('buyer', true)
  assert.deepEqual(bag.lines.map(line => line.selected), [true, false, false])
  const request = { requestKey: 'test-checkout-id', lines: [{ offerId: 'a', quantity: 1, ...quote(offer) }] }
  bag.pending = request
  switchBag('other')
  assert.equal(bag.lines.length, 0)
  assert.equal(bag.pending, null)
  switchBag('buyer')
  assert.deepEqual(bag.pending, request)
  assert.deepEqual(bag.lines.map(line => line.selected), [true, false, false])
})

test('同店跨日分单，临近截止仅计仍可取的分钟', () => {
  const tomorrow = { ...offer, id: 'next', pickupDate: '2026-10-23' }
  const plan = pickupGroups([{ offer: tomorrow, quantity: 1 }, { offer, quantity: 1 }])
  assert.equal(plan.length, 2)
  assert.equal(usableMinutes(offer, Date.parse('2026-10-22T09:59Z')), 120)
  assert.equal(usableMinutes(offer, Date.parse('2026-10-22T11:45Z')), 15)
  assert.equal(usableMinutes(offer, Date.parse('2026-10-22T12:00Z')), 0)
})

test('单店 1023 种时段组合的分组数与穷举结果一致', () => {
  const windows = []
  for (let start = 16; start < 20; start++) for (let end = start + 1; end <= 20; end++) {
    const id = start + '-' + end
    windows.push({ ...offer, id, name: id, pickupStart: start + ':00', pickupEnd: end + ':00' })
  }
  const hours = ['16:00', '17:00', '18:00', '19:00']
  const schedules = Array.from({ length: 1 << hours.length }, (_, bits) => hours.filter((_, i) => bits & (1 << i)))
    .sort((a, b) => a.length - b.length)
  for (let mask = 1; mask < (1 << windows.length); mask++) {
    const selected = windows.filter((_, i) => mask & (1 << i))
    const best = schedules.find(times => selected.every(w => times.some(t => w.pickupStart <= t && t < w.pickupEnd)))
    const groups = pickupGroups(selected.map(w => ({ offer: w, quantity: 1 })))
    assert.equal(groups.length, best.length)
    assert.deepEqual(groups.flatMap(g => g.items.map(item => item.name)).sort(), selected.map(w => w.name).sort())
    for (const g of groups) {
      assert.ok(g.pickupStart < g.pickupEnd)
      const members = selected.filter(w => g.items.some(item => item.name === w.name))
      assert.equal(g.pickupStart, members.map(w => w.pickupStart).sort().at(-1))
      assert.equal(g.pickupEnd, members.map(w => w.pickupEnd).sort()[0])
    }
  }
})
