const DEFAULT_THEME = { rgb: '30, 215, 96', rgb2: '22, 156, 70', fg: '#07120c' }
const themeCache = new Map()

function rgbToHsl(r, g, b) {
  r /= 255; g /= 255; b /= 255
  const max = Math.max(r, g, b), min = Math.min(r, g, b)
  let h = 0, s = 0
  const l = (max + min) / 2
  if (max !== min) {
    const d = max - min
    s = l > 0.5 ? d / (2 - max - min) : d / (max + min)
    if (max === r) h = ((g - b) / d + (g < b ? 6 : 0)) / 6
    else if (max === g) h = ((b - r) / d + 2) / 6
    else h = ((r - g) / d + 4) / 6
  }
  return [h, s, l]
}

function hslToRgb(h, s, l) {
  const hue2rgb = (p, q, t) => {
    if (t < 0) t += 1
    if (t > 1) t -= 1
    if (t < 1 / 6) return p + (q - p) * 6 * t
    if (t < 1 / 2) return q
    if (t < 2 / 3) return p + (q - p) * (2 / 3 - t) * 6
    return p
  }
  const q = l < 0.5 ? l * (1 + s) : l + s - l * s
  const p = 2 * l - q
  return [
    Math.round(hue2rgb(p, q, h + 1 / 3) * 255),
    Math.round(hue2rgb(p, q, h) * 255),
    Math.round(hue2rgb(p, q, h - 1 / 3) * 255),
  ]
}

export function extractThumbnailTheme(url) {
  if (!url) return Promise.resolve(DEFAULT_THEME)
  if (themeCache.has(url)) return Promise.resolve(themeCache.get(url))

  return new Promise((resolve) => {
    const img = new Image()
    img.crossOrigin = 'anonymous'
    img.onload = () => {
      try {
        const size = 24
        const canvas = document.createElement('canvas')
        canvas.width = size
        canvas.height = size
        const ctx = canvas.getContext('2d', { willReadFrequently: true })
        ctx.drawImage(img, 0, 0, size, size)
        const { data } = ctx.getImageData(0, 0, size, size)

        let bestScore = -1
        let bestRgb = null
        let avgR = 0, avgG = 0, avgB = 0, count = 0

        for (let i = 0; i < data.length; i += 4) {
          const r = data[i], g = data[i + 1], b = data[i + 2], a = data[i + 3]
          if (a < 180) continue
          const [, s, l] = rgbToHsl(r, g, b)
          if (l < 0.14 || l > 0.9) continue
          avgR += r; avgG += g; avgB += b; count++
          const score = s * (0.45 + (1 - Math.abs(l - 0.54)))
          if (score > bestScore) {
            bestScore = score
            bestRgb = [r, g, b]
          }
        }

        const picked = bestRgb || (count > 0 ? [Math.round(avgR / count), Math.round(avgG / count), Math.round(avgB / count)] : null)
        if (!picked) {
          themeCache.set(url, DEFAULT_THEME)
          return resolve(DEFAULT_THEME)
        }

        const [h, s, l] = rgbToHsl(picked[0], picked[1], picked[2])
        const normS = Math.min(0.88, Math.max(0.45, s))
        const normL = Math.min(0.64, Math.max(0.48, l))
        const [r1, g1, b1] = hslToRgb(h, normS, normL)
        const [r2, g2, b2] = hslToRgb(h, Math.min(0.9, normS + 0.05), Math.max(0.32, normL - 0.15))

        const lum = (0.299 * r1 + 0.587 * g1 + 0.114 * b1) / 255
        const theme = {
          rgb: `${r1}, ${g1}, ${b1}`,
          rgb2: `${r2}, ${g2}, ${b2}`,
          fg: lum > 0.56 ? '#07120c' : '#ffffff',
        }
        themeCache.set(url, theme)
        resolve(theme)
      } catch {
        resolve(DEFAULT_THEME)
      }
    }
    img.onerror = () => resolve(DEFAULT_THEME)
    img.src = url
  })
}
