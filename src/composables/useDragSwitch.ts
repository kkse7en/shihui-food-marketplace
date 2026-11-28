import { onBeforeUnmount, ref } from 'vue'

/**
 * 按住横向滑动切换相邻标签。零依赖，和 LiquidTabs 共用同一套手感：
 * 8px 起拖阈值、轴向优先、按落点最近的项吸附、松手后抑制误触的 click。
 *
 * 与 LiquidTabs 的区别：这里不画透镜，只负责"手势 → 目标项"。
 * 用在导航条这种项目宽度不等、且要跳路由的地方。
 */
export interface DragSwitchOptions {
  /** 当前可拖拽的项，按视觉顺序 */
  items: () => HTMLElement[]
  /** 落点命中的项下标 */
  onSelect: (index: number) => void
  threshold?: number
}

export function useDragSwitch({ items, onSelect, threshold = 8 }: DragSwitchOptions) {
  const dragging = ref(false)

  let gesture: { id: number; startX: number; startY: number; axis: 'none' | 'x' | 'y'; dragging: boolean } | null = null
  let suppressClick = false

  /** 指针横向位置 → 最近的项下标（按每项中心距离，兼容不等宽） */
  function indexAt(clientX: number) {
    const list = items()
    if (!list.length) return -1
    let best = -1
    let bestDistance = Infinity
    list.forEach((element, index) => {
      const box = element.getBoundingClientRect()
      const distance = Math.abs(clientX - (box.left + box.width / 2))
      if (distance < bestDistance) { bestDistance = distance; best = index }
    })
    return best
  }

  function release() {
    gesture = null
    dragging.value = false
  }

  function onPointerDown(event: PointerEvent) {
    if (event.pointerType === 'mouse' && event.button !== 0) return
    if (!event.isPrimary) return
    suppressClick = false
    gesture = { id: event.pointerId, startX: event.clientX, startY: event.clientY, axis: 'none', dragging: false }
  }

  function onPointerMove(event: PointerEvent) {
    const current = gesture
    if (!current || current.id !== event.pointerId) return
    const dx = event.clientX - current.startX
    const dy = event.clientY - current.startY
    if (current.axis === 'none') {
      if (Math.abs(dx) < threshold && Math.abs(dy) < threshold) return
      // 纵向是页面滚动，不抢
      current.axis = Math.abs(dy) > Math.abs(dx) * 1.2 ? 'y' : 'x'
      if (current.axis === 'y') { release(); return }
      current.dragging = true
      dragging.value = true
      ;(event.currentTarget as HTMLElement | null)?.setPointerCapture?.(event.pointerId)
    }
    if (current.axis !== 'x') return
    // 拖拽期间不做落点预高亮 —— 只有松手才切换
  }

  function finish(event: PointerEvent) {
    const current = gesture
    if (!current || current.id !== event.pointerId) return
    const wasDragging = current.dragging
    const target = wasDragging ? indexAt(event.clientX) : -1
    release()
    if (!wasDragging) return
    suppressClick = true
    window.setTimeout(() => { suppressClick = false }, 0)
    if (target >= 0) onSelect(target)
  }

  /** 挂在容器上：拖拽结束后拦掉紧随其后的 click，避免"拖一下顺便点了链接" */
  function onClickCapture(event: MouseEvent) {
    if (!suppressClick) return
    event.preventDefault()
    event.stopPropagation()
  }

  onBeforeUnmount(release)

  return { dragging, onPointerDown, onPointerMove, finish, onClickCapture }
}
