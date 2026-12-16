const dayFormat = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Shanghai' })

export function shanghaiKey(offsetDays = 0, now = Date.now()) {
  return dayFormat.format(new Date(now + offsetDays * 86_400_000))
}

function shanghaiParts(date: Date) {
  const parts = new Intl.DateTimeFormat('zh-CN', {
    timeZone: 'Asia/Shanghai', month: 'numeric', day: 'numeric', weekday: 'short',
  }).formatToParts(date)
  const pick = (type: string) => parts.find((part) => part.type === type)?.value ?? ''
  return { month: pick('month'), day: pick('day'), weekday: pick('weekday') }
}

/** `2026-12-31` → `今天` / `明天` / `后天` / `12月31日 周四` */
export function formatPickupDate(value: string) {
  const key = value.slice(0, 10)
  if (!/^\d{4}-\d{2}-\d{2}$/.test(key)) return value
  if (key === shanghaiKey(0)) return '今天'
  if (key === shanghaiKey(1)) return '明天'
  if (key === shanghaiKey(2)) return '后天'
  const date = new Date(`${key}T00:00:00+08:00`)
  if (Number.isNaN(date.getTime())) return value
  const { month, day, weekday } = shanghaiParts(date)
  return `${month}月${day}日 ${weekday}`
}

/** `2026-11-25T14:03:00` → `11月25日 14:03`；只有日期时退回日期格式 */
export function formatDateTime(value: string) {
  const match = /^(\d{4})-(\d{2})-(\d{2})(?:[T ](\d{2}):(\d{2}))?/.exec(value)
  if (!match) return value
  const [, , month, day, hour, minute] = match
  if (!hour || !minute) return formatPickupDate(value)
  return `${Number(month)}月${Number(day)}日 ${hour}:${minute}`
}
