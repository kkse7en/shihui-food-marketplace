<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { useDialog } from '../composables/useDialog'
import AppIcon from '../icons/AppIcon.vue'
import OfferArtwork from './OfferArtwork.vue'
import { addToCart, isOfferCurrent } from '../store/marketplace'
import { formatPickupDate } from '../utils/format'
import type { FoodOffer } from '../types'

const props = defineProps<{ offer: FoodOffer | null; quantity: number }>()
const emit = defineEmits<{
  close: []
  increment: []
  decrement: []
}>()

useDialog(computed(() => props.offer !== null), () => emit('close'))

const track = ref<HTMLElement | null>(null)
const nextAction = ref<HTMLButtonElement | null>(null)
const failedImage = ref('')
const added = ref(false)
const travel = ref(0)
const dragging = ref(false)
const unavailable = computed(() => {
  const offer = props.offer
  return !offer || offer.stock <= 0 || offer.status !== 'active' || !isOfferCurrent(offer)
})
let gesture: { id: number; x: number; max: number } | null = null

function resetSlide() {
  gesture = null
  travel.value = 0
  dragging.value = false
}
watch(() => props.offer?.id, () => { added.value = false; resetSlide() })
watch(unavailable, resetSlide)

function confirm() {
  if (unavailable.value || added.value || !props.offer) return
  if (!addToCart(props.offer, props.quantity)) { resetSlide(); return }
  added.value = true
  nextTick(() => nextAction.value?.focus({ preventScroll: true }))
}

function start(event: PointerEvent) {
  if (!event.isPrimary || event.button !== 0 || unavailable.value || !track.value) return
  const handle = event.currentTarget as HTMLElement
  const max = track.value.clientWidth - handle.offsetWidth - 10
  if (max <= 0) return
  gesture = { id: event.pointerId, x: event.clientX, max }
  dragging.value = true
  handle.setPointerCapture(event.pointerId)
}

function move(event: PointerEvent) {
  if (gesture?.id === event.pointerId) travel.value = Math.min(gesture.max, Math.max(0, event.clientX - gesture.x))
}

function release(event: PointerEvent) {
  if (gesture?.id !== event.pointerId) return
  const confirmed = event.type === 'pointerup' && event.clientX - gesture.x >= gesture.max * .94
  resetSlide()
  if (confirmed) confirm()
}
</script>

<template>
  <Teleport to="body">
    <Transition name="overlay">
      <div v-if="offer" class="modal-backdrop" @click.self="emit('close')">
        <section ref="dialog" tabindex="-1" class="detail-sheet" :class="{ 'bag-confirmed': added }" role="dialog" aria-modal="true" :aria-label="added ? '加入好食袋成功' : `${offer.name}详情`">
          <div v-if="added" class="bag-success">
            <div class="bag-success-seal" aria-hidden="true">
              <svg viewBox="0 0 64 64"><circle cx="32" cy="32" r="29" pathLength="1" /><path d="m19 33 9 9 18-21" pathLength="1" /></svg>
            </div>
            <h2>已加入好食袋</h2>
            <p>{{ offer.name }} × {{ quantity }}</p>
            <div class="bag-success-actions">
              <button ref="nextAction" type="button" class="button button-paper" @click="emit('close')">继续逛</button>
              <RouterLink class="button button-primary" to="/cart" @click="emit('close')">查看购物袋 <AppIcon name="arrowRight" :size="17" /></RouterLink>
            </div>
          </div>
          <template v-else>
          <button class="icon-button detail-close" aria-label="关闭商品详情" type="button" @click="emit('close')"><AppIcon name="close" :size="20" replay /></button>
          <div class="detail-photo">
            <img v-if="offer.image?.startsWith('https://') && offer.image !== failedImage" :src="offer.image" :alt="offer.name" referrerpolicy="no-referrer" @error="failedImage = offer.image" />
            <OfferArtwork v-else :offer="offer" />
          </div>
          <div class="detail-content">
            <h2>{{ offer.name }}</h2>
            <p class="detail-description">{{ offer.description }}</p>
            <div class="detail-facts">
              <div><AppIcon name="clock" :size="17" /><span><b>{{ formatPickupDate(offer.pickupDate) }} · {{ offer.pickupStart }}—{{ offer.pickupEnd }}</b></span></div>
              <div><AppIcon name="mapPin" :size="17" /><span><b>{{ offer.address }}</b></span></div>
              <div><AppIcon name="confirm" :size="17" /><span><b>{{ offer.unit }}</b></span></div>
            </div>
            <div class="detail-bottom">
              <div class="detail-price"><strong>¥{{ offer.price.toFixed(2) }}</strong><del class="sketch-strike">¥{{ offer.originalPrice.toFixed(2) }}</del></div>
              <div class="quantity-stepper" aria-label="选择数量">
                <button aria-label="减少一份" :disabled="quantity <= 1" type="button" @click="emit('decrement')"><AppIcon name="minus" :size="16" /></button>
                <span>{{ quantity }}</span>
                <button aria-label="增加一份" :disabled="quantity >= offer.stock || !isOfferCurrent(offer)" type="button" @click="emit('increment')"><AppIcon name="plus" :size="16" /></button>
              </div>
            </div>
            <div ref="track" class="bag-slide" :class="{ 'is-dragging': dragging, 'is-disabled': unavailable }" :style="{ '--travel': `${travel}px` }">
              <div class="bag-slide-fill" aria-hidden="true" />
              <span class="bag-slide-label">{{ unavailable ? '当前不可预订' : '滑动加入好食袋' }}</span>
              <button
                class="bag-slide-handle"
                type="button"
                :disabled="unavailable"
                aria-label="滑动加入好食袋，按回车或空格确认"
                @pointerdown="start"
                @pointermove="move"
                @pointerup="release"
                @pointercancel="release"
                @lostpointercapture="release"
                @click="event => { if (event.detail === 0) confirm() }"
              ><AppIcon name="arrowRight" :size="22" /></button>
            </div>
            <button v-if="!unavailable" class="text-action bag-direct" type="button" @click="confirm">直接加入好食袋</button>
          </div>
          </template>
        </section>
      </div>
    </Transition>
  </Teleport>
</template>
