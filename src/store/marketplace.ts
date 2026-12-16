import { computed, reactive, ref } from 'vue'
import { api, ApiError, clearCsrf } from '../api'
import { bag, switchBag } from './cart'
import { quote, termsChanged } from '../utils/checkout'
import type { Account, CategoryId, FoodCategory, FoodOffer, MerchantApplication, MerchantStatus, Notification, PickupOrder, ToastMessage } from '../types'

interface ServerState {
  offers: FoodOffer[]
  favorites: string[]
  archivedFavorites: { id: string; name: string; storeName: string; expired: boolean }[]
  orders: PickupOrder[]
  orderCounts: Record<string, number>
  historyCursor: string | null
  dashboard: { pending: number; active: number } | null
  unreadTotal: number
  application: MerchantApplication | null
  applications: MerchantApplication[]
  merchantStatus: MerchantStatus
  storeId: string | null
  categories: FoodCategory[]
  notifications: Notification[]
  user: Account | null
  reviewSession: boolean
}
export const marketplace = reactive<ServerState & {
  toasts: ToastMessage[]; authOpen: boolean;
  lastOrderId: string | null; loaded: boolean; loading: boolean; busy: boolean; error: string; connected: boolean
}>({
  offers: [], favorites: [], archivedFavorites: [], orders: [], orderCounts: {}, application: null, applications: [], merchantStatus: 'none',
  storeId: null, categories: [], notifications: [], user: null, reviewSession: false, historyCursor: null, dashboard: null, unreadTotal: 0, toasts: [],
  authOpen: false, lastOrderId: null, loaded: false, loading: false, busy: false, error: '', connected: false,
})
const savedGuestRole = sessionStorage.getItem('shihui-guest')
export const guestRole = ref<Account['role'] | null>(
  savedGuestRole === 'CUSTOMER' || savedGuestRole === 'MERCHANT' || savedGuestRole === 'ADMIN' ? savedGuestRole : null,
)
if (guestRole.value === 'CUSTOMER') switchBag('guest')
export const activeRole = computed(() => marketplace.user?.role ?? guestRole.value)
export const favoriteIds = computed(() => guestRole.value === 'CUSTOMER' ? bag.guestFavorites : marketplace.favorites)

export function setGuestRole(role: Account['role'] | null) {
  if (guestRole.value === role) return
  guestRole.value = role
  switchBag(role === 'CUSTOMER' ? 'guest' : null)
  marketplace.toasts = []
  if (role) sessionStorage.setItem('shihui-guest', role)
  else sessionStorage.removeItem('shihui-guest')
}

export const cartCount = computed(() => bag.lines.reduce((sum, line) => sum + line.quantity, 0))
const maxOrderLines = 30
export const currentTime = ref(Date.now())
export function isOfferCurrent(offer: FoodOffer) { return Date.parse(`${offer.pickupDate}T${offer.pickupEnd}:00+08:00`) > currentTime.value }
export const availableOffers = computed(() => marketplace.offers.filter(o => o.status === 'active' && o.stock > 0 && isOfferCurrent(o)))
export const orderCount = computed(() => Object.values(marketplace.orderCounts).reduce((sum, n) => sum + n, 0))
export const customerOrders = computed(() => allOrders.value.filter(o => o.userId === marketplace.user?.id))
export const unreadCount = computed(() => marketplace.unreadTotal)

let toastId = 0
export function pushToast(message: string, tone: ToastMessage['tone'] = 'success') {
  const id = ++toastId
  marketplace.toasts = [{ id, message, tone }]
  window.setTimeout(() => { marketplace.toasts = marketplace.toasts.filter(t => t.id !== id) }, 4500)
}

let stream: EventSource | null = null
let sessionUser: string | null = null
let refreshPromise: Promise<void> | null = null
let refreshAgain = false
let initialized = false
const history = ref<PickupOrder[]>([])
const olderCursor = ref<string | null>(null)
export const allOrders = computed(() => {
  const ids = new Set(marketplace.orders.map(order => order.id))
  return [...marketplace.orders, ...history.value.filter(order => !ids.has(order.id))]
})
export const moreOrders = computed(() => history.value.length ? olderCursor.value : marketplace.historyCursor)
export const historyBusy = ref(false)
export async function loadHistory() {
  const user = marketplace.user?.id
  if (!user || historyBusy.value || !moreOrders.value) return
  historyBusy.value = true
  try {
    const page = await api<{ orders: PickupOrder[]; next: string | null }>(
      '/orders/history?before=' + encodeURIComponent(moreOrders.value))
    if (user !== marketplace.user?.id) return
    history.value.push(...page.orders)
    olderCursor.value = page.next
  } catch { pushToast('无法加载历史订单，请重试', 'error') }
  finally { historyBusy.value = false }
}

function requestId() {
  const bytes = crypto.getRandomValues(new Uint8Array(16))
  return Array.from(bytes, byte => byte.toString(16).padStart(2, '0')).join('')
}

const streamClientId = requestId()

function connect() {
  stream?.close(); stream = null; marketplace.connected = false
  if (!marketplace.user) return
  stream = new EventSource(`/api/events?clientId=${encodeURIComponent(streamClientId)}`)
  stream.addEventListener('connected', () => { marketplace.connected = true; void refreshState() })
  stream.addEventListener('changed', () => { void refreshState() })
  stream.onerror = () => { marketplace.connected = false }
}

export function refreshState(): Promise<void> {
  refreshAgain = true
  if (refreshPromise) return refreshPromise
  refreshPromise = (async () => {
    do {
      refreshAgain = false
      try {
        const state = await api<ServerState>('/state')
        const oldUser = marketplace.user?.id
        const known = new Set(marketplace.notifications.map(n => n.id))
        const sameUser = oldUser === state.user?.id
        if (marketplace.loaded && sameUser && !marketplace.busy) {
          const fresh = state.notifications.filter(n => !known.has(n.id) && !n.isRead)
          if (fresh.length) pushToast(fresh[0]!.title, 'info')
        }
        if (sameUser && history.value.length) {
          const knownIds = new Set([...state.orders, ...history.value].map(o => o.id))
          const displaced = marketplace.orders.filter(o => !knownIds.has(o.id) && !['ready', 'pending'].includes(o.status))
          history.value.unshift(...displaced)
        }
        Object.assign(marketplace, state, { loaded: true, loading: false, error: '' })
        if (!sameUser || (state.user && guestRole.value)) {
          const transfer = guestRole.value === 'CUSTOMER' && state.user?.role === 'CUSTOMER'
          const favorites = transfer ? bag.guestFavorites : []
          switchBag(state.user?.role === 'CUSTOMER' ? state.user.id : null, transfer)
          guestRole.value = null
          sessionStorage.removeItem('shihui-guest')
          marketplace.lastOrderId = null
          marketplace.toasts = []
          history.value = []
          olderCursor.value = null
          for (const id of favorites) {
            if (!state.favorites.includes(id) && state.offers.some(o => o.id === id)) {
              try {
                await api('/favorites/' + encodeURIComponent(id), 'PUT')
                marketplace.favorites.push(id)
              } catch { pushToast('部分游客收藏未能同步，请重新收藏', 'info') }
            }
          }
        }
        if (!bag.pending) {
          const offers = new Map(state.offers.map(o => [o.id, o]))
          for (const line of bag.lines) {
            const offer = offers.get(line.offerId)
            if (!offer || offer.stock < line.quantity || !isOfferCurrent(offer)) line.selected = false
          }
        }
        const nextUser = state.user?.id ?? null
        if (nextUser !== sessionUser) { sessionUser = nextUser; connect() }
      } catch (error) {
        marketplace.error = error instanceof Error ? error.message : '无法连接服务'
        marketplace.loading = false
      }
    } while (refreshAgain)
  })().finally(() => { refreshPromise = null })
  return refreshPromise
}

export function initializeMarketplace(): Promise<void> {
  if (initialized) return refreshPromise ?? Promise.resolve()
  initialized = true; marketplace.loading = true
  window.setInterval(() => {
    const now = Date.now()
    if (Math.floor(now / 60000) !== Math.floor(currentTime.value / 60000)) currentTime.value = now
  }, 1000)
  const ready = refreshState()
  let tick = 0
  window.setInterval(() => {
    if (!document.hidden && (!marketplace.connected || ++tick % 4 === 0)) void refreshState()
  }, 15000)
  window.addEventListener('online', () => { void refreshState() })
  window.addEventListener('pagehide', () => {
    stream?.close()
    stream = null
    marketplace.connected = false
  })
  window.addEventListener('pageshow', (event) => {
    if (event.persisted && !stream) connect()
  })
  document.addEventListener('visibilitychange', () => { if (!document.hidden) void refreshState() })
  return ready
}

async function mutate<T>(path: string, method: string, body: unknown, message: string): Promise<T | null> {
  if (guestRole.value) { marketplace.authOpen = true; return null }
  if (marketplace.busy) return null
  marketplace.busy = true
  try {
    const result = await api<T>(path, method, body)
    await refreshState()
    if (message) pushToast(message)
    return result
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      stream?.close(); stream = null; sessionUser = null
      Object.assign(marketplace, { user: null, orders: [], orderCounts: {}, favorites: [], archivedFavorites: [], notifications: [], application: null, applications: [], storeId: null, merchantStatus: 'none', unreadTotal: 0, dashboard: null, historyCursor: null, connected: false, authOpen: true })
      history.value = []; switchBag(null)
    }
    if (path === '/orders/checkout') {
      if (error instanceof ApiError && error.status >= 400 && error.status < 500) bag.pending = null
      else {
        pushToast('预订结果尚未确认，请用原请求重试', 'info')
        return null
      }
    }
    pushToast(error instanceof Error ? error.message : '操作失败，请重试', 'error')
    if (error instanceof ApiError && error.status === 409) await refreshState()
    return null
  } finally { marketplace.busy = false }
}

async function authenticate(path: string, body: unknown) {
  if (marketplace.busy) return { ok: false, message: '正在提交，请稍候' }
  marketplace.busy = true
  try {
    await api(path, 'POST', body)
    clearCsrf()
    await refreshState()
    if (marketplace.error || !marketplace.user) throw new Error('账号已验证，暂时无法加载数据，请重试')
    marketplace.authOpen = false
    return { ok: true, message: '' }
  } catch (error) { return { ok: false, message: error instanceof Error ? error.message : '登录失败，请重试' } }
  finally { marketplace.busy = false }
}
export function signIn(username: string, password: string, role: Account['role'], displayName?: string) {
  return authenticate(displayName === undefined ? '/auth/login' : '/auth/register', { username, password, role, displayName })
}
export function signInForReview(token: string) {
  return authenticate('/auth/admin-review', { token })
}
export async function saveProfile(profile: { username: string; displayName: string; avatar?: string; currentPassword?: string; newPassword?: string }) {
  return !!await mutate('/auth/profile', 'PUT', profile, '账号资料已保存')
}
export async function signOut() {
  if (guestRole.value) { setGuestRole(null); return }
  const done = await mutate('/auth/logout', 'POST', undefined, '已退出登录')
  if (done) clearCsrf()
}

export async function clearExpiredFavorites() {
  await mutate('/favorites/expired', 'DELETE', undefined, '已清理过期收藏')
}

export async function toggleFavorite(id: string) {
  if (guestRole.value === 'CUSTOMER') {
    bag.guestFavorites = bag.guestFavorites.includes(id)
      ? bag.guestFavorites.filter(item => item !== id)
      : [...bag.guestFavorites, id]
    return
  }
  if (!marketplace.user) { marketplace.authOpen = true; return }
  const exists = marketplace.favorites.includes(id)
  await mutate(`/favorites/${id}`, exists ? 'DELETE' : 'PUT', undefined, exists ? '已取消收藏' : '已收藏这份好食')
}

export function addToCart(offer: FoodOffer, quantity = 1) {
  if (bag.pending) { pushToast('请先在购物袋核对上次预订结果', 'info'); return false }
  if (marketplace.busy) return false
  if (!Number.isInteger(quantity) || quantity < 1 || offer.status !== 'active' || !isOfferCurrent(offer) || offer.stock < quantity) { pushToast('这份余量已售罄或不在可售时间内', 'error'); return false }
  const line = bag.lines.find(l => l.offerId === offer.id)
  if (line) {
    if (line.quantity + quantity > offer.stock) { pushToast('已达到当前可预订数量', 'error'); return false }
    line.quantity += quantity
    line.selected = true
  } else {
    if (bag.lines.length >= maxOrderLines) {
      pushToast('购物袋最多放 30 种商品，请先提交或移除部分商品。', 'info')
      return false
    }
    bag.lines.push({ offerId: offer.id, quantity, selected: true, ...quote(offer) })
  }
  return true
}
export function setCartQuantity(id: string, quantity: number) {
  if (marketplace.busy || bag.pending) return
  const line = bag.lines.find(item => item.offerId === id)
  if (!line || !Number.isInteger(quantity)) return
  if (quantity < 1) { removeFromCart(id); return }
  if (quantity > line.quantity) {
    const offer = marketplace.offers.find(item => item.id === id)
    if (!offer || offer.status !== 'active' || !isOfferCurrent(offer) || quantity > offer.stock) {
      pushToast('数量不能超过当前余量', 'error')
      return
    }
  }
  line.quantity = quantity
}
export function removeFromCart(id: string) {
  if (!marketplace.busy && !bag.pending) bag.lines = bag.lines.filter(line => line.offerId !== id)
}
export async function createOrder() {
  const user = marketplace.user
  if (!user) { marketplace.authOpen = true; return null }
  if (marketplace.busy) return null
  if (!bag.pending) {
    const selected = bag.lines.filter(line => line.selected)
    if (!selected.length) return null
    if (selected.length > maxOrderLines) {
      pushToast('一次最多预订 30 种商品，请分次提交', 'info')
      return null
    }
    for (const line of selected) {
      const offer = marketplace.offers.find(item => item.id === line.offerId)
      if (!offer || !isOfferCurrent(offer) || offer.stock < line.quantity || termsChanged(line, offer)) {
        pushToast('商品信息已变化，请核对后再预订', 'error')
        return null
      }
    }
    bag.pending = {
      requestKey: requestId(),
      lines: selected.map(({ offerId, quantity, expectedPrice, expectedOffer }) =>
        ({ offerId, quantity, expectedPrice, expectedOffer: { ...expectedOffer } })),
    }
  }
  const request = bag.pending
  const result = await mutate<{ ids: string[] }>('/orders/checkout', 'POST', request, '')
  if (result && marketplace.user?.id === user.id) {
    const submitted = new Set(request.lines.map(line => line.offerId))
    bag.lines = bag.lines.filter(line => !submitted.has(line.offerId))
    bag.pending = null
    marketplace.lastOrderId = result.ids[0] ?? null
    pushToast(marketplace.error ? '已提交预订，正在同步订单' : '已提交 ' + result.ids.length + ' 笔预订，等待商家确认')
  }
  return result
}
export async function updateOrderStatus(id: string, status: PickupOrder['status']) { return !!await mutate(`/orders/${id}/status`, 'PUT', { status }, '订单状态已更新') }
export async function verifyPickupCode(id: string, code: string) { return !!await mutate(`/orders/${id}/verify`, 'POST', { code: code.trim() }, '取货核销完成') }
export async function submitApplication(payload: Omit<MerchantApplication, 'id' | 'revision' | 'status' | 'note' | 'submittedAt'>) { return !!await mutate('/applications', 'POST', payload, '入驻申请已提交') }
export async function reviewApplication(id: string, revision: number, status: 'approved' | 'revision', note: string) { return !!await mutate(`/admin/applications/${id}`, 'PUT', { revision, status, note }, '审核结果已发送给商家') }
export async function createOffer(payload: Omit<FoodOffer, 'id' | 'status' | 'version' | 'storeId'>) { return await mutate<{ id: string }>('/seller/offers', 'POST', payload, '今日余量已发布') }
export async function updateOffer(id: string, patch: Partial<FoodOffer>) {
  const current = marketplace.offers.find(o => o.id === id)
  if (!current) return false
  return !!await mutate(`/seller/offers/${id}`, 'PUT', { ...current, ...patch }, '商品信息已保存')
}
export async function deleteOffer(id: string) { return !!await mutate(`/seller/offers/${id}`, 'DELETE', undefined, '已删除商品；有订单的商品保留下架记录') }
export async function deleteCategory(id: CategoryId) { return !!await mutate(`/admin/categories/${id}`, 'DELETE', undefined, '分类已删除') }
export async function updateCategory(id: CategoryId, patch: Pick<FoodCategory, 'name' | 'description'>) { return !!await mutate(`/admin/categories/${id}`, 'PUT', patch, '分类信息已更新') }
export async function addCategory(name: string, _id: CategoryId, description = '探索今日好食') { return !!await mutate('/admin/categories', 'POST', { name, description: description || '探索今日好食' }, '新分类已添加') }
export async function readNotifications(through: number) { return !!await mutate('/notifications/read?through=' + through, 'PUT', undefined, '') }
