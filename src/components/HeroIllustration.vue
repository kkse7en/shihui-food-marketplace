<script setup lang="ts">
import CategoryIllustration from './CategoryIllustration.vue'
</script>

<template>
  <div class="hero-illustration" aria-hidden="true">
    <svg class="market-sketch" viewBox="0 0 520 360" fill="none">
      <ellipse cx="269" cy="281" rx="179" ry="29" fill="#fffef9" stroke="#193500" stroke-width="2.5" />
      <path d="M112 282c40 20 224 26 313-2" stroke="#193500" stroke-width="2" stroke-linecap="round" />
      <g transform="translate(58 111) rotate(-13 105 85) scale(2.25)">
        <CategoryIllustration class="hero-food-art" width="96" height="80" category-id="bakery" />
      </g>
      <g transform="translate(266 77) rotate(13 100 95) scale(2.2)">
        <CategoryIllustration class="hero-food-art" width="96" height="80" category-id="vegetable" />
      </g>
      <g transform="translate(205 143) scale(2.05)">
        <CategoryIllustration class="hero-food-art" width="96" height="80" category-id="fruit" />
      </g>
      <g stroke="#193500" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round">
        <path d="m124 83 3-10 3 10 10 3-10 3-3 10-3-10-10-3Z" fill="#ffe443" />
        <path d="m430 220 3-9 3 9 9 3-9 3-3 9-3-9-9-3Z" fill="#ff9a70" />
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
