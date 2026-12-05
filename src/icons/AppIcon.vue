<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { Icon } from '@iconify/vue'
import { resolveIcon, type IconName } from './index'
import { playIconDraw, replayIconDraw } from './motion'

/**
 * 全站唯一图标入口。
 *
 * - 传 `name`（图标登记表的键）而不是名字字符串 → 零网络请求
 * - 渲染结果是裸 `<svg>`（不是 span 包一层），所以 `.auth-submit > svg:last-child`
 *   这类既有选择器全部继续生效
 * - `stroke` 微调线条粗细（line-md 官方图标没有 stroke-width prop）
 * - `spin` 给需要旋转的图标加 CSS 旋转
 * - `replay` 让图标在指针进入时把自绘动画重放一次
 *
 * SMIL 的 begin 挂在文档时间轴上，晚挂载的图标（弹层、路由切换）会
 * 一出现就"已经画完"。挂载时把该 svg 的时间轴归零，让自绘动画每次可见。
 */
const props = withDefaults(defineProps<{
  name: IconName
  size?: number | string
  stroke?: number
  spin?: boolean
  replay?: boolean
}>(), { size: 20, stroke: 2, spin: false, replay: false })

const icon = computed(() => resolveIcon(props.name, props.stroke))
const root = ref<{ $el?: unknown } | null>(null)

function svgOf(value: unknown): SVGSVGElement | null {
  return value instanceof SVGSVGElement ? value : null
}

/* 点击重绘：图标本身几乎从来不是点击目标（目标是包着它的按钮 / 链接 / 标签），
   所以监听最近的交互祖先，点一次就把这一枚图标重画一遍。
   只在这一下点击时动，不会常驻播放。
   每次从 root 重新取节点：name / stroke 变化时 Iconify 会换掉 svg，缓存会失效。 */
let host: HTMLElement | null = null
const onActivate = () => replayIconDraw(svgOf(root.value?.$el))

onMounted(() => {
  playIconDraw(svgOf(root.value?.$el))
  host = svgOf(root.value?.$el)?.closest<HTMLElement>('button, a, label, [role="tab"], [role="button"]') ?? null
  host?.addEventListener('click', onActivate)
})

onBeforeUnmount(() => host?.removeEventListener('click', onActivate))
watch(icon, () => playIconDraw(svgOf(root.value?.$el)), { flush: 'post' })

function onPointerEnter(event: PointerEvent) {
  if (!props.replay) return
  replayIconDraw(svgOf(event.currentTarget))
}
</script>

<template>
  <Icon
    ref="root"
    :icon="icon"
    mode="svg"
    :width="size"
    :height="size"
    :data-icon="name"
    :class="['app-icon', { spin }]"
    @pointerenter="onPointerEnter"
  />
</template>
