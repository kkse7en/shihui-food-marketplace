<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { ArrowRight, Check, ChevronDown, Clock3, Search, SlidersHorizontal, X } from 'lucide-vue-next'
import CategoryIllustration from '../components/CategoryIllustration.vue'
import HeroIllustration from '../components/HeroIllustration.vue'
import OfferCard from '../components/OfferCard.vue'
import OfferDetailsDialog from '../components/OfferDetailsDialog.vue'
import { addToCart, marketplace, toggleFavorite, isOfferCurrent } from '../store/marketplace'
import type { CategoryId, FoodOffer } from '../types'

const categoryId = ref<CategoryId | ''>('')
const searchText = ref('')
const minPrice = ref('')
const maxPrice = ref('')
const pickupSlot = ref('any')
const sortOrder = ref('recommended')
const inStockOnly = ref(true)
const filtersOpen = ref(false)
const selectedOffer = ref<FoodOffer | null>(null)
const detailQuantity = ref(1)
const offers = computed(() => {
  const query = searchText.value.trim().toLocaleLowerCase()
  const result = marketplace.offers.filter((offer) => {
    if (offer.status !== 'active' || !isOfferCurrent(offer)) return false
    if (categoryId.value && offer.categoryId !== categoryId.value) return false
    if (inStockOnly.value && offer.stock < 1) return false
    if (minPrice.value && offer.price < Number(minPrice.value)) return false
    if (maxPrice.value && offer.price > Number(maxPrice.value)) return false
    if (query && !`${offer.name} ${offer.storeName} ${offer.description}`.toLocaleLowerCase().includes(query)) return false
    if (pickupSlot.value === 'before19' && offer.pickupStart >= '19:00') return false
    if (pickupSlot.value === 'after19' && offer.pickupEnd <= '19:00') return false
    return true
  })
  if (sortOrder.value === 'price-asc') return [...result].sort((a, b) => a.price - b.price)
  if (sortOrder.value === 'price-desc') return [...result].sort((a, b) => b.price - a.price)
  if (sortOrder.value === 'ending') return [...result].sort((a, b) => `${a.pickupDate}T${a.pickupEnd}`.localeCompare(`${b.pickupDate}T${b.pickupEnd}`))
  return [...result].sort((a, b) => Number(!!b.featured) - Number(!!a.featured) || a.price - b.price)
})
const activeFilters = computed(() => Number(!!categoryId.value) + Number(!!searchText.value) + Number(!!minPrice.value) + Number(!!maxPrice.value) + Number(pickupSlot.value !== 'any'))

watch(() => marketplace.offers, () => {
  if (!selectedOffer.value) return
  const current = marketplace.offers.find(offer => offer.id === selectedOffer.value?.id)
  selectedOffer.value = current?.status === 'active' && isOfferCurrent(current) ? current : null
  detailQuantity.value = Math.max(1, Math.min(detailQuantity.value, current?.stock ?? 1))
})

function setCategory(id: CategoryId | '') {
  categoryId.value = categoryId.value === id ? '' : id
  nextTick(() => document.querySelector('#offer-catalog')?.scrollIntoView({ behavior: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth', block: 'start' }))
}

function showDetails(offer: FoodOffer) {
  selectedOffer.value = offer
  detailQuantity.value = 1
}

function addFromDetails(quantity: number) {
  if (!selectedOffer.value) return
  if (addToCart(selectedOffer.value, quantity)) selectedOffer.value = null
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
        <h1>把今天的<span class="marker-word">好味道</span><br />带回家吧<span class="hero-period">。</span></h1>
        <p class="hero-lede">附近小店，当日余量。喜欢就预订，到店带回家。</p>
        <div class="hero-actions">
          <a class="button button-primary" href="#offer-catalog"><span>逛今日好食</span><ArrowRight :size="17" /></a>
          <RouterLink class="button button-paper" to="/orders">我的预订 <span aria-hidden="true">↗</span></RouterLink>
        </div>
      </div>
      <HeroIllustration />
    </section>

    <section class="category-section" aria-labelledby="category-heading">
      <div class="section-heading category-heading">
        <h2 id="category-heading">今天想吃什么？</h2>
        <button class="text-action" type="button" @click="setCategory('')">看全部 <ArrowRight :size="15" /></button>
      </div>
      <div class="category-row">
        <button v-for="category in marketplace.categories" :key="category.id" class="category-tile" :class="[`category-${category.id}`, { selected: categoryId === category.id }]" type="button" :aria-pressed="categoryId === category.id" @click="setCategory(category.id)">
          <span class="category-art-wrap"><CategoryIllustration :category-id="category.id" /></span>
          <span class="category-name">{{ category.name }}</span>
        </button>
      </div>
    </section>

    <section class="catalog-section" id="offer-catalog" aria-labelledby="catalog-heading">
      <div class="catalog-intro">
        <h2 id="catalog-heading">{{ categoryId ? marketplace.categories.find(item => item.id === categoryId)?.name : '今日好食' }}<span class="catalog-count">{{ offers.length }}</span></h2>
        <div class="catalog-search-wrap">
          <label class="search-box"><Search :size="17" /><input v-model="searchText" type="search" placeholder="搜一搜小店、好食" aria-label="搜索小店或商品" /><button v-if="searchText" class="search-clear" type="button" aria-label="清除搜索" @click="searchText = ''"><X :size="15" /></button></label>
        </div>
      </div>

      <div class="filter-bar">
        <span class="filter-label"><SlidersHorizontal :size="16" /> 筛选</span>
        <div class="price-filter"><label for="min-price">¥</label><input id="min-price" v-model="minPrice" aria-label="最低价格" type="number" min="0" step="1" placeholder="最低" /><span>—</span><input v-model="maxPrice" aria-label="最高价格" type="number" min="0" step="1" placeholder="最高" /><label for="min-price">元</label></div>
        <label class="select-filter"><Clock3 :size="15" /><select v-model="pickupSlot" aria-label="筛选取货时段"><option value="any">任意取货时段</option><option value="before19">19 点前可取</option><option value="after19">19 点后可取</option></select><ChevronDown :size="14" /></label>
        <label class="stock-filter"><input v-model="inStockOnly" type="checkbox" /><span class="fake-checkbox"><Check :size="12" /></span><span>只看有货</span></label>
        <label class="sort-filter"><span>排序</span><select v-model="sortOrder" aria-label="商品排序"><option value="recommended">为你挑选</option><option value="ending">即将结束</option><option value="price-asc">价格由低到高</option><option value="price-desc">价格由高到低</option></select><ChevronDown :size="13" /></label>
        <button v-if="activeFilters" class="clear-filter" type="button" @click="resetFilters">清除 <X :size="13" /></button>
        <button class="mobile-filter-trigger" type="button" @click="filtersOpen = !filtersOpen"><SlidersHorizontal :size="16" /> 筛选 <span v-if="activeFilters">{{ activeFilters }}</span></button>
      </div>
      <div v-if="filtersOpen" class="mobile-filter-panel">
        <div class="mobile-price-range"><span>价格区间</span><div class="price-filter"><label for="mobile-min-price">¥</label><input id="mobile-min-price" v-model="minPrice" aria-label="最低价格" type="number" min="0" placeholder="最低" /><span>—</span><input v-model="maxPrice" aria-label="最高价格" type="number" min="0" placeholder="最高" /><label>元</label></div></div>
        <label class="mobile-select"><Clock3 :size="15" /><select v-model="pickupSlot" aria-label="筛选取货时段"><option value="any">任意取货时段</option><option value="before19">19 点前可取</option><option value="after19">19 点后可取</option></select><ChevronDown :size="14" /></label>
        <label class="stock-filter"><input v-model="inStockOnly" type="checkbox" /><span class="fake-checkbox"><Check :size="12" /></span><span>只看有货</span></label>
        <button class="button button-paper mobile-filter-done" type="button" @click="filtersOpen = false">看 {{ offers.length }} 份好食</button>
      </div>

      <div v-if="offers.length" class="offer-grid">
        <OfferCard v-for="offer in offers" :key="offer.id" :offer="offer" :favorite="marketplace.favorites.includes(offer.id)" @favorite="toggleFavorite" @add="addToCart" @details="showDetails" />
      </div>
      <div v-else class="empty-results">
        <div class="empty-doodle"><CategoryIllustration :category-id="categoryId || 'fruit'" /></div>
        <h3>暂时没有合适的好食</h3>
        <p>换个分类或筛选条件试试。</p>
        <button class="button button-primary" type="button" @click="resetFilters"><span>再找找看</span><ArrowRight :size="16" /></button>
      </div>
    </section>

    <OfferDetailsDialog :offer="selectedOffer" :quantity="detailQuantity" @close="selectedOffer = null" @increment="detailQuantity = Math.min((selectedOffer?.stock ?? 1), detailQuantity + 1)" @decrement="detailQuantity = Math.max(1, detailQuantity - 1)" @add="addFromDetails" />
  </div>
</template>
