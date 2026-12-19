const channels = (hex: string) => [1, 3, 5].map(index => parseInt(hex.slice(index, index + 2), 16))

export function luminance(hex: string): number {
  const linear = channels(hex).map(value => value / 255).map(value => value <= 0.04045 ? value / 12.92 : ((value + 0.055) / 1.055) ** 2.4)
  return linear[0] * 0.2126 + linear[1] * 0.7152 + linear[2] * 0.0722
}

export function contrastingText(hex: string): '#000000' | '#ffffff' {
  return luminance(hex) > 0.179 ? '#000000' : '#ffffff'
}

// Keep the chosen color for fills, but darken its text variant enough for light surfaces.
export function brandInk(hex: string): string {
  if (luminance(hex) <= 0.12) return hex
  const rgb = channels(hex)
  const darken = (factor: number) => `#${rgb.map(value => Math.floor(value * factor).toString(16).padStart(2, '0')).join('')}`
  let low = 0
  let high = 1
  for (let step = 0; step < 12; step++) {
    const mid = (low + high) / 2
    if (luminance(darken(mid)) <= 0.12) low = mid
    else high = mid
  }
  return darken(low)
}
