import jpeg from 'jpeg-js'
import jsQR from 'jsqr'
import { bankMemo } from './src/lib/bank-memo.ts'

function checksum(input: string) {
  let crc = 0xffff
  for (const char of input) {
    crc ^= char.charCodeAt(0) << 8
    for (let i = 0; i < 8; i++) {
      crc = ((crc << 1) ^ (crc & 0x8000 ? 0x1021 : 0)) & 0xffff
    }
  }
  return crc.toString(16).toUpperCase().padStart(4, '0')
}

let cached: { bytes: Buffer; recipient: string } | undefined

export function readRecipient(bytes: Buffer) {
  if (cached?.bytes.equals(bytes)) return cached.recipient
  const image = jpeg.decode(bytes, { useTArray: true, maxResolutionInMP: 8, maxMemoryUsageInMB: 128 })
  const raw = jsQR(new Uint8ClampedArray(image.data), image.width, image.height)?.data ?? ''
  // Accept only a static VPBank account transfer. Reuse the exact NAPAS recipient block.
  const match = /^000201010211(38\d{2}0010A00000072701\d{2}000697043201\d{2}\d{1,19}0208QRIBFTTA)53037045802VN(?:6200)?6304([A-Fa-f0-9]{4})$/.exec(raw)
  if (!match || checksum(raw.slice(0, -4)) !== match[2].toUpperCase()) throw new Error('Invalid VPBank QR')
  const recipient = match[1]
  if (Number(recipient.slice(2, 4)) !== recipient.length - 4
    || Number(recipient.slice(20, 22)) !== recipient.length - 34
    || Number(recipient.slice(34, 36)) !== recipient.length - 48) throw new Error('Invalid recipient length')
  cached = { bytes, recipient }
  return recipient
}

function field(tag: string, value: string) {
  return tag + String(value.length).padStart(2, '0') + value
}

export function transferQr(recipient: string, amount: number, id: string) {
  if (!Number.isSafeInteger(amount) || amount <= 0 || String(amount).length > 13) throw new Error('Invalid VND amount')
  const memo = bankMemo(id)
  const body = '000201010212' + recipient + '5303704' + field('54', String(amount))
    + '5802VN' + field('62', field('08', memo)) + '6304'
  return { amount, memo, payload: body + checksum(body) }
}
