import assert from 'node:assert/strict'
import { randomUUID } from 'node:crypto'

const gateway = 'http://127.0.0.1:18080/api/'
const seededDemoEvent = '10400000-0000-4000-8000-000000000003'
const uuidPattern = /^[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}$/i
const capacity = 20
const price = 25000
const hour = 60 * 60 * 1000

function eventLocalTime(timestamp) {
  // Event dates use a LocalDateTime in Asia/Ho_Chi_Minh (UTC+07:00).
  return new Date(timestamp + 7 * hour).toISOString().slice(0, 19)
}

async function request(path, { method = 'GET', token, body, expected = 200 } = {}) {
  const response = await fetch(gateway + path, {
    method,
    redirect: 'error',
    signal: AbortSignal.timeout(20000),
    headers: {
      Accept: 'application/json',
      ...(token && { Authorization: 'Bearer ' + token }),
      ...(body && { 'Content-Type': 'application/json' }),
    },
    body: JSON.stringify(body),
  })
  assert.equal(response.status, expected, method + ' ' + path + ' HTTP ' + response.status)
  return response.json()
}

export async function createEvent(adminToken) {
  assert.ok(typeof adminToken === 'string' && adminToken.trim(), 'A simulator admin token is required')
  const token = adminToken
  const seed = await request('events/admin/' + seededDemoEvent, { token })
  assert.equal(seed.dataset, 'DEMO', 'The local simulator seed must be present')

  const now = Date.now()
  const title = 'DEMO Payment Simulator ' + randomUUID()
  const draft = await request('events/admin/drafts', {
    method: 'POST',
    token,
    expected: 201,
    body: {
      title,
      description: 'Local payment simulator acceptance event.',
      location: 'Demo Venue',
      category: 'Music',
      eventDate: eventLocalTime(now + 48 * hour),
      eventEndAt: eventLocalTime(now + 50 * hour),
      salesStartAt: new Date(now - hour).toISOString(),
      salesEndAt: new Date(now + 24 * hour).toISOString(),
      ticketCategories: [{ name: 'General Admission', price, totalQuantity: capacity }],
    },
  })
  assert.match(draft.id, uuidPattern)
  const storedDraft = await request('events/admin/' + draft.id, { token })
  assert.equal(storedDraft.title, title)
  assert.equal(storedDraft.dataset, 'DEMO', 'The draft must be classified as DEMO before publication')
  assert.equal(storedDraft.publicationStatus, 'DRAFT')

  await request('events/admin/drafts/' + draft.id + '/publish', { method: 'POST', token })
  const event = await request('events/' + draft.id)
  assert.equal(event.id, draft.id)
  assert.equal(event.title, title)
  assert.equal(event.dataset, 'DEMO')
  assert.equal(event.publicationStatus, 'PUBLISHED')
  assert.equal(event.lifecycleStatus, 'ON_SALE')
  assert.equal(event.ticketCategories.length, 1)
  const [category] = event.ticketCategories
  assert.match(category.id, uuidPattern)
  assert.equal(category.price, price)
  assert.equal(category.totalQuantity, capacity)
  assert.equal(category.availableQuantity, capacity)
  return event
}
