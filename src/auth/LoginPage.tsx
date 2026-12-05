import { useEffect, useRef, useState } from 'react'
import type { CSSProperties, FormEvent, PointerEvent as ReactPointerEvent } from 'react'
import { Icon } from '@iconify/react'
import type { Account } from '../types'
import { roleNames } from '../auth'
import { resolveIcon, type IconName } from '../icons'
import { playIconDraw, replayIconDraw } from '../icons/motion'

/** 图标统一走登记表：与 Vue 端同一份 line-md 自绘图标，登录页与主站规格不会漂移。 */
function AppIcon({ name, size = 20, stroke = 2, className }: { name: IconName; size?: number; stroke?: number; className?: string }) {
  const svg = useRef<SVGSVGElement>(null)
  // SMIL 的 begin 挂在文档时间轴上：组件晚挂载时动画已经"放完"。
  // 挂载时把该 svg 的时间轴归零，让每一枚图标出现时都重新自绘一遍。
  useEffect(() => { playIconDraw(svg.current) }, [name])
  // 点击重绘：图标很少是点击目标（目标是包着它的按钮 / 标签），
  // 所以监听最近的交互祖先，点一下就把这一枚重画一次，不常驻播放。
  useEffect(() => {
    const host = svg.current?.closest<HTMLElement>('button, a, label, [role="tab"], [role="button"]')
    if (!host) return
    const replay = () => replayIconDraw(svg.current)
    host.addEventListener('click', replay)
    return () => host.removeEventListener('click', replay)
  }, [name])
  return <Icon ref={svg} icon={resolveIcon(name, stroke)} mode="svg" width={size} height={size} className={className} data-icon={name} aria-hidden="true" />
}

export interface LoginProps {
  initialRole: Account['role']
  adminAccount: boolean
  busy: boolean
  serviceError: string
  retry: () => void
  enterGuest: (role: Account['role']) => Promise<void>
  enterReview?: () => Promise<{ ok: boolean; message: string }>
  authenticate: (username: string, password: string, role: Account['role'], displayName?: string) => Promise<{ ok: boolean; message: string }>
}

const roles: { id: Account['role']; label: string; icon: IconName }[] = [
  { id: 'CUSTOMER', label: '顾客', icon: 'shoppingBag' },
  { id: 'MERCHANT', label: '商家', icon: 'store' },
  { id: 'ADMIN', label: '管理员', icon: 'shieldCheck' },
]

const proofs = [
  { value: '附近', label: '发现小店' },
  { value: '今日', label: '新鲜余量' },
  { value: '自提', label: '到店领取' },
]

export default function LoginPage({ initialRole, adminAccount, busy, serviceError, retry, authenticate, enterGuest, enterReview }: LoginProps) {
  const [role, setRole] = useState(initialRole)
  const [register, setRegister] = useState(false)
  const [reveal, setReveal] = useState(false)
  const [error, setError] = useState('')
  const [form, setForm] = useState({ username: '', password: '', displayName: '', confirmation: '' })
  const [submitting, setSubmitting] = useState(false)
  const shell = useRef<HTMLDivElement>(null)
  const picker = useRef<HTMLFieldSetElement>(null)
  /* 手势状态放在 ref 里：指针每动一次都改 DOM 上的 --role-pos，不走 React 重渲染。 */
  const pickerDrag = useRef<{ id: number; startX: number; startY: number; axis: 'none' | 'x' | 'y'; moved: boolean } | null>(null)
  const suppressClick = useRef(false)
  const [pickerDragging, setPickerDragging] = useState(false)
  const locked = busy || submitting
  const review = role === 'ADMIN' ? enterReview : undefined
  const adminDemo = role === 'ADMIN' && !adminAccount && !review
  const roleIndex = Math.max(0, roles.findIndex(item => item.id === role))

  // 纸面是纯色：没有跟随指针的光斑，所以不需要 pointermove 监听。

  const title = role === 'ADMIN' ? '管理员入口' : register ? '初次见面' : '好食在等你'
  const field = (key: keyof typeof form, value: string) => setForm(current => ({ ...current, [key]: value }))
  function resetMode(nextRole: Account['role'], nextRegister: boolean) {
    if (nextRole === 'ADMIN' && !adminAccount && !enterReview) {
      void enterGuest('ADMIN')
      return
    }
    setRole(nextRole); setRegister(nextRole === 'ADMIN' ? false : nextRegister)
    setForm(current => ({ ...current, password: '', confirmation: '' })); setReveal(false); setError('')
  }
  /* ---- 身份选择器：与 LiquidTabs 同一套手感 ----
     8px 起拖、轴向优先（纵向留给页面滚动）、拖动中透镜跟手并横向胀开、
     松手按落点最近的一格吸附。拖拽期间不预选，只有松手才切换身份。 */
  function roleAtPoint(clientX: number): number {
    const labels = picker.current?.querySelectorAll<HTMLElement>('label')
    if (!labels?.length) return roleIndex
    let best = roleIndex
    let bestDistance = Infinity
    labels.forEach((label, index) => {
      const box = label.getBoundingClientRect()
      const distance = Math.abs(clientX - (box.left + box.width / 2))
      if (distance < bestDistance) { bestDistance = distance; best = index }
    })
    return best
  }
  /** 指针横向位置 → 小数格位（0..2），两端留 0.32 阻尼 */
  function rolePosAt(clientX: number) {
    const labels = picker.current?.querySelectorAll<HTMLElement>('label')
    if (!labels?.length) return roleIndex
    const first = labels[0].getBoundingClientRect()
    const slot = first.width + 4
    const raw = (clientX - (first.left + first.width / 2)) / slot
    const last = labels.length - 1
    if (raw < 0) return raw * 0.32
    if (raw > last) return last + (raw - last) * 0.32
    return raw
  }
  function paintRole(pos: number) {
    const el = picker.current
    if (!el) return
    el.style.setProperty('--role-pos', pos.toFixed(3))
    el.style.setProperty('--role-scale', (1 + Math.abs(pos - Math.round(pos)) * 0.34).toFixed(3))
  }
  function pickerDown(event: ReactPointerEvent<HTMLFieldSetElement>) {
    if (locked) return
    if (event.pointerType === 'mouse' && event.button !== 0) return
    if (!event.isPrimary) return
    suppressClick.current = false
    pickerDrag.current = { id: event.pointerId, startX: event.clientX, startY: event.clientY, axis: 'none', moved: false }
  }
  function pickerMove(event: ReactPointerEvent<HTMLFieldSetElement>) {
    const current = pickerDrag.current
    if (!current || current.id !== event.pointerId) return
    if (event.pointerType === 'mouse' && event.buttons === 0) { pickerUp(event); return }
    const dx = event.clientX - current.startX
    const dy = event.clientY - current.startY
    if (current.axis === 'none') {
      if (Math.abs(dx) < 8 && Math.abs(dy) < 8) return
      // 纵向是页面滚动，不抢
      current.axis = Math.abs(dy) > Math.abs(dx) * 1.2 ? 'y' : 'x'
      if (current.axis === 'y') { endPicker(); return }
      current.moved = true
      setPickerDragging(true)
      try { event.currentTarget.setPointerCapture?.(event.pointerId) } catch { /* 指针已失效 */ }
    }
    if (current.axis !== 'x') return
    paintRole(rolePosAt(event.clientX))
  }
  function endPicker() {
    const current = pickerDrag.current
    if (current) { try { picker.current?.releasePointerCapture?.(current.id) } catch { /* 指针已失效 */ } }
    pickerDrag.current = null
    setPickerDragging(false)
    // 等 React 把 .is-dragging 摘掉、transform 过渡重新生效之后，再撤掉跟手的位置，
    // 透镜才会从松手处弹回选中格，而不是硬跳。（隔两帧，确保样式已提交）
    const el = picker.current
    if (el) requestAnimationFrame(() => requestAnimationFrame(() => {
      el.style.removeProperty('--role-pos'); el.style.removeProperty('--role-scale')
    }))
  }
  function pickerUp(event: ReactPointerEvent<HTMLFieldSetElement>) {
    const current = pickerDrag.current
    if (!current || current.id !== event.pointerId) return
    const wasDragging = current.moved
    const target = wasDragging && event.type !== 'pointercancel' ? roleAtPoint(event.clientX) : roleIndex
    endPicker()
    if (!wasDragging) return
    // 拖完紧跟着的那次 click 必须拦掉，否则 label 会把身份弹回起点
    suppressClick.current = true
    window.setTimeout(() => { suppressClick.current = false }, 0)
    if (target !== roleIndex) resetMode(roles[target].id, register)
  }
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); if (locked) return
    if (adminDemo) { await enterGuest('ADMIN'); return }
    setError('')
    if (register && form.password !== form.confirmation) { setError('两次输入的密码不一致'); return }
    setSubmitting(true)
    try {
      const result = review
        ? await review()
        : await authenticate(form.username.trim(), form.password, role, register ? form.displayName.trim() : undefined)
      if (!result.ok) setError(result.message)
    } catch { setError('暂时无法连接，请稍后重试') }
    finally { setSubmitting(false) }
  }

  return (
    <main className="auth-page" id="main-content" data-role={role.toLowerCase()} style={{ '--role-index': roleIndex } as CSSProperties}>
      <div ref={shell} className="auth-shell">
        {/* 左：品牌陈述。信息密度低、留白大，是这一页的"封面"。
            纸面保持一整块纯色 —— 不放纹样、不放光晕。 */}
        <aside className="auth-story" aria-hidden="true">
          <div className="auth-story-copy">
            <p className="auth-eyebrow"><i />每日余量 · 到店自提</p>
            <h1>今天的好味道，<br />不该被扔掉<span className="auth-period">。</span></h1>
            <p className="auth-lede">附近小店每天把没卖完的好食留给你。价格更轻，味道不变。</p>
          </div>
          <ul className="auth-proof">
            {proofs.map(item => (
              <li key={item.label}>
                <strong>{item.value}</strong>
                <span>{item.label}</span>
              </li>
            ))}
          </ul>
        </aside>

        {/* 右：表单。视觉克制，所有注意力给输入框与主按钮。 */}
        <section className="auth-panel">
          <a className="auth-brand-row" href="/login" aria-label="拾惠登录">
            <span className="brand-mark"><svg viewBox="0 0 42 42" aria-hidden="true"><path d="M10 26c3 2 7 2 11-1 4-4 5-10 2-12-3-2-7 0-8 4-1 4 1 8 5 10 3 2 8 1 12-3M9 32c8 2 17 2 25-2" fill="none" stroke="currentColor" strokeWidth="3" strokeLinecap="round" /></svg></span>
            <span className="brand-type"><strong>拾惠</strong><small>每日余量好食</small></span>
          </a>

          <div className="auth-form-heading">
            <h2 id="auth-title">{title}</h2>
            {role !== 'ADMIN' && (
              <button className="auth-mode-switch" type="button" disabled={locked} onClick={() => resetMode(role, !register)}>
                {register ? '返回登录' : '注册账号'}
                <AppIcon name="arrowRight" size={15} />
              </button>
            )}
          </div>

          <fieldset
            ref={picker}
            className={`auth-role-picker${pickerDragging ? ' is-dragging' : ''}`}
            disabled={locked}
            onPointerDown={pickerDown}
            onPointerMove={pickerMove}
            onPointerUp={pickerUp}
            onPointerCancel={pickerUp}
            onClickCapture={event => {
              if (!suppressClick.current) return
              event.preventDefault(); event.stopPropagation()
            }}
          >
            <legend className="sr-only">选择登录身份</legend>
            <span className="auth-role-lens" aria-hidden="true" />
            {roles.map(item => (
              <label key={item.id} className={role === item.id ? 'selected' : ''}>
                <input type="radio" name="role" value={item.id} checked={role === item.id} onChange={() => resetMode(item.id, register)} />
                <AppIcon name={item.icon} size={17} stroke={1.8} />
                <span>{item.label}</span>
              </label>
            ))}
          </fieldset>

          {serviceError && !error && (
            <div className="auth-error" role="alert">
              <AppIcon name="alert" size={16} /><span>{serviceError}</span>
              <button type="button" onClick={retry}>重试</button>
            </div>
          )}

          <form className="entry-form" aria-busy={locked} onSubmit={submit}>
            <fieldset disabled={locked}>
              {register && (
                <label className="field-label" htmlFor="auth-display-name">称呼
                  <input id="auth-display-name" name="displayName" autoComplete="nickname" required maxLength={40} placeholder="怎么称呼你" value={form.displayName} onChange={e => field('displayName', e.target.value)} />
                </label>
              )}
              {!review && !adminDemo && <><label className="field-label" htmlFor="auth-username">账号
                <input id="auth-username" name="username" autoComplete="username" autoCapitalize="none" spellCheck={false} required pattern="[a-zA-Z0-9_]{3,32}" minLength={3} maxLength={32} placeholder={register ? '3—32 位字母、数字或下划线' : '输入你的账号'} title="3 至 32 位字母、数字或下划线" value={form.username} onChange={e => field('username', e.target.value)} />
              </label>
              <div className="field-label">
                <label htmlFor="auth-password">密码</label>
                <div className="password-field">
                  <input id="auth-password" name="password" type={reveal ? 'text' : 'password'} autoComplete={register ? 'new-password' : 'current-password'} required minLength={8} maxLength={72} placeholder={register ? '至少 8 位字符' : '输入你的密码'} aria-describedby={error ? 'auth-error' : undefined} value={form.password} onChange={e => field('password', e.target.value)} />
                  <button type="button" aria-label={reveal ? '隐藏密码' : '显示密码'} aria-pressed={reveal} onPointerDown={e => e.preventDefault()} onClick={() => setReveal(!reveal)}>
                    {reveal ? <AppIcon name="eyeOff" size={19} /> : <AppIcon name="eye" size={19} />}
                  </button>
                </div>
              </div></>}
              {register && (
                <label className="field-label" htmlFor="auth-confirmation">确认密码
                  <input id="auth-confirmation" name="confirmation" type="password" autoComplete="new-password" required minLength={8} maxLength={72} placeholder="再输入一次密码" value={form.confirmation} onChange={e => field('confirmation', e.target.value)} />
                </label>
              )}
              {error && <p id="auth-error" className="auth-error" role="alert"><AppIcon name="alert" size={16} /><span>{error}</span></p>}
              <button className="button button-primary auth-submit" type="submit">
                <span className="auth-submit-label">
                  {locked && <AppIcon name="loader" size={18} />}
                  {locked ? '正在验证' : review || adminDemo ? '进入管理员端' : register ? `注册${roleNames[role]}账号` : '登录拾惠'}
                </span>
                {!locked && <AppIcon name="arrowRight" size={18} />}
              </button>
            </fieldset>
          </form>

          {!register && role !== 'ADMIN' && <button type="button" className="button auth-guest" disabled={locked} onClick={() => void enterGuest(role)}>以{roleNames[role]}游客身份体验</button>}
          {register && role === 'MERCHANT' && <p className="entry-footnote">注册后完善门店资料，审核通过即可开店。</p>}
          {!register && role === 'CUSTOMER' && <p className="entry-footnote">还没有账号？<button type="button" className="auth-inline-link" onClick={() => resetMode(role, true)}>用一分钟注册</button></p>}
        </section>
      </div>
    </main>
  )
}
