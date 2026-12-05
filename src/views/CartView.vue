<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import AppIcon from '../icons/AppIcon.vue'
import OfferArtwork from '../components/OfferArtwork.vue'
import { cartCount, cartSubtotal, createOrder, guestRole, marketplace, removeFromCart, setCartQuantity, isOfferCurrent } from '../store/marketplace'
import { formatPickupDate } from '../utils/format'

const router = useRouter()
const lines = computed(() => marketplace.cart.flatMap((line) => {
  const offer = marketplace.offers.find((item) => item.id === line.offerId)
  return offer ? [{ ...line, offer }] : []
}))
const missingLines = computed(() => marketplace.cart.filter(line => !marketplace.offers.some(offer => offer.id === line.offerId)))
const pickupWindow = computed(() => {
  const starts = lines.value.map(line => `${line.offer.pickupDate}T${line.offer.pickupStart}`).sort()
  const ends = lines.value.map(line => `${line.offer.pickupDate}T${line.offer.pickupEnd}`).sort()
  const start = starts.at(-1) ?? '', end = ends[0] ?? ''
  return { valid: !!start && end > start, label: `${formatPickupDate(start.slice(0, 10))} ${start.slice(11)}—${end.slice(11)}` }
})
const cartChanged = computed(() => !!missingLines.value.length || lines.value.some(line => line.quantity > line.offer.stock || line.offer.status !== 'active' || !isOfferCurrent(line.offer)))

async function checkout() {
  const order = await createOrder()
  if (order) router.push('/orders')
}
</script>

<template>
  <div class="page-shell cart-page">
    <header class="page-masthead">
      <h1><span class="marker-word">购物袋</span><span class="masthead-count">{{ cartCount }}</span></h1>
      <RouterLink class="button button-paper" to="/">继续逛好食 <AppIcon name="arrowRight" :size="16" /></RouterLink>
    </header>
    <section class="cart-page-panel" aria-label="购物袋商品">
    <div v-if="!pickupWindow.valid && lines.length" class="cart-warning" role="alert">商品取货时段不重合，请分开预订。</div>
    <div v-if="cartChanged" class="cart-warning" role="alert">部分商品余量已变化，请调整后再预订。</div>
    <div v-for="line in missingLines" :key="line.offerId" class="unavailable-cart-line"><span>商品已结束销售</span><button class="icon-button" :aria-label="`移除失效商品${line.offerId}`" type="button" @click="removeFromCart(line.offerId)"><AppIcon name="trash" :size="16" replay /></button></div>
    <div v-if="lines.length" class="cart-lines">
      <article v-for="line in lines" :key="line.offer.id" class="cart-line" v-reveal>
        <div class="cart-thumb">
          <OfferArtwork :offer="line.offer" />
        </div>
        <div class="cart-line-copy">
          <small>{{ line.offer.storeName }}</small><h3>{{ line.offer.name }}</h3><span>{{ line.offer.unit }}<b v-if="line.quantity > line.offer.stock"> · 仅剩 {{ line.offer.stock }} 份</b></span>
          <div class="cart-line-actions">
            <strong>¥{{ line.offer.price.toFixed(2) }}</strong>
            <div class="quantity-stepper compact">
              <button :aria-label="`减少${line.offer.name}数量`" type="button" @click="setCartQuantity(line.offer.id, line.quantity - 1)"><AppIcon name="minus" :size="13" /></button>
              <span>{{ line.quantity }}</span>
              <button :aria-label="`增加${line.offer.name}数量`" :disabled="line.quantity >= line.offer.stock || line.offer.status !== 'active' || !isOfferCurrent(line.offer)" type="button" @click="setCartQuantity(line.offer.id, line.quantity + 1)"><AppIcon name="plus" :size="13" /></button>
            </div>
            <button class="remove-line" :aria-label="`移除${line.offer.name}`" type="button" @click="removeFromCart(line.offer.id)"><AppIcon name="trash" :size="15" replay /></button>
          </div>
        </div>
      </article>
    </div>
    <div v-else-if="!missingLines.length" class="cart-empty">
      <div class="empty-basket"><AppIcon name="shoppingBag" :size="36" :stroke="1.3" /></div>
      <h3>好食袋还空着呢</h3>
      <RouterLink class="button button-ink" to="/">去逛一逛</RouterLink>
    </div>
    <footer v-if="lines.length" class="cart-footer">
      <div class="pickup-summary"><span class="tiny-dot" /><div><b>{{ lines[0]?.offer.storeName }}</b><small>{{ pickupWindow.label }} 到店取货</small></div></div>
      <div class="cart-total"><span>合计（{{ lines.reduce((sum, line) => sum + line.quantity, 0) }} 份）</span><strong>¥{{ cartSubtotal.toFixed(2) }}</strong></div>
      <RouterLink v-if="guestRole" class="button button-primary checkout-button" to="/login?next=/cart">登录后预订</RouterLink>
      <button v-else class="button button-primary checkout-button" :disabled="marketplace.busy || cartChanged || !pickupWindow.valid" type="button" @click="checkout">{{ marketplace.busy ? '正在提交' : '提交预订' }} <span>¥{{ cartSubtotal.toFixed(2) }}</span></button>
    </footer>
    </section>
  </div>
</template>
