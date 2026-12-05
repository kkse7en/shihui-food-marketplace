import type { Directive } from 'vue'

let observer: IntersectionObserver | undefined

export const reveal: Directive<HTMLElement> = {
  mounted(element) {
    if (!('IntersectionObserver' in window) || window.matchMedia('(prefers-reduced-motion: reduce)').matches) return
    if (element.getBoundingClientRect().top < window.innerHeight) return
    observer ??= new IntersectionObserver(entries => {
      for (const entry of entries) {
        if (entry.isIntersecting) {
          entry.target.classList.remove('awaiting-reveal')
          observer?.unobserve(entry.target)
        }
      }
    }, { threshold: .04 })
    element.classList.add('reveal-on-scroll', 'awaiting-reveal')
    observer.observe(element)
  },
  unmounted(element) {
    observer?.unobserve(element)
  },
}
