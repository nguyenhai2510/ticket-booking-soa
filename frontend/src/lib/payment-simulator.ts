export const paymentSimulatorEnabled = import.meta.env.VITE_PAYMENT_SIMULATOR === 'true';
export const paymentSimulatorPath = '/admin/payment-simulator';

export function paymentSimulatorOrderUrl(bookingId: string): string {
  return `${paymentSimulatorPath}?bookingId=${encodeURIComponent(bookingId)}`;
}
