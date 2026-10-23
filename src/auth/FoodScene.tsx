import { useEffect, useRef, useState } from 'react'
import type { CSSProperties } from 'react'
import CursorMascot from './CursorMascot'
import mascotAssets from './mascot-assets.json'

const foods = [
  { kind: 'toast', name: '吐司小方', mood: 'delighted', cell: 8, announcement: '吐司小方开心地跳了一下。' },
  { kind: 'baguette', name: '法棍阿长', mood: 'angry', cell: 7, announcement: '法棍阿长皱了皱眉。' },
  { kind: 'croissant', name: '牛角弯弯', mood: 'unimpressed', cell: 6, announcement: '牛角弯弯嫌弃地看了你一眼。' },
  { kind: 'bagel', name: '贝果小圆', mood: 'surprised', cell: 3, announcement: '贝果小圆吃惊地睁大眼睛。' },
] as const

type Food = typeof foods[number]
const responses: Record<Food['kind'], Keyframe[]> = {
  toast: [{ transform: 'translateY(0) scale(1)' }, { transform: 'translateY(-9px) scale(1.04, .97)', offset: .35 }, { transform: 'translateY(0) scale(.99, 1.02)', offset: .75 }, { transform: 'translateY(0) scale(1)' }],
  baguette: [{ transform: 'rotate(0)' }, { transform: 'rotate(-3deg)', offset: .2 }, { transform: 'rotate(3deg)', offset: .4 }, { transform: 'rotate(-2deg)', offset: .6 }, { transform: 'rotate(0)' }],
  croissant: [{ transform: 'translateX(0) rotate(0)' }, { transform: 'translateX(-4px) rotate(-6deg)', offset: .35 }, { transform: 'translateX(-4px) rotate(-6deg)', offset: .65 }, { transform: 'translateX(0) rotate(0)' }],
  bagel: [{ transform: 'scale(1)' }, { transform: 'translateY(-5px) scale(.95, 1.04)', offset: .25 }, { transform: 'translateY(1px) scale(1.025, .98)', offset: .55 }, { transform: 'scale(1)' }],
}

function FoodCharacter({ kind, name, mood, cell, announcement, index, privacy, attentive, reduced, greet }: Food & {
  index: number; privacy: boolean; attentive: boolean; reduced: boolean; greet: (message: string) => void
}) {
  const [active, setActive] = useState(false)
  const mascotHost = useRef<HTMLDivElement>(null)
  const responseHost = useRef<HTMLDivElement>(null)
  const responseTimer = useRef(0)
  const responseAnimation = useRef<Animation | null>(null)
  useEffect(() => { mascotHost.current?.querySelector('button')?.setAttribute('aria-label', `和${name}打招呼`) }, [name])
  useEffect(() => () => { clearTimeout(responseTimer.current); responseAnimation.current?.cancel() }, [])
  useEffect(() => {
    if (!privacy) return
    clearTimeout(responseTimer.current); responseAnimation.current?.cancel(); setActive(false)
  }, [privacy])
  const react = () => {
    if (privacy) return
    clearTimeout(responseTimer.current); responseAnimation.current?.cancel()
    setActive(true); greet(announcement)
    if (!reduced) responseAnimation.current = responseHost.current?.animate(responses[kind], { duration: kind === 'croissant' ? 820 : 640, easing: 'cubic-bezier(.22,.61,.36,1)' }) ?? null
    responseTimer.current = window.setTimeout(() => setActive(false), 1100)
  }
  const reaction = privacy || active
  const reactionCell = privacy ? 5 : active ? cell : 0
  const position = reaction ? `${(reactionCell % 3) * 50}% ${Math.floor(reactionCell / 3) * 50}%` : '50% 50%'
  return (
    <div className={`food-character character-${kind} ${privacy ? 'is-private' : ''} ${active ? 'is-reacting' : ''} ${reduced ? 'is-reduced' : ''}`} data-kind={kind} data-reaction={privacy ? 'bashful' : active ? mood : 'none'} style={{ '--delay': `${index * 45}ms` } as CSSProperties}>
      <div className="character-motion">
        <div className="character-idle">
          <div ref={responseHost} className="character-response">
            <div ref={mascotHost} className="mascot-interactive" onClickCapture={event => { event.stopPropagation(); react() }} style={{ opacity: reaction ? 0 : 1 }}>
              <CursorMascot directions={mascotAssets[kind].directions} size={240} className="food-mascot" label={name} attentive={attentive} />
            </div>
            <div className="mascot-fixed sprite-frame" aria-hidden="true" style={{ backgroundImage: `url(${mascotAssets[kind][reaction ? 'reactions' : 'directions']})`, backgroundPosition: position, opacity: reaction ? 1 : 0 }} />
          </div>
        </div>
      </div>
    </div>
  )
}

export default function FoodScene({ privacy, attentive }: { privacy: boolean; attentive: boolean }) {
  const scene = useRef<HTMLDivElement>(null)
  const privateRef = useRef(privacy)
  const [reduced, setReduced] = useState(false)
  const [greeting, setGreeting] = useState('')
  privateRef.current = privacy
  useEffect(() => {
    const media = matchMedia('(prefers-reduced-motion: reduce)')
    const update = () => setReduced(media.matches)
    update(); media.addEventListener('change', update)
    return () => media.removeEventListener('change', update)
  }, [])
  useEffect(() => {
    const container = scene.current
    if (!container || reduced) return
    const characters = Array.from(container.querySelectorAll<HTMLElement>('.food-character'))
    const poses = characters.map(() => ({ x: 0, y: 0, r: 0, vx: 0, vy: 0, vr: 0 }))
    let pointer: { x: number; y: number } | null = null
    let frame = 0, lastTime = 0
    const render = (now: number) => {
      const dt = Math.min(2, lastTime ? (now - lastTime) / 16.67 : 1); lastTime = now
      let moving = false
      characters.forEach((el, i) => {
        const box = el.getBoundingClientRect()
        const dx = pointer ? pointer.x - box.x - box.width / 2 : 0
        const dy = pointer ? pointer.y - box.y - box.height * .4 : 0
        const hiding = privateRef.current
        const tx = hiding ? (i % 2 ? 3 : -3) : Math.max(-5, Math.min(5, dx / (95 + i * 8)))
        const ty = hiding ? -2 : Math.max(-2.5, Math.min(2.5, dy / 190))
        const tr = hiding ? (i % 2 ? 3 : -4) : Math.max(-4, Math.min(4, dx / (115 + i * 10)))
        const pose = poses[i]!
        for (const [key, v, target] of [['x', 'vx', tx], ['y', 'vy', ty], ['r', 'vr', tr]] as const) {
          pose[v] = (pose[v] + (target - pose[key]) * .095 * dt) * Math.pow(.68, dt)
          pose[key] += pose[v] * dt
          if (Math.abs(target - pose[key]) > .008 || Math.abs(pose[v]) > .008) moving = true
        }
        el.style.setProperty('--follow-x', `${pose.x.toFixed(3)}px`)
        el.style.setProperty('--follow-y', `${pose.y.toFixed(3)}px`)
        el.style.setProperty('--follow-r', `${pose.r.toFixed(3)}deg`)
      })
      if (moving) frame = requestAnimationFrame(render)
      else { frame = 0; lastTime = 0 }
    }
    const wake = () => { if (!frame) frame = requestAnimationFrame(render) }
    const move = (e: MouseEvent | PointerEvent) => {
      if ('pointerType' in e && e.pointerType === 'touch') return
      if ('sourceCapabilities' in e && (e.sourceCapabilities as { firesTouchEvents?: boolean } | null)?.firesTouchEvents) return
      pointer = { x: e.clientX, y: e.clientY }; wake()
    }
    const reset = () => { pointer = null; wake() }
    const observer = new MutationObserver(wake)
    observer.observe(container, { attributes: true, attributeFilter: ['data-private'] })
    window.addEventListener('pointermove', move, { passive: true })
    window.addEventListener('mousemove', move, { passive: true })
    window.addEventListener('scroll', wake, { passive: true })
    document.documentElement.addEventListener('pointerleave', reset)
    wake()
    return () => {
      cancelAnimationFrame(frame); observer.disconnect()
      window.removeEventListener('pointermove', move); window.removeEventListener('mousemove', move); window.removeEventListener('scroll', wake)
      document.documentElement.removeEventListener('pointerleave', reset)
      characters.forEach(el => ['--follow-x', '--follow-y', '--follow-r'].forEach(p => el.style.removeProperty(p)))
    }
  }, [reduced])
  return (
    <div ref={scene} className={`mascot-scene ${privacy ? 'scene-private' : ''}`} data-private={privacy} aria-label="拾惠面包小队">
      <div className="scene-halo" aria-hidden="true" />
      <div className="mascot-lineup">{foods.map((food, i) => <FoodCharacter key={food.kind} {...food} index={i} privacy={privacy} attentive={attentive} reduced={reduced} greet={setGreeting} />)}</div>
      <div className="scene-counter" aria-hidden="true" />
      <span className="sr-only" role="status" aria-live="polite">{privacy ? '小伙伴们移开了目光。' : greeting}</span>
    </div>
  )
}
