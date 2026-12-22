// Run against a fresh local simulator. Creates one demo order, one unlinked
// exception and one matched payment. Never accepts an external URL or secrets.
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'

const credentials = readFileSync(new URL('accounts.local.txt', import.meta.url), 'utf8').trim().split('\n')
async function api(path, token, body, expected = 200) {
  const res = await fetch('http://127.0.0.1:8080/api/' + path, {
    method: body ? 'POST' : 'GET', redirect: 'error', signal: AbortSignal.timeout(20000),
    headers: { Origin: 'http://127.0.0.1:4173', 'Content-Type': 'application/json',
      ...(token && {Authorization: 'Bearer ' + token}) },
    body: JSON.stringify(body),
  })
  assert.equal(res.status, expected, path + ' HTTP ' + res.status)
  if (expected >= 400) return
  if (/^(image\/png|application\/pdf)/.test(res.headers.get('content-type'))) return Buffer.from(await res.arrayBuffer())
  return res.json()
}
const [admin, buyer] = await Promise.all(credentials.map(line => {
  const [username, password] = line.split(' ')
  return api('users/login', null, { username, password })
}))
assert.equal(admin.role, 'ADMIN')
assert.equal(buyer.role, 'USER')
const event = await api('events/10400000-0000-4000-8000-000000000003')
const category = event.ticketCategories[0]
const order = await api('bookings', buyer.token, {
  userId: buyer.id, eventId: event.id, items: [{ticketCategoryId: category.id, quantity: 2}],
  contactName: 'Demo Buyer', contactPhone: '0900000000',
}, 201)
assert.equal(order.dataset, 'DEMO')
const path = 'bookings/' + order.id
const info = await api(path + '/payment-info', buyer.token)
assert.equal(info.bank, 'SIMULATOR')
assert.equal(info.qrUrl, '')
assert.equal(info.account, '')
const simulate = (scenario, token = admin.token, expected) =>
  api('bookings/admin/payment-simulator', token, {bookingId: order.id, scenario}, expected)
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
