<script setup lang="ts">
import { computed } from 'vue'
import { useDialog } from '../composables/useDialog'
import { useRouter } from 'vue-router'
import { ArrowLeft, Minus, Plus, ShoppingBag, Trash2, X } from 'lucide-vue-next'
import CategoryIllustration from './CategoryIllustration.vue'
import { cartSubtotal, createOrder, marketplace, removeFromCart, setCartQuantity, isOfferCurrent } from '../store/marketplace'

const router = useRouter()
const { dialog } = useDialog(computed(() => marketplace.cartOpen), () => { marketplace.cartOpen = false })
const lines = computed(() => marketplace.cart.flatMap((line) => {
  const offer = marketplace.offers.find((item) => item.id === line.offerId)
  return offer ? [{ ...line, offer }] : []
}))
const missingLines = computed(() => marketplace.cart.filter(line => !marketplace.offers.some(offer => offer.id === line.offerId)))
const pickupWindow = computed(() => {
  const starts = lines.value.map(line => `${line.offer.pickupDate}T${line.offer.pickupStart}`).sort()
  const ends = lines.value.map(line => `${line.offer.pickupDate}T${line.offer.pickupEnd}`).sort()
  const start = starts.at(-1) ?? '', end = ends[0] ?? ''
  return { valid: !!start && end > start, label: `${start.replace('T', ' ')}—${end.slice(11)}` }
})
const cartChanged = computed(() => !!missingLines.value.length || lines.value.some(line => line.quantity > line.offer.stock || line.offer.status !== 'active' || !isOfferCurrent(line.offer)))

async function checkout() {
  const order = await createOrder()
  if (order) router.push('/orders')
}
</script>

<template>
  <Teleport to="body">
    <Transition name="drawer">
      <div v-if="marketplace.cartOpen" class="drawer-backdrop" @click.self="marketplace.cartOpen = false">
        <aside ref="dialog" tabindex="-1" class="cart-drawer" aria-label="今日好食袋" role="dialog" aria-modal="true">
          <header class="drawer-header">
            <button class="icon-button drawer-back" aria-label="返回购物页面" type="button" @click="marketplace.cartOpen = false"><ArrowLeft :size="20" /></button>
            <div><span class="eyebrow">PICKED WITH CARE</span><h2>今日好食袋 <span>{{ lines.reduce((sum, line) => sum + line.quantity, 0) }}</span></h2></div>
            <button class="icon-button" aria-label="关闭购物袋" type="button" @click="marketplace.cartOpen = false"><X :size="19" /></button>
          </header>
          <div class="drawer-rule" />
          <div v-if="!pickupWindow.valid && lines.length" class="cart-warning" role="alert">商品取货时段不重合，请分开预订。</div>
          <div v-if="cartChanged" class="cart-warning" role="alert">部分商品余量已变化，请调整后再预订。</div>
          <div v-for="line in missingLines" :key="line.offerId" class="unavailable-cart-line"><span>商品已结束销售</span><button class="icon-button" :aria-label="`移除失效商品${line.offerId}`" type="button" @click="removeFromCart(line.offerId)"><Trash2 :size="16" /></button></div>
          <div v-if="lines.length" class="cart-lines">
            <article v-for="line in lines" :key="line.offer.id" class="cart-line">
              <div class="cart-thumb">
                <CategoryIllustration :category-id="line.offer.categoryId" />
                <img v-if="line.offer.image" :src="line.offer.image" :alt="line.offer.name" @error="($event.target as HTMLImageElement).hidden = true" />
              </div>
              <div class="cart-line-copy">
                <small>{{ line.offer.storeName }}</small><h3>{{ line.offer.name }}</h3><span>{{ line.offer.unit }}<b v-if="line.quantity > line.offer.stock"> · 仅剩 {{ line.offer.stock }} 份</b></span>
                <div class="cart-line-actions">
                  <strong>¥{{ line.offer.price.toFixed(2) }}</strong>
                  <div class="quantity-stepper compact">
                    <button :aria-label="`减少${line.offer.name}数量`" type="button" @click="setCartQuantity(line.offer.id, line.quantity - 1)"><Minus :size="13" /></button>
                    <span>{{ line.quantity }}</span>
                    <button :aria-label="`增加${line.offer.name}数量`" :disabled="line.quantity >= line.offer.stock" type="button" @click="setCartQuantity(line.offer.id, line.quantity + 1)"><Plus :size="13" /></button>
                  </div>
                  <button class="remove-line" :aria-label="`移除${line.offer.name}`" type="button" @click="removeFromCart(line.offer.id)"><Trash2 :size="15" /></button>
                </div>
              </div>
            </article>
          </div>
          <div v-else class="cart-empty">
            <div class="empty-basket"><ShoppingBag :size="36" :stroke-width="1.3" /></div>
            <h3>好食袋还空着呢</h3><p>挑一份今天的好味道吧。</p>
            <button class="button button-ink" type="button" @click="marketplace.cartOpen = false">去逛一逛</button>
          </div>
          <footer v-if="lines.length" class="cart-footer">
            <div class="pickup-summary"><span class="tiny-dot" /><div><b>{{ lines[0]?.offer.storeName }}</b><small>{{ pickupWindow.label }} 到店取货</small></div></div>
            <div class="cart-total"><span>合计（{{ lines.reduce((sum, line) => sum + line.quantity, 0) }} 份）</span><strong>¥{{ cartSubtotal.toFixed(2) }}</strong></div>
            <button class="button button-primary checkout-button" :disabled="marketplace.busy || cartChanged || !pickupWindow.valid" type="button" @click="checkout">{{ marketplace.busy ? '正在提交' : '提交预订' }} <span>¥{{ cartSubtotal.toFixed(2) }}</span></button>
            <p>到店付款 · 商家确认后保留取货名额</p>
          </footer>
        </aside>
      </div>
    </Transition>
  </Teleport>
</template>
