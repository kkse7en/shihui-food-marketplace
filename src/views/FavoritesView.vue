<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import AppIcon from '../icons/AppIcon.vue'
import OfferCard from '../components/OfferCard.vue'
import OfferDetailsDialog from '../components/OfferDetailsDialog.vue'
import LiquidTabs from '../components/LiquidTabs.vue'
import { clearExpiredFavorites, favoriteIds, guestRole, isOfferCurrent, marketplace, toggleFavorite } from '../store/marketplace'
import type { FoodOffer } from '../types'

const tab = ref<'all' | 'available' | 'unavailable'>('all')
const searchText = ref('')
const selectedOffer = ref<FoodOffer | null>(null)
const quantity = ref(1)
const savedOffers = computed(() => marketplace.offers.filter(offer => favoriteIds.value.includes(offer.id)))
const canReserve = (offer: FoodOffer) => offer.status === 'active' && isOfferCurrent(offer) && offer.stock > 0
const availableCount = computed(() => savedOffers.value.filter(canReserve).length)
const unavailableIds = computed(() => favoriteIds.value.filter(id => !savedOffers.value.some(offer => offer.id === id)))
const visibleOffers = computed(() => {
  const query = searchText.value.trim().toLocaleLowerCase()
  return savedOffers.value.filter(offer => {
    if (tab.value === 'available' && !canReserve(offer)) return false
    if (tab.value === 'unavailable' && canReserve(offer)) return false
    return !query || `${offer.name} ${offer.storeName}`.toLocaleLowerCase().includes(query)
  })
})
const archived = computed(() => new Map(marketplace.archivedFavorites.map(item => [item.id, item])))
const expiredCount = computed(() => marketplace.archivedFavorites.filter(item => item.expired).length)
const visibleUnavailableIds = computed(() => {
  if (tab.value === 'available') return []
  const query = searchText.value.trim().toLocaleLowerCase()
  return unavailableIds.value.filter(id => {
    const item = archived.value.get(id)
    return !query || (item && (item.name + ' ' + item.storeName).toLocaleLowerCase().includes(query))
  })
})
function clearExpired() {
  if (window.confirm('确认移除所有已过取货时间的收藏？')) void clearExpiredFavorites()
}
const hasResults = computed(() => visibleOffers.value.length + visibleUnavailableIds.value.length > 0)

watch(() => marketplace.offers, () => {
  if (!selectedOffer.value) return
  const offer = marketplace.offers.find(item => item.id === selectedOffer.value?.id)
  selectedOffer.value = offer ?? null
  quantity.value = Math.max(1, Math.min(quantity.value, offer?.stock ?? 1))
})

const tabOptions = computed(() => [
  { value: 'all', label: '全部', count: favoriteIds.value.length },
  { value: 'available', label: '可预订', count: availableCount.value },
  { value: 'unavailable', label: '暂不可订', count: favoriteIds.value.length - availableCount.value },
])
function setTab(value: string) { tab.value = value as 'all' | 'available' | 'unavailable' }

function showDetails(offer: FoodOffer) { selectedOffer.value = offer; quantity.value = 1 }
</script>

<template>
  <div class="page-shell favorites-page">
    <header class="page-masthead">
      <div><h1><span class="marker-word">我的收藏</span><span class="masthead-count">{{ favoriteIds.length }}</span></h1></div>
      <RouterLink to="/" class="button button-primary">去逛逛 <AppIcon name="arrowRight" :size="16" replay /></RouterLink>
    </header>

    <section v-if="!marketplace.user && !guestRole" class="favorites-empty" aria-label="登录查看收藏">
      <span class="empty-feature-icon"><AppIcon name="heart" :size="34" :stroke="1.4" /></span>
      <h2>登录后查看收藏</h2>
      <button type="button" class="button button-primary" @click="marketplace.authOpen = true">登录 / 注册</button>
    </section>

    <template v-else>
      <div v-if="favoriteIds.length" class="favorites-toolbar">
        <LiquidTabs :model-value="tab" :options="tabOptions" aria-label="筛选收藏" @update:model-value="setTab" />
        <label class="search-box favorites-search"><AppIcon name="search" :size="17" /><input v-model="searchText" type="search" placeholder="搜索收藏" aria-label="搜索收藏" /><button v-if="searchText" class="search-clear" type="button" aria-label="清除收藏搜索" @click="searchText = ''"><AppIcon name="close" :size="16" replay /></button></label>
      </div>
      <button v-if="expiredCount && tab !== 'available' && !searchText" class="text-action" :disabled="marketplace.busy" type="button" @click="clearExpired">清理过期收藏（{{ expiredCount }}）</button>
      <div v-if="hasResults" class="favorites-list">
        <OfferCard v-for="offer in visibleOffers" :key="offer.id" :offer="offer" favorite layout="saved" @favorite="toggleFavorite" @details="showDetails" />
        <article v-for="id in visibleUnavailableIds" :key="id" class="archived-favorite"><span class="archived-favorite-icon"><AppIcon name="heart" :size="24" :stroke="1.4" /></span><div><h3>{{ archived.get(id)?.name || '已结束销售' }}</h3><small v-if="archived.has(id)">{{ archived.get(id)?.storeName }} · {{ archived.get(id)?.expired ? '取货已截止' : '已下架' }}</small></div><button type="button" class="favorite-toggle is-favorite" :aria-label="'取消收藏' + (archived.get(id)?.name || '已结束商品')" :disabled="marketplace.busy" @click="toggleFavorite(id)"><AppIcon name="heartFilled" :size="19" replay /></button></article>
      </div>
      <section v-else class="favorites-empty">
        <span class="empty-feature-icon"><AppIcon name="heart" :size="34" :stroke="1.4" /></span>
        <h2>{{ favoriteIds.length ? '没有找到对应的收藏' : '还没有收藏的好食' }}</h2>
        <button v-if="favoriteIds.length" class="button button-paper" type="button" @click="tab = 'all'; searchText = ''">查看全部收藏</button>
      </section>
    </template>
    <OfferDetailsDialog :offer="selectedOffer" :quantity="quantity" @close="selectedOffer = null" @increment="quantity = Math.min(selectedOffer?.stock ?? 1, quantity + 1)" @decrement="quantity = Math.max(1, quantity - 1)" />
  </div>
</template>
