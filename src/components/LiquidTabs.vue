<script setup lang="ts">
import { nextTick, ref, watch } from 'vue'
import { useDragSwitch } from '../composables/useDragSwitch'

export interface LiquidTabOption {
  value: string
  label: string
  count?: number
}

const props = defineProps<{
  modelValue: string
  options: LiquidTabOption[]
  ariaLabel?: string
  stretch?: boolean
  scrollable?: boolean
}>()
const emit = defineEmits<{ 'update:modelValue': [value: string] }>()
const track = ref<HTMLElement | null>(null)
const buttons = () => [...(track.value?.querySelectorAll<HTMLButtonElement>('.liquid-tab') ?? [])]
const active = () => Math.max(0, props.options.findIndex(option => option.value === props.modelValue))

function select(index: number) {
  const option = props.options[index]
  if (option && option.value !== props.modelValue) emit('update:modelValue', option.value)
}

const drag = useDragSwitch({ track, items: buttons, active, onSelect: select, scrollable: props.scrollable })
watch(() => props.options, () => nextTick(drag.measure))

function onKeydown(event: KeyboardEvent, index: number) {
  const last = props.options.length - 1
  let next: number
  if (event.key === 'ArrowRight') next = Math.min(last, index + 1)
  else if (event.key === 'ArrowLeft') next = Math.max(0, index - 1)
  else if (event.key === 'Home') next = 0
  else if (event.key === 'End') next = last
  else return
  event.preventDefault()
  select(next)
  nextTick(() => buttons()[next]?.focus())
}
</script>

<template>
  <div
    ref="track"
    class="liquid-tabs"
    :class="{ 'is-dragging': drag.dragging.value, 'is-stretch': stretch, 'is-scrollable': scrollable }"
    role="tablist"
    :aria-label="ariaLabel"
    @pointerdown="drag.onPointerDown"
    @pointermove="drag.onPointerMove"
    @pointerup="drag.finish"
    @pointercancel="drag.cancel"
    @lostpointercapture="drag.cancel"
    @scroll.passive="drag.updateEdges"
    @click.capture="drag.onClickCapture"
  >
    <span class="switch-lens" aria-hidden="true" />
    <button
      v-for="(option, index) in options"
      :key="option.value"
      class="liquid-tab"
      :class="{ active: option.value === modelValue }"
      type="button"
      role="tab"
      :aria-selected="option.value === modelValue"
      :tabindex="option.value === modelValue ? 0 : -1"
      @click="select(index)"
      @keydown="onKeydown($event, index)"
    >
      <span>{{ option.label }}</span>
      <span v-if="option.count !== undefined" class="liquid-tab-count">{{ option.count }}</span>
    </button>
  </div>
</template>
