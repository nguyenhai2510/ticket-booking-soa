import axiosClient from './axiosClient';
export type Branding = {
  siteName: string; primaryColor: string; contactEmail: string; contactPhone: string; address: string;
  facebookUrl: string; instagramUrl: string; privacyPolicy: string; termsPolicy: string;
  version: number; hasLogo: boolean; hasFavicon: boolean; updatedBy?: string; updatedAt?: string;
};
export const defaultBranding: Branding = { siteName: 'EventPass', primaryColor: '#3525CD', contactEmail: '', contactPhone: '', address: '', facebookUrl: '', instagramUrl: '', privacyPolicy: '', termsPolicy: '', version: 0, hasLogo: false, hasFavicon: false };
export const brandImage = (kind: 'logo' | 'favicon', version: number) => `${(axiosClient.defaults.baseURL || '').replace(/\/$/, '')}/api/events/branding/images/${kind}?v=${version}`;
export const brandService = {
  get: () => axiosClient.get<unknown, Branding>('/api/events/branding'),
  getAdmin: () => axiosClient.get<unknown, Branding>('/api/events/admin/branding'),
  save: (settings: Branding, logo: File | null, favicon: File | null, removeLogo: boolean, removeFavicon: boolean) => {
    const body = new FormData();
    body.append('settings', new Blob([JSON.stringify({ ...settings, confirmed: true, removeLogo, removeFavicon })], { type: 'application/json' }));
    if (logo) body.append('logo', logo); if (favicon) body.append('favicon', favicon);
    return axiosClient.put<unknown, Branding>('/api/events/admin/branding', body, { headers: { 'Content-Type': 'multipart/form-data' } });
  },
};
