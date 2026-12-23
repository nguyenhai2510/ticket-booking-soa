import { arch, availableParallelism, cpus, platform, totalmem } from 'node:os'
import { createEvent } from './create-event.mjs'

const gateway = 'http://127.0.0.1:18080/api/'
const timeoutMs = 20000
const verificationConcurrency = 5

function round(value) {
  return Number(value.toFixed(2))
}

async function request({ path, token, method = 'GET', body }) {
  let status
  const started = performance.now()
  try {
    const response = await fetch(gateway + path, {
      method,
      redirect: 'error',
      signal: AbortSignal.timeout(timeoutMs),
      headers: {
        Accept: 'application/json',
        ...(token && { Authorization: `Bearer ${token}` }),
        ...(body && { 'Content-Type': 'application/json' }),
      },
      body: JSON.stringify(body),
    })
    status = response.status
    const contents = await response.text()
    const duration = performance.now() - started
    try {
      return { status, duration, payload: contents ? JSON.parse(contents) : null }
    } catch {
      return { status, duration, invalidJson: true }
    }
  } catch (error) {
    return { status, duration: performance.now() - started, failure: error.name === 'TimeoutError' ? 'timeout' : 'transport' }
  }
}

function stockRejection(payload, categoryName) {
  if (payload?.message === `Not enough tickets for category: ${categoryName}`) return 'bookingPrecheck'
  // Booking maps a 400 from Event inventory to this message. The controlled fixture and stock checks
  // are also required before the contention scenario passes.
  if (payload?.message === 'Inventory reservation failed') return 'inventoryReservation'
  return null
}

async function phase(report, name, rows, makeRequest, {
  expectedStatus = 200, validate, soldOutCategory, concurrency = rows.length,
}) {
  const started = performance.now()
  const results = []
  let next = 0
  await Promise.all(Array.from({ length: Math.min(concurrency, rows.length) }, async () => {
    while (next < rows.length) {
      const index = next++
      const row = rows[index]
      results[index] = { row, ...await request(makeRequest(row)) }
    }
  }))
  const elapsedMs = round(performance.now() - started)
  const durations = results.map(result => result.duration).sort((a, b) => a - b)
  const percentile = fraction => durations.length ? round(durations[Math.ceil(durations.length * fraction) - 1]) : null
  const counts = {
    http: {}, passed: 0, expectedStockRejections: 0, unexpectedErrors: 0, systemErrors: 0, errorsByKind: {},
  }
  const stockRejections = {}
  const successes = []
  for (const { row, status, payload, failure, invalidJson } of results) {
    const code = status ?? 'noResponse'
    counts.http[code] = (counts.http[code] ?? 0) + 1
    const expectedRejection = soldOutCategory && status === 400 && stockRejection(payload, soldOutCategory)
    if (expectedRejection) {
      counts.expectedStockRejections++
      stockRejections[expectedRejection] = (stockRejections[expectedRejection] ?? 0) + 1
    } else if (!failure && status === expectedStatus && validate(payload, row)) {
      counts.passed++
      successes.push({ row, payload })
    } else {
      const kind = failure ?? (status !== expectedStatus ? `HTTP ${status}` : invalidJson ? 'invalidJson' : 'invalidResponse')
      counts.errorsByKind[kind] = (counts.errorsByKind[kind] ?? 0) + 1
      if (failure || status >= 500) counts.systemErrors++
      else counts.unexpectedErrors++
    }
  }
  report.phases[name] = {
    requests: rows.length,
    concurrency,
    elapsedMs,
    latencyMs: { p50: percentile(0.5), p95: percentile(0.95), p99: percentile(0.99), max: percentile(1) },
    ...counts,
    stockRejections,
    errorRatePercent: rows.length ? round(100 * (counts.systemErrors + counts.unexpectedErrors) / rows.length) : null,
  }
  return successes
}

function expect(report, passed, message) {
  if (!passed) report.failures.push(message)
}

function eventRequest(event, token) {
  return { path: `events/${event.id}`, token }
}

function matchesStock(payload, event, remaining) {
  const category = payload?.ticketCategories?.[0]
  return payload?.id === event.id && payload.dataset === 'DEMO' && category?.id === event.ticketCategories[0].id
    && category.totalQuantity === event.ticketCategories[0].totalQuantity && category.availableQuantity === remaining
}

async function checkStock(report, name, event, remaining) {
  let observed = null
  const [result] = await phase(report, name, [event], eventRequest, {
    validate: payload => {
      const quantity = payload?.ticketCategories?.[0]?.availableQuantity
      if (Number.isInteger(quantity)) observed = quantity
      return matchesStock(payload, event, remaining)
    },
  })
  report.phases[name].inventory = { expected: remaining, observed }
  expect(report, result, `${name} must report ${remaining} available tickets`)
}

async function reserve(report, name, event, buyers, soldOutCategory) {
  const [category] = event.ticketCategories
  return phase(report, name, buyers, buyer => ({
    path: 'bookings', token: buyer.token, method: 'POST',
    body: {
      userId: buyer.id,
      eventId: event.id,
      items: [{ ticketCategoryId: category.id, quantity: 1 }],
      contactName: 'Local load test',
      contactPhone: '0900000000',
    },
  }), {
    expectedStatus: 201,
    soldOutCategory,
    validate: (booking, buyer) => Boolean(booking?.id) && booking.dataset === 'DEMO'
      && booking.status === 'RESERVED' && booking.eventId === event.id && booking.userId === buyer.id
      && booking.totalAmount === category.price && booking.items?.length === 1
      && booking.items[0].ticketCategoryId === category.id && booking.items[0].quantity === 1,
  })
}

async function benchmark(report, event, admin, buyers) {
  const views = await phase(report, 'view', buyers, buyer => eventRequest(event, buyer.token), {
    validate: payload => matchesStock(payload, event, 5000),
  })
  const holds = await reserve(report, 'reserve', event, buyers)
  expect(report, views.length === 100, 'Expected 100 successful event reads')
  expect(report, new Set(holds.map(({ payload }) => payload.id)).size === 100, 'Expected 100 distinct one-ticket reservations')
  await checkStock(report, 'stockAfterReserve', event, 4900)
  if (!holds.length) return

  const payments = await phase(report, 'simulatePayment', holds, ({ payload: booking }) => ({
    path: 'bookings/admin/payment-simulator', token: admin.token, method: 'POST',
    body: { bookingId: booking.id, scenario: 'SUCCESS' },
  }), { concurrency: verificationConcurrency, validate: payload => payload?.outcome === 'MATCHED' })
  expect(report, payments.length === 100, 'Expected 100 matched simulated payments')
  const tickets = await phase(report, 'verifyTickets', holds, ({ row: buyer, payload: booking }) => ({
    path: `bookings/${booking.id}/tickets`, token: buyer.token,
  }), {
    concurrency: verificationConcurrency,
    validate: payload => Array.isArray(payload) && payload.length === 1 && Boolean(payload[0]?.id)
      && payload[0].ticketCategoryId === event.ticketCategories[0].id,
  })
  const ticketCount = new Set(tickets.map(({ payload }) => payload[0].id)).size
  report.verifiedDistinctTickets = ticketCount
  expect(report, ticketCount === 100, 'Expected one distinct issued ticket for each of the 100 buyers')
  await checkStock(report, 'stockAfterPayment', event, 4900)
}

async function contention(report, event, buyers) {
  const holds = await reserve(report, 'reserve', event, buyers.slice(0, 20), event.ticketCategories[0].name)
  expect(report, new Set(holds.map(({ payload }) => payload.id)).size === 10, 'T07 must create 10 distinct one-ticket reservations')
  expect(report, report.phases.reserve.expectedStockRejections === 10, 'T07 must reject exactly 10 requests for insufficient stock')
  expect(report, !report.phases.reserve.systemErrors && !report.phases.reserve.unexpectedErrors,
    'T07 must have zero system or unexpected request errors')
  await checkStock(report, 'stockAtSellout', event, 0)
  if (holds.length) {
    const cancellations = await phase(report, 'cancel', holds, ({ row: buyer, payload: booking }) => ({
      path: `bookings/${booking.id}/cancel`, token: buyer.token, method: 'POST',
    }), {
      concurrency: verificationConcurrency,
      validate: (payload, { payload: booking }) => payload?.status === 'CANCELLED' && payload.id === booking.id,
    })
    expect(report, cancellations.length === 10, 'T07 must cancel all 10 winning reservations')
  }
  await checkStock(report, 'stockAfterCancellation', event, 10)
}

export async function runLoad(admin, buyers) {
  const report = {
    test: 'Sprint 12.3 local Payment Simulator',
    machine: { platform: platform(), arch: arch(), cpu: cpus()[0]?.model, parallelism: availableParallelism(), memoryBytes: totalmem() },
    node: process.version,
    requestTimeoutMs: timeoutMs,
    scenarios: {},
    failures: [],
  }
  const started = performance.now()
  expect(report, admin?.role === 'ADMIN' && admin.token, 'Expected an authenticated ADMIN fixture')
  expect(report, Array.isArray(buyers) && buyers.length === 100 && buyers.every(buyer => buyer?.id && buyer.token && buyer.role === 'USER')
    && new Set(buyers.map(buyer => buyer.id)).size === 100, 'Expected 100 distinct authenticated USER fixtures')
  if (!report.failures.length) {
    for (const [name, capacity, exercise] of [
      ['load', 5000, (scenario, event) => benchmark(scenario, event, admin, buyers)],
      ['T07', 10, (scenario, event) => contention(scenario, event, buyers)],
    ]) {
      const scenario = { capacity, phases: {}, failures: [] }
      report.scenarios[name] = scenario
      let event
      try {
        event = await createEvent(admin.token, capacity)
        await exercise(scenario, event)
      } catch {
        scenario.failures.push(event ? 'Load scenario aborted unexpectedly' : 'Unable to create the isolated DEMO event')
      }
    }
  }
  report.elapsedMs = round(performance.now() - started)
  report.passed = !report.failures.length && Object.values(report.scenarios).every(scenario => !scenario.failures.length)
  console.log(JSON.stringify(report))
  if (!report.passed) throw new Error('Sprint 12.3 load checks failed. See the JSON report for measured phases and failing checks.')
  return report
}
