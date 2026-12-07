import { useState, useEffect, useRef } from 'react'
import { Search, X } from 'lucide-react'
import { apiFetch } from './api'

export default function SuggestBar({
  value,
  onChange,
  onSelect,
  placeholder,
  buttonLabel = 'Find',
  icon: Icon = Search,
  iconColor = '#71717a',
  suggestionSuffix = '',
}) {
  const [suggestions, setSuggestions] = useState([])
  const [open, setOpen] = useState(false)
  const suppressRef = useRef(false)
  const wrapRef = useRef(null)
  const cacheRef = useRef(new Map())
  const abortRef = useRef(null)

  useEffect(() => {
    const q = value.trim()
    if (!q || suppressRef.current) {
      abortRef.current?.abort()
      setSuggestions([])
      setOpen(false)
      return
    }
    const query = suggestionSuffix ? `${q} ${suggestionSuffix}` : q
    const cacheKey = query.toLowerCase()
    const cached = cacheRef.current.get(cacheKey)
    if (cached && Date.now() - cached.ts < 120000) {
      setSuggestions(cached.list)
      setOpen(cached.list.length > 0)
      return
    }
    const t = setTimeout(async () => {
      abortRef.current?.abort()
      const controller = new AbortController()
      abortRef.current = controller
      try {
        const res = await apiFetch(`/api/search-suggestions?q=${encodeURIComponent(query)}`, {
          signal: controller.signal,
        })
        if (!res.ok) return
        const data = await res.json()
        const list = Array.isArray(data.suggestions) ? data.suggestions.slice(0, 7) : []
        cacheRef.current.set(cacheKey, { list, ts: Date.now() })
        if (!suppressRef.current && list.length > 0) {
          setSuggestions(list)
          setOpen(true)
        } else {
          setSuggestions([])
          setOpen(false)
        }
      } catch (err) {
        if (err.name === 'AbortError') return
      }
    }, 80)
    return () => clearTimeout(t)
  }, [value, suggestionSuffix])

  useEffect(() => {
    const onOutside = (e) => {
      if (wrapRef.current && !wrapRef.current.contains(e.target)) setOpen(false)
    }
    document.addEventListener('mousedown', onOutside)
    document.addEventListener('touchstart', onOutside)
    return () => {
      document.removeEventListener('mousedown', onOutside)
      document.removeEventListener('touchstart', onOutside)
    }
  }, [])

  const submitValue = (val) => {
    const text = val.trim()
    if (!text) return
    suppressRef.current = true
    setOpen(false)
    setSuggestions([])
    onSelect(text)
  }

  return (
    <form
      ref={wrapRef}
      className="suggest-bar"
      onSubmit={(e) => { e.preventDefault(); submitValue(value) }}
      style={{ position: 'relative', display: 'flex', alignItems: 'center', gap: 10, marginBottom: 18, zIndex: 30 }}
    >
      <div className="suggest-bar-input-wrap" style={{
        flex: 1, display: 'flex', alignItems: 'center', gap: 10,
        background: '#1c1e20', border: '1px solid rgba(255,255,255,0.08)',
        borderRadius: 100, padding: '8px 14px', minWidth: 0,
      }}>
        <Icon size={15} color={iconColor} style={{ flexShrink: 0 }} />
        <input
          type="text"
          value={value}
          onChange={(e) => { suppressRef.current = false; onChange(e.target.value) }}
          onFocus={() => { if (suggestions.length > 0 && value.trim()) setOpen(true) }}
          onKeyDown={(e) => { if (e.key === 'Escape') setOpen(false) }}
          placeholder={placeholder}
          style={{
            flex: 1, background: 'transparent', border: 'none', outline: 'none',
            color: '#fff', fontSize: 13, minWidth: 0,
          }}
        />
        {value && (
          <button
            type="button"
            onClick={() => { suppressRef.current = true; onChange(''); setSuggestions([]); setOpen(false) }}
            style={{ background: 'none', border: 'none', color: '#71717a', cursor: 'pointer', display: 'flex', padding: 2 }}
          >
            <X size={14} />
          </button>
        )}
      </div>

      <button type="submit" className="collection-play-btn suggest-bar-btn" style={{ padding: '9px 18px', flexShrink: 0 }}>
        {buttonLabel}
      </button>

      {open && suggestions.length > 0 && (
        <div
          className="topbar-recent-searches"
          style={{ left: 0, right: 0, top: 'calc(100% + 8px)', width: '100%', maxHeight: 280 }}
        >
          {suggestions.map((item, idx) => (
            <div
              key={idx}
              className="topbar-recent-item"
              onMouseDown={(e) => { e.preventDefault(); submitValue(item) }}
            >
              <Search size={15} style={{ color: '#71717a', flexShrink: 0 }} />
              <span className="topbar-recent-text">{item}</span>
            </div>
          ))}
        </div>
      )}
    </form>
  )
}
