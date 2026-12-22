import axiosClient from './axiosClient';

export type SimulatorScenario = 'SUCCESS' | 'UNDERPAY' | 'OVERPAY' | 'WRONG_CONTENT' | 'DUPLICATE' | 'LATE';

export type SimulatorResult = {
  providerId: string;
  outcome: string;
  reason: string | null;
  amount: number;
  bookingId: string;
};

export function simulatePayment(bookingId: string, scenario: SimulatorScenario): Promise<SimulatorResult> {
  return axiosClient.post<unknown, SimulatorResult>('/api/bookings/admin/payment-simulator', { bookingId, scenario });
}
