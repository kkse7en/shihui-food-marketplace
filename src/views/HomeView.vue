<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import AppIcon from '../icons/AppIcon.vue'
import CategoryIllustration from '../components/CategoryIllustration.vue'
import HeroIllustration from '../components/HeroIllustration.vue'
import OfferCard from '../components/OfferCard.vue'
import OfferDetailsDialog from '../components/OfferDetailsDialog.vue'
import { useDragSwitch } from '../composables/useDragSwitch'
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

/* 品类是连排标签：按住横向滑动即可切换，拖拽期间不预高亮，只有松手才选中。 */
const chipsEl = ref<HTMLElement | null>(null)
const chipItems = computed(() => [{ id: '' as CategoryId | '', name: '全部' }, ...marketplace.categories])
const chipDrag = useDragSwitch({
  items: () => [...(chipsEl.value?.querySelectorAll<HTMLElement>('.category-chip') ?? [])],
  onSelect: (i) => { const target = chipItems.value[i]; if (target) setCategory(target.id === categoryId.value ? '' : target.id, false) },
})

watch(() => marketplace.offers, () => {
  if (!selectedOffer.value) return
  const current = marketplace.offers.find(offer => offer.id === selectedOffer.value?.id)
  selectedOffer.value = current?.status === 'active' && isOfferCurrent(current) ? current : null
  detailQuantity.value = Math.max(1, Math.min(detailQuantity.value, current?.stock ?? 1))
})

function setCategory(id: CategoryId | '', scroll = true) {
  categoryId.value = categoryId.value === id ? '' : id
  if (!scroll) return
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
      <div class="hero-copy" data-reveal>
        <h1>把今天的<span class="marker-word marker-leaf">好味道</span><br />带回家<span class="hero-period">。</span></h1>
        <div class="hero-actions">
          <a class="button button-primary" href="#offer-catalog"><span>逛今日好食</span><AppIcon name="arrowRight" :size="17" replay /></a>
          <RouterLink class="button button-paper" to="/orders">我的预订 <AppIcon name="arrowUpRight" :size="15" replay /></RouterLink>
        </div>
      </div>
      <HeroIllustration data-reveal style="--reveal-delay: 1" />
    </section>

    <section class="catalog-section" id="offer-catalog" aria-labelledby="catalog-heading">
      <div class="catalog-intro" data-reveal>
        <h2 id="catalog-heading">{{ categoryId ? marketplace.categories.find(item => item.id === categoryId)?.name : '今日好食' }}<span class="catalog-count">{{ offers.length }}</span></h2>
        <div class="catalog-search-wrap">
          <label class="search-box"><AppIcon name="search" :size="17" /><input v-model="searchText" type="search" placeholder="搜一搜小店、好食" aria-label="搜索小店或商品" /><button v-if="searchText" class="search-clear" type="button" aria-label="清除搜索" @click="searchText = ''"><AppIcon name="close" :size="15" replay /></button></label>
        </div>
      </div>

      <div class="catalog-controls" data-reveal style="--reveal-delay: 1">
        <div
          ref="chipsEl"
          class="category-chips"
          :class="{ 'is-dragging': chipDrag.dragging.value }"
          role="group"
          aria-label="按品类筛选，可左右滑动切换"
          @pointerdown="chipDrag.onPointerDown"
          @pointermove="chipDrag.onPointerMove"
          @pointerup="chipDrag.finish"
          @pointercancel="chipDrag.finish"
          @click.capture="chipDrag.onClickCapture"
        >
          <button
            v-for="item in chipItems"
            :key="item.id || 'all'"
            class="category-chip"
            :class="{ active: categoryId === item.id }"
            type="button"
            :aria-pressed="categoryId === item.id"
            @click="setCategory(item.id, false)"
          >{{ item.name }}</button>
        </div>

        <div class="catalog-tools">
          <label class="sort-filter"><select v-model="sortOrder" aria-label="商品排序"><option value="recommended">为你挑选</option><option value="ending">即将结束</option><option value="price-asc">价格由低到高</option><option value="price-desc">价格由高到低</option></select><AppIcon name="chevronDown" :size="13" /></label>
          <button class="filter-trigger" :class="{ 'is-on': filtersOpen || activeFilters }" type="button" :aria-expanded="filtersOpen" @click="filtersOpen = !filtersOpen">
            <AppIcon name="sliders" :size="16" /><span>筛选</span><i v-if="activeFilters">{{ activeFilters }}</i>
          </button>
        </div>
      </div>

      <Transition name="filter">
        <div v-if="filtersOpen" class="filter-panel">
          <div class="price-filter"><label for="min-price">¥</label><input id="min-price" v-model="minPrice" aria-label="最低价格" type="number" min="0" step="1" placeholder="最低" /><span>—</span><input v-model="maxPrice" aria-label="最高价格" type="number" min="0" step="1" placeholder="最高" /><label for="min-price">元</label></div>
          <label class="select-filter"><AppIcon name="clock" :size="15" /><select v-model="pickupSlot" aria-label="筛选取货时段"><option value="any">任意取货时段</option><option value="before19">19 点前可取</option><option value="after19">19 点后可取</option></select><AppIcon name="chevronDown" :size="14" /></label>
          <label class="stock-filter"><input v-model="inStockOnly" type="checkbox" /><span class="fake-checkbox"><AppIcon name="confirm" :size="12" /></span><span>只看有货</span></label>
          <button v-if="activeFilters" class="clear-filter" type="button" @click="resetFilters">清除 <AppIcon name="close" :size="13" replay /></button>
        </div>
      </Transition>

      <div v-if="offers.length" class="offer-grid">
        <OfferCard v-for="offer in offers" :key="offer.id" :offer="offer" :favorite="marketplace.favorites.includes(offer.id)" @favorite="toggleFavorite" @add="addToCart" @details="showDetails" />
      </div>
      <div v-else class="empty-results">
        <div class="empty-doodle"><CategoryIllustration :category-id="categoryId || 'fruit'" /></div>
        <h3>暂时没有合适的好食</h3>
        <button class="button button-primary" type="button" @click="resetFilters"><span>再找找看</span><AppIcon name="arrowRight" :size="16" replay /></button>
      </div>
    </section>

    <OfferDetailsDialog :offer="selectedOffer" :quantity="detailQuantity" @close="selectedOffer = null" @increment="detailQuantity = Math.min((selectedOffer?.stock ?? 1), detailQuantity + 1)" @decrement="detailQuantity = Math.max(1, detailQuantity - 1)" @add="addFromDetails" />
  </div>
</template>
