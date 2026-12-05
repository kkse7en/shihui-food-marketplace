import { computed, reactive, ref } from 'vue'
import { api, ApiError, clearCsrf } from '../api'
import type { Account, CartLine, CategoryId, FoodCategory, FoodOffer, MerchantApplication, MerchantStatus, Notification, PickupOrder, ToastMessage } from '../types'

interface ServerState {
  offers: FoodOffer[]
  favorites: string[]
  orders: PickupOrder[]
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
  cart: CartLine[]; toasts: ToastMessage[]; authOpen: boolean;
  lastOrderId: string | null; loaded: boolean; loading: boolean; busy: boolean; error: string; connected: boolean
}>({
  offers: [], favorites: [], orders: [], application: null, applications: [], merchantStatus: 'none',
  storeId: null, categories: [], notifications: [], user: null, reviewSession: false, cart: [], toasts: [],
  authOpen: false, lastOrderId: null, loaded: false, loading: false, busy: false, error: '', connected: false,
})
const savedGuestRole = sessionStorage.getItem('shihui-guest')
export const guestRole = ref<Account['role'] | null>(
  savedGuestRole === 'CUSTOMER' || savedGuestRole === 'MERCHANT' || savedGuestRole === 'ADMIN' ? savedGuestRole : null,
)
const guestFavorites = ref<string[]>([])
export const activeRole = computed(() => marketplace.user?.role ?? guestRole.value)
export const favoriteIds = computed(() => guestRole.value === 'CUSTOMER' ? guestFavorites.value : marketplace.favorites)

export function setGuestRole(role: Account['role'] | null) {
  if (guestRole.value === role) return
  guestRole.value = role
  marketplace.cart = []
  marketplace.toasts = []
  guestFavorites.value = []
  if (role) sessionStorage.setItem('shihui-guest', role)
  else sessionStorage.removeItem('shihui-guest')
}

export const cartCount = computed(() => marketplace.cart.reduce((sum, line) => sum + line.quantity, 0))
const maxOrderLines = 30
const currentTime = ref(Date.now())
export function isOfferCurrent(offer: FoodOffer) { return Date.parse(`${offer.pickupDate}T${offer.pickupEnd}:00+08:00`) > currentTime.value }
export const availableOffers = computed(() => marketplace.offers.filter(o => o.status === 'active' && o.stock > 0 && isOfferCurrent(o)))
export const customerOrders = computed(() => marketplace.orders.filter(o => o.userId === marketplace.user?.id))
export const unreadCount = computed(() => marketplace.notifications.filter(n => !n.isRead).length)

let toastId = 0
export function pushToast(message: string, tone: ToastMessage['tone'] = 'success') {
  const id = ++toastId
  marketplace.toasts.push({ id, message, tone })
  window.setTimeout(() => { marketplace.toasts = marketplace.toasts.filter(t => t.id !== id) }, 4500)
}

let stream: EventSource | null = null
let sessionUser: string | null = null
let refreshPromise: Promise<void> | null = null
let refreshAgain = false
let initialized = false
let orderRequest: { serialized: string; key: string } | null = null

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
        if (marketplace.loaded && sameUser) {
          const fresh = state.notifications.filter(n => !known.has(n.id) && !n.isRead)
          if (fresh.length) pushToast(fresh[0]!.title, 'info')
        }
        Object.assign(marketplace, state, { loaded: true, loading: false, error: '' })
        if (state.user && guestRole.value) {
          const guestCart = guestRole.value === 'CUSTOMER' && state.user.role === 'CUSTOMER' ? marketplace.cart : []
          setGuestRole(null)
          marketplace.cart = guestCart
        }
        if (!sameUser && oldUser) { marketplace.cart = []; marketplace.lastOrderId = null; marketplace.toasts = []; orderRequest = null }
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
  window.setInterval(() => { currentTime.value = Date.now() }, 1000)
  const ready = refreshState()
  window.setInterval(() => { if (!document.hidden) void refreshState() }, 15000)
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
      Object.assign(marketplace, { user: null, orders: [], favorites: [], notifications: [], application: null, applications: [], storeId: null, merchantStatus: 'none', cart: [], connected: false, authOpen: true })
      orderRequest = null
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

export async function toggleFavorite(id: string) {
  if (guestRole.value === 'CUSTOMER') {
    guestFavorites.value = guestFavorites.value.includes(id)
      ? guestFavorites.value.filter(item => item !== id)
      : [...guestFavorites.value, id]
    return
  }
  if (!marketplace.user) { marketplace.authOpen = true; return }
  const exists = marketplace.favorites.includes(id)
  await mutate(`/favorites/${id}`, exists ? 'DELETE' : 'PUT', undefined, exists ? '已取消收藏' : '已收藏这份好食')
}

export function addToCart(offer: FoodOffer, quantity = 1) {
  if (marketplace.busy) return false
  if (!Number.isInteger(quantity) || quantity < 1 || offer.status !== 'active' || !isOfferCurrent(offer) || offer.stock < quantity) { pushToast('这份余量已售罄或不在可售时间内', 'error'); return false }
  const line = marketplace.cart.find(l => l.offerId === offer.id)
  if (line) {
    if (line.quantity + quantity > offer.stock) { pushToast('已达到当前可预订数量', 'error'); return false }
    line.quantity += quantity
  } else {
    if (marketplace.cart.length >= maxOrderLines) {
      pushToast('购物袋最多放 30 种商品，请先提交或移除部分商品。', 'info')
      return false
    }
    marketplace.cart.push({ offerId: offer.id, quantity })
  }
  return true
}
export function setCartQuantity(id: string, quantity: number) {
  if (marketplace.busy) return
  const line = marketplace.cart.find(item => item.offerId === id)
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
  if (!marketplace.busy) marketplace.cart = marketplace.cart.filter(line => line.offerId !== id)
}
export async function createOrder(offerIds: string[]) {
  const user = marketplace.user
  if (!user) { marketplace.authOpen = true; return null }
  if (marketplace.busy) return null
  const selected = new Set(offerIds)
  const cartLines = marketplace.cart.filter(line => selected.has(line.offerId))
  if (!cartLines.length) return null
  const lines = cartLines.flatMap(line => {
    const offer = marketplace.offers.find(item => item.id === line.offerId)
    return offer ? [{ ...line, expectedPrice: offer.price }] : []
  })
  if (lines.length !== cartLines.length) {
    pushToast('部分商品已结束销售，请调整购物袋后再预订。', 'error')
    return null
  }
  const serialized = JSON.stringify(cartLines)
  if (!orderRequest || orderRequest.serialized !== serialized) orderRequest = { serialized, key: requestId() }
  const result = await mutate<{ ids: string[] }>('/orders/checkout', 'POST', { lines, requestKey: orderRequest.key }, '')
  if (result && marketplace.user?.id === user.id) {
    marketplace.cart = marketplace.cart.filter(line => !selected.has(line.offerId))
    marketplace.lastOrderId = result.ids[0] ?? null
    orderRequest = null
    pushToast(result.ids.length > 1 ? `已提交 ${result.ids.length} 笔预订，等待商家确认` : '预订已送到小店，等商家确认。')
  }
  return result
}
export async function updateOrderStatus(id: string, status: PickupOrder['status']) { return !!await mutate(`/orders/${id}/status`, 'PUT', { status }, '订单状态已更新') }
export async function verifyPickupCode(id: string, code: string) { return !!await mutate(`/orders/${id}/verify`, 'POST', { code: code.trim() }, '取货核销完成') }
export async function submitApplication(payload: Omit<MerchantApplication, 'id' | 'status' | 'note' | 'submittedAt'>) { return !!await mutate('/applications', 'POST', payload, '入驻申请已提交') }
export async function reviewApplication(id: string, status: 'approved' | 'revision', note: string) { return !!await mutate(`/admin/applications/${id}`, 'PUT', { status, note }, '审核结果已发送给商家') }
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
export async function readNotifications() { return !!await mutate('/notifications/read', 'PUT', undefined, '') }
