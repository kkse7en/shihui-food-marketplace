<script setup lang="ts">
import { computed } from 'vue'
import { ArrowUpRight, Heart, MapPin, ShoppingBag } from 'lucide-vue-next'
import CategoryIllustration from './CategoryIllustration.vue'
import type { FoodOffer } from '../types'

const props = defineProps<{ offer: FoodOffer; favorite?: boolean }>()
const emit = defineEmits<{
  favorite: [id: string]
  add: [offer: FoodOffer]
  details: [offer: FoodOffer]
}>()

const discount = computed(() => Math.round((1 - props.offer.price / props.offer.originalPrice) * 100))
function hideBrokenImage(event: Event) {
  ;(event.currentTarget as HTMLImageElement).hidden = true
}
</script>

<template>
  <article class="offer-card">
    <button class="offer-photo" type="button" :aria-label="`查看${offer.name}详情`" @click="emit('details', offer)">
      <CategoryIllustration :category-id="offer.categoryId" />
      <img :src="offer.image" :alt="offer.name" loading="lazy" @error="hideBrokenImage" />
      <span class="discount-mark">省 {{ discount }}%</span>
      <span v-if="offer.surprise" class="surprise-mark">今日盲袋</span>
    </button>
    <div class="offer-copy">
      <div class="offer-meta">
        <span class="offer-category">{{ offer.storeName }}</span>
        <button class="favorite-toggle" :class="{ 'is-favorite': favorite }" type="button" :aria-label="favorite ? '取消收藏' : '收藏商品'" @click="emit('favorite', offer.id)">
          <Heart :size="17" :fill="favorite ? 'currentColor' : 'none'" />
        </button>
      </div>
      <button class="offer-title" type="button" @click="emit('details', offer)">{{ offer.name }}</button>
      <p class="offer-unit">{{ offer.unit }}</p>
      <div class="offer-bottom">
        <div>
          <div class="price-line"><strong>¥{{ offer.price.toFixed(2) }}</strong><del>¥{{ offer.originalPrice.toFixed(2) }}</del></div>
          <span class="pickup-line"><MapPin :size="12" /> {{ offer.distance }} · {{ offer.cutoffLabel }}</span>
        </div>
        <button class="add-offer" type="button" :disabled="offer.stock < 1" :aria-label="`将${offer.name}加入购物袋`" @click="emit('add', offer)">
          <ShoppingBag :size="16" />
        </button>
      </div>
      <div class="remaining-track" role="progressbar" :aria-label="`剩余 ${offer.stock} 份`" :aria-valuenow="offer.stock" :aria-valuemin="0" :aria-valuemax="12">
        <span :style="{ width: `${Math.min(100, (offer.stock / 12) * 100)}%` }" />
      </div>
      <div class="offer-stock-line"><span>{{ offer.stock < 4 ? `余量 ${offer.stock} 份` : '今天可自提' }}</span><button type="button" @click="emit('details', offer)">详情 <ArrowUpRight :size="12" /></button></div>
    </div>
  </article>
</template>
