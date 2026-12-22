import assert from 'node:assert/strict'

const gateway = 'http://127.0.0.1:18080/api/'
const fields = [
  'section', 'event_id', 'event_name', 'paid_orders', 'revenue', 'customers',
  'issued_tickets', 'total_capacity', 'available', 'held', 'created_orders',
]

async function readReport(path, token, params, mediaType) {
  const url = new URL(path, gateway)
  url.search = new URLSearchParams(params)
  const response = await fetch(url, {
    redirect: 'error',
    signal: AbortSignal.timeout(20000),
    headers: { Authorization: `Bearer ${token}`, Accept: mediaType },
  })
  assert.equal(response.status, 200, `${path} returned HTTP ${response.status}`)
  assert.ok(response.headers.get('content-type')?.split(';')[0] === mediaType,
    `${path} expected ${mediaType}`)
  return mediaType === 'text/csv' ? response.text() : response.json()
}

function parseRows(csv) {
  const source = csv.replace(/^\uFEFF/, '')
  const cell = /(?:"((?:[^"]|"")*)"|([^",\r\n]*))(,|\r?\n|$)/y
  const rows = []
  let row = []
  while (cell.lastIndex < source.length) {
    const match = cell.exec(source)
    assert.ok(match, 'Malformed report CSV field')
    const [, quoted, unquoted, delimiter] = match
    row.push(quoted === undefined ? unquoted : quoted.replaceAll('""', '"'))
    if (delimiter === ',') {
      assert.ok(cell.lastIndex < source.length, 'Truncated report CSV row')
    } else {
      assert.equal(row.length, fields.length, 'Unexpected report CSV row width')
      rows.push(row)
      row = []
    }
  }
  assert.deepEqual(rows.shift(), fields, 'Unexpected report CSV header')
  return rows.map(values => Object.fromEntries(fields.map((field, index) => [field, values[index]])))
}

function expectNumber(value, expected, label) {
  assert.ok(value !== null && value !== undefined && String(value).trim() !== ''
    && Number(value) === expected, `${label} did not equal ${expected}`)
}

export async function verifyCsv(adminToken, { eventId, bookingId, quantity, amount }) {
  const expectedAmount = Number(amount)
  assert.ok(Number.isFinite(expectedAmount) && expectedAmount > 0, 'Expected a positive payment amount')
  assert.ok(Number.isSafeInteger(quantity) && quantity > 0, 'Expected a positive ticket quantity')

  const csv = await readReport('bookings/admin/reports/csv', adminToken,
    { dataset: 'DEMO', eventId }, 'text/csv')
  const rows = parseRows(csv)
  const singleRow = section => {
    const matches = rows.filter(row => row.section === section)
    assert.equal(matches.length, 1, `Expected one CSV ${section} row`)
    return matches[0]
  }
  const filters = singleRow('filters')
  assert.equal(filters.event_id, 'DEMO')
  assert.ok(filters.event_name.split(';').includes(`event=${eventId}`), 'CSV event filter mismatch')
  const summary = singleRow('summary')
  const event = singleRow('event')
  assert.equal(event.event_id, eventId)
  expectNumber(event.total_capacity, 20, 'CSV capacity')
  expectNumber(event.available, 20 - quantity, 'CSV available stock')
  expectNumber(event.held, 0, 'CSV held stock')
  expectNumber(summary.created_orders, 1, 'CSV created orders')
  for (const row of [summary, event]) {
    expectNumber(row.paid_orders, 1, `CSV ${row.section} paid orders`)
    expectNumber(row.revenue, expectedAmount, `CSV ${row.section} revenue`)
    expectNumber(row.issued_tickets, quantity, `CSV ${row.section} issued tickets`)
    expectNumber(row.customers, 1, `CSV ${row.section} customers`)
  }

  // The CSV aggregates by event. Use the order and transaction APIs to tie it to this booking.
  const params = { eventId, search: bookingId, size: 2 }
  const [orders, transactions] = await Promise.all([
    readReport('bookings/admin/orders', adminToken, params, 'application/json'),
    readReport('bookings/admin/transactions', adminToken, { ...params, status: 'MATCHED' }, 'application/json'),
  ])
  assert.equal(orders.items.length, 1, 'Expected one matching booking')
  const [order] = orders.items
  assert.ok(order.id === bookingId && order.event_id === eventId && order.dataset === 'DEMO'
    && order.status === 'CONFIRMED', 'Expected the confirmed DEMO booking for this event')
  expectNumber(order.total_amount, expectedAmount, 'Booking total')
  expectNumber(order.ticket_count, quantity, 'Booking issued tickets')

  assert.equal(transactions.items.length, 1, 'Expected one matching payment')
  const [payment] = transactions.items
  assert.ok(payment.booking_id === bookingId && payment.event_id === eventId && payment.dataset === 'DEMO'
    && payment.outcome === 'MATCHED' && payment.transfer_type === 'in', 'Expected a matched inbound DEMO payment')
  expectNumber(payment.transfer_amount, expectedAmount, 'Matched payment amount')

  return { dataset: 'DEMO', eventId, bookingId, paidOrders: 1, issuedTickets: quantity,
    revenue: expectedAmount, paymentOutcome: 'MATCHED' }
}
