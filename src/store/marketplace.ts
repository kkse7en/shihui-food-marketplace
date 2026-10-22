import { computed, reactive, watch } from 'vue'
import { categories, seedOffers } from '../data/seed'
import type { CartLine, CategoryId, FoodCategory, FoodOffer, MerchantApplication, MerchantStatus, PickupOrder, ToastMessage } from '../types'

const STORAGE_KEY = 'shihui-marketplace-v1'

interface PersistedState {
  offers: FoodOffer[]
  favorites: string[]
  cart: CartLine[]
  orders: PickupOrder[]
  application: MerchantApplication | null
  merchantStatus: MerchantStatus
  categories: typeof categories
}

function loadState(): PersistedState {
  const defaults: PersistedState = {
    offers: structuredClone(seedOffers),
    favorites: [],
    cart: [],
    orders: [],
    application: null,
    merchantStatus: 'none',
    categories: structuredClone(categories),
  }
  if (typeof window === 'undefined') {
    return defaults
  }
  try {
    const saved = window.localStorage.getItem(STORAGE_KEY)
    if (saved) {
      const parsed = JSON.parse(saved) as Partial<PersistedState>
      return {
        ...defaults,
        ...parsed,
        categories: Array.isArray(parsed.categories) ? parsed.categories : defaults.categories,
      }
    }
  } catch {
    window.localStorage.removeItem(STORAGE_KEY)
  }
  return defaults
}

export const marketplace = reactive<PersistedState & { toasts: ToastMessage[]; cartOpen: boolean; lastOrderId: string | null }>({
  ...loadState(),
  toasts: [],
  cartOpen: false,
  lastOrderId: null,
})

watch(marketplace, (state) => {
  if (typeof window === 'undefined') return
  const { offers, favorites, cart, orders, application, merchantStatus, categories: savedCategories } = state
  const serialized = JSON.stringify({ offers, favorites, cart, orders, application, merchantStatus, categories: savedCategories })
  try {
    if (window.localStorage.getItem(STORAGE_KEY) !== serialized) window.localStorage.setItem(STORAGE_KEY, serialized)
  } catch {
    console.warn('浏览器存储不可用，本次更改只在当前页面保留。')
  }
}, { deep: true })

if (typeof window !== 'undefined') {
  window.addEventListener('storage', (event) => {
    if (event.key !== STORAGE_KEY || !event.newValue) return
    try {
      Object.assign(marketplace, JSON.parse(event.newValue))
    } catch {
      pushToast('同步状态失败，请刷新页面后重试。', 'error')
    }
  })
}

export const cartCount = computed(() => marketplace.cart.reduce((total, line) => total + line.quantity, 0))
export const cartSubtotal = computed(() => marketplace.cart.reduce((total, line) => {
  const offer = marketplace.offers.find((item) => item.id === line.offerId)
  return total + (offer?.price ?? 0) * line.quantity
}, 0))
export const availableOffers = computed(() => marketplace.offers.filter((offer) => offer.status === 'active' && offer.stock > 0))
export const merchantOrders = computed(() => marketplace.orders.filter((order) => order.status === 'pending' || order.status === 'ready'))

let toastId = 0
export function pushToast(message: string, tone: ToastMessage['tone'] = 'success') {
  const id = ++toastId
  marketplace.toasts.push({ id, message, tone })
  window.setTimeout(() => {
    const index = marketplace.toasts.findIndex((toast) => toast.id === id)
    if (index >= 0) marketplace.toasts.splice(index, 1)
  }, 3200)
}

export function toggleFavorite(id: string) {
  const index = marketplace.favorites.indexOf(id)
  if (index >= 0) {
    marketplace.favorites.splice(index, 1)
    pushToast('已从收藏中移除', 'info')
  } else {
    marketplace.favorites.push(id)
    pushToast('已收藏这份好食')
  }
}

export function addToCart(offer: FoodOffer, quantity = 1) {
  if (!Number.isInteger(quantity) || quantity < 1 || offer.status !== 'active' || offer.stock < quantity) {
    pushToast('这份余量不够啦', 'error')
    return false
  }
  if (marketplace.cart.length && marketplace.cart.some((line) => marketplace.offers.find((item) => item.id === line.offerId)?.storeName !== offer.storeName)) {
    pushToast('一次结算一家小店，请先完成或清空当前袋子。', 'info')
    marketplace.cartOpen = true
    return false
  }
  const line = marketplace.cart.find((item) => item.offerId === offer.id)
  if (line) {
    if (line.quantity + quantity > offer.stock) {
      pushToast('已达到这份商品的可预订数量', 'error')
      return false
    }
    line.quantity += quantity
  } else {
    marketplace.cart.push({ offerId: offer.id, quantity })
  }
  pushToast('放进今日好食袋了')
  return true
}

export function setCartQuantity(offerId: string, quantity: number) {
  const line = marketplace.cart.find((item) => item.offerId === offerId)
  const offer = marketplace.offers.find((item) => item.id === offerId)
  if (!line) return
  if (!quantity || quantity < 1) {
    removeFromCart(offerId)
    return
  }
  if (!offer || quantity > offer.stock) {
    pushToast('数量不能超过当前余量', 'error')
    return
  }
  line.quantity = quantity
}

export function removeFromCart(offerId: string) {
  const index = marketplace.cart.findIndex((item) => item.offerId === offerId)
  if (index >= 0) marketplace.cart.splice(index, 1)
}

export function createOrder() {
  if (!marketplace.cart.length) return null
  for (const line of marketplace.cart) {
    const offer = marketplace.offers.find((item) => item.id === line.offerId)
    if (!offer || offer.stock < line.quantity || offer.status !== 'active') {
      pushToast('余量刚刚有变化，请核对购物袋。', 'error')
      return null
    }
  }
  const firstOffer = marketplace.offers.find((item) => item.id === marketplace.cart[0]?.offerId)
  if (!firstOffer) return null
  const order: PickupOrder = {
    id: `SH${Date.now().toString().slice(-8)}`,
    code: `${Math.floor(100000 + Math.random() * 900000)}`,
    storeName: firstOffer.storeName,
    address: firstOffer.address,
    pickupStart: firstOffer.pickupStart,
    pickupEnd: firstOffer.pickupEnd,
    createdAt: new Date().toLocaleString('zh-CN', { hour12: false }),
    status: 'pending',
    lines: marketplace.cart.map((line) => {
      const offer = marketplace.offers.find((item) => item.id === line.offerId)!
      offer.stock -= line.quantity
      return { offerId: offer.id, name: offer.name, unit: offer.unit, price: offer.price, quantity: line.quantity, image: offer.image }
    }),
  }
  marketplace.orders.unshift(order)
  marketplace.cart.splice(0)
  marketplace.cartOpen = false
  marketplace.lastOrderId = order.id
  pushToast('预订已送到小店，等商家确认。')
  return order
}

export function updateOrderStatus(orderId: string, status: PickupOrder['status']) {
  const order = marketplace.orders.find((item) => item.id === orderId)
  if (!order) return false
  const allowed: Record<PickupOrder['status'], PickupOrder['status'][]> = {
    pending: ['ready', 'rejected', 'cancelled'],
    ready: ['completed', 'cancelled', 'expired'],
    completed: [], cancelled: [], rejected: [], expired: [],
  }
  if (!allowed[order.status].includes(status)) {
    pushToast('这笔订单现在不能进行该操作', 'error')
    return false
  }
  if (status === 'cancelled' || status === 'rejected') {
    const now = new Date().toTimeString().slice(0, 5)
    for (const line of order.lines) {
      const offer = marketplace.offers.find((item) => item.id === line.offerId)
      if (offer && offer.status === 'active' && offer.pickupEnd >= now) offer.stock += line.quantity
    }
  }
  order.status = status
  pushToast(status === 'ready' ? '已确认，顾客可以来取货。' : status === 'completed' ? '取货核销完成。' : status === 'rejected' ? '订单已拒绝，库存已释放。' : '订单状态已更新。')
  return true
}

export function verifyPickupCode(orderId: string, code: string) {
  const order = marketplace.orders.find((item) => item.id === orderId)
  if (!order || order.status !== 'ready') {
    pushToast('只有待取货订单可以核销', 'error')
    return false
  }
  if (order.code !== code.trim()) {
    pushToast('取货码不匹配，请核对顾客订单', 'error')
    return false
  }
  return updateOrderStatus(orderId, 'completed')
}

export function submitApplication(payload: Omit<MerchantApplication, 'id' | 'status' | 'note' | 'submittedAt'>) {
  marketplace.application = {
    ...payload,
    id: `AP${Date.now().toString().slice(-7)}`,
    status: 'pending',
    note: '',
    submittedAt: new Date().toLocaleDateString('zh-CN'),
  }
  marketplace.merchantStatus = 'pending'
  pushToast('申请已提交，可在小店工作台查看审核结果。')
}

export function reviewApplication(status: 'approved' | 'revision', note: string) {
  if (!marketplace.application) return
  marketplace.application.status = status
  marketplace.application.note = note
  marketplace.merchantStatus = status
  pushToast(status === 'approved' ? '入驻申请已通过。' : '已保存补充资料要求。')
}

export function createOffer(payload: Omit<FoodOffer, 'id' | 'status'>) {
  const offer: FoodOffer = { ...payload, id: `offer-${Date.now()}`, status: 'active' }
  marketplace.offers.unshift(offer)
  pushToast('今日余量已发布')
  return offer
}

export function updateOffer(id: string, patch: Partial<Omit<FoodOffer, 'id' | 'storeName'>>) {
  const offer = marketplace.offers.find((item) => item.id === id)
  if (!offer) return false
  Object.assign(offer, patch)
  pushToast('商品信息已保存')
  return true
}

export function deleteOffer(id: string) {
  const index = marketplace.offers.findIndex((item) => item.id === id)
  if (index < 0) return false
  const hasOrderHistory = marketplace.orders.some((order) => order.lines.some((line) => line.offerId === id))
  if (hasOrderHistory) {
    marketplace.offers[index]!.status = 'hidden'
    pushToast('商品已有订单记录，已下架并保留历史数据。', 'info')
    return true
  }
  marketplace.offers.splice(index, 1)
  marketplace.cart = marketplace.cart.filter((line) => line.offerId !== id)
  pushToast('余量商品已删除')
  return true
}

export function deleteCategory(id: CategoryId) {
  if (marketplace.offers.some((offer) => offer.categoryId === id) || marketplace.orders.some((order) => order.lines.some((line) => marketplace.offers.find((offer) => offer.id === line.offerId)?.categoryId === id))) {
    pushToast('该分类已有商品或订单记录，不能删除', 'error')
    return false
  }
  const index = marketplace.categories.findIndex((item) => item.id === id)
  if (index < 0) return false
  marketplace.categories.splice(index, 1)
  pushToast('分类已删除')
  return true
}

export function updateCategory(id: CategoryId, patch: Pick<FoodCategory, 'name' | 'description'>) {
  const category = marketplace.categories.find((item) => item.id === id)
  const name = patch.name.trim()
  const description = patch.description.trim()
  if (!category || !name || !description) {
    pushToast('分类名称和说明不能为空', 'error')
    return false
  }
  if (marketplace.categories.some((item) => item.id !== id && item.name === name)) {
    pushToast('分类名称已存在', 'error')
    return false
  }
  Object.assign(category, { name, description })
  pushToast('分类信息已更新')
  return true
}

export function addCategory(name: string, id: CategoryId, description = '探索今日好食') {
  const normalizedName = name.trim()
  if (!normalizedName || marketplace.categories.some((item) => item.id === id || item.name === normalizedName)) {
    pushToast('分类名称已存在', 'error')
    return false
  }
  marketplace.categories.push({ id, name: normalizedName, description: description.trim() || '探索今日好食' })
  pushToast('新分类已添加')
  return true
}
