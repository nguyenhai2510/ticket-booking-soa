import test from 'node:test'
import assert from 'node:assert/strict'
import { categorizeEvent, eventCategories, matchesEventFilter } from './src/lib/event-categories.ts'

test('all categories offered in the event form are filterable', () => {
  for (const { id, label } of eventCategories) {
    const event = { title: 'Sự kiện', location: 'Hà Nội', category: label }
    assert.equal(categorizeEvent(event), id)
    assert.equal(matchesEventFilter(event, '', id), true)
    assert.equal(matchesEventFilter(event, '', 'All'), true)
  }
})

test('search combines with categories and recognizes existing legacy records', () => {
  const legacy = { title: 'Đêm nhạc', location: 'Hà Nội', description: '[Category: Music]' }
  assert.equal(matchesEventFilter(legacy, ' HÀ NỘI ', 'Music'), true)
  assert.equal(matchesEventFilter(legacy, 'Hà Nội', 'Sports'), false)
  assert.equal(matchesEventFilter(legacy, 'Đà Nẵng', 'Music'), false)
  assert.equal(categorizeEvent({ ...legacy, category: 'Sports' }), 'Sports')
  assert.equal(categorizeEvent({ ...legacy, category: 'Hội thảo' }), 'Conference')
  assert.equal(categorizeEvent({ title: 'Ngày hội', location: '', category: 'Danh mục khác' }), 'Other')
  assert.equal(matchesEventFilter(legacy, '', 'Other'), false)
})
