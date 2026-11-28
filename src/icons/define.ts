import type { IconifyIcon } from '@iconify/vue'

/**
 * 手写 line-md 风格图标的统一规格。
 *
 * 约定（与 @iconify-icons/line-md 官方图标完全一致）：
 * - 24×24 视框、stroke-width 2、round cap / join、currentColor
 * - 入场节奏 = draw-on：`stroke-dasharray="L"` + `stroke-dashoffset` 由 L 收到 0
 * - 首个 path 直接写 `values="L;0"`（无初始 offset 属性）
 * - 后续 path 写 `stroke-dashoffset="L"` + `begin` + `to="0"`
 * - twotone 主体：`fill="currentColor" fill-opacity="0"`，末端把 fill-opacity 动画到 .3
 *
 * 因此每一枚图标在挂载时会自动"画"出来，无需 JS 驱动。
 */
export function defineIcon(body: string): IconifyIcon {
  return { width: 24, height: 24, body }
}
