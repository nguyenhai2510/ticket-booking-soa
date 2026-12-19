import axiosClient from './axiosClient';
export interface Slide { id: string; title: string; imageUrl: string; linkUrl: string; displayOrder: number; isActive: boolean }
export const sliderService = {
  getSlides: () => axiosClient.get<unknown, Slide[]>('/api/events/admin/branding/banners'),
  getPublicSlides: () => axiosClient.get<unknown, Slide[]>('/api/events/branding/banners'),
  createSlide: (data: Omit<Slide, 'id'>) => axiosClient.post<unknown, Slide>('/api/events/admin/branding/banners', data),
  updateSlide: (id: string, data: Partial<Slide>) => axiosClient.put<unknown, Slide>(`/api/events/admin/branding/banners/${id}`, data),
  deleteSlide: (id: string) => axiosClient.delete(`/api/events/admin/branding/banners/${id}`),
};
