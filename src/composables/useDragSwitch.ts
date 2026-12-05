import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import type { Ref } from 'vue'

interface DragSwitchOptions {
  track: Ref<HTMLElement | null>
  items: () => HTMLElement[]
  active: () => number
  onSelect: (index: number) => void
  scrollable?: boolean
}

export function useDragSwitch({ track, items, active, onSelect, scrollable }: DragSwitchOptions) {
  const dragging = ref(false)
  let gesture: { id: number; x: number; y: number; clientX: number; moved: boolean } | null = null
  let suppressClick = false
  let box = { left: 0, width: 0 }
  let slots: { left: number; width: number; center: number }[] = []
  let observer: ResizeObserver | undefined
  let frame = 0

  function paint(left: number, width: number) {
    track.value?.style.setProperty('--lens-x', `${left}px`)
    track.value?.style.setProperty('--lens-width', String(width))
  }

  function measure() {
    const element = track.value
    if (!element || dragging.value) return
    const bounds = element.getBoundingClientRect()
    box = { left: bounds.left + element.clientLeft, width: element.clientWidth }
    slots = items().map(item => {
      const width = item.offsetWidth
      const left = item.offsetLeft
      return { left, width, center: left + width / 2 }
    })
    settle()
    updateEdges()
  }

  function updateEdges() {
    const element = track.value
    if (!scrollable || !element) return
    const start = Math.min(18, Math.max(0, element.scrollLeft))
    const end = Math.min(18, Math.max(0, element.scrollWidth - element.clientWidth - element.scrollLeft))
    element.style.setProperty('--fade-start', `${start}px`)
    element.style.setProperty('--fade-end', `${end}px`)
  }

  function settle(index = active()) {
    const slot = slots[index]
    paint(slot?.left ?? 0, slot?.width ?? 0)
  }

  function pointerPosition(clientX: number) {
    return clientX - box.left + (track.value?.scrollLeft ?? 0)
  }

  function draw() {
    frame = 0
    const element = track.value
    if (!gesture || !element || !slots.length) return
    if (scrollable) {
      const x = gesture.clientX - box.left
      const edge = 28
      if (x < edge && gesture.clientX < gesture.x && element.scrollLeft > 0) element.scrollLeft -= 10
      else if (x > box.width - edge && gesture.clientX > gesture.x && element.scrollLeft < element.scrollWidth - element.clientWidth) element.scrollLeft += 10
      else return paintPointer()
      frame = requestAnimationFrame(draw)
    }
    paintPointer()
  }

  function paintPointer() {
    if (!gesture || !slots.length) return
    const x = pointerPosition(gesture.clientX)
    const index = slots.findIndex(slot => slot.center >= x)
    const right = slots[index < 0 ? slots.length - 1 : index]!
    const left = slots[index < 0 ? slots.length - 1 : Math.max(0, index - 1)]!
    const span = right.center - left.center
    const t = span ? (x - left.center) / span : 0
    const center = span ? x : right.center + Math.max(-24, Math.min(24, (x - right.center) * .23))
    const width = (left.width * (1 - t) + right.width * t) * (1 + .16 * Math.sin(t * Math.PI))
    paint(center - width / 2, width)
  }

  function onPointerDown(event: PointerEvent) {
    if (!event.isPrimary || event.button !== 0) return
    if (gesture) finishGesture()
    measure()
    if (!slots.length) return
    suppressClick = false
    gesture = { id: event.pointerId, x: event.clientX, y: event.clientY, clientX: event.clientX, moved: false }
  }

  function onPointerMove(event: PointerEvent) {
    if (!gesture || gesture.id !== event.pointerId) return
    if (event.pointerType === 'mouse' && !event.buttons) { cancel(event); return }
    const dx = Math.abs(event.clientX - gesture.x)
    const dy = Math.abs(event.clientY - gesture.y)
    if (!gesture.moved) {
      if (dx < 8 && dy < 8) return
      if (dy > dx) { cancel(event); return }
      gesture.moved = true
      dragging.value = true
      track.value?.setPointerCapture(event.pointerId)
    }
    gesture.clientX = event.clientX
    if (!frame) frame = requestAnimationFrame(draw)
  }

  function finishGesture() {
    const id = gesture?.id
    gesture = null
    if (id !== undefined && track.value?.hasPointerCapture(id)) track.value.releasePointerCapture(id)
    if (frame) cancelAnimationFrame(frame)
    frame = 0
    dragging.value = false
  }

  function finish(event: PointerEvent) {
    if (!gesture || gesture.id !== event.pointerId) return
    const moved = gesture.moved
    finishGesture()
    if (!moved) return
    suppressClick = true
    const x = pointerPosition(event.clientX)
    const index = slots.reduce((nearest, slot, i) =>
      Math.abs(x - slot.center) < Math.abs(x - (slots[nearest]?.center ?? Infinity)) ? i : nearest, 0)
    if (slots[index]) onSelect(index)
    settle(index)
  }

  function cancel(event: PointerEvent) {
    if (event.type === 'lostpointercapture' && event.target !== track.value) return
    if (!gesture || gesture.id !== event.pointerId) return
    finishGesture()
    settle()
  }

  function onClickCapture(event: MouseEvent) {
    if (suppressClick && event.detail) {
      suppressClick = false
      event.preventDefault()
      event.stopPropagation()
    }
  }

  watch(active, () => nextTick(measure))
  onMounted(() => {
    observer = new ResizeObserver(measure)
    observeTrack()
  })
  watch(track, observeTrack, { flush: 'post' })
  function observeTrack() {
    observer?.disconnect()
    if (track.value) observer?.observe(track.value)
    measure()
  }
  onBeforeUnmount(() => { observer?.disconnect(); finishGesture() })

  return { dragging, measure, updateEdges, onPointerDown, onPointerMove, finish, cancel, onClickCapture }
}
