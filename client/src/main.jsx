import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './App.css'
import './liquidGlass.css'
import App from './App.jsx'
import { isNativeAndroid } from './nativeAudio'

const apkVer = import.meta.env.VITE_APP_VERSION_CODE
if (isNativeAndroid() && apkVer) {
  const origFetch = window.fetch.bind(window)
  window.fetch = (input, init = {}) => {
    const headers = new Headers(init.headers || (input instanceof Request ? input.headers : undefined) || {})
    if (!headers.has('X-App-Version')) {
      headers.set('X-App-Version', String(apkVer))
    }
    return origFetch(input, { ...init, headers })
  }
}

const LG_SELECTOR = 'button, .header-btn, .cta-btn, .back-btn, .submit-btn, .topbar-icon-btn, .topbar-search-btn, .topbar-account-pill, .np-icon-btn, .np-close, .np-btn-sm, .np-btn-md, .np-btn-play, .np-vol-btn, .np-vol-popup, .np-sleep-sheet, .np-sleep-chip, .np-sleep-step, .np-sleep-save, .np-sleep-off, .np-sleep-back, .rx-track-sheet, .hero-slideshow, .hero-play-btn, .hero-like-btn, .hero-nav-btn, .collection-back-btn, .collection-play-btn, .collection-pill-btn, .refresh-btn, .suggest-bar-btn'
let lgRaf = 0
const updateLiquidRefraction = (clientX, clientY, target) => {
  const btn = target && target.closest ? target.closest(LG_SELECTOR) : null
  if (!btn || lgRaf) return
  lgRaf = requestAnimationFrame(() => {
    lgRaf = 0
    const rect = btn.getBoundingClientRect()
    if (!rect.width || !rect.height) return
    const x = Math.max(0, Math.min(100, ((clientX - rect.left) / rect.width) * 100))
    const y = Math.max(0, Math.min(100, ((clientY - rect.top) / rect.height) * 100))
    btn.style.setProperty('--lg-x', `${x.toFixed(1)}%`)
    btn.style.setProperty('--lg-y', `${y.toFixed(1)}%`)
  })
}
if (typeof window !== 'undefined') {
  window.addEventListener('pointermove', (e) => updateLiquidRefraction(e.clientX, e.clientY, e.target), { passive: true })
  window.addEventListener('pointerdown', (e) => updateLiquidRefraction(e.clientX, e.clientY, e.target), { passive: true })
}

createRoot(document.getElementById('root')).render(
  <StrictMode><App /></StrictMode>
)
