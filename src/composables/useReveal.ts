let observer: IntersectionObserver | null = null

function revealAll() {
  document.querySelectorAll<HTMLElement>('[data-reveal]').forEach((element) => element.classList.add('is-revealed'))
}

function scan() {
  if (!observer) return
  document.querySelectorAll<HTMLElement>('[data-reveal]:not(.is-revealed)').forEach((element) => observer?.observe(element))
}

/** Start the shared scroll-reveal observer. Safe to call once at boot. */
export function startReveal() {
  if (typeof window === 'undefined') return
  if (!('IntersectionObserver' in window) || window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
    revealAll()
    return
  }
  if (!observer) {
    observer = new IntersectionObserver(
      (entries) => {
        for (const entry of entries) {
          if (!entry.isIntersecting) continue
          entry.target.classList.add('is-revealed')
          observer?.unobserve(entry.target)
        }
      },
      { rootMargin: '0px 0px -6% 0px', threshold: 0.08 },
    )
  }
  scan()
}

/** Re-scan after a route or list change. */
export function rescanReveal() {
  if (!observer) return
  requestAnimationFrame(() => requestAnimationFrame(scan))
}

export function stopReveal() {
  observer?.disconnect()
  observer = null
}
