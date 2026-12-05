<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { guestRole, marketplace, createOffer, deleteOffer, isOfferCurrent, pushToast, submitApplication, updateOffer, updateOrderStatus, verifyPickupCode } from '../store/marketplace'
import AppIcon from '../icons/AppIcon.vue'
import LiquidTabs from '../components/LiquidTabs.vue'
import { formatDateTime, formatPickupDate } from '../utils/format'
import type { CategoryId, FoodOffer, PickupOrder } from '../types'

const applicationForm = reactive({ shopName: marketplace.application?.shopName ?? '', contactName: marketplace.application?.contactName ?? '', phone: marketplace.application?.phone ?? '', categoryId: (marketplace.application?.categoryId ?? marketplace.categories[0]?.id ?? 'bakery') as CategoryId, address: marketplace.application?.address ?? '' })
const applicationOpen = ref(marketplace.merchantStatus === 'none' || marketplace.merchantStatus === 'revision')
const publishingOpen = ref(false)
const orderScope = ref<'action' | 'all'>('action')
const codeEntries = reactive<Record<string, string>>({})
const today = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Shanghai' }).format(new Date())
const newOffer = reactive({ pickupDate: today, image: '', name: '', categoryId: (marketplace.categories[0]?.id ?? 'bakery') as CategoryId, description: '', unit: '1 份', price: 0, originalPrice: 0, stock: 1, pickupStart: '18:00', pickupEnd: '20:00' })
const editingId = ref<string | null>(null)
const editDraft = reactive({ version: 0, categoryId: '' as CategoryId, pickupDate: '', image: '', name: '', description: '', unit: '', price: 0, originalPrice: 0, stock: 0, pickupStart: '', pickupEnd: '' })
const preview = computed(() => guestRole.value === 'MERCHANT')
const shopName = computed(() => preview.value ? '巷口烘焙 · 示例店铺' : marketplace.application?.shopName ?? '')
const sampleOffer: FoodOffer = {
  id: 'sample-bread', storeId: 'sample-shop', version: 1, pickupDate: today,
  name: '晚间烘焙组合', categoryId: 'bakery', description: '当天烘烤的可颂与餐包。',
  unit: '3 个 / 袋', price: 12.9, originalPrice: 24, stock: 8,
  storeName: '巷口烘焙', address: '', distance: '门店自提', pickupStart: '18:00', pickupEnd: '23:59',
  image: '', cutoffLabel: '23:59 前取', status: 'active',
}
const sampleOrder: PickupOrder = {
  id: '示例订单 01', userId: 'sample-customer', storeId: sampleOffer.storeId,
  pickupDate: today, code: '', storePhone: '', storeName: sampleOffer.storeName, address: '',
  pickupStart: sampleOffer.pickupStart, pickupEnd: sampleOffer.pickupEnd, createdAt: `${today}T17:30`,
  status: 'pending', lines: [{ ...sampleOffer, offerId: sampleOffer.id, quantity: 1 }],
}
const storeOffers = computed(() => preview.value ? [sampleOffer] : marketplace.offers.filter(offer => offer.storeId === marketplace.storeId))
const storeOrders = computed(() => preview.value ? [sampleOrder] : marketplace.orders.filter(order => order.storeId === marketplace.storeId))
const visibleOrders = computed(() => orderScope.value === 'action' ? storeOrders.value.filter((order) => order.status === 'pending' || order.status === 'ready') : storeOrders.value)
const orderScopeOptions = computed(() => [
  { value: 'action', label: '待处理', count: storeOrders.value.filter((order) => order.status === 'pending' || order.status === 'ready').length },
  { value: 'all', label: '全部订单', count: storeOrders.value.length },
])
function setOrderScope(value: string) { orderScope.value = value as 'action' | 'all' }
const pendingCount = computed(() => storeOrders.value.filter((order) => order.status === 'pending').length)
const liveCount = computed(() => storeOffers.value.filter((offer) => offer.status === 'active' && offer.stock > 0 && isOfferCurrent(offer)).length)

watch(() => `${marketplace.user?.id}:${marketplace.application?.id}:${marketplace.application?.status}`, () => {
  const value = marketplace.application
  Object.assign(applicationForm, value ? {
    shopName: value.shopName, contactName: value.contactName, phone: value.phone, categoryId: value.categoryId, address: value.address,
  } : { shopName: '', contactName: '', phone: '', categoryId: marketplace.categories[0]?.id ?? 'bakery', address: '' })
}, { immediate: true })
watch(() => marketplace.user?.id, () => {
  editingId.value = null; publishingOpen.value = false; applicationOpen.value = true
  Object.keys(codeEntries).forEach(key => delete codeEntries[key])
  Object.assign(newOffer, { name: '', description: '', price: 0, originalPrice: 0, stock: 1, image: '' })
})

async function sendApplication() {
  if (await submitApplication({ ...applicationForm })) applicationOpen.value = false
}

async function publishOffer() {
  const name = newOffer.name.trim()
  if (!name || newOffer.price <= 0 || newOffer.originalPrice < newOffer.price || newOffer.stock < 1) {
    pushToast('请检查名称、售价、原价和余量。', 'error')
    return
  }
  if (newOffer.pickupStart >= newOffer.pickupEnd) {
    pushToast('结束取货时间需要晚于开始时间。', 'error')
    return
  }
  const saved = await createOffer({
    name, categoryId: newOffer.categoryId, description: newOffer.description.trim() || '今日新鲜余量，数量有限。', unit: newOffer.unit.trim() || '1 份',
    price: Number(newOffer.price), originalPrice: Number(newOffer.originalPrice), stock: Number(newOffer.stock), storeName: shopName.value,
    address: marketplace.application?.address ?? '', distance: '本店自提', pickupStart: newOffer.pickupStart, pickupEnd: newOffer.pickupEnd,
    pickupDate: newOffer.pickupDate, image: newOffer.image, cutoffLabel: `截止 ${newOffer.pickupEnd}`,
  })
  if (!saved) return
  newOffer.name = ''
  newOffer.description = ''
  newOffer.price = 0
  newOffer.originalPrice = 0
  newOffer.stock = 1
  publishingOpen.value = false
}

function startEditing(offer: FoodOffer) {
  editingId.value = offer.id
  Object.assign(editDraft, {
    version: offer.version, categoryId: offer.categoryId, pickupDate: offer.pickupDate,
    image: offer.image, name: offer.name, description: offer.description, unit: offer.unit,
    price: offer.price, originalPrice: offer.originalPrice, stock: offer.stock,
    pickupStart: offer.pickupStart, pickupEnd: offer.pickupEnd,
  })
}

async function saveOffer(offer: FoodOffer) {
  if (preview.value) { marketplace.authOpen = true; return }
  if (!editDraft.name.trim() || editDraft.price <= 0 || editDraft.originalPrice < editDraft.price || editDraft.stock < 0 || editDraft.pickupStart >= editDraft.pickupEnd) {
    pushToast('请检查商品名称、价格、库存与取货时间。', 'error')
    return
  }
  if (offer.version !== editDraft.version) return
  const saved = await updateOffer(offer.id, {
    ...editDraft,
    name: editDraft.name.trim(),
    description: editDraft.description.trim() || '今日新鲜余量，数量有限。',
    unit: editDraft.unit.trim(),
  })
  if (saved) editingId.value = null
}

function isPastPickup(order: PickupOrder) {
  return Date.now() >= Date.parse(`${order.pickupDate}T${order.pickupEnd}:00+08:00`)
}

function removeOffer(offer: FoodOffer) {
  if (window.confirm(`确定删除“${offer.name}”吗？有订单记录的商品会保留下架。`)) deleteOffer(offer.id)
}

function rejectOrder(order: PickupOrder) {
  if (window.confirm(`确定婉拒订单 ${order.id}？`)) updateOrderStatus(order.id, 'rejected')
}
</script>

<template>
  <div class="page-shell seller-page">
    <section class="page-masthead seller-masthead">
      <div>
        <h1><span class="marker-word">小店工作台</span><span class="masthead-dot">.</span></h1>
        <p v-if="shopName">{{ shopName }}</p>
      </div>
      <button v-if="!preview && marketplace.merchantStatus === 'approved'" class="button button-primary" type="button" @click="publishingOpen = true"><AppIcon name="plus" :size="16" replay />发布余量</button>
    </section>
    <div v-if="preview" class="guest-banner"><span>游客预览 · 登录后可发布商品和处理订单</span><RouterLink class="text-action" to="/login?next=/seller">商家登录</RouterLink></div>

    <div class="merchant-metrics">
      <div><span>待处理订单</span><strong>{{ pendingCount.toString().padStart(2, '0') }}</strong></div>
      <div><span>在售余量</span><strong>{{ liveCount.toString().padStart(2, '0') }}</strong></div>
      <div><span>入驻状态</span><strong class="metric-status">{{ preview ? '游客预览' : marketplace.merchantStatus === 'approved' ? '已通过' : marketplace.merchantStatus === 'pending' ? '审核中' : marketplace.merchantStatus === 'revision' ? '待补充' : '未申请' }}</strong></div>
    </div>

    <section v-if="!preview && marketplace.merchantStatus !== 'approved'" class="application-section">
      <header class="section-heading compact-heading"><div><h2>{{ marketplace.merchantStatus === 'pending' ? '申请正在审核' : marketplace.merchantStatus === 'revision' ? '补充入驻资料' : '让附近的人遇见你的小店' }}</h2></div><button v-if="marketplace.merchantStatus === 'none' || marketplace.merchantStatus === 'revision'" class="text-action" type="button" @click="applicationOpen = !applicationOpen">{{ applicationOpen ? '收起' : '填写申请' }} <AppIcon name="chevronDown" :size="15" /></button></header>
      <div v-if="marketplace.merchantStatus === 'pending'" class="review-state"><span class="review-state-icon"><AppIcon name="clock" :size="22" /></span><div><strong>{{ marketplace.application?.shopName }} · 等待平台审核</strong></div><span class="status-label status-pending"><i />审核中</span></div>
      <div v-else-if="marketplace.merchantStatus === 'revision'" class="revision-note"><AppIcon name="alert" :size="17" /><span>平台反馈：{{ marketplace.application?.note || '请补充经营信息后重新提交。' }}</span></div>
      <form v-if="applicationOpen && marketplace.merchantStatus !== 'pending'" class="application-form form-grid" @submit.prevent="sendApplication">
        <label class="field-label">店铺名称<input v-model.trim="applicationForm.shopName" required maxlength="40" placeholder="例如：街角麦香" /></label>
        <label class="field-label">联系人<input v-model.trim="applicationForm.contactName" required maxlength="20" placeholder="姓名" /></label>
        <label class="field-label">联系电话<input v-model.trim="applicationForm.phone" required inputmode="tel" type="tel" pattern="[+]?[0-9 ]{7,20}" placeholder="用于订单联系" /></label>
        <label class="field-label">主要经营分类<span class="select-with-icon"><select v-model="applicationForm.categoryId" aria-label="主要经营分类" required><option v-for="category in marketplace.categories" :key="category.id" :value="category.id">{{ category.name }}</option></select><AppIcon name="chevronDown" :size="15" /></span></label>
        <label class="field-label field-wide">门店地址<input v-model.trim="applicationForm.address" required maxlength="120" placeholder="街道、门牌号或商场楼层" /></label>
        <div class="form-actions field-wide"><button class="button button-primary" type="submit" :disabled="marketplace.busy">提交入驻申请 <AppIcon name="arrowRight" :size="16" replay /></button></div>
      </form>
      <div v-else-if="marketplace.merchantStatus === 'none'" class="application-prompt"><span>正在寻找愿意分享当日余量的小店</span><button class="button button-primary" type="button" @click="applicationOpen = true">申请入驻 <AppIcon name="arrowRight" :size="16" replay /></button></div>
    </section>

    <template v-if="preview || marketplace.merchantStatus === 'approved'">
      <section class="seller-work-section">
        <header class="section-heading seller-section-heading"><div><h2>今日余量 <span class="catalog-count">{{ storeOffers.length.toString().padStart(2, '0') }}</span></h2></div><button class="button button-primary" type="button" @click="publishingOpen = !publishingOpen"><AppIcon name="plus" :size="17" replay /> 发布余量</button></header>
        <form v-if="publishingOpen" class="publish-form form-grid" @submit.prevent="publishOffer">
          <label class="field-label">商品名称<input v-model.trim="newOffer.name" required maxlength="60" placeholder="例如：今晚的烘焙组合" /></label>
          <label class="field-label">商品分类<span class="select-with-icon"><select v-model="newOffer.categoryId" aria-label="商品分类"><option v-for="category in marketplace.categories" :key="category.id" :value="category.id">{{ category.name }}</option></select><AppIcon name="chevronDown" :size="15" /></span></label>
          <label class="field-label">售价（元）<input v-model.number="newOffer.price" required type="number" min="0.01" step="0.01" /></label>
          <label class="field-label">日常价（元）<input v-model.number="newOffer.originalPrice" required type="number" min="0.01" step="0.01" /></label>
          <label class="field-label">剩余数量<input v-model.number="newOffer.stock" required type="number" min="1" step="1" /></label>
          <label class="field-label">每份规格<input v-model.trim="newOffer.unit" required maxlength="30" placeholder="2 个 / 袋" /></label>
          <label class="field-label">取货日期<input v-model="newOffer.pickupDate" required type="date" :min="today" /></label>
          <label class="field-label">图片地址<input v-model.trim="newOffer.image" type="url" maxlength="1000" placeholder="https://…（可选）" /></label>
          <label class="field-label">开始取货<input v-model="newOffer.pickupStart" required type="time" /></label>
          <label class="field-label">结束取货<input v-model="newOffer.pickupEnd" required type="time" /></label>
          <label class="field-label field-wide">商品说明<textarea v-model.trim="newOffer.description" maxlength="180" rows="2" placeholder="组成、保存方式或取货提醒" /></label>
          <div class="form-actions field-wide"><button class="button button-primary" type="submit" :disabled="marketplace.busy">发布到今日余量 <AppIcon name="arrowRight" :size="16" replay /></button></div>
        </form>

        <div v-if="storeOffers.length" class="seller-offer-list">
          <article v-for="offer in storeOffers" :key="offer.id" class="seller-offer-row" v-reveal>
            <div v-if="editingId !== offer.id" class="seller-offer-summary">
              <div class="seller-product-monogram">{{ offer.name.slice(0, 1) }}</div>
              <div class="seller-product-copy"><div><strong>{{ offer.name }}</strong><span class="offer-state" :class="`offer-state-${offer.status}`">{{ !isOfferCurrent(offer) ? '已结束' : offer.status === 'active' ? (offer.stock ? '在售' : '已售罄') : offer.status === 'hidden' ? '已下架' : '草稿' }}</span></div><small><span>{{ marketplace.categories.find((item) => item.id === offer.categoryId)?.name ?? '其他' }} · {{ offer.unit }}</span><span>{{ formatPickupDate(offer.pickupDate) }}</span><span>{{ offer.pickupStart }}—{{ offer.pickupEnd }}</span></small></div>
              <div class="seller-product-numbers"><strong>¥{{ offer.price.toFixed(2) }}</strong><span>余量 {{ offer.stock }}</span></div>
              <div class="seller-row-actions"><button class="seller-quick-action" type="button" :disabled="preview" @click="updateOffer(offer.id, { status: offer.status === 'active' ? 'hidden' : 'active' })">{{ offer.status === 'active' ? '暂时下架' : '重新上架' }}</button><button class="icon-action" type="button" :aria-label="`编辑${offer.name}`" @click="startEditing(offer)">编辑</button><button class="icon-action icon-action-danger" type="button" :disabled="preview" :aria-label="`删除${offer.name}`" @click="removeOffer(offer)"><AppIcon name="trash" :size="15" replay /></button></div>
            </div>
            <form v-else class="seller-edit-form form-grid" @submit.prevent="saveOffer(offer)">
              <label class="field-label">名称<input v-model.trim="editDraft.name" required maxlength="60" /></label>
              <label class="field-label">分类<span class="select-with-icon"><select v-model="editDraft.categoryId" required><option v-for="category in marketplace.categories" :key="category.id" :value="category.id">{{ category.name }}</option></select><AppIcon name="chevronDown" :size="15" /></span></label>
              <label class="field-label">规格<input v-model.trim="editDraft.unit" required maxlength="30" /></label>
              <label class="field-label">售价<input v-model.number="editDraft.price" required type="number" min="0.01" step="0.01" /></label>
              <label class="field-label">日常价<input v-model.number="editDraft.originalPrice" required type="number" min="0.01" step="0.01" /></label>
              <label class="field-label">余量<input v-model.number="editDraft.stock" required type="number" min="0" step="1" /></label>
              <label class="field-label">取货日期<input v-model="editDraft.pickupDate" required type="date" /></label>
              <label class="field-label">图片地址<input v-model.trim="editDraft.image" type="url" maxlength="1000" /></label>
              <label class="field-label">开始取货<input v-model="editDraft.pickupStart" required type="time" /></label>
              <label class="field-label">结束取货<input v-model="editDraft.pickupEnd" required type="time" /></label>
              <label class="field-label field-wide">说明<textarea v-model.trim="editDraft.description" rows="2" maxlength="180" /></label>
              <p v-if="offer.version !== editDraft.version" class="field-wide" role="status">商品或库存已变化。载入最新数据后可重新编辑。</p>
              <div class="form-actions field-wide"><button class="text-action" type="button" @click="editingId = null">取消</button><button v-if="offer.version !== editDraft.version" class="button button-primary" type="button" @click="startEditing(offer)">载入最新数据</button><button v-else class="button button-primary" type="submit" :disabled="marketplace.busy"><AppIcon name="confirm" :size="16" /> 保存修改</button></div>
            </form>
          </article>
        </div>
        <div v-else class="seller-empty-inline"><AppIcon name="packageCheck" :size="22" /><span>还没有发布余量</span><button type="button" @click="publishingOpen = true">发布第一份</button></div>
      </section>

      <section class="seller-work-section seller-orders-section">
        <header class="section-heading seller-section-heading"><div><h2>到店订单 <span class="catalog-count">{{ storeOrders.length.toString().padStart(2, '0') }}</span></h2></div><LiquidTabs :model-value="orderScope" :options="orderScopeOptions" aria-label="筛选到店订单" @update:model-value="setOrderScope" /></header>
        <div v-if="visibleOrders.length" class="merchant-order-list">
          <article v-for="order in visibleOrders" :key="order.id" class="merchant-order-card" v-reveal>
            <header><div><span class="order-number">{{ order.id }}</span><small>{{ formatDateTime(order.createdAt) }}</small></div><span class="status-label" :class="`status-${order.status}`"><i />{{ order.status === 'pending' ? '待确认' : order.status === 'ready' ? '待取货' : order.status === 'completed' ? '已完成' : order.status === 'rejected' ? '已婉拒' : order.status === 'cancelled' ? '已取消' : '已逾期' }}</span></header>
            <div class="merchant-order-lines"><div v-for="line in order.lines" :key="`${order.id}-${line.offerId}`"><strong>{{ line.name }}</strong><span>×{{ line.quantity }} · ¥{{ (line.price * line.quantity).toFixed(2) }}</span></div></div>
            <footer v-if="order.status === 'pending'" class="merchant-order-actions"><span><strong>¥{{ order.lines.reduce((sum, line) => sum + line.price * line.quantity, 0).toFixed(2) }}</strong> · 顾客到店付款</span><div><button class="text-action danger-action" type="button" @click="rejectOrder(order)">婉拒</button><button class="button button-primary" :disabled="marketplace.busy" type="button" @click="updateOrderStatus(order.id, 'ready')"><AppIcon name="confirm" :size="15" /> 接单并发送取货码</button></div></footer>
            <footer v-else-if="order.status === 'ready'" class="merchant-verify-row"><label>顾客取货码<input v-model="codeEntries[order.id]" inputmode="numeric" maxlength="6" autocomplete="one-time-code" placeholder="6 位数字" :aria-label="`${order.id}顾客取货码`" /></label><button class="button button-primary" :disabled="marketplace.busy" type="button" @click="verifyPickupCode(order.id, codeEntries[order.id] ?? '')"><AppIcon name="confirm" :size="15" /> 核销取货</button><button v-if="isPastPickup(order)" class="text-action danger-action" type="button" @click="updateOrderStatus(order.id, 'expired')">标记逾期</button></footer>
            <footer v-else class="merchant-order-closed"><span>{{ order.address }} · {{ order.pickupStart }}—{{ order.pickupEnd }}</span><span>{{ order.status === 'completed' ? '核销完成' : '订单已结束' }}</span></footer>
          </article>
        </div>
        <div v-else class="seller-empty-inline"><AppIcon name="clock" :size="21" /><span>{{ orderScope === 'action' ? '暂时没有待处理订单' : '还没有顾客下单' }}</span><span class="connection-state" :class="{ online: marketplace.connected }"><i />{{ marketplace.connected ? '订单实时同步中' : '正在重新连接' }}</span></div>
      </section>
    </template>
  </div>
</template>
