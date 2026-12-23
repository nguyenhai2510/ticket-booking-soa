// Run with the isolated --acceptance simulator and three verified local fixtures.
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { createEvent } from './create-event.mjs'
import { verifyCsv } from './verify-csv.mjs'

const gateway = 'http://127.0.0.1:18080/api/'
const simulator = 'bookings/admin/payment-simulator'
const reconciliation = 'bookings/reconciliation'

async function request(path, { token, body, method = body === undefined ? 'GET' : 'POST', expected = 200 } = {}) {
  const response = await fetch(gateway + path, {
    method,
    redirect: 'error',
    signal: AbortSignal.timeout(20000),
    headers: {
      ...(token && { Authorization: `Bearer ${token}` }),
      ...(body !== undefined && { 'Content-Type': 'application/json' }),
    },
    body: JSON.stringify(body),
  })
  assert.equal(response.status, expected, `${method} ${path} returned HTTP ${response.status}`)
  if (expected >= 400) {
    await response.arrayBuffer()
    return
  }
  if (path.endsWith('/qr.png') || path.endsWith('/ticket.pdf')) {
    return Buffer.from(await response.arrayBuffer())
  }
  const payload = await response.text()
  return payload ? JSON.parse(payload) : undefined
}

const credentials = readFileSync(new URL('acceptance.accounts.local.txt', import.meta.url), 'utf8')
  .trim().split(/\r?\n/).map(line => {
    const [username, password] = line.trim().split(/\s+/)
    assert.ok(username && password, 'Invalid local fixture entry')
    return { username, password }
  })
assert.ok(credentials.length >= 3, 'Add a separate verified USER fixture on line three of acceptance.accounts.local.txt')
const [admin, other, owner] = await Promise.all(credentials.slice(0, 3).map(body => request('users/login', { body })))
assert.deepEqual([admin.role, other.role, owner.role], ['ADMIN', 'USER', 'USER'])
assert.equal(new Set([admin.id, other.id, owner.id]).size, 3, 'Use three distinct accounts')

const asAdmin = { token: admin.token }
const asOwner = { token: owner.token }
const asOther = { token: other.token }

async function reserve(event, quantity) {
  const [category] = event.ticketCategories
  const booking = await request('bookings', {
    ...asOwner,
    expected: 201,
    body: {
      userId: owner.id,
      eventId: event.id,
      items: [{ ticketCategoryId: category.id, quantity }],
      contactName: 'API Regression',
      contactPhone: '0900000000',
    },
  })
  assert.equal(booking.dataset, 'DEMO')
  assert.equal(booking.eventId, event.id)
  assert.equal(booking.userId, owner.id)
  assert.equal(booking.status, 'RESERVED')
  assert.equal(booking.totalAmount, category.price * quantity)
  return booking
}

function simulate(bookingId, scenario, auth = asAdmin, expected = 200) {
  return request(simulator, { ...auth, expected, body: { bookingId, scenario } })
}

async function assertStock(event, quantityUsed) {
  const updated = await request(`events/${event.id}`)
  assert.equal(updated.ticketCategories[0].availableQuantity, event.ticketCategories[0].totalQuantity - quantityUsed)
}

async function assertReview(providerId, amount, reason, bookingId) {
  const matches = (await request(reconciliation, asAdmin)).filter(row => String(row.provider_id) === providerId)
  assert.equal(matches.length, 1, 'Expected exactly one review entry')
  const [row] = matches
  assert.equal(row.booking_id, bookingId)
  assert.equal(row.transfer_amount, amount)
  assert.equal(row.outcome, 'REVIEW')
  assert.equal(row.reason, reason)
}

async function assertActions(path, actions, reason) {
  const audit = await request(`${path}/actions`, asAdmin)
  assert.deepEqual(audit.map(row => row.action), actions)
  for (const row of audit) {
    assert.equal(row.admin_id, admin.id)
    assert.ok(row.reason.startsWith(reason))
    assert.ok(Number.isFinite(Date.parse(row.created_at)))
  }
}

const event = await createEvent(admin.token)
const booking = await reserve(event, 2)
const path = `bookings/${booking.id}`
const ticketPath = `${path}/tickets`
const invalid = { token: 'invalid.jwt.fixture' }

for (const endpoint of [path, `${path}/payment-info`, ticketPath]) {
  await request(endpoint, { expected: 401 })
  await request(endpoint, { ...invalid, expected: 401 })
  await request(endpoint, { ...asOther, expected: 404 })
}
await request(`${path}/cancel`, { ...asOther, method: 'POST', expected: 404 })
await request(`${path}/confirm-payment`, { ...asOwner, method: 'POST', expected: 403 })
assert.equal((await request(path, asAdmin)).id, booking.id)
assert.ok((await request('bookings/mine', asOwner)).some(row => row.id === booking.id))
assert.ok(!(await request('bookings/mine', asOther)).some(row => row.id === booking.id))
const instructions = await request(`${path}/payment-info`, asOwner)
assert.equal(instructions.bank, 'SIMULATOR')
assert.equal(instructions.account, '')
assert.equal(instructions.qrUrl, '')
assert.equal(instructions.expiresAt, booking.reservedUntil)
await simulate(booking.id, 'SUCCESS', {}, 401)
await simulate(booking.id, 'SUCCESS', asOwner, 403)
await request(reconciliation, { ...asOwner, expected: 403 })
await simulate(booking.id, 'DUPLICATE', asAdmin, 409)
const pending = await request(path, asOwner)
assert.equal(pending.status, 'RESERVED')
assert.equal(pending.paymentState, 'WAITING')
await assertStock(event, 2)
console.log('PASS missing and invalid JWT, owner and non-owner access, admin permissions')

const reviews = []
for (const [scenario, amount, reason, linkedId] of [
  ['WRONG_CONTENT', booking.totalAmount, 'INVALID_REFERENCE', null],
  ['UNDERPAY', booking.totalAmount / 2, 'AMOUNT_MISMATCH', booking.id],
  ['OVERPAY', booking.totalAmount + 1, 'AMOUNT_MISMATCH', booking.id],
]) {
  const payment = await simulate(booking.id, scenario)
  assert.equal(payment.outcome, 'REVIEW')
  assert.equal(payment.amount, amount)
  assert.equal(payment.reason, reason)
  await assertReview(payment.providerId, amount, reason, linkedId)
  const current = await request(path, asOwner)
  assert.equal(current.status, 'RESERVED')
  assert.equal(current.reservedUntil, booking.reservedUntil)
  assert.equal(current.paymentState, linkedId === null ? 'WAITING' : 'REVIEW')
  assert.deepEqual(await request(ticketPath, asOwner), [])
  await assertStock(event, 2)
  reviews.push(`${reconciliation}/${payment.providerId}`)
}
const underpaid = reviews[1]
const rejectionReason = 'Regression verifies insufficient amount'
await request(`${underpaid}/approve`, {
  ...asOwner, body: { reason: rejectionReason }, expected: 403,
})
const rejected = await request(`${underpaid}/approve`, { ...asAdmin, body: { reason: rejectionReason } })
assert.equal(rejected.outcome, 'REVIEW')
assert.equal(rejected.reason, 'AMOUNT_MISMATCH')
await assertActions(underpaid, ['APPROVAL_REQUESTED', 'APPROVAL_REJECTED'], rejectionReason)
assert.equal((await request(path, asOwner)).status, 'RESERVED')
assert.deepEqual(await request(ticketPath, asOwner), [])
await assertStock(event, 2)

const resolutionReason = 'Regression closes simulated transfer'
for (const review of reviews) {
  await request(`${review}/resolve-externally`, { ...asAdmin, body: { reason: resolutionReason } })
  await request(`${review}/resolve-externally`, { ...asAdmin, body: { reason: resolutionReason }, expected: 409 })
  const audit = await request(`${review}/actions`, asAdmin)
  assert.deepEqual(audit.filter(row => row.action === 'RESOLVED_EXTERNALLY').map(row => [row.admin_id, row.reason]),
    [[admin.id, resolutionReason]])
}
assert.ok((await request(reconciliation, asAdmin)).every(row =>
  !reviews.includes(`${reconciliation}/${row.provider_id}`)))
const resolved = await request(path, asOwner)
assert.equal(resolved.status, 'RESERVED')
assert.equal(resolved.paymentState, 'WAITING')
assert.deepEqual(await request(ticketPath, asOwner), [])
await assertStock(event, 2)
console.log('PASS wrong reference, underpayment, overpayment and audited reconciliation without stock or ticket changes')

const [matched, replay] = await Promise.all([simulate(booking.id, 'SUCCESS'), simulate(booking.id, 'SUCCESS')])
assert.equal(matched.outcome, 'MATCHED')
assert.deepEqual(replay, matched)
const tickets = await request(ticketPath, asOwner)
assert.equal(tickets.length, 2)
assert.equal(new Set(tickets.map(ticket => ticket.id)).size, 2)
const images = []
for (const ticket of tickets) {
  const png = `${ticketPath}/${ticket.id}/qr.png`
  const pdf = `${ticketPath}/${ticket.id}/ticket.pdf`
  await request(png, { ...asOther, expected: 404 })
  await request(pdf, { ...asOther, expected: 404 })
  const [image, document] = await Promise.all([request(png, asOwner), request(pdf, asOwner)])
  assert.equal(image.subarray(0, 8).toString('hex'), '89504e470d0a1a0a')
  assert.equal(document.toString('ascii', 0, 4), '%PDF')
  images.push(image)
}
assert.ok(!images[0].equals(images[1]))
assert.deepEqual(await simulate(booking.id, 'DUPLICATE'), matched)
assert.deepEqual(await request(ticketPath, asOwner), tickets)
assert.equal((await request(path, asOwner)).status, 'CONFIRMED')
await assertStock(event, 2)
await verifyCsv(admin.token, { eventId: event.id, bookingId: booking.id, quantity: 2, amount: booking.totalAmount })
console.log('PASS concurrent success and duplicate preserve one payment, two tickets, stock and CSV', event.id, booking.id)

const approvalEvent = await createEvent(admin.token)
const approvalOrder = await reserve(approvalEvent, 1)
const unlinked = await simulate(approvalOrder.id, 'WRONG_CONTENT')
await assertReview(unlinked.providerId, approvalOrder.totalAmount, 'INVALID_REFERENCE', null)
const approvalPath = `${reconciliation}/${unlinked.providerId}`
const approvalReason = 'Regression matches full simulated transfer to its order'
const approval = { ...asAdmin, body: { reason: approvalReason, bookingId: approvalOrder.id } }
const approved = await request(`${approvalPath}/approve`, approval)
assert.equal(approved.booking_id, approvalOrder.id)
assert.equal(approved.outcome, 'MATCHED')
await request(`${approvalPath}/approve`, { ...approval, expected: 409 })
await assertActions(approvalPath, ['APPROVAL_REQUESTED', 'APPROVED'], approvalReason)
assert.equal((await request(`bookings/${approvalOrder.id}`, asOwner)).status, 'CONFIRMED')
assert.equal((await request(`bookings/${approvalOrder.id}/tickets`, asOwner)).length, 1)
await assertStock(approvalEvent, 1)
await verifyCsv(admin.token, {
  eventId: approvalEvent.id, bookingId: approvalOrder.id, quantity: 1, amount: approvalOrder.totalAmount,
})
console.log('PASS manual approval and replay, one ticket, stock, audit and CSV', approvalEvent.id, approvalOrder.id)
