/**
 * SMIL 动画不受 `prefers-reduced-motion` 影响（那是 CSS 的事），
 * 所以"减少动态"要在 JS 里显式处理：
 * - 正常：把该 svg 的时间轴归零，让自绘动画从第一帧开始播
 * - 减少动态：跳到动画结束态并暂停，图标保持"画完"的样子
 *
 * 图标是内联 SMIL，时间轴按 svg 各自计算，所以每次挂载都要单独处理。
 */
const reduceQuery = () => window.matchMedia('(prefers-reduced-motion: reduce)')

export function prefersReducedMotion(): boolean {
  return reduceQuery().matches
}

export function playIconDraw(svg: SVGSVGElement | null | undefined) {
  if (!svg) return
  if (prefersReducedMotion()) {
    // 2s 足够越过所有 line-md 图标的动画时长
    svg.setCurrentTime(2)
    svg.pauseAnimations()
    return
  }
  svg.setCurrentTime(0)
}

export function replayIconDraw(svg: SVGSVGElement | null | undefined) {
  if (!svg || prefersReducedMotion()) return
  svg.setCurrentTime(0)
}
