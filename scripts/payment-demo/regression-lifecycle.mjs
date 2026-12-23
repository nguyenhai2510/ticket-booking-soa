import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { setTimeout as delay } from 'node:timers/promises'
import { createEvent } from './create-event.mjs'

async function api(path, token, body, expected = 200) {
  const response = await fetch('http://127.0.0.1:18080/api/' + path, {
    method: body ? 'POST' : 'GET', redirect: 'error', signal: AbortSignal.timeout(15000),
    headers: { 'Content-Type': 'application/json', ...(token && { Authorization: 'Bearer ' + token }) },
    body: JSON.stringify(body),
  })
  assert.equal(response.status, expected, path + ' HTTP ' + response.status)
  if (expected !== 202) return response.json()
}

async function until(label, check, seconds = 90) {
  const end = Date.now() + seconds * 1000
  while (Date.now() < end) {
    if (await check()) return
    await delay(2000)
  }
  throw new Error('Timeout: ' + label)
}

export async function runRegression({ restartBooking, delivery, setFailure }) {
  const accounts = readFileSync(new URL('acceptance.accounts.local.txt', import.meta.url), 'utf8')
  const [admin, buyer] = await Promise.all(accounts.trim().split(/\r?\n/).slice(0, 2).map(line => {
    const [username, password] = line.split(' ')
    return api('users/login', null, { username, password })
  }))
  const event = await createEvent(admin.token)
  const stock = async () => (await api('events/' + event.id)).ticketCategories[0].availableQuantity
  const reserve = () => api('bookings', buyer.token, {
    userId: buyer.id, eventId: event.id, items: [{ ticketCategoryId: event.ticketCategories[0].id, quantity: 2 }],
    contactName: 'Regression Buyer', contactPhone: '0900000000',
  }, 201)
  const simulate = (bookingId, scenario) => api('bookings/admin/payment-simulator', admin.token, { bookingId, scenario })
  const held = await reserve()
  const path = 'bookings/' + held.id
  const remaining = Date.parse(held.reservedUntil) - Date.now()
  assert.ok(remaining > 285000 && remaining <= 301000, 'Expected a five-minute hold')
  assert.equal(await stock(), 18)
  console.log('PASS hold, restarting Booking')
  await restartBooking()
  await until('Booking restart', () => api(path, buyer.token).then(() => true, () => false), 180)
  const restored = await api(path, buyer.token)
  assert.equal(restored.status, 'RESERVED')
  assert.equal(restored.reservedUntil, held.reservedUntil)
  assert.equal(await stock(), 18)
  console.log('PASS restart, waiting for natural expiry')
  await delay(Math.max(0, Date.parse(held.reservedUntil) - Date.now() + 1000))
  await until('expiry', async () => (await api(path, buyer.token)).status === 'CANCELLED' && await stock() === 20)
  assert.equal((await simulate(held.id, 'LATE')).outcome, 'REVIEW')
  assert.equal((await api(path, buyer.token)).status, 'CANCELLED')
  assert.equal(await stock(), 20)
  console.log('PASS expiration, release and late payment review')

  const paid = await reserve()
  const tickets = () => api('bookings/' + paid.id + '/tickets', buyer.token)
  setFailure(true)
  assert.equal((await simulate(paid.id, 'SUCCESS')).outcome, 'MATCHED')
  await until('SMTP rejection', () => delivery.failed)
  const issued = (await tickets()).map(t => t.id).sort()
  assert.equal(new Set(issued).size, 2)
  setFailure(false)
  await api('bookings/' + paid.id + '/ticket-email/resend', admin.token, {}, 202)
  await until('SMTP resend', () => delivery.received)
  assert.deepEqual((await tickets()).map(t => t.id).sort(), issued)
  assert.equal(await stock(), 18)
  console.log('PASS SMTP 451, tickets still accessible, admin resend and stock')
}
