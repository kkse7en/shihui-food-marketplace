import type { IconifyIcon } from '@iconify/vue'

/* --------------------------------------------------------------------------
   图标登记表 · Icon registry
   --------------------------------------------------------------------------
   全部图标都是「挂载即自绘」的 line-md 风格 SMIL 图标：
   - 官方图标走 `@iconify-icons/line-md/<name>` 子路径导入（可 tree-shake）
   - 官方缺的由 `./custom/*` 手写补齐，规格与官方完全一致
   - 传给 `<Icon :icon>` 的是图标对象而非名字 → 不触发任何网络请求

   因此模板里只需要写一个稳定的键名，尺寸 / 描边 / 颜色全部由外层控制。
   -------------------------------------------------------------------------- */

import arrowRight from '@iconify-icons/line-md/arrow-right'
import arrowLeft from '@iconify-icons/line-md/arrow-left'
import chevronDown from '@iconify-icons/line-md/chevron-down'
import chevronLeft from '@iconify-icons/line-md/chevron-left'
import chevronRight from '@iconify-icons/line-md/chevron-right'
import { defineIcon } from './define'
import logOut from '@iconify-icons/line-md/log-out'
import logIn from '@iconify-icons/line-md/log-in'
import loader from '@iconify-icons/line-md/loading-twotone-loop'
import menu from '@iconify-icons/line-md/menu'
import close from '@iconify-icons/line-md/close'
import confirm from '@iconify-icons/line-md/confirm'
import confirmCircle from '@iconify-icons/line-md/confirm-circle-twotone'
import checkAll from '@iconify-icons/line-md/check-all'
import alert from '@iconify-icons/line-md/alert-circle-twotone'
import search from '@iconify-icons/line-md/search-twotone'
import trash from '@iconify-icons/line-md/trash'
import minus from '@iconify-icons/line-md/minus'
import plus from '@iconify-icons/line-md/plus'
import mapPin from '@iconify-icons/line-md/map-marker'
import phone from '@iconify-icons/line-md/phone-twotone'
import navigation from '@iconify-icons/line-md/my-location-twotone'
import clipboardCheck from '@iconify-icons/line-md/clipboard-check-twotone'
import folder from '@iconify-icons/line-md/folder-twotone'
import filter from '@iconify-icons/line-md/filter-twotone'
import grid3 from '@iconify-icons/line-md/grid-3'
import list3 from '@iconify-icons/line-md/list-3'

import shoppingBag from './custom/shopping-bag'
import store from './custom/store'
import shieldCheck from './custom/shield-check'
import clock from './custom/clock'
import copy from './custom/copy'
import eye from './custom/eye'
import eyeOff from './custom/eye-off'
import lock from './custom/lock-keyhole'
import packageCheck from './custom/package-check'
import refresh from './custom/refresh'
import sliders from './custom/sliders'
import arrowUpRight from './custom/arrow-up-right'

const bell = defineIcon('<path d="M10 20a2 2 0 0 0 4 0M12 3v2" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/><path d="M4 19v-1l2-2v-5a6 6 0 0 1 12 0v5l2 2v1Z" fill="currentColor" fill-opacity=".3" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>')
const heartPath = 'M20.8 5.8a5 5 0 0 0-7.1 0L12 7.5l-1.7-1.7a5 5 0 0 0-7.1 7.1l8.1 8a1 1 0 0 0 1.4 0l8.1-8a5 5 0 0 0 0-7.1Z'
const heart = defineIcon(`<g transform="translate(12 12)"><g><animateTransform attributeName="transform" type="scale" values=".84;1.14;.96;1" keyTimes="0;.38;.68;1" dur=".48s"/><path transform="translate(-12 -12)" d="${heartPath}" fill="currentColor"/></g></g>`)
const heartFilled = heart
const person = defineIcon('<g fill="currentColor"><circle cx="12" cy="7" r="4"><animateTransform attributeName="transform" type="translate" values="0 0;0 -2;0 .4;0 0" keyTimes="0;.32;.72;1" dur=".46s"/></circle><path d="M4 21v-2a6 6 0 0 1 6-6h4a6 6 0 0 1 6 6v2a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1Z"/></g>')

export const icons = {
  /* 方向 */
  arrowRight,
  arrowLeft,
  arrowUpRight,
  chevronDown,
  chevronLeft,
  chevronRight,
  /* 状态 / 反馈 */
  bell,
  heart,
  heartFilled,
  person,
  loader,
  menu,
  close,
  confirm,
  confirmCircle,
  checkAll,
  alert,
  search,
  /* 操作 */
  trash,
  minus,
  plus,
  copy,
  refresh,
  filter,
  sliders,
  /* 视图切换 */
  grid3,
  list3,
  /* 场景 */
  mapPin,
  phone,
  navigation,
  clipboardCheck,
  folder,
  logOut,
  logIn,
  lock,
  eye,
  eyeOff,
  /* 品牌 */
  shoppingBag,
  store,
  shieldCheck,
  clock,
  packageCheck,
} satisfies Record<string, IconifyIcon>

export type IconName = keyof typeof icons

/* 描边微调：line-md 的描边写死在 path 上，需要更细的线条时直接改写数值。
   结果按 (图标, 描边) 缓存，同一组合只算一次。 */
const strokeCache = new Map<string, IconifyIcon>()

export function resolveIcon(name: IconName, stroke = 2): IconifyIcon {
  const base = icons[name]
  if (stroke === 2) return base
  const key = `${name}:${stroke}`
  const hit = strokeCache.get(key)
  if (hit) return hit
  const next: IconifyIcon = {
    ...base,
    body: base.body.split('stroke-width="2"').join(`stroke-width="${stroke}"`),
  }
  strokeCache.set(key, next)
  return next
}
