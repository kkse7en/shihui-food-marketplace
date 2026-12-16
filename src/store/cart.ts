import { reactive, watch } from 'vue'
import type { CartLine } from '../types'

interface Bag {
  lines: CartLine[]
  guestFavorites: string[]
  pending: { requestKey: string; lines: Omit<CartLine, 'selected'>[] } | null
}

export const bag = reactive<Bag>({ lines: [], pending: null, guestFavorites: [] })
let storageKey = ''

function validLine(line: CartLine) {
  return typeof line?.offerId === 'string' && typeof line.expectedOffer?.name === 'string'
    && Number.isFinite(line.expectedPrice) && Number.isInteger(line.quantity) && line.quantity > 0
}

function save() {
  if (!storageKey) return
  try { sessionStorage.setItem(storageKey, JSON.stringify(bag)) }
  catch { /* Storage may be disabled or full. */ }
}
watch(bag, save, { flush: 'sync' })

export function switchBag(owner: string | null, transferGuest = false) {
  const moving = transferGuest ? bag.lines : []
  const key = owner ? 'shihui-bag:' + owner : ''
  let saved: Bag | null = null
  try {
    if (storageKey === 'shihui-bag:guest' && key !== storageKey) sessionStorage.removeItem(storageKey)
    if (key) saved = JSON.parse(sessionStorage.getItem(key) ?? 'null')
  } catch { /* Start with an empty bag if session data is unavailable. */ }

  storageKey = ''
  const pending = saved?.pending
  bag.pending = pending?.requestKey && Array.isArray(pending.lines) && pending.lines.length
    && pending.lines.every(line => validLine({ ...line, selected: true })) ? pending : null
  bag.lines = Array.isArray(saved?.lines) ? saved.lines.filter(validLine) : []
  bag.guestFavorites = owner === 'guest' && Array.isArray(saved?.guestFavorites) ? saved.guestFavorites : []
  if (moving.length) {
    const existing = bag.lines
    if (bag.pending) {
      const ids = new Set(existing.map(line => line.offerId))
      bag.lines = [...existing, ...moving.filter(line => !ids.has(line.offerId))]
    } else {
      const ids = new Set(moving.map(line => line.offerId))
      const unselected = existing.filter(line => !ids.has(line.offerId)).map(line => ({ ...line, selected: false }))
      bag.lines = [...moving, ...unselected]
    }
  }
  storageKey = key
  save()
}
