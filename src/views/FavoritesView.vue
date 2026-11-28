<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import AppIcon from '../icons/AppIcon.vue'
import OfferCard from '../components/OfferCard.vue'
import OfferDetailsDialog from '../components/OfferDetailsDialog.vue'
import LiquidTabs from '../components/LiquidTabs.vue'
import { addToCart, isOfferCurrent, marketplace, toggleFavorite } from '../store/marketplace'
import type { FoodOffer } from '../types'

const tab = ref<'all' | 'available' | 'unavailable'>('all')
const searchText = ref('')
const selectedOffer = ref<FoodOffer | null>(null)
const quantity = ref(1)
const savedOffers = computed(() => marketplace.offers.filter(offer => marketplace.favorites.includes(offer.id)))
const canReserve = (offer: FoodOffer) => offer.status === 'active' && isOfferCurrent(offer) && offer.stock > 0
const availableCount = computed(() => savedOffers.value.filter(canReserve).length)
const unavailableIds = computed(() => marketplace.favorites.filter(id => !savedOffers.value.some(offer => offer.id === id)))
const visibleOffers = computed(() => {
  const query = searchText.value.trim().toLocaleLowerCase()
  return savedOffers.value.filter(offer => {
    if (tab.value === 'available' && !canReserve(offer)) return false
    if (tab.value === 'unavailable' && canReserve(offer)) return false
    return !query || `${offer.name} ${offer.storeName}`.toLocaleLowerCase().includes(query)
  })
})
const visibleUnavailableIds = computed(() => tab.value !== 'available' && !searchText.value.trim() ? unavailableIds.value : [])
const hasResults = computed(() => visibleOffers.value.length + visibleUnavailableIds.value.length > 0)

watch(() => marketplace.offers, () => {
  if (!selectedOffer.value) return
  const offer = marketplace.offers.find(item => item.id === selectedOffer.value?.id)
  selectedOffer.value = offer ?? null
  quantity.value = Math.max(1, Math.min(quantity.value, offer?.stock ?? 1))
})

const tabOptions = computed(() => [
  { value: 'all', label: '全部', count: marketplace.favorites.length },
  { value: 'available', label: '可预订', count: availableCount.value },
  { value: 'unavailable', label: '暂不可订', count: marketplace.favorites.length - availableCount.value },
])
function setTab(value: string) { tab.value = value as 'all' | 'available' | 'unavailable' }

function showDetails(offer: FoodOffer) { selectedOffer.value = offer; quantity.value = 1 }
function addFromDetails(value: number) {
  if (selectedOffer.value && addToCart(selectedOffer.value, value)) selectedOffer.value = null
}
</script>

<template>
  <div class="page-shell favorites-page">
    <header class="favorites-masthead">
      <div class="favorites-heading"><span class="favorites-emblem"><AppIcon name="heart" :size="28" :stroke="1.6" /></span><div><h1><span class="marker-word">我的收藏</span><span v-if="marketplace.user" class="favorites-total">{{ marketplace.favorites.length }}</span></h1></div></div>
      <RouterLink to="/" class="button button-paper">去逛逛 <AppIcon name="arrowRight" :size="16" replay /></RouterLink>
    </header>

    <section v-if="!marketplace.user" class="favorites-empty" aria-label="登录查看收藏">
      <span class="favorites-empty-icon"><AppIcon name="heart" :size="34" :stroke="1.4" /></span>
      <h2>登录后查看收藏</h2>
      <button type="button" class="button button-primary" @click="marketplace.authOpen = true">登录 / 注册</button>
    </section>

    <template v-else>
      <div v-if="marketplace.favorites.length" class="favorites-toolbar">
        <LiquidTabs :model-value="tab" :options="tabOptions" aria-label="筛选收藏" @update:model-value="setTab" />
        <label class="search-box favorites-search"><AppIcon name="search" :size="17" /><input v-model="searchText" type="search" placeholder="搜索收藏" aria-label="搜索收藏" /><button v-if="searchText" class="search-clear" type="button" aria-label="清除收藏搜索" @click="searchText = ''"><AppIcon name="close" :size="16" replay /></button></label>
      </div>
      <div v-if="hasResults" class="favorites-list">
        <OfferCard v-for="offer in visibleOffers" :key="offer.id" :offer="offer" favorite layout="saved" @favorite="toggleFavorite" @details="showDetails" @add="addToCart" />
        <article v-for="id in visibleUnavailableIds" :key="id" class="archived-favorite"><span class="archived-favorite-icon"><AppIcon name="heart" :size="24" :stroke="1.4" /></span><div><h3>已结束销售</h3></div><button type="button" class="favorite-toggle is-favorite" aria-label="取消已结束商品的收藏" :disabled="marketplace.busy" @click="toggleFavorite(id)"><AppIcon name="heartFilled" :size="19" replay /></button></article>
      </div>
      <section v-else class="favorites-empty">
        <span class="favorites-empty-icon"><AppIcon name="heart" :size="34" :stroke="1.4" /></span>
        <h2>{{ marketplace.favorites.length ? '没有找到对应的收藏' : '还没有收藏的好食' }}</h2>
        <button v-if="marketplace.favorites.length" class="button button-paper" type="button" @click="tab = 'all'; searchText = ''">查看全部收藏</button>
        <RouterLink v-else to="/" class="button button-primary">去逛今日好食 <AppIcon name="arrowRight" :size="16" replay /></RouterLink>
      </section>
    </template>
    <OfferDetailsDialog :offer="selectedOffer" :quantity="quantity" @close="selectedOffer = null" @increment="quantity = Math.min(selectedOffer?.stock ?? 1, quantity + 1)" @decrement="quantity = Math.max(1, quantity - 1)" @add="addFromDetails" />
  </div>
</template>
