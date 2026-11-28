<script setup lang="ts">
import CategoryIllustration from './CategoryIllustration.vue'
</script>

<template>
  <div class="hero-illustration" aria-hidden="true">
    <div class="hero-stage">
      <div class="hero-card hero-card-a"><CategoryIllustration category-id="fruit" /></div>
      <div class="hero-card hero-card-b"><CategoryIllustration category-id="bakery" /></div>
      <div class="hero-card hero-card-c"><CategoryIllustration category-id="vegetable" /></div>
    </div>
  </div>
</template>
