import { nextTick, onUnmounted, useTemplateRef, watch, type Ref } from 'vue'

export function useDialog(open: Ref<boolean>, close: () => void) {
  const dialog = useTemplateRef<HTMLElement>('dialog')
  let previousFocus: HTMLElement | null = null
  let previousOverflow = ''

  function onKeydown(event: KeyboardEvent) {
    if (event.key === 'Escape') {
      event.preventDefault()
      close()
      return
    }
    if (event.key !== 'Tab' || !dialog.value) return
    const targets = Array.from(dialog.value.querySelectorAll<HTMLElement>('button:not(:disabled), a[href], input:not(:disabled), select:not(:disabled), textarea:not(:disabled), [tabindex="0"]')).filter((element) => element.getClientRects().length > 0)
    const first = targets[0]
    const last = targets[targets.length - 1]
    if (!first || !last) {
      event.preventDefault()
      dialog.value.focus()
    } else if (event.shiftKey && (document.activeElement === first || document.activeElement === dialog.value)) {
      event.preventDefault()
      last.focus()
    } else if (!event.shiftKey && document.activeElement === last) {
      event.preventDefault()
      first.focus()
    }
  }

  function cleanup() {
    document.removeEventListener('keydown', onKeydown)
    document.body.style.overflow = previousOverflow
    if (previousFocus?.isConnected) previousFocus.focus({ preventScroll: true })
  }

  watch(open, async (isOpen) => {
    if (!isOpen) { cleanup(); return }
    previousFocus = document.activeElement instanceof HTMLElement ? document.activeElement : null
    previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    document.addEventListener('keydown', onKeydown)
    await nextTick()
    if (open.value) dialog.value?.querySelector<HTMLElement>('button')?.focus({ preventScroll: true })
  })

  onUnmounted(() => { if (open.value) cleanup() })
}
