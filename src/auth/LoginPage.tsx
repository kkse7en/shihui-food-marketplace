import { useState } from 'react'
import type { FormEvent } from 'react'
import { ArrowRight, Eye, EyeOff, LoaderCircle, ShieldCheck, ShoppingBag, Store, CircleAlert } from 'lucide-react'
import FoodScene from './FoodScene'
import type { Account } from '../types'
import { roleNames } from '../auth'

export interface LoginProps {
  initialRole: Account['role']
  busy: boolean
  serviceError: string
  retry: () => void
  authenticate: (username: string, password: string, role: Account['role'], displayName?: string) => Promise<{ ok: boolean; message: string }>
}
const roles = [{ id: 'CUSTOMER', label: '顾客', icon: ShoppingBag }, { id: 'MERCHANT', label: '商家', icon: Store }, { id: 'ADMIN', label: '管理员', icon: ShieldCheck }] as const

export default function LoginPage({ initialRole, busy, serviceError, retry, authenticate }: LoginProps) {
  const [role, setRole] = useState(initialRole)
  const [register, setRegister] = useState(false)
  const [reveal, setReveal] = useState(false)
  const [focus, setFocus] = useState('')
  const [error, setError] = useState('')
  const [form, setForm] = useState({ username: '', password: '', displayName: '', confirmation: '' })
  const [submitting, setSubmitting] = useState(false)
  const locked = busy || submitting
  const privacy = focus === 'password' || focus === 'confirmation' || reveal
  const title = role === 'ADMIN' ? '管理员登录' : register ? '初次见面' : '好食在等你'
  const field = (key: keyof typeof form, value: string) => setForm(current => ({ ...current, [key]: value }))
  function resetMode(nextRole: Account['role'], nextRegister: boolean) {
    setRole(nextRole); setRegister(nextRole === 'ADMIN' ? false : nextRegister)
    setForm(current => ({ ...current, password: '', confirmation: '' })); setReveal(false); setFocus(''); setError('')
  }
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); if (locked) return
    setError('')
    if (register && form.password !== form.confirmation) { setError('两次输入的密码不一致'); return }
    setSubmitting(true)
    try {
      const result = await authenticate(form.username.trim(), form.password, role, register ? form.displayName.trim() : undefined)
      if (!result.ok) setError(result.message)
    } catch { setError('暂时无法连接，请稍后重试') }
    finally { setSubmitting(false) }
  }
  return (
    <main className="auth-page" id="main-content">
      <header className="auth-brand-row">
        <a className="brand-lockup" href="/login" aria-label="拾惠登录"><span className="brand-mark"><svg viewBox="0 0 42 42" aria-hidden="true"><path d="M10 26c3 2 7 2 11-1 4-4 5-10 2-12-3-2-7 0-8 4-1 4 1 8 5 10 3 2 8 1 12-3M9 32c8 2 17 2 25-2" fill="none" stroke="currentColor" strokeWidth="3" strokeLinecap="round" /></svg></span><span className="brand-type"><strong>拾惠</strong></span></a>
      </header>
      <div className="auth-layout tw:grid tw:place-items-center">
        <div className="auth-entry">
          <FoodScene privacy={privacy} attentive={focus === 'username' || focus === 'displayName'} />
          <section className="auth-form-panel" aria-labelledby="auth-title">
            <div className="auth-form-heading tw:flex tw:items-center tw:justify-between"><h1 id="auth-title" aria-label={`${title}。`}><span className="marker-word marker-mint">{title}</span><span className="masthead-dot">。</span></h1>{role !== 'ADMIN' && <button className="auth-mode-switch" type="button" disabled={locked} onClick={() => resetMode(role, !register)}>{register ? '返回登录' : '注册账号'}<ArrowRight size={16} /></button>}</div>
            <fieldset className="auth-role-picker tw:grid tw:grid-cols-3" disabled={locked}><legend className="sr-only">选择登录身份</legend>{roles.map(item => <label key={item.id} className={role === item.id ? 'selected' : ''}><input type="radio" name="role" value={item.id} checked={role === item.id} onChange={() => resetMode(item.id, register)} /><item.icon size={18} strokeWidth={1.8} /><span>{item.label}</span></label>)}</fieldset>
            {role === 'ADMIN' && <p className="admin-entry-note"><ShieldCheck size={16} />仅限平台预设账号</p>}
            {serviceError && !error && <div className="auth-error" role="alert"><CircleAlert size={17} /><span>{serviceError}</span><button type="button" onClick={retry}>重试</button></div>}
            <form className="entry-form" aria-busy={locked} onSubmit={submit} onBlur={e => { if (!(e.relatedTarget instanceof Node) || !e.currentTarget.contains(e.relatedTarget)) setFocus('') }}>
              <fieldset disabled={locked}>
                {register && <label className="field-label" htmlFor="auth-display-name">称呼<input id="auth-display-name" name="displayName" autoComplete="nickname" required maxLength={40} placeholder="怎么称呼你" value={form.displayName} onChange={e => field('displayName', e.target.value)} onFocus={() => setFocus('displayName')} /></label>}
                <label className="field-label" htmlFor="auth-username">账号<input id="auth-username" name="username" autoComplete="username" autoCapitalize="none" spellCheck={false} required pattern="[a-zA-Z0-9_]{3,32}" minLength={3} maxLength={32} placeholder={register ? '3—32 位字母、数字或下划线' : '输入你的账号'} title="3 至 32 位字母、数字或下划线" value={form.username} onChange={e => field('username', e.target.value)} onFocus={() => setFocus('username')} /></label>
                <div className="field-label"><label htmlFor="auth-password">密码</label><div className="password-field"><input id="auth-password" name="password" type={reveal ? 'text' : 'password'} autoComplete={register ? 'new-password' : 'current-password'} required minLength={8} maxLength={72} placeholder={register ? '至少 8 位字符' : '输入你的密码'} aria-describedby={error ? 'auth-error' : undefined} value={form.password} onChange={e => field('password', e.target.value)} onFocus={() => setFocus('password')} /><button type="button" aria-label={reveal ? '隐藏密码' : '显示密码'} aria-pressed={reveal} onPointerDown={e => e.preventDefault()} onFocus={() => setFocus('password')} onClick={() => setReveal(!reveal)}>{reveal ? <EyeOff size={20} /> : <Eye size={20} />}</button></div></div>
                {register && <label className="field-label" htmlFor="auth-confirmation">确认密码<input id="auth-confirmation" name="confirmation" type="password" autoComplete="new-password" required minLength={8} maxLength={72} placeholder="再输入一次密码" value={form.confirmation} onChange={e => field('confirmation', e.target.value)} onFocus={() => setFocus('confirmation')} /></label>}
                {error && <p id="auth-error" className="auth-error" role="alert"><CircleAlert size={17} /><span>{error}</span></p>}
                <button className="button button-primary auth-submit tw:w-full" type="submit" onFocus={() => setFocus('')}><span className="tw:flex tw:items-center tw:gap-2">{locked && <LoaderCircle className="spin" size={19} />}{locked ? '正在验证' : register ? `注册${roleNames[role]}账号` : '登录拾惠'}</span>{!locked && <ArrowRight size={19} />}</button>
              </fieldset>
            </form>
            {register && role === 'MERCHANT' && <p className="entry-footnote">注册后完善门店资料，审核通过即可开店。</p>}
          </section>
        </div>
      </div>
    </main>
  )
}
