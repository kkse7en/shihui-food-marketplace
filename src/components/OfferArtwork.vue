<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import type { FoodOffer } from '../types'

const props = defineProps<{ offer: Pick<FoodOffer, 'id' | 'name' | 'categoryId' | 'image'> }>()
const imageFailed = ref(false)
watch(() => props.offer.image, () => { imageFailed.value = false })
const variant = computed(() => {
  let hash = 2166136261
  for (const character of props.offer.id) hash = Math.imul(hash ^ character.charCodeAt(0), 16777619) >>> 0
  return hash % 3
})
const backgrounds: Record<string, string[]> = {
  bakery: ['#ffdf8a', '#c5ec99', '#ffc5a0'],
  fruit: ['#ffe98e', '#c7ef9e', '#ffcaa8'],
  vegetable: ['#c4ed8e', '#ffe49a', '#b7eacc'],
  dessert: ['#fac2e3', '#ffe3a5', '#c2ebd5'],
  deli: ['#c0e99d', '#ffd08e', '#f8d8ad'],
  drink: ['#ffd7b2', '#ffe986', '#9ce5d7'],
}
const background = computed(() => (backgrounds[props.offer.categoryId] ?? ['#e7eadc', '#efe4d5', '#e2e9e8'])[variant.value])
</script>

<template>
  <div class="offer-artwork" :style="{ backgroundColor: background }" :data-artwork="`${offer.categoryId}-${variant}`">
    <svg v-if="!offer.image || imageFailed" viewBox="0 0 320 210" fill="none" aria-hidden="true">
      <ellipse cx="161" cy="171" rx="87" ry="9" fill="#34412b" opacity=".07" />
      <g class="offer-food-drawing" stroke="#4d563c" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round">
        <template v-if="offer.categoryId === 'bakery'">
          <g v-if="variant === 0">
            <ellipse cx="161" cy="151" rx="96" ry="28" fill="#faf7ed" stroke="#c0b99f" />
            <ellipse cx="161" cy="150" rx="77" ry="19" stroke="#e3dbc5" />
            <path d="M93 129c-8-18-3-41 17-49l22 16-3 30-36 3Z" fill="#dca353" />
            <path d="m129 126-16-41c9-15 25-23 42-18l10 43-36 16Z" fill="#efbc6c" />
            <path d="m154 120-5-53c17-7 37-1 45 14l-12 43-28-4Z" fill="#f4ca83" />
            <path d="m180 122 10-43c18 3 32 19 28 37l-21 16-17-10Z" fill="#e9b166" />
            <path d="m215 100 18 7c13 12 9 27-1 35l-28-16 11-26Zm-110 8-16 2c-14 9-15 24-5 34l29-18-8-18Z" fill="#dba05b" />
            <path d="m126 91 7 21m35-30 3 22m30-6-4 15" stroke="#fff0c9" stroke-width="4" />
          </g>
          <g v-else-if="variant === 1">
            <path d="m105 109 15 63h103l13-63H105Z" fill="#b99064" stroke="#957747" />
            <g transform="rotate(-17 154 104)">
              <rect x="127" y="37" width="37" height="119" rx="18" fill="#eac181" />
              <path d="m136 62 17 10m-17 12 17 10m-17 12 17 10" stroke="#ac7e46" stroke-width="3" />
            </g>
            <path d="M163 130c-11-20-4-42 17-48 19-6 40 9 43 29l-9 26-51-7Z" fill="#f1d092" />
            <path d="m174 103 8 13m4-17 8 14m4-11 7 11" stroke="#b48b50" />
            <path d="m105 109 22 14 17-10 19 12 18-9 18 11 19-12 18-6-10 64H119l-14-64Z" fill="#ddc5a1" />
            <path d="M156 142h43m-33 10h23" stroke="#9f8054" stroke-width="2" />
          </g>
          <g v-else>
            <rect x="82" y="144" width="164" height="22" rx="11" fill="#c7a77d" stroke="#9d845f" />
            <path d="m112 146-9-55c-25-25 9-49 32-36 21-16 58 4 37 29l8 62h-68Z" fill="#d9a263" />
            <path d="m120 136-6-49c-20-20 8-36 22-22 16-14 42 1 26 20l7 51h-49Z" fill="#f7e4b5" stroke="#e6c88e" />
            <path d="M164 146v-51c-18-28 21-45 39-26 24-9 49 20 26 37l-1 40h-64Z" fill="#e7ba7d" />
            <path d="M175 137V94c-13-16 11-27 25-14 15-8 34 10 18 21v36h-43Z" fill="#fae7b6" stroke="#e6c88e" />
            <path d="M187 100c8-5 21 3 20 12s-7 15-17 10-14-17-3-22Z" fill="#c16f55" stroke="#a75d47" />
            <path d="m236 104 15-13m-10 21 14-3" stroke="#899471" />
          </g>
        </template>
        <template v-else-if="offer.categoryId === 'fruit'">
          <g v-if="variant === 0">
            <ellipse cx="159" cy="157" rx="87" ry="20" fill="#f9f4e7" stroke="#c9bda0" />
            <path d="M100 104c-27-21-43 13-27 38 16 23 39 23 53-2 13-23-2-54-26-36Z" fill="#d98b79" /><path d="M99 105c-3-15 4-22 12-25m-10 9c10-14 22-13 28-9-6 13-16 17-28 9Z" fill="#8aa476" />
            <path d="M150 95c-6-20 7-29 18-25 16 6 7 17 16 27 33 35 18 66-17 66s-48-34-17-68Z" fill="#bfd08f" /><path d="m166 71 4-17" />
            <circle cx="218" cy="131" r="30" fill="#e6a15c" /><path d="M217 102c-1-9 11-15 22-11-2 10-13 14-22 11Z" fill="#859b6d" />
          </g>
          <g v-else-if="variant === 1">
            <path d="M89 105h149l-17 62H106l-17-62Z" fill="#d8bf94" /><path d="m117 114 7 40m25-40 3 40m25-40-2 40m27-40-5 40" stroke="#b39a70" />
            <circle cx="125" cy="96" r="30" fill="#e49d5f" /><circle cx="189" cy="91" r="33" fill="#f1c26e" /><circle cx="163" cy="119" r="29" fill="#e9ad60" />
            <path d="M179 60c8-17 26-19 35-13-7 15-19 20-35 13Zm-57 8c-10-10-18-10-24-6 5 11 13 14 24 6Z" fill="#7f9b6c" /><path d="M113 91c-4 3-6 7-6 11m73-22c-5 2-8 6-9 10" stroke="#ffeac7" stroke-width="4" />
          </g>
          <g v-else>
            <ellipse cx="160" cy="155" rx="92" ry="24" fill="#fbf5e9" stroke="#cbbca1" />
            <circle cx="127" cy="116" r="47" fill="#ecbc69" /><circle cx="127" cy="116" r="36" fill="#ffe3a7" stroke="#f7f0d9" stroke-width="5" /><path d="m127 82 1 69m-34-35h68m-59-24 48 49m-48 0 48-49" stroke="#f7f0d9" stroke-width="3" />
            <path d="M168 119c13-26 40-30 63-13-1 31-22 53-48 48l-15-35Z" fill="#93aa78" /><path d="M175 118c11-15 29-18 47-9-3 23-18 40-36 38l-11-29Z" fill="#d3dfa6" /><path d="m189 123 5-2m12 1 4 3m-15 8 1 4" stroke-width="3" />
          </g>
        </template>
        <template v-else-if="offer.categoryId === 'vegetable'">
          <g v-if="variant === 0">
            <path d="M88 124c-29-42 12-61 32-28-3-45 46-44 38 4 32-31 57 7 19 30l-40 34-49-40Z" fill="#91ad74" /><path d="m117 105 17 53m17-54-15 49" stroke="#deebc6" />
            <path d="m161 91 31 67c3 7 9 5 11-2l15-74-57 9Z" fill="#e7a06b" /><path d="m189 85-3-35m10 32 17-30m-32 30-19-21" stroke="#739563" stroke-width="8" /><path d="m181 111 13-3m-4 24 9-2" stroke="#b9764b" />
          </g>
          <g v-else-if="variant === 1">
            <ellipse cx="161" cy="157" rx="92" ry="21" fill="#f9f4e7" stroke="#c9bda0" /><circle cx="123" cy="125" r="37" fill="#d88670" /><path d="m122 87-3 18-15-5 17 15 15-13-13 3 5-18" fill="#7d9965" stroke="#7d9965" />
            <path d="M170 102c-20-29 5-44 18-29 25-16 42 8 26 28 15 38-4 69-21 56-22 18-44-14-23-55Z" fill="#d9b16b" /><path d="m188 78 5-23m-3 55-3 32" stroke="#819365" stroke-width="4" />
          </g>
          <g v-else>
            <path d="m90 116 18 53h107l17-53H90Z" fill="#d4bf98" /><path d="M113 117c-24-20-8-48 12-40 0-29 37-30 39-1 27-8 41 18 18 40" fill="#84a576" /><path d="m149 116 4-35m-8 24-19-14m30 16 17-17" stroke="#d8e5bb" />
            <path d="m179 120 13-58c3-13 24-10 23 4l-5 61" fill="#adc28a" /><path d="m196 77 9 1m-13 14 9 1m-11 14 9 1" stroke="#6e8c5e" /><path d="m103 137 116-1m-112 15h107" stroke="#b49b76" />
          </g>
        </template>
        <template v-else-if="offer.categoryId === 'dessert'">
          <g v-if="variant === 0">
            <ellipse cx="164" cy="158" rx="89" ry="20" fill="#fbf6ee" stroke="#c8b8b6" /><path d="m103 106 86-44 36 44v51H103v-51Z" fill="#e9c6a5" /><path d="m103 106 86-44 36 44H103Z" fill="#f5e9d6" /><path d="M104 126h120v14H104Z" fill="#c78383" stroke="none" /><path d="M103 106h122" /><path d="M173 83c-12-15-5-27 10-26 13 1 16 13 5 24l-15 2Z" fill="#cf8278" /><path d="m181 59-7-11m6 11 11-9" stroke="#81916b" />
          </g>
          <g v-else-if="variant === 1">
            <ellipse cx="160" cy="158" rx="82" ry="20" fill="#fbf6ee" stroke="#c8b8b6" /><path d="m111 111 15 48h73l14-48H111Z" fill="#dbc3a4" /><path d="m131 122 6 28m23-28v28m24-28-6 28" stroke="#b89d7b" /><path d="M105 110c-3-13 5-22 18-23-3-15 7-24 21-24 0-13 12-19 23-14 16-6 27 5 25 20 14 0 22 13 18 25 18 3 20 23 1 25H116c-6 0-10-3-11-9Z" fill="#f8e9d7" /><path d="M141 75c12 4 27 4 39 0m-56 24c25 5 47 5 72 0" stroke="#dccbb6" /><circle cx="165" cy="46" r="10" fill="#c9786a" /><path d="M166 37c-1-12 7-17 12-18" />
          </g>
          <g v-else>
            <ellipse cx="163" cy="159" rx="91" ry="21" fill="#fbf6ee" stroke="#b9c1b0" /><ellipse cx="135" cy="120" rx="48" ry="37" fill="#d9a66d" /><path d="M89 112c2-31 49-46 77-21 17 16 12 30 2 26-12-8-9 12-20 8-10-10-13 8-22 0-12-13-17 9-27-1-8 0-10-4-10-12Z" fill="#cf999a" /><ellipse cx="136" cy="108" rx="15" ry="11" fill="#e2e9e6" /><path d="m107 100 6 3m10-14 2 6m26 1 5-3m3 16 6 1" stroke="#fff0d8" stroke-width="3" /><path d="M201 111c-30-14-26 28 4 44 33-22 31-59-4-44Z" fill="#d88577" /><path d="m199 110-4-13m7 12 12-9" stroke="#80976a" />
          </g>
        </template>
        <template v-else-if="offer.categoryId === 'deli'">
          <g v-if="variant === 0">
            <path d="M85 117c5 37 25 55 76 55s73-18 78-55H85Z" fill="#91b6a2" /><ellipse cx="162" cy="116" rx="77" ry="30" fill="#fbf5df" /><path d="M108 112c8-20 35-27 55-14 15-17 40-8 49 12" fill="#fff9e9" stroke="#d9d2b9" /><path d="m100 118 21-20 9 23m66-20 21 18-24 7" fill="#8eaa72" stroke="#6c8c58" /><ellipse cx="162" cy="109" rx="23" ry="19" fill="#fff9ec" stroke="#d9d2b9" /><circle cx="164" cy="110" r="11" fill="#e7b55d" stroke="none" /><path d="m127 135 17-3m35 3 12-4" stroke="#c38c5e" stroke-width="4" />
          </g>
          <g v-else-if="variant === 1">
            <ellipse cx="164" cy="156" rx="92" ry="21" fill="#faf6ec" stroke="#c3b89f" /><path d="m88 146 68-83 78 83H88Z" fill="#d1a16a" /><path d="m97 134 59-70 65 70H97Z" fill="#f6e1b6" /><path d="m95 139 21-9 15 10 18-7 14 7 21-9 16 9 19-9 10 11" stroke="#86a06a" stroke-width="8" /><path d="m104 149 111-1" stroke="#ce8c75" stroke-width="6" /><path d="m148 92 14-2m-36 27 13-1m27-7 12 4" stroke="#debf8d" />
          </g>
          <g v-else>
            <rect x="79" y="84" width="163" height="82" rx="20" fill="#fbf5e7" stroke="#bab69f" /><path d="M157 91v66" stroke="#d5cbb5" /><path d="M92 139c-6-23 9-38 30-36 20 1 27 16 20 39l-50-3Z" fill="#f4e7c4" stroke="#ddd0ab" /><path d="M173 112c-7-18 10-30 20-15 13-12 30 5 14 19l-34-4Z" fill="#8da570" /><path d="m170 131 21-12 32 17-19 16-34-21Z" fill="#c98b63" /><path d="m184 130 21 11m-14-17 20 11" stroke="#f3c193" />
          </g>
        </template>
        <template v-else-if="offer.categoryId === 'drink'">
          <g v-if="variant === 0">
            <ellipse cx="155" cy="161" rx="78" ry="18" fill="#faf5ea" stroke="#bfb39f" /><path d="M109 100h88v24c0 46-88 46-88 0v-24Z" fill="#f6efe1" /><path d="M198 107c42-9 43 34 3 33" stroke-width="7" stroke="#f6efe1" /><path d="M198 103c47-10 47 44 0 42" /><ellipse cx="153" cy="101" rx="44" ry="15" fill="#b68b63" /><path d="M138 98c6-10 14-2 15 3 2-9 13-10 17-3-2 8-10 12-16 13-6-2-13-5-16-13Z" fill="#f9e7cd" stroke="none" />
          </g>
          <g v-else-if="variant === 1">
            <path d="m125 72 10 95h61l10-95h-81Z" fill="#f8f4e7" /><path d="m131 102 8 61h53l7-61h-68Z" fill="#e7b65e" stroke="none" /><ellipse cx="165" cy="73" rx="40" ry="9" fill="#faf7ee" /><path d="m173 128 13-82 21-9" stroke="#80976a" stroke-width="6" /><rect x="141" y="88" width="16" height="17" rx="3" fill="#fff7dc" stroke="none" transform="rotate(-12 149 96)" /><circle cx="216" cy="144" r="25" fill="#e9c77b" /><path d="m217 123-1 42m-20-21h40" stroke="#fff0c6" />
          </g>
          <g v-else>
            <path d="M120 83c0-12 10-13 10-25V46h48v12c0 12 10 13 10 25v78c0 11-68 11-68 0V83Z" fill="#f9f5e8" /><rect x="128" y="40" width="52" height="14" rx="4" fill="#98ad9d" /><path d="M121 99h66v45h-66Z" fill="#bdd0bf" stroke="none" /><path d="M145 121c-9-16 15-23 18-9 1 12-10 21-18 9Z" fill="#eef2de" /><path d="m206 115 3 49c0 7 35 7 35 0l3-49h-41Z" fill="#fbf7e9" /><ellipse cx="226" cy="115" rx="21" ry="6" fill="#e2e5d8" />
          </g>
        </template>
        <g v-else>
          <path d="m105 97 15 71h85l15-71H105Z" fill="#d8c69f" /><path d="M133 98V82c0-37 58-37 58 0v16" stroke="#f6f0dd" stroke-width="8" /><path d="M145 145c-8-26 15-38 35-34 2 22-12 35-35 34Zm0 0 21-22" fill="#a5bc89" />
        </g>
      </g>
    </svg>
    <img v-else :src="offer.image" :alt="offer.name" loading="lazy" decoding="async" @error="imageFailed = true" />
  </div>
</template>

<style scoped>
.offer-artwork { position: absolute; inset: 0; display: grid; place-items: center; overflow: hidden; }
.offer-artwork > svg { width: 100%; height: 100%; object-fit: contain; }
.offer-artwork > img { width: 100%; height: 100%; object-fit: cover; }
.offer-food-drawing { transform-origin: 50% 75%; transition: transform 240ms ease; }
.offer-artwork:hover .offer-food-drawing { transform: translateY(-3px) rotate(-1deg); }
@media (prefers-reduced-motion: reduce) { .offer-food-drawing { transition: none; } .offer-artwork:hover .offer-food-drawing { transform: none; } }
</style>
