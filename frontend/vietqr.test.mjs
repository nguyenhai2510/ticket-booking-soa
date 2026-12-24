import test from 'node:test'
import assert from 'node:assert/strict'
import { bankMemo, bookingFromMemo } from './src/lib/bank-memo.ts'
import { transferQr } from './vietqr.ts'

const id = '00000000-0000-0000-0000-000000000001'
const recipient = '3804TEST'

test('25-character memo preserves the complete booking ID', () => {
  for (const value of [id, 'ffffffff-ffff-ffff-ffff-ffffffffffff', 'ee520874-01bf-4c61-98ae-46c29192beab']) {
    const memo = bankMemo(value)
    assert.match(memo, /^[A-Z0-9]{25}$/)
    assert.equal(bookingFromMemo(memo.toLowerCase()), value)
  }
  assert.equal(bookingFromMemo('Z'.repeat(25)), null)
  assert.equal(bookingFromMemo('0'.repeat(24)), null)
})

test('dynamic QR contains the VND amount, purpose and expected CRC', () => {
  const first = transferQr(recipient, 120000, id)
  assert.equal(first.payload, '000201010212' + recipient + '530370454061200005802VN62290825' + '0'.repeat(24) + '16304BD77')
  const next = transferQr(recipient, 240000, id.slice(0, -1) + '2')
  assert.notEqual(first.memo, next.memo)
  assert.ok(next.payload.includes('5406240000'))
  for (const invalid of [0, -1, 1.5, NaN, 1e13]) assert.throws(() => transferQr(recipient, invalid, id))
})
