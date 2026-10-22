<script setup lang="ts">
import { computed } from 'vue'
import { useDialog } from '../composables/useDialog'
import { Check, Clock3, MapPin, Minus, Plus, ShoppingBag, X } from 'lucide-vue-next'
import CategoryIllustration from './CategoryIllustration.vue'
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
          <button class="icon-button detail-close" aria-label="关闭商品详情" type="button" @click="emit('close')"><X :size="20" /></button>
          <div class="detail-photo">
            <CategoryIllustration :category-id="offer.categoryId" />
            <img v-if="offer.image" :src="offer.image" :alt="offer.name" @error="($event.target as HTMLImageElement).hidden = true" />
            <span class="detail-ribbon">今天的好食，不多等</span>
          </div>
          <div class="detail-content">
            <div class="eyebrow"><span class="tiny-dot" /> 今日余量 · {{ offer.storeName }}</div>
            <h2>{{ offer.name }}</h2>
            <p class="detail-description">{{ offer.description }}</p>
            <div class="detail-facts">
              <div><Clock3 :size="17" /><span><b>{{ offer.pickupDate }} · {{ offer.pickupStart }}—{{ offer.pickupEnd }}</b><small>到店取货时段</small></span></div>
              <div><MapPin :size="17" /><span><b>{{ offer.address }}</b><small>{{ offer.distance }} · 具体位置以门店信息为准</small></span></div>
              <div><Check :size="17" /><span><b>{{ offer.unit }}</b><small>每份规格</small></span></div>
            </div>
            <div class="detail-bottom">
              <div class="detail-price"><strong>¥{{ offer.price.toFixed(2) }}</strong><del>¥{{ offer.originalPrice.toFixed(2) }}</del></div>
              <div class="quantity-stepper" aria-label="选择数量">
                <button aria-label="减少一份" :disabled="quantity <= 1" type="button" @click="emit('decrement')"><Minus :size="16" /></button>
                <span>{{ quantity }}</span>
                <button aria-label="增加一份" :disabled="quantity >= offer.stock" type="button" @click="emit('increment')"><Plus :size="16" /></button>
              </div>
            </div>
            <button class="button button-primary detail-add" :disabled="offer.stock <= 0" type="button" @click="emit('add', quantity)">
              <ShoppingBag :size="17" /> 加入好食袋 · ¥{{ (offer.price * quantity).toFixed(2) }}
            </button>
            <p class="detail-note">剩余 {{ offer.stock }} 份 · 到店付款 · 请在取货时段内领取</p>
          </div>
        </section>
      </div>
    </Transition>
  </Teleport>
</template>
