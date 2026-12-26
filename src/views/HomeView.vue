<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import AppIcon from '../icons/AppIcon.vue'
import CategoryIllustration from '../components/CategoryIllustration.vue'
import HeroIllustration from '../components/HeroIllustration.vue'
import OfferCard from '../components/OfferCard.vue'
import OfferDetailsDialog from '../components/OfferDetailsDialog.vue'
import LiquidTabs from '../components/LiquidTabs.vue'
import { matchesPickup } from '../utils/checkout'
import { currentTime, favoriteIds, marketplace, toggleFavorite, isOfferCurrent } from '../store/marketplace'
import type { CategoryId, FoodOffer } from '../types'

const categoryId = ref<CategoryId | ''>('')
const searchText = ref('')
const minPrice = ref<number | ''>('')
const maxPrice = ref<number | ''>('')
const pickupSlot = ref('any')
const sortOrder = ref('recommended')
const inStockOnly = ref(true)
const filtersOpen = ref(false)
const selectedOffer = ref<FoodOffer | null>(null)
const detailQuantity = ref(1)

const priceError = computed(() => {
  const min = minPrice.value, max = maxPrice.value
  if ((min !== '' && min < 0) || (max !== '' && max < 0)) return '价格不能低于零'
  if (min !== '' && max !== '' && min > max) return '最低价格不能高于最高价格'
  return ''
})

const offers = computed(() => {
  if (priceError.value) return []
  const query = searchText.value.trim().toLocaleLowerCase()
  const result = marketplace.offers.filter((offer) => {
    if (offer.status !== 'active' || !isOfferCurrent(offer)) return false
    if (categoryId.value && offer.categoryId !== categoryId.value) return false
    if (inStockOnly.value && offer.stock < 1) return false
    if (minPrice.value !== '' && offer.price < minPrice.value) return false
    if (maxPrice.value !== '' && offer.price > maxPrice.value) return false
    if (query && !`${offer.name} ${offer.storeName} ${offer.description}`.toLocaleLowerCase().includes(query)) return false
    return matchesPickup(offer, pickupSlot.value, currentTime.value)
  })
  if (sortOrder.value === 'price-asc') return [...result].sort((a, b) => a.price - b.price)
  if (sortOrder.value === 'price-desc') return [...result].sort((a, b) => b.price - a.price)
  if (sortOrder.value === 'ending') return [...result].sort((a, b) => `${a.pickupDate}T${a.pickupEnd}`.localeCompare(`${b.pickupDate}T${b.pickupEnd}`))
  return [...result].sort((a, b) => a.pickupDate.localeCompare(b.pickupDate) || Number(!!b.featured) - Number(!!a.featured) || a.price - b.price)
})
const readyCount = computed(() => marketplace.offers.filter(offer =>
  offer.status === 'active' && offer.stock > 0 && matchesPickup(offer, 'now', currentTime.value)).length)
const catalogTitle = computed(() => {
  if (categoryId.value) return marketplace.categories.find(item => item.id === categoryId.value)?.name
  switch (pickupSlot.value) {
    case 'now': return '现在可取'
    case 'tomorrow': return '明日好食'
    case 'today': return '今日好食'
    default: return '好食集市'
  }
})
const activeFilters = computed(() => [
  categoryId.value, searchText.value.trim(), minPrice.value !== '', maxPrice.value !== '',
  pickupSlot.value !== 'any', !inStockOnly.value,
].filter(Boolean).length)

watch(() => marketplace.categories, categories => {
  if (!categories.some(category => category.id === categoryId.value)) categoryId.value = ''
})

const chipItems = computed(() => [{ value: '', label: '全部' }, ...marketplace.categories.map(category => ({ value: category.id, label: category.name }))])

watch(() => marketplace.offers, () => {
  if (!selectedOffer.value) return
  const current = marketplace.offers.find(offer => offer.id === selectedOffer.value?.id)
  selectedOffer.value = current?.status === 'active' && isOfferCurrent(current) ? current : null
  detailQuantity.value = Math.max(1, Math.min(detailQuantity.value, current?.stock ?? 1))
})

function showDetails(offer: FoodOffer) {
  selectedOffer.value = offer
  detailQuantity.value = 1
}

function finishSearch(event: KeyboardEvent) {
  if (!event.isComposing && event.currentTarget instanceof HTMLInputElement) event.currentTarget.blur()
}

function showReady() {
  resetFilters()
  if (!readyCount.value) return
  pickupSlot.value = 'now'
  sortOrder.value = 'ending'
}

function resetFilters() {
  categoryId.value = ''
  searchText.value = ''
  minPrice.value = ''
  maxPrice.value = ''
  pickupSlot.value = 'any'
  sortOrder.value = 'recommended'
  inStockOnly.value = true
}
</script>

<template>
  <div class="home-page">
    <section class="hero-section">
      <div class="hero-copy">
        <h1>把今天的<span class="marker-word marker-leaf">好味道</span><br />带回家<span class="hero-period">。</span></h1>
        <div class="hero-actions">
          <a class="button button-primary" href="#offer-catalog" @click="showReady"><span>{{ readyCount ? '现在可取 · ' + readyCount : '查看全部好食' }}</span><AppIcon name="arrowRight" :size="17" replay /></a>
          <RouterLink class="button button-paper" to="/orders">我的预订 <AppIcon name="arrowUpRight" :size="15" replay /></RouterLink>
        </div>
      </div>
      <HeroIllustration />
    </section>

    <section class="catalog-section" id="offer-catalog" aria-labelledby="catalog-heading">
      <div class="catalog-intro">
        <h2 id="catalog-heading">{{ catalogTitle }}<span class="catalog-count">{{ offers.length }}</span></h2>
        <div class="catalog-search-wrap">
          <label class="search-box"><AppIcon name="search" :size="17" /><input v-model="searchText" type="search" enterkeyhint="search" placeholder="搜一搜小店、好食" aria-label="搜索小店或商品" @keydown.enter="finishSearch" /><button v-if="searchText" class="search-clear" type="button" aria-label="清除搜索" @click="searchText = ''"><AppIcon name="close" :size="15" replay /></button></label>
        </div>
      </div>

      <div class="catalog-controls">
        <LiquidTabs class="category-tabs" v-model="categoryId" :options="chipItems" aria-label="按品类筛选" scrollable />

        <div class="catalog-tools">
          <label class="sort-filter"><select v-model="sortOrder" aria-label="商品排序"><option value="recommended">为你挑选</option><option value="ending">即将结束</option><option value="price-asc">价格由低到高</option><option value="price-desc">价格由高到低</option></select><AppIcon name="chevronDown" :size="13" /></label>
          <button class="filter-trigger" :class="{ 'is-on': filtersOpen || activeFilters }" type="button" :aria-expanded="filtersOpen" @click="filtersOpen = !filtersOpen">
            <AppIcon name="sliders" :size="16" /><span>筛选</span><i v-if="activeFilters">{{ activeFilters }}</i>
          </button>
        </div>
      </div>

      <Transition name="filter">
        <div v-if="filtersOpen" class="filter-panel">
          <div class="price-filter"><label for="min-price">¥</label><input id="min-price" v-model="minPrice" aria-label="最低价格" type="number" min="0" step="0.01" inputmode="decimal" placeholder="最低" /><span>—</span><input id="max-price" v-model="maxPrice" aria-label="最高价格" type="number" min="0" step="0.01" inputmode="decimal" placeholder="最高" /><label for="max-price">元</label></div>
          <label class="select-filter"><AppIcon name="clock" :size="15" /><select v-model="pickupSlot" aria-label="筛选取货时段"><option value="any">任意取货时段</option><option value="now">现在可取</option><option value="today">今天取货</option><option value="tomorrow">明天取货</option><option value="before19">19 点前可取</option><option value="after19">19 点后可取</option><option value="after21">21 点后可取</option></select><AppIcon name="chevronDown" :size="14" /></label>
          <label class="stock-filter"><input v-model="inStockOnly" type="checkbox" /><span class="fake-checkbox"><AppIcon name="confirm" :size="12" /></span><span>只看有货</span></label>
          <button v-if="activeFilters" class="clear-filter" type="button" @click="resetFilters">清除 <AppIcon name="close" :size="13" replay /></button>
        </div>
      </Transition>

      <button v-if="pickupSlot === 'now'" type="button" class="text-action show-entire-catalog" @click="resetFilters">清除筛选，查看全部好食 <AppIcon name="refresh" :size="14" /></button>
      <div v-if="offers.length" class="offer-grid">
        <OfferCard v-for="offer in offers" :key="offer.id" :offer="offer" :favorite="favoriteIds.includes(offer.id)" @favorite="toggleFavorite" @details="showDetails" />
      </div>
      <div v-else class="empty-results">
        <div class="empty-doodle"><CategoryIllustration :category-id="categoryId || 'fruit'" /></div>
        <h3 role="status">{{ priceError || '暂时没有合适的好食' }}</h3>
        <button class="button button-primary" type="button" @click="resetFilters"><span>再找找看</span><AppIcon name="arrowRight" :size="16" replay /></button>
      </div>
    </section>

    <OfferDetailsDialog :offer="selectedOffer" :quantity="detailQuantity" @close="selectedOffer = null" @increment="detailQuantity = Math.min((selectedOffer?.stock ?? 1), detailQuantity + 1)" @decrement="detailQuantity = Math.max(1, detailQuantity - 1)" />
  </div>
</template>
