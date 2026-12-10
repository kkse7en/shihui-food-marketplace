<script setup lang="ts">
import { computed, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import AppIcon from '../icons/AppIcon.vue'
import OfferArtwork from '../components/OfferArtwork.vue'
import { cartCount, createOrder, guestRole, marketplace, removeFromCart, setCartQuantity, isOfferCurrent } from '../store/marketplace'
import { formatPickupDate } from '../utils/format'

const router = useRouter()
const excluded = ref(new Set<string>())
const lines = computed(() => marketplace.cart.flatMap((line) => {
  const offer = marketplace.offers.find((item) => item.id === line.offerId)
  if (!offer) return []
  const available = line.quantity <= offer.stock && offer.status === 'active' && isOfferCurrent(offer)
  return [{ ...line, offer, available }]
}))
const missingLines = computed(() => marketplace.cart.filter(line => !marketplace.offers.some(offer => offer.id === line.offerId)))
const availableLines = computed(() => lines.value.filter(line => line.available))
const selectedLines = computed(() => availableLines.value.filter(line => !excluded.value.has(line.offerId)))
const allSelected = computed(() => availableLines.value.length > 0 && selectedLines.value.length === availableLines.value.length)
const selectedQuantity = computed(() => selectedLines.value.reduce((sum, line) => sum + line.quantity, 0))
const subtotal = computed(() => selectedLines.value.reduce((sum, line) => sum + line.offer.price * line.quantity, 0))
const separatePickup = computed(() => {
  if (selectedLines.value.length < 2) return false
  const stores = new Set(selectedLines.value.map(line => line.offer.storeId))
  const starts = selectedLines.value.map(({ offer }) => `${offer.pickupDate}T${offer.pickupStart}`).sort()
  const ends = selectedLines.value.map(({ offer }) => `${offer.pickupDate}T${offer.pickupEnd}`).sort()
  return stores.size > 1 || starts[starts.length - 1]! >= ends[0]!
})

function selectAll() {
  excluded.value = new Set(allSelected.value ? availableLines.value.map(line => line.offerId) : [])
}

function remove(id: string) {
  removeFromCart(id)
  excluded.value.delete(id)
}

async function checkout() {
  const order = await createOrder(selectedLines.value.map(line => line.offerId))
  if (order) router.push('/orders')
}
</script>

<template>
  <div class="page-shell cart-page">
    <header class="page-masthead">
      <h1><span class="marker-word marker-leaf">购物袋</span><span class="masthead-count">{{ cartCount }}</span></h1>
      <RouterLink class="button button-primary" to="/">继续逛好食 <AppIcon name="arrowRight" :size="16" replay /></RouterLink>
    </header>
    <section v-if="lines.length || missingLines.length" class="cart-page-panel" aria-label="购物袋商品">
    <div v-if="lines.length" class="cart-selection">
      <label class="cart-select"><input type="checkbox" :checked="allSelected" :indeterminate.prop="!allSelected && selectedLines.length > 0" :disabled="!availableLines.length || marketplace.busy" @change="selectAll" />全选</label>
      <span>已选 {{ selectedLines.length }} 件商品</span>
    </div>
    <div v-for="line in missingLines" :key="line.offerId" class="unavailable-cart-line"><span>商品已结束销售</span><button class="icon-button" :disabled="marketplace.busy" :aria-label="`移除失效商品${line.offerId}`" type="button" @click="remove(line.offerId)"><AppIcon name="trash" :size="16" replay /></button></div>
    <div v-if="lines.length" class="cart-lines">
      <article v-for="line in lines" :key="line.offer.id" class="cart-line" v-reveal>
        <label class="cart-select cart-select-item">
          <input type="checkbox" :aria-label="`选择${line.offer.name}`" :checked="line.available && !excluded.has(line.offerId)" :disabled="!line.available || marketplace.busy"
            @change="excluded.has(line.offerId) ? excluded.delete(line.offerId) : excluded.add(line.offerId)" />
        </label>
        <div class="cart-thumb">
          <OfferArtwork :offer="line.offer" />
        </div>
        <div class="cart-line-copy">
          <small>{{ line.offer.storeName }}</small><h3>{{ line.offer.name }}</h3><span>{{ line.offer.unit }}<b v-if="line.quantity > line.offer.stock"> · 仅剩 {{ line.offer.stock }} 份</b></span>
          <small v-if="line.available" class="cart-line-pickup">{{ formatPickupDate(line.offer.pickupDate) }} {{ line.offer.pickupStart }}—{{ line.offer.pickupEnd }} 自提</small>
          <small v-else-if="line.quantity <= line.offer.stock" class="cart-line-pickup">当前不可预订</small>
          <div class="cart-line-actions">
            <strong>¥{{ line.offer.price.toFixed(2) }}</strong>
            <div class="quantity-stepper compact">
              <button :aria-label="`减少${line.offer.name}数量`" :disabled="marketplace.busy" type="button" @click="line.quantity === 1 ? remove(line.offerId) : setCartQuantity(line.offerId, line.quantity - 1)"><AppIcon name="minus" :size="13" /></button>
              <span>{{ line.quantity }}</span>
              <button :aria-label="`增加${line.offer.name}数量`" :disabled="marketplace.busy || !line.available || line.quantity >= line.offer.stock" type="button" @click="setCartQuantity(line.offerId, line.quantity + 1)"><AppIcon name="plus" :size="13" /></button>
            </div>
            <button class="remove-line" :aria-label="`移除${line.offer.name}`" :disabled="marketplace.busy" type="button" @click="remove(line.offerId)"><AppIcon name="trash" :size="15" replay /></button>
          </div>
        </div>
      </article>
    </div>
    <footer v-if="lines.length" class="cart-footer">
      <p v-if="separatePickup" class="cart-pickup-note">将按门店和取货时段生成订单，请分别到店取货。</p>
      <div class="cart-total"><span>合计（{{ selectedQuantity }} 份）</span><strong>¥{{ subtotal.toFixed(2) }}</strong></div>
      <RouterLink v-if="guestRole && selectedLines.length" class="button button-primary checkout-button" to="/login?next=/cart">登录后预订</RouterLink>
      <button v-else class="button button-primary checkout-button" :disabled="marketplace.busy || !selectedLines.length" type="button" @click="checkout">{{ marketplace.busy ? '正在提交' : '提交预订' }}</button>
    </footer>
    </section>
    <section v-else class="empty-state cart-empty">
      <div class="empty-bag"><AppIcon name="shoppingBag" :size="34" /></div>
      <h2>好食袋还空着呢</h2>
      <RouterLink class="button button-primary" to="/">去逛一逛 <AppIcon name="arrowRight" :size="16" replay /></RouterLink>
    </section>
  </div>
</template>
