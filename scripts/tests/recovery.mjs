import assert from 'node:assert/strict'
import { setTimeout as delay } from 'node:timers/promises'

const deadline = Date.now() + 180000
let token
async function read(path, body, authorization) {
  for (;;) {
    const response = await fetch('http://api-gateway:8080/api/' + path, {
      signal: AbortSignal.timeout(10000),
      method: body ? 'POST' : 'GET',
      headers: { 'Content-Type': 'application/json', ...(authorization || token ? { Authorization: authorization || 'Bearer ' + token } : {}) },
      body: JSON.stringify(body),
    }).catch(() => null)
    if (response?.ok) {
      return response.headers.get('content-type')?.includes('image/')
        ? Buffer.from(await response.arrayBuffer()) : response.json()
    }
    await response?.body?.cancel()
    if (Date.now() >= deadline || (response && response.status < 500)) {
      throw new Error(path + ' HTTP ' + (response?.status || 'unavailable'))
    }
    await delay(5000)
  }
}
const brand = await read('events/branding')
assert.equal(brand.siteName, 'Drill 114')
assert.equal(brand.privacyPolicy, 'Privacy 114')
assert.equal(brand.termsPolicy, 'Terms 114')
const event = await read('events/10400000-0000-4000-8000-000000000003')
assert.equal(event.ticketCategories[0].availableQuantity, 99)
const image = await read('events/images/11400000-0000-4000-8000-000000000002')
assert.ok(Buffer.isBuffer(image) && image.length > 0)
for (const kind of ['logo', 'favicon']) {
  assert.deepEqual(await read('events/branding/images/' + kind), image)
}
assert.equal((await read('events/branding/banners'))[0].title, 'Banner 114')
console.log('PASS Gateway event inventory, images, brand, banner and policies')
token = (await read('users/login', { username: 'drilladmin', password: process.env.DRILL_PASSWORD })).token
assert.ok(token)
const admin = 'bookings/admin/'
const [order] = (await read(admin + 'orders')).items
assert.equal(order.status, 'CONFIRMED')
assert.equal(order.total_amount, 100000)
assert.equal(order.ticket_count, 1)
assert.equal((await read(admin + 'tickets')).items[0].booking_id, order.id)
const [payment] = (await read(admin + 'transactions')).items
assert.equal(payment.booking_id, order.id)
assert.equal(payment.outcome, 'MATCHED')
assert.equal(Number(payment.transfer_amount), order.total_amount)
console.log('PASS Gateway ADMIN login, confirmed order, ticket and matched transaction')

const replay = {
  id: 114, transferAmount: 100000, transferType: 'in', gateway: 'DRILL', accountNumber: 'TEST',
  transactionDate: '2026-01-01 12:00:00', content: 'EP' + order.id.replaceAll('-', '').toUpperCase(),
}
const result = await read('webhooks/sepay', replay, 'Apikey ' + process.env.DRILL_WEBHOOK)
assert.equal(result.success, true)
assert.deepEqual((await read(admin + 'transactions')).items, [payment])
assert.equal((await read(admin + 'tickets')).items.length, 1)
assert.equal((await read('events/' + order.event_id)).ticketCategories[0].availableQuantity, 99)
console.log('PASS simulated duplicate provider ID after recovery, transaction, ticket count and stock unchanged')
