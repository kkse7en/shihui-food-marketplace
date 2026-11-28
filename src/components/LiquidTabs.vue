<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'

export interface LiquidTabOption {
  value: string
  label: string
  count?: number
}

const props = defineProps<{
  modelValue: string
  options: LiquidTabOption[]
  ariaLabel?: string
  /** 铺满容器：每格等分宽度，而不是按内容宽度收拢 */
  stretch?: boolean
}>()

const emit = defineEmits<{ 'update:modelValue': [value: string] }>()

const track = ref<HTMLElement | null>(null)
const indicatorEl = ref<HTMLElement | null>(null)
const buttons = ref<HTMLElement[]>([])
const ready = ref(false)
const dragging = ref(false)

const activeIndex = computed(() => Math.max(0, props.options.findIndex((option) => option.value === props.modelValue)))

/* ---- 几何 ----
   等宽格是这套手感的根：透镜宽度固定，位移只用 transform，
   拖拽期间浏览器不需要重排，也不会重绘任何带模糊的层。 */
let slot = 0          // 一格中心到下一格中心的距离（含 gap）
let trackLeft = 0     // 首格左边缘
let observer: ResizeObserver | null = null
let frame = 0
let pendingPos = 0
let gesture: { id: number; startX: number; startY: number; axis: 'none' | 'x' | 'y'; dragging: boolean } | null = null
let suppressClick = false

function paint(pos: number) {
  const el = indicatorEl.value
  if (!el) return
  /* 两格之间时透镜横向胀开（像液体被拉着走），落到格心即收回原宽。
     只写 transform —— 位移与缩放同一个合成属性，一帧一次。 */
  const bulge = Math.abs(pos - Math.round(pos)) * 0.34
  el.style.transform = `translate3d(${(pos * slot).toFixed(2)}px, 0, 0) scaleX(${(1 + bulge).toFixed(3)})`
}

function cacheTrackLeft() {
  const first = buttons.value[0]
  if (!first) return
  trackLeft = first.getBoundingClientRect().left
}

function measure() {
  const el = track.value
  const items = buttons.value.filter(Boolean)
  if (!el || !items.length) return
  const gap = parseFloat(getComputedStyle(el).columnGap) || 0
  const count = items.length
  if (props.stretch) {
    // 铺满：每格由 flex 均分，透镜宽度直接由轨道宽度推出
    const usable = el.clientWidth - gap * (count - 1)
    slot = usable / count + gap
    el.style.setProperty('--tab-w', `${(usable / count).toFixed(2)}px`)
  } else {
    // 按内容收拢：取最宽的一格统一成等宽格（等宽是这套手感的根）
    el.style.setProperty('--tab-w', 'auto')
    const widest = Math.max(...items.map((item) => Math.ceil(item.getBoundingClientRect().width)))
    el.style.setProperty('--tab-w', `${widest}px`)
    slot = widest + gap
  }
  cacheTrackLeft()
  paint(dragging.value ? pendingPos : activeIndex.value)
  ready.value = true
}

/** 指针横向位置 → 小数格位。允许超出两端，交给 render 做阻尼。 */
function posAt(clientX: number) {
  if (!slot) return activeIndex.value
  const raw = (clientX - trackLeft - slot / 2) / slot
  const last = props.options.length - 1
  if (raw < 0) return raw * 0.32
  if (raw > last) return last + (raw - last) * 0.32
  return raw
}

function nearestIndex(pos: number) {
  return Math.min(props.options.length - 1, Math.max(0, Math.round(pos)))
}

function schedule(pos: number) {
  pendingPos = pos
  if (frame) return
  frame = requestAnimationFrame(() => {
    frame = 0
    paint(pendingPos)
  })
}

/* ---- 手势：与参考实现同一套判定 —— 8px 阈值、轴向优先、松手按落点吸附 ---- */
function onPointerDown(event: PointerEvent) {
  if (event.pointerType === 'mouse' && event.button !== 0) return
  if (!event.isPrimary) return
  const target = (event.target as HTMLElement).closest<HTMLElement>('.liquid-tab')
  if (!target) return
  suppressClick = false
  gesture = { id: event.pointerId, startX: event.clientX, startY: event.clientY, axis: 'none', dragging: false }
  cacheTrackLeft()
}

function onPointerMove(event: PointerEvent) {
  const current = gesture
  if (!current || current.id !== event.pointerId) return
  if (event.pointerType === 'mouse' && event.buttons === 0) { finish(event); return }
  const dx = event.clientX - current.startX
  const dy = event.clientY - current.startY
  if (current.axis === 'none') {
    if (Math.abs(dx) < 8 && Math.abs(dy) < 8) return
    // 纵向是页面滚动，不抢
    current.axis = Math.abs(dy) > Math.abs(dx) * 1.2 ? 'y' : 'x'
    if (current.axis === 'y') { release(); return }
    current.dragging = true
    dragging.value = true
    track.value?.setPointerCapture?.(event.pointerId)
  }
  if (current.axis !== 'x') return
  schedule(posAt(event.clientX))
}

function select(index: number) {
  const option = props.options[index]
  if (!option) return
  if (option.value !== props.modelValue) emit('update:modelValue', option.value)
  else paint(index)
}

function release() {
  const id = gesture?.id ?? -1
  /* 指针可能已经被系统收回（切后台、手势被浏览器接管），
     此时 releasePointerCapture 会抛 NotFoundError —— 吞掉它，
     否则后面的 select() 不会执行，组件会卡在 dragging 状态。 */
  if (id !== -1) { try { track.value?.releasePointerCapture?.(id) } catch { /* 指针已失效 */ } }
  gesture = null
  if (frame) { cancelAnimationFrame(frame); frame = 0 }
  dragging.value = false
}

function finish(event: PointerEvent) {
  const current = gesture
  if (!current || current.id !== event.pointerId) return
  const wasDragging = current.dragging
  const target = wasDragging ? nearestIndex(posAt(event.clientX)) : -1
  release()
  if (wasDragging) {
    suppressClick = true
    window.setTimeout(() => { suppressClick = false }, 0)
    select(target)
  } else {
    paint(activeIndex.value)
  }
}

function onClick(index: number) {
  if (suppressClick) return
  select(index)
}

function onKeydown(event: KeyboardEvent, index: number) {
  const last = props.options.length - 1
  let next = index
  if (event.key === 'ArrowRight' || event.key === 'ArrowDown') next = Math.min(last, index + 1)
  else if (event.key === 'ArrowLeft' || event.key === 'ArrowUp') next = Math.max(0, index - 1)
  else if (event.key === 'Home') next = 0
  else if (event.key === 'End') next = last
  else return
  event.preventDefault()
  select(next)
  nextTick(() => buttons.value[next]?.focus())
}

watch(() => props.modelValue, () => { if (!dragging.value) nextTick(() => paint(activeIndex.value)) })
watch(() => props.options.length, () => nextTick(measure))

onMounted(() => {
  nextTick(measure)
  if (typeof ResizeObserver !== 'undefined' && track.value) {
    observer = new ResizeObserver(() => measure())
    observer.observe(track.value)
  }
  window.addEventListener('resize', measure)
  window.addEventListener('scroll', cacheTrackLeft, { passive: true })
  // 字体是异步加载的：换上去之后自然宽度会变，重量一次
  document.fonts?.ready.then(() => measure())
})

onBeforeUnmount(() => {
  observer?.disconnect()
  window.removeEventListener('resize', measure)
  window.removeEventListener('scroll', cacheTrackLeft)
  if (frame) cancelAnimationFrame(frame)
})
</script>

<template>
  <div class="liquid-tabs" :class="{ 'is-dragging': dragging, 'is-ready': ready, 'is-stretch': stretch }">
    <div
      ref="track"
      class="liquid-tabs-track"
      role="tablist"
      :aria-label="ariaLabel"
      @pointerdown="onPointerDown"
      @pointermove="onPointerMove"
      @pointerup="finish"
      @pointercancel="finish"
    >
      <span ref="indicatorEl" class="liquid-indicator" aria-hidden="true"><i /></span>
      <button
        v-for="(option, index) in options"
        :key="option.value"
        ref="buttons"
        class="liquid-tab"
        :class="{ active: option.value === modelValue }"
        type="button"
        role="tab"
        :data-index="index"
        :aria-selected="option.value === modelValue"
        :tabindex="option.value === modelValue ? 0 : -1"
        @click="onClick(index)"
        @keydown="onKeydown($event, index)"
      >
        <span>{{ option.label }}</span>
        <span v-if="option.count !== undefined" class="liquid-tab-count">{{ option.count }}</span>
      </button>
    </div>
  </div>
</template>
