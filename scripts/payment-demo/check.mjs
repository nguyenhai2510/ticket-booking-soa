// Use --acceptance for Sprint 12.2 on the isolated simulator.
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { setTimeout as delay } from 'node:timers/promises'
import { createEvent } from './create-event.mjs'

const acceptance = process.argv.includes('--acceptance')
const origin = acceptance ? 'http://127.0.0.1:14173' : 'http://127.0.0.1:4173'
const gateway = acceptance ? 'http://127.0.0.1:18080/api/' : 'http://127.0.0.1:8080/api/'
const file = acceptance ? 'acceptance.accounts.local.txt' : 'accounts.local.txt'
const credentials = readFileSync(new URL(file, import.meta.url), 'utf8').trim().split(/\r?\n/)

async function api(path, token, body, expected = 200) {
  const res = await fetch(gateway + path, {
    method: body ? 'POST' : 'GET', redirect: 'error', signal: AbortSignal.timeout(20000),
    headers: { Origin: origin, 'Content-Type': 'application/json',
      ...(token && {Authorization: 'Bearer ' + token}) },
    body: JSON.stringify(body),
  })
  assert.equal(res.status, expected, path + ' HTTP ' + res.status)
  if (expected >= 400) return
  if (/^(image\/png|application\/pdf)/.test(res.headers.get('content-type'))) return Buffer.from(await res.arrayBuffer())
  return res.json()
}
const [admin, buyer, other] = await Promise.all(credentials.map(line => {
  const [username, password] = line.split(' ')
  return api('users/login', null, { username, password })
}))
assert.equal(admin.role, 'ADMIN')
assert.equal(buyer.role, 'USER')
if (acceptance) {
  assert.equal(other?.role, 'USER', 'Restart the acceptance simulator with the updated launcher')
  assert.notEqual(other.id, buyer.id)
}
const event = acceptance ? await createEvent(admin.token) : await api('events/10400000-0000-4000-8000-000000000003')
const category = event.ticketCategories[0]
const reserve = () => api('bookings', buyer.token, {
  userId: buyer.id, eventId: event.id, items: [{ticketCategoryId: category.id, quantity: 2}],
  contactName: 'Demo Buyer', contactPhone: '0900000000',
}, 201)
const order = await reserve()
assert.equal(order.dataset, 'DEMO')
const path = 'bookings/' + order.id
if (acceptance) {
  await api(path, null, undefined, 401)
  await api(path, 'invalid', undefined, 401)
  await api(path, other.token, undefined, 404)
  await api(path + '/payment-info', other.token, undefined, 404)
  await api(path + '/cancel', other.token, {}, 404)
}
const info = await api(path + '/payment-info', buyer.token)
assert.equal(info.bank, 'SIMULATOR')
assert.equal(info.qrUrl, '')
assert.equal(info.account, '')
const simulator = bookingId => (scenario, token = admin.token, expected) =>
  api('bookings/admin/payment-simulator', token, {bookingId, scenario}, expected)
const simulate = simulator(order.id)
await simulate('SUCCESS', null, 401)
await simulate('SUCCESS', buyer.token, 403)
await simulate('DUPLICATE', admin.token, 409)
await simulate('LATE', admin.token, 409)
await api('webhooks/sepay', null, {id:114}, 503)
console.log('PASS demo checkout, access control, blocked webhook and invalid transitions')
const wrong = await simulate('WRONG_CONTENT')
assert.equal(wrong.reason, 'INVALID_REFERENCE')
assert.equal(wrong.outcome, 'REVIEW')
assert.equal((await api(path, buyer.token)).status, 'RESERVED')
const [payment, retried] = await Promise.all([simulate('SUCCESS'), simulate('SUCCESS')])
assert.equal(payment.outcome, 'MATCHED')
assert.equal(retried.providerId, payment.providerId)
assert.equal((await simulate('DUPLICATE')).providerId, payment.providerId)
assert.equal((await api(path, buyer.token)).status, 'CONFIRMED')
const tickets = await api(path + '/tickets', buyer.token)
assert.equal(tickets.length, 2)
const images = []
for (const ticket of tickets) {
  const png = await api(path + '/tickets/' + ticket.id + '/qr.png', buyer.token)
  const pdf = await api(path + '/tickets/' + ticket.id + '/ticket.pdf', buyer.token)
  assert.equal(png.toString('ascii', 1, 4), 'PNG')
  assert.equal(pdf.toString('ascii', 0, 4), '%PDF')
  images.push(png)
}
assert.ok(!images[0].equals(images[1]))
assert.equal((await api('events/' + event.id)).ticketCategories[0].availableQuantity, category.availableQuantity - 2)
const orders = await api('bookings/admin/orders?search=' + order.id, admin.token)
assert.equal(orders.items[0].ticket_count, 2)
console.log('PASS wrong content, concurrent success, duplicate, two tickets and stock')

if (acceptance) await checkExpiry()

async function checkExpiry() {
  const held = await reserve()
  assert.equal(held.dataset, 'DEMO')
  assert.notEqual(held.id, order.id)
  const attempt = simulator(held.id)
  const heldPath = 'bookings/' + held.id
  const stock = async () => (await api('events/' + event.id)).ticketCategories[0].availableQuantity
  async function checkHeld(status, remaining) {
    assert.equal((await api(heldPath, buyer.token)).status, status)
    const report = await api('bookings/admin/orders?search=' + held.id, admin.token)
    assert.equal(report.items.length, 1)
    assert.equal(report.items[0].ticket_count, 0)
    assert.equal(await stock(), remaining)
  }
  for (const [scenario, amount] of [['UNDERPAY', 25000], ['OVERPAY', 50001]]) {
    const result = await attempt(scenario)
    assert.equal(result.outcome, 'REVIEW')
    assert.equal(result.reason, 'AMOUNT_MISMATCH')
    assert.equal(Number(result.amount), amount)
    await checkHeld('RESERVED', category.availableQuantity - 4)
  }
  console.log('PASS amount mismatches, waiting for actual expiry')
  const deadline = Date.now() + 7 * 60_000
  while (true) {
    const { status } = await api(heldPath, buyer.token)
    if (status === 'CANCELLED' && await stock() === category.availableQuantity - 2) break
    assert.ok(['RESERVED', 'CANCELLED'].includes(status), status)
    assert.ok(Date.now() < deadline, 'Expiry or stock release timed out')
    await delay(5000)
  }
  const late = await attempt('LATE')
  assert.equal(late.outcome, 'REVIEW')
  assert.equal(late.reason, 'OUTSIDE_RESERVATION')
  await checkHeld('CANCELLED', category.availableQuantity - 2)
  console.log('PASS expiry, late payment, stock release and no extra tickets')
}
