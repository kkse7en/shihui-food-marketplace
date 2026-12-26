<script setup lang="ts">
import { computed, nextTick, ref } from 'vue'
import { RouterLink } from 'vue-router'
import AppIcon from '../icons/AppIcon.vue'
import CategoryIllustration from '../components/CategoryIllustration.vue'
import LiquidTabs from '../components/LiquidTabs.vue'
import { marketplace, currentTime, orderCount, customerOrders, historyBusy, loadHistory, moreOrders, guestRole, updateOrderStatus, pushToast } from '../store/marketplace'
import { formatDateTime, formatPickupDate } from '../utils/format'
import { pickupPhase, total } from '../utils/checkout'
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
const filterOptions = computed(() => {
  const { pending = 0, ready = 0, completed = 0, cancelled = 0, rejected = 0, expired = 0 } = marketplace.orderCounts
  const counts = { all: orderCount.value, waiting: pending, pickup: ready, finished: completed, other: cancelled + rejected + expired }
  return filters.map(item => ({ value: item.id, label: item.label, count: counts[item.id] }))
})
const orderList = ref<HTMLElement | null>(null)
async function setFilter(value: string) {
  filter.value = value as OrderFilter
  await nextTick()
  if (orderList.value && orderList.value.getBoundingClientRect().top < 150) {
    orderList.value.scrollIntoView({ block: 'start', behavior: 'instant' })
  }
}

function openOrder(order: PickupOrder) {
  return (order.status === 'pending' || order.status === 'ready') && pickupPhase(order, currentTime.value) !== 'past'
}

function statusLabel(order: PickupOrder) {
  if (order.status === 'ready' || order.status === 'pending') {
    const phase = pickupPhase(order, currentTime.value)
    if (phase === 'past') return '取货已截止'
    if (phase === 'early' && order.status === 'ready') return '已接单 · 等待取货时段'
  }
  return labels[order.status]
}

async function copyAddress(address: string) {
  try { await navigator.clipboard.writeText(address); pushToast('门店地址已复制') }
  catch { pushToast('暂时无法复制，可长按门店地址手动复制', 'info') }
}
function mapLink(order: PickupOrder) {
  return `https://uri.amap.com/search?keyword=${encodeURIComponent(order.storeName + ' ' + order.address)}&callnative=0`
}
function cancelOrder(order: PickupOrder) {
  if (window.confirm(`确认取消 ${order.storeName} · ${formatPickupDate(order.pickupDate)} ${order.pickupStart}—${order.pickupEnd} 的预订？取消后不再保留余量。`))
    void updateOrderStatus(order.id, 'cancelled')
}
</script>

<template>
  <div class="page-shell orders-page">
    <section class="page-masthead">
      <div>
        <h1><span class="marker-word">我的订单</span><span class="masthead-count">{{ orderCount.toString().padStart(2, '0') }}</span></h1>
      </div>
      <RouterLink class="button button-primary" to="/"><span>继续逛好食</span><AppIcon name="arrowRight" :size="16" replay /></RouterLink>
    </section>

    <LiquidTabs class="orders-tabs" :model-value="filter" :options="filterOptions" aria-label="订单状态筛选" stretch @update:model-value="setFilter" />

    <section v-if="visibleOrders.length" ref="orderList" class="order-list" aria-label="订单列表">
      <article v-for="order in visibleOrders" :key="order.id" class="order-card" v-reveal :class="`order-${order.status}`">
        <header class="order-card-head">
          <div class="order-store-lockup"><span class="store-monogram">{{ order.storeName.slice(0, 1) }}</span><div><strong>{{ order.storeName }}</strong><small>下单时间 {{ formatDateTime(order.createdAt) }}</small></div></div>
          <span class="status-label" :class="`status-${order.status}`"><i />{{ statusLabel(order) }}</span>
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
            <div class="pickup-panel-title"><AppIcon name="mapPin" :size="15" /><span>到店自提</span></div>
            <small>{{ formatPickupDate(order.pickupDate) }}</small><strong>{{ order.pickupStart }}—{{ order.pickupEnd }}</strong>
            <p>{{ order.address }}</p>
            <div class="pickup-contact-actions"><button type="button" @click="copyAddress(order.address)"><AppIcon name="copy" :size="13" replay />复制地址</button><a :href="mapLink(order)" target="_blank" rel="noopener noreferrer" :aria-label="`在地图中查找${order.storeName}`"><AppIcon name="navigation" :size="13" replay />地图找店</a><a v-if="order.storePhone" :href="`tel:${order.storePhone.replace(/[^+0-9]/g, '')}`"><AppIcon name="phone" :size="13" replay />联系门店</a></div>
            <div v-if="order.status === 'ready' && openOrder(order) && order.code" class="pickup-code-block" aria-live="polite">
              <small>{{ pickupPhase(order, currentTime) === 'early' ? '请在约定时段到店出示取货码' : '向店员出示取货码' }}</small>
              <div class="pickup-digits" :aria-label="`取货码 ${order.code.split('').join(' ')}`"><span v-for="(digit, index) in order.code.split('')" :key="`${order.id}-${index}`">{{ digit }}</span></div>
            </div>
            <p v-else class="pickup-status-note"><AppIcon v-if="order.status === 'completed'" name="confirmCircle" :size="14" /><AppIcon v-else name="clock" :size="14" />{{ !openOrder(order) && ['ready', 'pending'].includes(order.status) ? '已过取货时间，正在更新订单。' : descriptions[order.status] }}</p>
          </aside>
        </div>
        <footer class="order-card-foot">
          <span>订单号 <b>{{ order.id }}</b></span>
          <div><strong v-if="openOrder(order) || order.status === 'completed'">{{ order.status === 'completed' ? '订单金额' : '到店应付' }} <b>¥{{ total(order.lines).toFixed(2) }}</b></strong><strong v-else>无需付款</strong><button v-if="openOrder(order)" class="order-cancel-button" :disabled="marketplace.busy" type="button" @click="cancelOrder(order)"><AppIcon name="close" :size="14" replay />取消预订</button></div>
        </footer>
      </article>
    </section>

    <section v-else class="empty-state order-empty">
      <span class="empty-feature-icon"><AppIcon name="clipboardCheck" :size="34" /></span>

      <h2>{{ guestRole ? '登录后可查看你的订单' : moreOrders && ['finished', 'other'].includes(filter) ? '本页暂无匹配订单' : customerOrders.length ? '这个状态下还没有订单' : '今天还没有预订' }}</h2>
    </section>
    <button v-if="moreOrders && !['waiting', 'pickup'].includes(filter)" class="button button-paper history-more" :disabled="historyBusy" @click="loadHistory">加载更早订单</button>
  </div>
</template>
