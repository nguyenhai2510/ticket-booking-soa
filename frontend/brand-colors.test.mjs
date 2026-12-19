import test from 'node:test'
import assert from 'node:assert/strict'
import { brandInk, contrastingText, luminance } from './src/lib/brand-colors.ts'

const contrast = (a, b) => { const [light, dark] = [luminance(a), luminance(b)].sort((x, y) => y - x); return (light + 0.05) / (dark + 0.05) }

test('brand fills and text on light surfaces remain readable for light and dark colors', () => {
  for (const color of ['#ffffff', '#000000', '#ffff00', '#ff0000', '#00ff00', '#0000ff', '#3525cd', '#808080']) {
    assert.ok(contrast(color, contrastingText(color)) >= 4.5, `fill ${color}`)
    assert.ok(contrast(brandInk(color), '#e4e1ee') >= 4.5, `text ${color}`)
    assert.ok(contrast(brandInk(color), '#ffffff') >= 4.5, `text on white ${color}`)
  }
  assert.equal(brandInk('#3525cd'), '#3525cd')
})

test('sampled RGB palette maintains contrast on button fills and light surfaces', () => {
  for (const r of [0, 51, 102, 153, 204, 255]) for (const g of [0, 51, 102, 153, 204, 255]) for (const b of [0, 51, 102, 153, 204, 255]) {
    const color = `#${[r, g, b].map(value => value.toString(16).padStart(2, '0')).join('')}`
    assert.ok(contrast(color, contrastingText(color)) >= 4.5, color)
    assert.ok(contrast(brandInk(color), '#e4e1ee') >= 4.5, color)
  }
})
