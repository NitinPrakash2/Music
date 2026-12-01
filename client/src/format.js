import { useState, useEffect } from 'react'

const API = import.meta.env.VITE_API_URL || ''
const durMem = new Map()
const durInFlight = new Set()
const listeners = new Set()

const notify = () => listeners.forEach((fn) => fn())

export function fmtDuration(sec) {
  const s = Math.floor(Number(sec) || 0)
  if (s <= 0) return ''
  const h = Math.floor(s / 3600)
  const m = Math.floor((s % 3600) / 60)
  const rem = String(s % 60).padStart(2, '0')
  return h > 0 ? `${h}:${String(m).padStart(2, '0')}:${rem}` : `${m}:${rem}`
}

export function getCachedDuration(videoId, fallbackDur) {
  if (Number(fallbackDur) > 0) return fmtDuration(fallbackDur)
  return fmtDuration(durMem.get(videoId) || 0)
}

export function useMissingDurations(items = []) {
  const [, setTick] = useState(0)

  useEffect(() => {
    const fn = () => setTick((t) => t + 1)
    listeners.add(fn)
    return () => listeners.delete(fn)
  }, [])

  useEffect(() => {
    const missing = []
    for (const item of items) {
      const id = item?.videoId || item?.video_id
      const dur = Number(item?.duration || 0)
      if (!id) continue
      if (dur > 0) {
        if (!durMem.has(id)) durMem.set(id, dur)
        continue
      }
      if (!durMem.has(id) && !durInFlight.has(id)) {
        missing.push(id)
        durInFlight.add(id)
      }
    }
    if (missing.length === 0) return

    const batch = missing.slice(0, 50)
    fetch(`${API}/api/durations?ids=${encodeURIComponent(batch.join(','))}`)
      .then((r) => r.json())
      .then((data) => {
        const durs = data?.durations || {}
        let updated = false
        for (const id of batch) {
          if (Number(durs[id]) > 0) {
            durMem.set(id, Number(durs[id]))
            updated = true
          }
        }
        if (updated) notify()
      })
      .catch(() => {})
      .finally(() => {
        for (const id of batch) durInFlight.delete(id)
      })
  }, [items])
}
