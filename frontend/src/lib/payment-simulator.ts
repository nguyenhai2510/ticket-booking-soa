import { bookingFromMemo } from './bank-memo';

export const paymentSimulatorEnabled = import.meta.env.VITE_PAYMENT_SIMULATOR === 'true';
export const paymentSimulatorPath = '/admin/payment-simulator';

export function paymentSimulatorOrderUrl(bookingId: string): string {
  return `${paymentSimulatorPath}?bookingId=${encodeURIComponent(bookingId)}`;
}

export function demoReference(id: string) {
  return 'EP' + id.replace(/-/g, '').toUpperCase();
}

export function demoQrText(reference: string, amount: number) {
  return `EventPass DEMO - KHONG CHUYEN TIEN\n${reference}\n${amount} VND`;
}

export function parseDemoOrder(input: string) {
  const text = input.trim().toLowerCase();
  const booking = bookingFromMemo(text);
  if (booking) return booking;
  const reference = /^(?:eventpass demo - khong chuyen tien\s*)?ep([0-9a-f]{32})(?:\s*\d+(?:\.\d+)? vnd)?$/.exec(text);
  return reference ? reference[1].replace(/^(.{8})(.{4})(.{4})(.{4})(.{12})$/, '$1-$2-$3-$4-$5') : text;
}
