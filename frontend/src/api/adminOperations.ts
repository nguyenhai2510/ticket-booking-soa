import axiosClient from './axiosClient';

type Dataset = 'REAL' | 'DEMO' | 'ACCEPTANCE';
export type AdminOrder = { id: string; user_id: string; event_id: string; dataset: Dataset; status: string; total_amount: number; booking_time: string; reserved_until: string | null; contact_name: string | null; contact_email: string | null; contact_phone: string | null; ticket_count: number };
export type AdminTicket = { id: string; booking_id: string; event_id: string; dataset: Dataset; ticket_category_id: string; ordinal: number; issued_at: string; contact_name: string | null; contact_email: string | null };
export type AdminTransaction = { provider_id: string; booking_id: string | null; event_id: string | null; dataset: Dataset | null; transfer_amount: string; transfer_type: string; transaction_time: string; outcome: string; reason: string | null; gateway: string | null; reference_code: string | null; content: string | null; contact_email: string | null };
export type Audit = { admin_id: string; action: string; reason: string; created_at: string };
export type Page<T> = { items: T[]; page: number; hasNext: boolean };
export type Filter = { search: string; status?: string; eventId?: string; page: number; size: number };

export const adminOperations = {
  orders: (params: Filter) => axiosClient.get<unknown, Page<AdminOrder>>('/api/bookings/admin/orders', { params }),
  tickets: (params: Filter) => axiosClient.get<unknown, Page<AdminTicket>>('/api/bookings/admin/tickets', { params }),
  transactions: (params: Filter) => axiosClient.get<unknown, Page<AdminTransaction>>('/api/bookings/admin/transactions', { params }),
  cancel: (id: string, reason: string) => axiosClient.post(`/api/bookings/admin/orders/${id}/cancel`, { confirmed: true, reason }),
  orderActions: (id: string) => axiosClient.get<unknown, Audit[]>(`/api/bookings/admin/orders/${id}/actions`),
  transactionActions: (id: string) => axiosClient.get<unknown, Audit[]>(`/api/bookings/reconciliation/${id}/actions`),
  approve: (id: string, reason: string, bookingId?: string) => axiosClient.post(`/api/bookings/reconciliation/${id}/approve`, { reason, bookingId: bookingId || null }),
  resolve: (id: string, reason: string) => axiosClient.post(`/api/bookings/reconciliation/${id}/resolve-externally`, { reason }),
};
