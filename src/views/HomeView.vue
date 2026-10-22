<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowRight, Check, ChevronDown, Clock3, Search, SlidersHorizontal, Sparkles, X } from 'lucide-vue-next'
import CategoryIllustration from '../components/CategoryIllustration.vue'
import HeroIllustration from '../components/HeroIllustration.vue'
import OfferCard from '../components/OfferCard.vue'
import OfferDetailsDialog from '../components/OfferDetailsDialog.vue'
import { addToCart, availableOffers, marketplace, toggleFavorite, isOfferCurrent } from '../store/marketplace'
import type { CategoryId, FoodOffer } from '../types'

const route = useRoute()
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
const isFavoritePage = computed(() => route.path === '/favorites')
const offers = computed(() => {
  const query = searchText.value.trim().toLocaleLowerCase()
  const result = marketplace.offers.filter((offer) => {
    if (offer.status !== 'active' || !isOfferCurrent(offer)) return false
    if (categoryId.value && offer.categoryId !== categoryId.value) return false
    if (isFavoritePage.value && !marketplace.favorites.includes(offer.id)) return false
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

watch(isFavoritePage, () => {
  categoryId.value = ''
  searchText.value = ''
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
        <div class="handwritten-kicker"><span class="kicker-pin"><Sparkles :size="15" /></span> 今日刚刚好 · {{ isFavoritePage ? '留给你的那一口' : '不让好食错过' }}</div>
        <h1 v-if="!isFavoritePage">把今天的<span class="marker-word">好味道</span><br />带回家吧<span class="hero-period">。</span></h1>
        <h1 v-else>你收藏的<span class="marker-word">好食</span><br />还在等着你<span class="hero-period">。</span></h1>
        <p class="hero-lede">{{ isFavoritePage ? '留住喜欢的小店和喜欢的那一口。' : '附近小店的当日余量，便宜一点，刚好被你遇见。' }}</p>
        <div class="hero-actions">
          <a class="button button-primary" href="#offer-catalog"><span>逛逛今日余量</span><ArrowRight :size="17" /></a>
          <RouterLink class="button button-paper" to="/seller">我是附近的小店 <span aria-hidden="true">↗</span></RouterLink>
        </div>
        <div class="hero-footnote"><span class="hero-check"><Check :size="13" /></span><span>每天新鲜上架</span><i /> <span>到店自提</span><i /><span>少一点浪费</span></div>
      </div>
      <HeroIllustration />
      <div class="hero-side-stamp"><span>GOOD</span><span>FOOD</span><span>DAY!</span></div>
    </section>

    <section class="market-pulse" aria-label="今日上新情况">
      <div class="pulse-label"><span class="pulse-dot" /> 正在上新</div>
      <p>附近 <strong>{{ availableOffers.length }} 款</strong> 今日好食，正等着被带回家。</p>
      <span class="pulse-time"><Clock3 :size="14" /> 新鲜不过夜</span>
    </section>

    <section class="category-section" aria-labelledby="category-heading">
      <div class="section-heading category-heading">
        <div><span class="section-kicker">A LITTLE OF EVERYTHING</span><h2 id="category-heading">今天想吃点什么？<span class="heading-doodle">✳</span></h2></div>
        <button class="text-action" type="button" @click="setCategory('')">看全部 <ArrowRight :size="15" /></button>
      </div>
      <div class="category-row">
        <button v-for="(category, index) in marketplace.categories" :key="category.id" class="category-tile" :class="[`category-${category.id}`, { selected: categoryId === category.id }]" type="button" :aria-pressed="categoryId === category.id" @click="setCategory(category.id)">
          <span class="category-art-wrap"><CategoryIllustration :category-id="category.id" /></span>
          <span class="category-name">{{ category.name }}</span><span class="category-description">{{ category.description }}</span>
          <span class="category-index">0{{ index + 1 }}</span>
        </button>
      </div>
    </section>

    <section class="catalog-section" id="offer-catalog" aria-labelledby="catalog-heading">
      <div class="catalog-intro">
        <div><span class="section-kicker">TODAY'S LITTLE FINDS</span><h2 id="catalog-heading">{{ isFavoritePage ? '留在心里的小店' : categoryId ? marketplace.categories.find((item) => item.id === categoryId)?.name : '今日余量，好好吃饭' }}<span class="catalog-count">{{ offers.length.toString().padStart(2, '0') }}</span></h2><p>认真挑过的好食，今天更值得。</p></div>
        <div class="catalog-search-wrap">
          <label class="search-box"><Search :size="17" /><input v-model="searchText" type="search" placeholder="搜一搜小店、好食" aria-label="搜索小店或商品" /><button v-if="searchText" class="search-clear" type="button" aria-label="清除搜索" @click="searchText = ''"><X :size="15" /></button><kbd>↵</kbd></label>
        </div>
      </div>

      <div class="filter-bar">
        <span class="filter-label"><SlidersHorizontal :size="16" /> 给今天加点筛选</span>
        <div class="price-filter"><label for="min-price">¥</label><input id="min-price" v-model="minPrice" aria-label="最低价格" type="number" min="0" step="1" placeholder="最低" /><span>—</span><input v-model="maxPrice" aria-label="最高价格" type="number" min="0" step="1" placeholder="最高" /><label for="min-price">元</label></div>
        <label class="select-filter"><Clock3 :size="15" /><select v-model="pickupSlot" aria-label="筛选取货时段"><option value="any">任意取货时段</option><option value="before19">19:00 前可开始取货</option><option value="after19">19:00 后仍可取货</option></select><ChevronDown :size="14" /></label>
        <label class="stock-filter"><input v-model="inStockOnly" type="checkbox" /><span class="fake-checkbox"><Check :size="12" /></span><span>只看有货</span></label>
        <label class="sort-filter"><span>排序</span><select v-model="sortOrder" aria-label="商品排序"><option value="recommended">为你挑选</option><option value="ending">即将结束</option><option value="price-asc">价格由低到高</option><option value="price-desc">价格由高到低</option></select><ChevronDown :size="13" /></label>
        <button v-if="activeFilters" class="clear-filter" type="button" @click="resetFilters">清除 <X :size="13" /></button>
        <button class="mobile-filter-trigger" type="button" @click="filtersOpen = !filtersOpen"><SlidersHorizontal :size="16" /> 筛选 <span v-if="activeFilters">{{ activeFilters }}</span></button>
      </div>
      <div v-if="filtersOpen" class="mobile-filter-panel">
        <div class="mobile-price-range"><span>价格区间</span><div class="price-filter"><label for="mobile-min-price">¥</label><input id="mobile-min-price" v-model="minPrice" aria-label="最低价格" type="number" min="0" placeholder="最低" /><span>—</span><input v-model="maxPrice" aria-label="最高价格" type="number" min="0" placeholder="最高" /><label>元</label></div></div>
        <label class="mobile-select"><Clock3 :size="15" /><select v-model="pickupSlot"><option value="any">任意取货时段</option><option value="before19">19:00 前可开始取货</option><option value="after19">19:00 后仍可取货</option></select><ChevronDown :size="14" /></label>
        <label class="stock-filter"><input v-model="inStockOnly" type="checkbox" /><span class="fake-checkbox"><Check :size="12" /></span><span>只看有货</span></label>
        <button class="button button-paper mobile-filter-done" type="button" @click="filtersOpen = false">看 {{ offers.length }} 份好食</button>
      </div>

      <div v-if="offers.length" class="offer-grid">
        <OfferCard v-for="offer in offers" :key="offer.id" :offer="offer" :favorite="marketplace.favorites.includes(offer.id)" @favorite="toggleFavorite" @add="addToCart" @details="showDetails" />
      </div>
      <div v-else class="empty-results">
        <div class="empty-doodle"><CategoryIllustration :category-id="categoryId || 'fruit'" /></div>
        <span class="section-kicker">NOT THIS TIME</span>
        <h3>{{ isFavoritePage ? '你还没有收藏好食' : '这一轮没有刚好遇见' }}</h3>
        <p>{{ isFavoritePage ? '看到喜欢的小店，点一颗小心心留住它。' : '试试放宽价格、换个分类，或者看看别的取货时间。' }}</p>
        <button class="button button-primary" type="button" @click="resetFilters"><span>再找找看</span><ArrowRight :size="16" /></button>
      </div>
    </section>

    <section class="waste-note" aria-label="拾惠小约定">
      <div class="waste-note-art"><svg viewBox="0 0 78 72" fill="none" aria-hidden="true"><path d="M16 22c11-10 39-10 48 0l-3 35H19l-3-35Z" stroke="currentColor" stroke-width="2.4" stroke-linejoin="round"/><path d="M27 22c-1-9 5-15 13-15s14 6 13 15" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"/><path d="M29 39c0-6 7-12 10-15 3 3 10 9 10 15a10 10 0 1 1-20 0Z" fill="#ef9a7e" stroke="currentColor" stroke-width="2"/><path d="M39 27v-5" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg></div>
      <div><span class="section-kicker">A SMALL, GOOD HABIT</span><h2>给好食一个新去处。</h2><p>每一份被认真带走的余量，都是对今天的一点温柔。</p></div>
      <RouterLink to="/seller" class="text-action waste-action">小店加入拾惠 <ArrowRight :size="16" /></RouterLink>
    </section>
    <OfferDetailsDialog :offer="selectedOffer" :quantity="detailQuantity" @close="selectedOffer = null" @increment="detailQuantity = Math.min((selectedOffer?.stock ?? 1), detailQuantity + 1)" @decrement="detailQuantity = Math.max(1, detailQuantity - 1)" @add="addFromDetails" />
  </div>
</template>
