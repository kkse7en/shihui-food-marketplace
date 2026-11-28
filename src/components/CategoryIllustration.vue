<script setup lang="ts">
import type { CategoryId } from '../types'

defineProps<{ categoryId: CategoryId }>()
</script>

<template>
  <svg class="category-art" viewBox="0 0 96 80" fill="none" aria-hidden="true">
    <g v-if="categoryId === 'fruit'" stroke="var(--art-line)" stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5">
      <path d="M47 22c-1-7 2-12 8-14" />
      <path d="M48 28c-7-8-21-4-23 7-4 18 7 34 22 34 5 0 7-3 10-3s5 3 10 3c13 0 23-14 21-29-2-14-16-19-26-12-4 3-9 3-14 0Z" fill="var(--art-leaf-2)" />
      <path d="M48 29c1 3 3 6 6 8" /><path d="M39 43c-3 5-3 10-1 14" stroke="var(--art-line-soft)" />
      <path d="M68 33c-4 2-6 6-6 10" stroke="var(--art-line-soft)" />
    </g>
    <g v-else-if="categoryId === 'vegetable'" stroke="var(--art-line)" stroke-linecap="round" stroke-linejoin="round" stroke-width="2.4">
      <path class="food-leaf" d="M50 39c-2-15 8-26 24-25-2 12-8 22-24 25Z" fill="var(--art-leaf-2)" />
      <path d="M48 39c-8-13-4-24 5-30 8 9 9 20-5 30Z" fill="var(--art-leaf-2)" />
      <path d="M46 38c-15-8-26-1-28 10 10 6 20 4 28-10Z" fill="var(--art-leaf-3)" />
      <path d="m37 35 17 32c1 2 4 2 5 0l12-29c1-2-1-4-3-4L40 31c-3 0-4 2-3 4Z" fill="var(--art-clay-3)" />
      <path d="m49 46 9-2m-5 12 7-2" /><path d="m68 39 9-7" />
    </g>
    <g v-else-if="categoryId === 'bakery'" stroke="var(--art-line)" stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5">
      <path class="food-steam" d="M34 17c-4-4 4-7 0-11m17 10c-4-4 4-7 0-11m17 10c-4-4 4-7 0-11" stroke-width="1.5" />
      <path d="M16 53c0-11 5-19 16-25 11-6 25-8 43-7 7 0 10 4 9 9-1 4-1 8 2 12 4 7 0 15-10 18-21 6-41 8-53 5-5-1-8-6-7-12Z" fill="var(--art-sand-3)" />
      <path d="m33 32 7 7m4-11 7 8m5-10 6 7m5-7 5 6" />
      <path d="M15 61c15 7 46 4 67-3" />
    </g>
    <g v-else-if="categoryId === 'dessert'" stroke="var(--art-line)" stroke-linecap="round" stroke-linejoin="round" stroke-width="2.3">
      <path d="m20 47 28-24 29 24H20Z" fill="var(--art-clay-2)" />
      <path d="M20 47h57v13H20z" fill="var(--art-sand-1)" />
      <path d="M20 58c15 5 42 5 57 0v8H20z" fill="var(--art-clay-2)" />
      <path d="M48 23v-9" /><path class="food-flame" d="M48 9c-4 4-3 7 0 9 4-3 4-6 0-9Z" fill="var(--art-sand-2)" />
      <path d="M14 67c20 5 49 5 68 0" />
    </g>
    <g v-else-if="categoryId === 'deli'" stroke="var(--art-line)" stroke-linecap="round" stroke-linejoin="round" stroke-width="2.4">
      <path d="M19 39c4 20 15 29 29 29s25-9 29-29H19Z" fill="var(--art-leaf-2)" />
      <path d="M15 39c0-5 14-9 33-9s33 4 33 9-14 9-33 9-33-4-33-9Z" fill="var(--art-paper)" />
      <path class="food-steam" d="M33 27c-6-7 5-7 0-15m18 13c-6-7 5-7 0-15m17 15c-6-7 5-7 0-15" stroke-width="1.5" />
      <path d="m24 40 7 3m12-7 7 3m14-4 7 3" />
    </g>
    <g v-else-if="categoryId === 'drink'" stroke="var(--art-line)" stroke-linecap="round" stroke-linejoin="round" stroke-width="2.4">
      <path d="M25 28h47l-5 38H31l-6-38Z" fill="var(--art-clay-2)" />
      <path d="M22 28h53v7H22z" fill="var(--art-paper)" />
      <path class="food-steam" d="M33 15v9m14-11v11m14-10v10" />
      <path d="M29 44c9 6 28 6 39 0" />
      <path d="M37 54h22" />
    </g>
    <g v-else stroke="var(--art-line)" stroke-linecap="round" stroke-linejoin="round" stroke-width="2.4">
      <path d="M22 33h52l-6 34H28l-6-34Z" fill="var(--art-leaf-1)" />
      <path d="M35 34c0-22 26-22 26 0M19 33h58M37 46v10m11-10v10m11-10v10" />
      <path class="food-leaf" d="M45 17c-8-10-17-7-18-4 3 9 11 13 18 10" fill="var(--art-sand-2)" />
    </g>
  </svg>
</template>
