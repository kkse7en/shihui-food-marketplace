<script setup lang="ts">
import { computed, ref } from 'vue'
import { ArrowRight, Check, Clock3, MapPin, ShoppingBag, X, Copy, Navigation, Phone } from 'lucide-vue-next'
import CategoryIllustration from '../components/CategoryIllustration.vue'
import AccessGate from '../components/AccessGate.vue'
import { marketplace, customerOrders, updateOrderStatus, pushToast } from '../store/marketplace'
import type { OrderStatus, PickupOrder } from '../types'

type OrderFilter = 'all' | 'waiting' | 'pickup' | 'finished' | 'other'
const filter = ref<OrderFilter>('all')
const filters: { id: OrderFilter; label: string }[] = [
  { id: 'all', label: '全部' },
  { id: 'waiting', label: '待确认' },
  { id: 'pickup', label: '待取货' },
  { id: 'finished', label: '已完成' },
  { id: 'other', label: '其他' },
]
const labels: Record<OrderStatus, string> = {
  pending: '等待商家确认', ready: '可以取货了', completed: '已完成', cancelled: '已取消', rejected: '商家已婉拒', expired: '已逾期',
}
const descriptions: Record<OrderStatus, string> = {
  pending: '商家确认后，取货码会在这里显示。',
  ready: '请在取货时段内到店出示取货码。',
  completed: '这份好食已经顺利交到你手上。',
  cancelled: '订单已取消，名额已按可售时间处理。',
  rejected: '商家无法接单，预留名额已释放。',
  expired: '取货时间已过，订单未完成核销。',
}
const visibleOrders = computed(() => customerOrders.value.filter((order) => {
  if (filter.value === 'waiting') return order.status === 'pending'
  if (filter.value === 'pickup') return order.status === 'ready'
  if (filter.value === 'finished') return order.status === 'completed'
  if (filter.value === 'other') return ['cancelled', 'rejected', 'expired'].includes(order.status)
  return true
}))
const openOrders = computed(() => customerOrders.value.filter((order) => order.status === 'pending' || order.status === 'ready').length)

function orderTotal(order: PickupOrder) {
  return order.lines.reduce((sum, line) => sum + line.price * line.quantity, 0)
}

async function copyAddress(address: string) {
  try { await navigator.clipboard.writeText(address); pushToast('门店地址已复制') }
  catch { pushToast('暂时无法复制，可长按门店地址手动复制', 'info') }
}
function mapLink(order: PickupOrder) {
  return `https://uri.amap.com/search?keyword=${encodeURIComponent(order.storeName + ' ' + order.address)}&callnative=0`
}
function cancelOrder(order: PickupOrder) {
  updateOrderStatus(order.id, 'cancelled')
}
</script>

<template>
  <AccessGate v-if="!marketplace.user" />
  <div v-else class="page-shell orders-page">
    <section class="page-masthead">
      <div>
        <h1><span class="marker-word marker-teal">我的订单</span><span class="masthead-count">{{ customerOrders.length.toString().padStart(2, '0') }}</span></h1>
        <p>预订记录、取货时间和取货码都在这里。</p>
      </div>
      <RouterLink class="button button-primary" to="/"><span>继续逛好食</span><ArrowRight :size="16" /></RouterLink>
    </section>

    <div class="order-summary-strip">
      <div class="summary-icon"><Clock3 :size="20" /></div>
      <div><strong>{{ openOrders }} 笔订单还在进行中</strong></div>

    </div>

    <div class="order-filter-row" role="tablist" aria-label="订单状态筛选">
      <button v-for="item in filters" :key="item.id" class="order-filter-tab" :class="{ active: filter === item.id }" role="tab" :aria-selected="filter === item.id" type="button" @click="filter = item.id">{{ item.label }}<span v-if="item.id === 'waiting' && customerOrders.some((order) => order.status === 'pending')">{{ customerOrders.filter((order) => order.status === 'pending').length }}</span></button>
    </div>

    <section v-if="visibleOrders.length" class="order-list" aria-label="订单列表">
      <article v-for="order in visibleOrders" :key="order.id" class="order-card" :class="`order-${order.status}`">
        <header class="order-card-head">
          <div class="order-store-lockup"><span class="store-monogram">{{ order.storeName.slice(0, 1) }}</span><div><strong>{{ order.storeName }}</strong><small>下单时间 {{ order.createdAt.replace('T', ' ').slice(0, 16) }}</small></div></div>
          <span class="status-label" :class="`status-${order.status}`"><i />{{ labels[order.status] }}</span>
        </header>
        <div class="order-card-main">
          <div class="order-lines">
            <div v-for="line in order.lines" :key="`${order.id}-${line.offerId}`" class="order-line">
              <div class="order-item-art"><CategoryIllustration :category-id="line.categoryId" /></div>
              <div class="order-item-name"><strong>{{ line.name }}</strong><span>{{ line.unit }} · ×{{ line.quantity }}</span></div>
              <strong class="order-line-price">¥{{ (line.price * line.quantity).toFixed(2) }}</strong>
            </div>
          </div>
          <aside class="order-pickup-panel">
            <div class="pickup-panel-title"><MapPin :size="15" /><span>到店自提</span></div>
            <small>{{ order.pickupDate }}</small><strong>{{ order.pickupStart }}—{{ order.pickupEnd }}</strong>
            <p>{{ order.address }}</p>
            <div class="pickup-contact-actions"><button type="button" @click="copyAddress(order.address)"><Copy :size="13" />复制地址</button><a :href="mapLink(order)" target="_blank" rel="noopener noreferrer" :aria-label="`在地图中查找${order.storeName}`"><Navigation :size="13" />地图找店</a><a v-if="order.storePhone" :href="`tel:${order.storePhone.replace(/[^+0-9]/g, '')}`"><Phone :size="13" />联系门店</a></div>
            <div v-if="order.status === 'ready'" class="pickup-code-block">
              <small>向店员出示取货码</small>
              <div class="pickup-digits" :aria-label="`取货码 ${order.code.split('').join(' ')}`"><span v-for="(digit, index) in order.code.split('')" :key="`${order.id}-${index}`">{{ digit }}</span></div>
            </div>
            <p v-else class="pickup-status-note"><Check v-if="order.status === 'completed'" :size="14" /><Clock3 v-else :size="14" />{{ descriptions[order.status] }}</p>
          </aside>
        </div>
        <footer class="order-card-foot">
          <span>订单号 <b>{{ order.id }}</b></span>
          <div><strong>到店应付 <b>¥{{ orderTotal(order).toFixed(2) }}</b></strong><button v-if="order.status === 'pending' || order.status === 'ready'" class="order-cancel-button" :disabled="marketplace.busy" type="button" @click="cancelOrder(order)"><X :size="14" />取消预订</button></div>
        </footer>
      </article>
    </section>

    <section v-else class="empty-state order-empty">
      <div class="empty-art"><div class="empty-bag"><ShoppingBag :size="34" /></div><span class="empty-star">✳</span></div>

      <h2>{{ customerOrders.length ? '这个状态下还没有订单' : '今天还没有预订' }}</h2>
      <p>{{ customerOrders.length ? '换个状态看看其他订单。' : '遇见喜欢的余量好食，就把它放进好食袋。' }}</p>
      <RouterLink class="button button-primary" to="/"><span>去发现今日好食</span><ArrowRight :size="16" /></RouterLink>
    </section>
  </div>
</template>
