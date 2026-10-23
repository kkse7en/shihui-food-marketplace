<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { ArrowRight, Heart, Search, X } from 'lucide-vue-next'
import OfferCard from '../components/OfferCard.vue'
import OfferDetailsDialog from '../components/OfferDetailsDialog.vue'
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

function showDetails(offer: FoodOffer) { selectedOffer.value = offer; quantity.value = 1 }
function addFromDetails(value: number) {
  if (selectedOffer.value && addToCart(selectedOffer.value, value)) selectedOffer.value = null
}
</script>

<template>
  <div class="page-shell favorites-page">
    <header class="favorites-masthead">
      <div class="favorites-heading"><span class="favorites-emblem"><Heart :size="28" :stroke-width="1.6" /></span><div><h1><span class="marker-word marker-blush">我的收藏</span><span v-if="marketplace.user" class="favorites-total">{{ marketplace.favorites.length }}</span></h1><p>喜欢的好食，下次不必再找。</p></div></div>
      <RouterLink to="/" class="button button-paper">去逛逛 <ArrowRight :size="16" /></RouterLink>
    </header>

    <section v-if="!marketplace.user" class="favorites-empty" aria-label="登录查看收藏">
      <span class="favorites-empty-icon"><Heart :size="34" :stroke-width="1.4" /></span>
      <h2>登录后查看收藏</h2><p>把喜欢的好食，留在自己的清单里。</p>
      <button type="button" class="button button-primary" @click="marketplace.authOpen = true">登录 / 注册</button>
    </section>

    <template v-else>
      <div v-if="marketplace.favorites.length" class="favorites-toolbar">
        <div class="favorites-tabs" role="group" aria-label="筛选收藏">
          <button type="button" :class="{ active: tab === 'all' }" :aria-pressed="tab === 'all'" @click="tab = 'all'">全部 <span>{{ marketplace.favorites.length }}</span></button>
          <button type="button" :class="{ active: tab === 'available' }" :aria-pressed="tab === 'available'" @click="tab = 'available'">可预订 <span>{{ availableCount }}</span></button>
          <button type="button" :class="{ active: tab === 'unavailable' }" :aria-pressed="tab === 'unavailable'" @click="tab = 'unavailable'">暂不可订 <span>{{ marketplace.favorites.length - availableCount }}</span></button>
        </div>
        <label class="search-box favorites-search"><Search :size="17" /><input v-model="searchText" type="search" placeholder="搜索收藏" aria-label="搜索收藏" /><button v-if="searchText" class="search-clear" type="button" aria-label="清除收藏搜索" @click="searchText = ''"><X :size="16" /></button></label>
      </div>
      <div v-if="hasResults" class="favorites-list">
        <OfferCard v-for="offer in visibleOffers" :key="offer.id" :offer="offer" favorite layout="saved" @favorite="toggleFavorite" @details="showDetails" @add="addToCart" />
        <article v-for="id in visibleUnavailableIds" :key="id" class="archived-favorite"><span class="archived-favorite-icon"><Heart :size="24" :stroke-width="1.4" /></span><div><h3>这份好食已结束销售</h3><p>期待小店的下一次上新。</p></div><button type="button" class="favorite-toggle is-favorite" aria-label="取消已结束商品的收藏" :disabled="marketplace.busy" @click="toggleFavorite(id)"><Heart :size="19" fill="currentColor" /></button></article>
      </div>
      <section v-else class="favorites-empty">
        <span class="favorites-empty-icon"><Heart :size="34" :stroke-width="1.4" /></span>
        <h2>{{ marketplace.favorites.length ? '没有找到对应的收藏' : '还没有收藏的好食' }}</h2>
        <p>{{ marketplace.favorites.length ? '换个关键词，或查看全部收藏。' : '逛到喜欢的，点一下爱心。' }}</p>
        <button v-if="marketplace.favorites.length" class="button button-paper" type="button" @click="tab = 'all'; searchText = ''">查看全部收藏</button>
        <RouterLink v-else to="/" class="button button-primary">去逛今日好食 <ArrowRight :size="16" /></RouterLink>
      </section>
    </template>
    <OfferDetailsDialog :offer="selectedOffer" :quantity="quantity" @close="selectedOffer = null" @increment="quantity = Math.min(selectedOffer?.stock ?? 1, quantity + 1)" @decrement="quantity = Math.max(1, quantity - 1)" @add="addFromDetails" />
  </div>
</template>
