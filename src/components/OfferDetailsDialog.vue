<script setup lang="ts">
import { computed } from 'vue'
import { useDialog } from '../composables/useDialog'
import AppIcon from '../icons/AppIcon.vue'
import OfferArtwork from './OfferArtwork.vue'
import { isOfferCurrent } from '../store/marketplace'
import { formatPickupDate } from '../utils/format'
import type { FoodOffer } from '../types'

const props = defineProps<{ offer: FoodOffer | null; quantity: number }>()
const emit = defineEmits<{
  close: []
  add: [quantity: number]
  increment: []
  decrement: []
}>()

const { dialog } = useDialog(computed(() => props.offer !== null), () => emit('close'))
</script>

<template>
  <Teleport to="body">
    <Transition name="overlay">
      <div v-if="offer" class="modal-backdrop" @click.self="emit('close')">
        <section ref="dialog" tabindex="-1" class="detail-sheet" role="dialog" aria-modal="true" :aria-label="`${offer.name}详情`">
          <button class="icon-button detail-close" aria-label="关闭商品详情" type="button" @click="emit('close')"><AppIcon name="close" :size="20" replay /></button>
          <div class="detail-photo">
            <OfferArtwork :offer="offer" />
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
            <button class="button button-primary detail-add" :disabled="offer.stock <= 0 || offer.status !== 'active' || !isOfferCurrent(offer)" type="button" @click="emit('add', quantity)">
              <AppIcon name="shoppingBag" :size="17" /> 加入好食袋 · ¥{{ (offer.price * quantity).toFixed(2) }}
            </button>
          </div>
        </section>
      </div>
    </Transition>
  </Teleport>
</template>
