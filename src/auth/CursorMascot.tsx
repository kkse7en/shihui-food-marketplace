/* Direction selection adapted from page-mascot.
MIT License

Copyright (c) 2026 Kamran Ahmed <https://kamran.fyi>

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
*/
import { useEffect, useRef, useState } from 'react'

const CLOCKWISE = [5, 8, 7, 6, 3, 0, 1, 2] as const
const SECTOR = Math.PI / 4
const HYSTERESIS = .12
const wrap = (angle: number) => Math.atan2(Math.sin(angle), Math.cos(angle))

// Use actual pointer input: an embedded browser can report touch capabilities
// while a mouse is attached. Keep page-mascot's aligned 3 x 3 atlas format.
export default function CursorMascot({ directions, size, className, label, attentive }: {
  directions: string; size: number; className: string; label: string; attentive: boolean
}) {
  const button = useRef<HTMLButtonElement>(null)
  const [direction, setDirection] = useState<number | null>(null)
  useEffect(() => {
    let pointer: { x: number; y: number } | null = null
    let sector = -1
    let frame = 0
    const aim = () => {
      frame = 0
      if (!pointer || !button.current) return
      const box = button.current.getBoundingClientRect()
      const dx = pointer.x - box.left - box.width / 2
      const dy = pointer.y - box.top - box.height / 2
      if (Math.hypot(dx, dy) < Math.min(70, box.width * .22)) {
        sector = -1; setDirection(4); return
      }
      const angle = Math.atan2(dy, dx)
      if (sector !== -1 && Math.abs(wrap(angle - sector * SECTOR)) < SECTOR / 2 + HYSTERESIS) return
      sector = (Math.round(angle / SECTOR) + CLOCKWISE.length) % CLOCKWISE.length
      setDirection(CLOCKWISE[sector]!)
    }
    const schedule = () => { if (!frame) frame = requestAnimationFrame(aim) }
    const move = (event: MouseEvent | PointerEvent) => {
      if ('pointerType' in event && event.pointerType === 'touch') return
      if ('sourceCapabilities' in event && (event.sourceCapabilities as { firesTouchEvents?: boolean } | null)?.firesTouchEvents) return
      pointer = { x: event.clientX, y: event.clientY }; schedule()
    }
    const reset = () => {
      pointer = null; sector = -1; cancelAnimationFrame(frame); frame = 0; setDirection(null)
    }
    // Some embedded hosts forward mousemove without forwarding pointermove.
    window.addEventListener('pointermove', move, { passive: true })
    window.addEventListener('mousemove', move, { passive: true })
    window.addEventListener('scroll', schedule, { passive: true })
    window.addEventListener('resize', schedule, { passive: true })
    window.addEventListener('blur', reset)
    document.documentElement.addEventListener('pointerleave', reset)
    return () => {
      cancelAnimationFrame(frame)
      window.removeEventListener('pointermove', move)
      window.removeEventListener('mousemove', move)
      window.removeEventListener('scroll', schedule)
      window.removeEventListener('resize', schedule)
      window.removeEventListener('blur', reset)
      document.documentElement.removeEventListener('pointerleave', reset)
    }
  }, [])
  const cell = direction ?? (attentive ? 7 : 4)
  return <button ref={button} type="button" aria-label={`和${label}打招呼`} className={className} data-direction={cell}
    style={{ position: 'relative', display: 'block', flexShrink: 0, width: size, height: size, padding: 0, border: 0, background: 'transparent', appearance: 'none', cursor: 'pointer', userSelect: 'none' }}>
    <span style={{ position: 'relative', display: 'block', width: '100%', height: '100%' }}>
      <span style={{ position: 'absolute', inset: 0, backgroundImage: `url(${directions})`, backgroundSize: '300% 300%', backgroundRepeat: 'no-repeat', backgroundPosition: `${cell % 3 * 50}% ${Math.floor(cell / 3) * 50}%` }} />
    </span>
  </button>
}
