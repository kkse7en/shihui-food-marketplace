import type { Directive } from 'vue'

let observer: IntersectionObserver | undefined
const visibleFraction = .08

export const reveal: Directive<HTMLElement> = {
  mounted(element) {
    if (!('IntersectionObserver' in window) || window.matchMedia('(prefers-reduced-motion: reduce)').matches) return
    observer ??= new IntersectionObserver(entries => {
      for (const entry of entries) {
        const item = entry.target as HTMLElement
        const outside = !entry.isIntersecting || entry.intersectionRatio < visibleFraction
        if (item.classList.contains('awaiting-reveal') === outside) continue
        if (outside) {
          const pastTop = entry.boundingClientRect.top < (entry.rootBounds?.top ?? 0)
          item.style.setProperty('--reveal-offset', pastTop ? '-12px' : '12px')
        }
        item.classList.toggle('awaiting-reveal', outside)
      }
    }, { threshold: visibleFraction })
    element.classList.add('reveal-on-scroll')
    const { top, bottom } = element.getBoundingClientRect()
    if (bottom <= 0 || top >= window.innerHeight) {
      element.classList.add('awaiting-reveal')
      if (bottom <= 0) element.style.setProperty('--reveal-offset', '-12px')
    }
    observer.observe(element)
  },
  unmounted(element) {
    observer?.unobserve(element)
  },
}
