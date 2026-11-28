<script setup lang="ts">
import { computed, onBeforeUnmount, ref } from 'vue'
import AppIcon from '../icons/AppIcon.vue'
import OfferArtwork from './OfferArtwork.vue'
import { isOfferCurrent, marketplace } from '../store/marketplace'
import { formatPickupDate } from '../utils/format'
import type { FoodOffer } from '../types'

const props = defineProps<{ offer: FoodOffer; favorite?: boolean; layout?: 'card' | 'saved' }>()
const emit = defineEmits<{ favorite: [id: string]; add: [offer: FoodOffer]; details: [offer: FoodOffer] }>()
const discount = computed(() => props.offer.originalPrice > props.offer.price ? Math.round((1 - props.offer.price / props.offer.originalPrice) * 100) : 0)
const current = computed(() => props.offer.status === 'active' && isOfferCurrent(props.offer))
const available = computed(() => current.value && props.offer.stock > 0)
const pickupDateLabel = computed(() => formatPickupDate(props.offer.pickupDate))

const added = ref(false)
let addedTimer = 0
function addToBag() {
  if (!available.value) return
  emit('add', props.offer)
  added.value = true
  window.clearTimeout(addedTimer)
  addedTimer = window.setTimeout(() => { added.value = false }, 950)
}
onBeforeUnmount(() => window.clearTimeout(addedTimer))
</script>

<template>
  <article class="offer-card" :class="{ 'saved-offer-card': layout === 'saved', 'offer-unavailable': !available }">
    <button class="offer-photo" type="button" :aria-label="`查看${offer.name}详情`" @click="emit('details', offer)">
      <OfferArtwork :offer="offer" />
      <span v-if="!available" class="offer-status-mark">{{ current ? '已售罄' : '已结束' }}</span>
      <span v-else-if="discount" class="discount-mark">省 {{ discount }}%</span>
      <span v-if="available && offer.stock < 4" class="offer-low-stock">仅剩 {{ offer.stock }} 份</span>
    </button>
    <button class="favorite-toggle" :class="{ 'is-favorite': favorite }" type="button" :aria-label="favorite ? '取消收藏' : '收藏商品'" :aria-pressed="!!favorite" :disabled="marketplace.busy" @click="emit('favorite', offer.id)">
      <AppIcon :name="favorite ? 'heartFilled' : 'heart'" :size="19" replay />
    </button>
    <div class="offer-copy">
      <div class="offer-meta"><span class="offer-category">{{ offer.storeName }}</span><span class="offer-unit">{{ offer.unit }}</span></div>
      <h3><button class="offer-title" type="button" @click="emit('details', offer)">{{ offer.name }}</button></h3>
      <span class="pickup-line" :title="`${offer.pickupDate} ${offer.pickupStart}—${offer.pickupEnd} 到店自提`"><AppIcon name="clock" :size="13" /><span>{{ current ? `${pickupDateLabel} ${offer.pickupEnd} 前取` : '本次销售已结束' }}</span></span>
      <div class="offer-bottom">
        <div class="price-line"><strong>¥{{ offer.price.toFixed(2) }}</strong><del v-if="discount" class="sketch-strike">¥{{ offer.originalPrice.toFixed(2) }}</del></div>
        <button class="add-offer" :class="{ 'is-added': added }" type="button" :disabled="!available" :aria-label="`将${offer.name}加入购物袋`" @click="addToBag">
          <AppIcon v-if="added" name="confirm" :size="20" />
          <AppIcon v-else name="plus" :size="20" />
          <span v-if="layout === 'saved'">{{ added ? '已加入' : available ? '加入好食袋' : current ? '已售罄' : '已结束' }}</span>
        </button>
      </div>
    </div>
  </article>
</template>
