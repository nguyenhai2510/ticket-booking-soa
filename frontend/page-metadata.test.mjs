import test from 'node:test'
import assert from 'node:assert/strict'
import { setPageMetadata } from './src/lib/page-metadata.ts'

function mockDocument() {
  const values = new Map()
  const head = {
    querySelector(selector) { const match = selector.match(/meta\[(name|property)="([^"]+)"\]/); return values.get(`${match[1]}:${match[2]}`) || null },
    appendChild(node) { values.set(`${node.attribute}:${node.key}`, node) },
  }
  return { values, head, title: '', createElement() { return { attribute: '', key: '', content: '', setAttribute(attribute, key) { this.attribute = attribute; this.key = key }, remove() { values.delete(`${this.attribute}:${this.key}`) } } } }
}

test('event metadata follows branding and clears stale event fields on leaving', () => {
  const doc = mockDocument()
  const event = { id: '123', title: 'Đêm nhạc', description: 'Xin chào [Category: Music]', imageUrl: '/api/events/images/123' }
  setPageMetadata(doc, 'https://tickets.example', 'Thương hiệu', event)
  assert.equal(doc.title, 'Đêm nhạc · Thương hiệu')
  assert.equal(doc.values.get('property:og:description').content, 'Xin chào')
  assert.equal(doc.values.get('property:og:url').content, 'https://tickets.example/events/123')
  assert.equal(doc.values.get('property:og:image').content, 'https://tickets.example/api/events/images/123')
  setPageMetadata(doc, 'https://tickets.example', 'Tên mới', event)
  assert.equal(doc.title, 'Đêm nhạc · Tên mới')
  setPageMetadata(doc, 'https://tickets.example', 'Tên mới')
  assert.equal(doc.title, 'Tên mới')
  assert.equal(doc.values.get('property:og:title').content, 'Tên mới')
  assert.equal(doc.values.has('property:og:image'), false)
  assert.equal(doc.values.has('property:og:url'), false)
  assert.equal(doc.values.has('name:twitter:title'), false)
})

test('unsafe image URLs are removed and empty descriptions use the default', () => {
  const doc = mockDocument()
  setPageMetadata(doc, 'https://tickets.example', 'Site', { id: '456', title: 'Sự kiện', imageUrl: 'javascript:alert(1)' })
  assert.equal(doc.values.has('property:og:image'), false)
  assert.equal(doc.values.get('name:twitter:card').content, 'summary')
  assert.equal(doc.values.get('name:description').content, 'Khám phá sự kiện và đặt vé trực tuyến.')
})
