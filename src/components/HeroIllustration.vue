<script setup lang="ts">
import CategoryIllustration from './CategoryIllustration.vue'
</script>

<template>
  <div class="hero-illustration" aria-hidden="true">
    <svg class="market-sketch" viewBox="0 0 520 360" fill="none">
      <g class="hero-plate" stroke="#193500" stroke-linejoin="round">
        <path d="M76 265c0 27 83 49 184 49s184-22 184-49v9c0 27-83 49-184 49S76 301 76 274Z" fill="#f5e9d0" stroke-width="2.5" />
        <ellipse class="hero-plate-surface" cx="260" cy="265" rx="184" ry="49" fill="#fffef9" stroke-width="2.5" />
        <ellipse cx="260" cy="265" rx="162" ry="34" stroke-width="1.7" />
      </g>
      <g fill="#e9dfc4">
        <ellipse cx="190" cy="277" rx="65" ry="7" />
        <ellipse cx="311" cy="283" rx="44" ry="6" />
      </g>
      <g class="hero-food-carrot" transform="translate(252 106) rotate(18 93.6 78) scale(1.95)">
        <CategoryIllustration class="hero-food-art" width="96" height="80" category-id="vegetable" />
      </g>
      <g class="hero-food-bread" transform="translate(77 122) rotate(-10 112.8 103.4) scale(2.35)">
        <CategoryIllustration class="hero-food-art" width="96" height="80" category-id="bakery" />
      </g>
      <g class="hero-food-apple" transform="translate(219 172) scale(1.65)">
        <CategoryIllustration class="hero-food-art" width="96" height="80" category-id="fruit" />
      </g>
      <g stroke="#193500" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round">
        <path d="m111 94 3-10 3 10 10 3-10 3-3 10-3-10-10-3Z" fill="#ffe443" />
        <path d="m438 202 3-8 3 8 8 3-8 3-3 8-3-8-8-3Z" fill="#ff9a70" />
      </g>
    </svg>
  </div>
</template>

<style scoped>
.market-sketch :deep(.hero-food-art) {
  width: 96px;
  height: 80px;
  max-width: none;
}
</style>
