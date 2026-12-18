import axiosClient from './axiosClient';

export interface TicketCategory {
  id: string;
  name: string;
  price: number;
  totalQuantity: number;
  availableQuantity: number;
  benefits?: string | null;
}

export interface Event {
  id: string;
  title: string;
  description?: string | null;
  location: string;
  eventDate: string;
  imageUrl?: string | null;
  version?: number;
  createdAt?: string | null;
  maxTicketsPerOrder?: number;
  salesStartAt?: string | null;
  salesEndAt?: string | null;
  publicationStatus?: 'DRAFT' | 'PUBLISHED';
  lifecycleStatus?: 'DRAFT' | 'UPCOMING' | 'ON_SALE' | 'SOLD_OUT' | 'CLOSED' | 'COMPLETED' | 'CANCELLED';
  category?: string | null;
  mapUrl?: string | null;
  contactInfo?: string | null;
  terms?: string | null;
  featured?: boolean;
  ticketCategories?: TicketCategory[];
}

export const eventService = {
  getAdminEvents: async (): Promise<Event[]> => await axiosClient.get('/api/events/admin'),
  createDraft: async (event: Partial<Event>): Promise<Event> => await axiosClient.post('/api/events/admin/drafts', event),
  updateDraft: async (id: string, event: Partial<Event>): Promise<Event> => await axiosClient.put(`/api/events/admin/drafts/${id}`, event),
  publishDraft: async (id: string): Promise<Event> => await axiosClient.post(`/api/events/admin/drafts/${id}/publish`, {}),
  uploadImage: async (file: File): Promise<{ imageUrl: string }> => {
    const data = new FormData(); data.append('file', file);
    return await axiosClient.post('/api/events/admin/images', data, { headers: { 'Content-Type': 'multipart/form-data' } });
  },
  previewImage: async (id: string): Promise<Blob> => await axiosClient.get<unknown, Blob>(`/api/events/admin/images/${id}`, { responseType: 'blob' }),
  getEvents: async (): Promise<Event[]> => {
    return await axiosClient.get('/api/events');
  },

  getEventById: async (id: string): Promise<Event> => {
    return await axiosClient.get(`/api/events/${id}`);
  },

  createEvent: async (event: Partial<Event>): Promise<Event> => {
    return await axiosClient.post('/api/events', event);
  },

  updateEvent: async (id: string, event: Partial<Event>): Promise<Event> => {
    return await axiosClient.put(`/api/events/${id}`, event);
  },

  deleteEvent: async (id: string): Promise<void> => {
    return await axiosClient.delete(`/api/events/${id}`);
  },
};

export const eventImageSrc = (url: string) => url.startsWith('/api/events/images/')
  ? `${(axiosClient.defaults.baseURL || '').replace(/\/$/, '')}${url}` : url;
