import axiosClient from './axiosClient';

export type BookingStatus =
  | 'PENDING'
  | 'RESERVED'
  | 'CONFIRMED'
  | 'FAILED'
  | 'CANCELLED'
  | 'COMPENSATING';

export interface BookingItem {
  id: string;
  ticketCategoryId: string;
  quantity: number;
  price: number;
}

export interface Booking {
  id: string;
  userId: string;
  eventId: string;
  dataset?: 'REAL' | 'DEMO' | 'ACCEPTANCE';
  totalAmount: number;
  status: BookingStatus;
  bookingTime?: string;
  reservedUntil?: string;
  serverTime?: string;
  paymentState?: 'WAITING' | 'PROCESSING' | 'REVIEW' | 'CONFIRMED' | 'UNAVAILABLE';
  contactName?: string | null;
  contactEmail?: string | null;
  contactPhone?: string | null;
  items: BookingItem[];
}

export interface PaymentInstructions {
  bank: string;
  account: string;
  amount: number;
  content: string;
  qrUrl: string;
  expiresAt: string;
}

export interface IssuedTicket {
  id: string;
  ticketCategoryId: string;
  ordinal: number;
  issuedAt: string;
}

export interface CreateBookingItem {
  ticketCategoryId: string;
  quantity: number;
}

export interface CreateBookingPayload {
  userId: string;
  eventId: string;
  items: CreateBookingItem[];
  contactName: string;
  contactPhone: string;
  contactEmail: string;
  expectedTotal: number;
}


export const bookingService = {
  createBooking: async (payload: CreateBookingPayload): Promise<Booking> => {
    return await axiosClient.post('/api/bookings', payload);
  },

  getBooking: async (id: string): Promise<Booking> => {
    return await axiosClient.get(`/api/bookings/${id}`);
  },

  getMyBookings: async (): Promise<Booking[]> => {
    return await axiosClient.get('/api/bookings/mine');
  },

  getPaymentInfo: async (id: string): Promise<PaymentInstructions> => {
    return await axiosClient.get(`/api/bookings/${id}/payment-info`);
  },

  getTickets: async (bookingId: string): Promise<IssuedTicket[]> => {
    return await axiosClient.get(`/api/bookings/${bookingId}/tickets`);
  },

  resendTicketEmail: async (bookingId: string): Promise<void> => {
    await axiosClient.post(`/api/bookings/${bookingId}/ticket-email/resend`, {});
  },

  downloadTicket: async (bookingId: string, ticketId: string, format: 'png' | 'pdf'): Promise<Blob> => {
    const filename = format === 'png' ? 'qr.png' : 'ticket.pdf';
    return await axiosClient.get<unknown, Blob>(`/api/bookings/${bookingId}/tickets/${ticketId}/${filename}`, { responseType: 'blob' });
  },

  cancelBooking: async (id: string): Promise<Booking> => {
    return await axiosClient.post(`/api/bookings/${id}/cancel`, {});
  },
};
