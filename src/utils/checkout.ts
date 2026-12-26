import { shanghaiKey } from './format.ts'
import type { CartLine, FoodOffer, PickupOrder } from '../types'

type Window = Pick<FoodOffer, 'pickupDate' | 'pickupStart' | 'pickupEnd'>

export function pickupPhase(window: Window, now: number) {
  const day = window.pickupDate + 'T'
  if (now >= Date.parse(day + window.pickupEnd + ':00+08:00')) return 'past'
  return now < Date.parse(day + window.pickupStart + ':00+08:00') ? 'early' : 'open'
}

export function matchesPickup(window: Window, slot: string, now: number) {
  switch (slot) {
    case 'now': return pickupPhase(window, now) === 'open'
    case 'today': return window.pickupDate === shanghaiKey(0, now)
    case 'tomorrow': return window.pickupDate === shanghaiKey(1, now)
    case 'before19': return window.pickupStart < '19:00' && now < Date.parse(window.pickupDate + 'T19:00:00+08:00')
    case 'after19': return window.pickupEnd > '19:00'
    case 'after21': return window.pickupEnd > '21:00'
    default: return true
  }
}

export function quote(offer: FoodOffer) {
  const { name, unit, pickupDate, pickupStart, pickupEnd } = offer
  return { expectedPrice: offer.price, expectedOffer: { name, unit, pickupDate, pickupStart, pickupEnd } }
}

export function termsChanged(line: CartLine, offer: FoodOffer) {
  const old = line.expectedOffer
  return line.expectedPrice !== offer.price || old.name !== offer.name || old.unit !== offer.unit
    || old.pickupDate !== offer.pickupDate || old.pickupStart !== offer.pickupStart || old.pickupEnd !== offer.pickupEnd
}

export function total(lines: Pick<PickupOrder['lines'][number], 'price' | 'quantity'>[]) {
  return lines.reduce((sum, line) => sum + Math.round(line.price * 100) * line.quantity, 0) / 100
}

export function pickupGroups(lines: { offer: FoodOffer; quantity: number }[]) {
  type Group = Window & {
    storeId: string; storeName: string; address: string; quantity: number; cents: number
    items: { name: string; quantity: number }[]
  }
  const groups: Group[] = []
  const current = new Map<string, Group>()
  const sorted = [...lines].sort(({ offer: a }, { offer: b }) =>
    a.pickupDate.localeCompare(b.pickupDate) || a.pickupEnd.localeCompare(b.pickupEnd) || a.id.localeCompare(b.id))
  for (const { offer, quantity } of sorted) {
    const { storeId, storeName, address, pickupDate, pickupStart, pickupEnd } = offer
    let group = current.get(storeId)
    if (!group || group.pickupDate !== pickupDate || pickupStart >= group.pickupEnd) {
      group = { storeId, storeName, address, pickupDate, pickupStart, pickupEnd, quantity: 0, cents: 0, items: [] }
      current.set(storeId, group)
      groups.push(group)
    }
    if (group.pickupStart < pickupStart) group.pickupStart = pickupStart
    group.items.push({ name: offer.name, quantity })
    group.quantity += quantity
    group.cents += Math.round(offer.price * 100) * quantity
  }
  return groups
}

export function usableMinutes(window: Window, now: number) {
  const start = Date.parse(window.pickupDate + 'T' + window.pickupStart + ':00+08:00')
  const end = Date.parse(window.pickupDate + 'T' + window.pickupEnd + ':00+08:00')
  return Math.max(0, Math.ceil((end - Math.max(start, now)) / 60000))
}
