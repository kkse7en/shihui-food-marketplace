<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import AppIcon from '../icons/AppIcon.vue'
import OfferArtwork from '../components/OfferArtwork.vue'
import { cartCount, createOrder, guestRole, marketplace, removeFromCart, setCartQuantity, isOfferCurrent } from '../store/marketplace'
import { formatPickupDate } from '../utils/format'

import { bag } from '../store/cart'
import { pickupGroups, quote, termsChanged } from '../utils/checkout'

const router = useRouter()
const locked = computed(() => marketplace.busy || !!bag.pending)
const offers = computed(() => new Map(marketplace.offers.map(o => [o.id, o])))
const lines = computed(() => bag.lines.flatMap((line) => {
  const offer = offers.value.get(line.offerId)
  if (!offer) return []
  const available = line.quantity <= offer.stock && offer.status === 'active' && isOfferCurrent(offer)
  return [{ ...line, item: line, offer, available, changed: termsChanged(line, offer) }]
}))
const missingLines = computed(() => bag.lines.filter(line => !offers.value.has(line.offerId)))
const availableLines = computed(() => lines.value.filter(line => line.available))
const selectedLines = computed(() => availableLines.value.filter(line => line.selected))
const allSelected = computed(() => availableLines.value.length > 0 && selectedLines.value.length === availableLines.value.length)
const selectedQuantity = computed(() => selectedLines.value.reduce((sum, line) => sum + line.quantity, 0))
const needsReview = computed(() => selectedLines.value.some(line => line.changed))
const groups = computed(() => pickupGroups(selectedLines.value))
const subtotal = computed(() => groups.value.reduce((sum, group) => sum + group.cents, 0) / 100)

function selectAll() {
  const selected = !allSelected.value
  for (const line of availableLines.value) line.item.selected = selected
}

async function checkout() {
  if (await createOrder()) await router.push('/orders')
}
</script>

<template>
  <div class="page-shell cart-page">
    <header class="page-masthead">
      <h1><span class="marker-word marker-leaf">购物袋</span><span class="masthead-count">{{ cartCount }}</span></h1>
      <RouterLink class="button button-primary" to="/">继续逛好食 <AppIcon name="arrowRight" :size="16" replay /></RouterLink>
    </header>
    <section v-if="bag.pending || lines.length || missingLines.length" class="cart-page-panel" aria-label="购物袋商品">
    <div v-if="lines.length" class="cart-selection">
      <label class="cart-select"><input type="checkbox" :checked="allSelected" :indeterminate.prop="!allSelected && selectedLines.length > 0" :disabled="!availableLines.length || locked" @change="selectAll" />全选</label>
      <span>已选 {{ selectedLines.length }} 件商品</span>
    </div>
    <div v-for="line in missingLines" :key="line.offerId" class="unavailable-cart-line"><span>{{ line.expectedOffer.name }} · 已结束销售</span><button class="icon-button" :disabled="locked" :aria-label="`移除失效商品${line.offerId}`" type="button" @click="removeFromCart(line.offerId)"><AppIcon name="trash" :size="16" replay /></button></div>
    <div v-if="lines.length" class="cart-lines">
      <article v-for="line in lines" :key="line.offer.id" class="cart-line" v-reveal>
        <label class="cart-select cart-select-item">
          <input type="checkbox" :aria-label="`选择${line.offer.name}`" :checked="line.available && line.selected" :disabled="!line.available || locked"
            @change="line.item.selected = !line.selected" />
        </label>
        <div class="cart-thumb">
          <OfferArtwork :offer="line.offer" />
        </div>
        <div class="cart-line-copy">
          <small>{{ line.offer.storeName }}</small><h3>{{ line.offer.name }}</h3><span>{{ line.offer.unit }}<b v-if="line.quantity > line.offer.stock"> · 仅剩 {{ line.offer.stock }} 份</b></span>
          <small v-if="line.available" class="cart-line-pickup">{{ formatPickupDate(line.offer.pickupDate) }} {{ line.offer.pickupStart }}—{{ line.offer.pickupEnd }} 自提</small>
          <small v-else-if="line.quantity <= line.offer.stock" class="cart-line-pickup">当前不可预订</small>
          <div v-if="line.changed && line.available" class="terms-change" role="status">
            <strong>商品信息已更新</strong>
            <span>原为 {{ line.expectedOffer.name }} · {{ line.expectedOffer.unit }} · ¥{{ line.expectedPrice.toFixed(2) }}</span>
            <span>{{ formatPickupDate(line.expectedOffer.pickupDate) }} {{ line.expectedOffer.pickupStart }}—{{ line.expectedOffer.pickupEnd }}</span>
            <button class="text-action" type="button" :disabled="locked" @click="Object.assign(line.item, quote(line.offer))">确认上方新信息及现价 ¥{{ line.offer.price.toFixed(2) }}</button>
          </div>
          <div class="cart-line-actions">
            <strong>¥{{ line.offer.price.toFixed(2) }}</strong>
            <div class="quantity-stepper compact">
              <button :aria-label="`减少${line.offer.name}数量`" :disabled="locked" type="button" @click="line.quantity === 1 ? removeFromCart(line.offerId) : setCartQuantity(line.offerId, line.quantity - 1)"><AppIcon name="minus" :size="13" /></button>
              <span>{{ line.quantity }}</span>
              <button :aria-label="`增加${line.offer.name}数量`" :disabled="locked || !line.available || line.quantity >= line.offer.stock" type="button" @click="setCartQuantity(line.offerId, line.quantity + 1)"><AppIcon name="plus" :size="13" /></button>
            </div>
            <button class="remove-line" :aria-label="`移除${line.offer.name}`" :disabled="locked" type="button" @click="removeFromCart(line.offerId)"><AppIcon name="trash" :size="15" replay /></button>
          </div>
        </div>
      </article>
    </div>
    <footer v-if="lines.length || bag.pending" class="cart-footer">
      <template v-if="bag.pending">
        <p class="cart-pickup-note">正在核对上次提交的 {{ bag.pending.lines.length }} 种商品。重试会沿用原预订编号。</p>
        <button class="button button-primary checkout-button" :disabled="marketplace.busy" @click="checkout">{{ marketplace.busy ? '提交中…' : '重试原预订' }}</button>
      </template>
      <template v-else>
      <div v-if="groups.length" class="pickup-summary">
        <strong>预计生成 {{ groups.length }} 笔预订</strong>
        <section v-for="(group, index) in groups" :key="index">
          <strong>{{ group.storeName }} · {{ formatPickupDate(group.pickupDate) }} {{ group.pickupStart }}—{{ group.pickupEnd }}</strong>
          <span>{{ group.quantity }} 份 · ¥{{ (group.cents / 100).toFixed(2) }}</span>
          <small>{{ group.address }}</small>
        </section>
      </div>
      <div class="cart-total"><span>合计（{{ selectedQuantity }} 份）</span><strong>¥{{ subtotal.toFixed(2) }}</strong></div>
      <RouterLink v-if="guestRole && selectedLines.length" class="button button-primary checkout-button" to="/login?next=/cart">登录后预订</RouterLink>
      <button v-else class="button button-primary checkout-button" :disabled="locked || !selectedLines.length || needsReview" type="button" @click="checkout">{{ needsReview ? '请确认变更的商品信息' : '提交预订' }}</button>
      </template>
    </footer>
    </section>
    <section v-else class="empty-state cart-empty">
      <span class="empty-feature-icon"><AppIcon name="shoppingBag" :size="34" /></span>
      <h2>好食袋还空着呢</h2>
    </section>
  </div>
</template>
