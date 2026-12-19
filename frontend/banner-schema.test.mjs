import test from 'node:test'
import assert from 'node:assert/strict'
import { bannerSchema } from './src/lib/banner-schema.ts'

const valid = { title: 'A', imageUrl: 'https://example.org/image.png', linkUrl: '/events/123', displayOrder: '0', isActive: true }

test('accepts server-supported zero order, HTTPS images and internal event images', () => {
  assert.equal(bannerSchema.parse(valid).displayOrder, 0)
  assert.equal(bannerSchema.safeParse({ ...valid, imageUrl: '/api/events/images/12345678-1234-1234-1234-123456789abc', linkUrl: 'https://example.org/event', displayOrder: 10000 }).success, true)
})

test('rejects invalid or unsafe URLs, titles and order values before submission', () => {
  for (const linkUrl of ['javascript:alert(1)', '//evil.example', 'https://user@evil.example', '/\\evil.example', '']) assert.equal(bannerSchema.safeParse({ ...valid, linkUrl }).success, false, linkUrl)
  for (const imageUrl of ['http://example.org/image', 'https://', '/api/events/images/short']) assert.equal(bannerSchema.safeParse({ ...valid, imageUrl }).success, false, imageUrl)
  for (const displayOrder of ['', -1, 1.5, 10001]) assert.equal(bannerSchema.safeParse({ ...valid, displayOrder }).success, false, String(displayOrder))
  for (const title of ['', '   ', 'a'.repeat(201), `${'a'.repeat(200)} `]) assert.equal(bannerSchema.safeParse({ ...valid, title }).success, false)
})
