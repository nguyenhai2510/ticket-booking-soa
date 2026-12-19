import { createContext, useContext, useEffect, useState, type ReactNode } from 'react';
import { brandImage, brandService, defaultBranding, type Branding } from '@/api/brandService';
const BrandContext = createContext<Branding>(defaultBranding);
function contrastingText(hex: string) {
  const channels = [1, 3, 5].map(i => parseInt(hex.slice(i, i + 2), 16) / 255).map(c => c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4);
  const luminance = channels[0] * 0.2126 + channels[1] * 0.7152 + channels[2] * 0.0722;
  return luminance > 0.179 ? '#000000' : '#ffffff';
}
export function BrandProvider({ children }: { children: ReactNode }) {
  const [brand, setBrand] = useState(defaultBranding);
  useEffect(() => { let live = true; brandService.get().then(value => { if (live) setBrand(value); }).catch(() => {}); return () => { live = false; }; }, []);
  useEffect(() => {
    document.title = brand.siteName;
    const siteName = document.querySelector<HTMLMetaElement>('meta[property="og:site_name"]');
    if (siteName) siteName.content = brand.siteName;
    const root = document.documentElement; root.style.setProperty('--color-primary', brand.primaryColor);
    root.style.setProperty('--color-primary-container', brand.primaryColor);
    root.style.setProperty('--color-surface-tint', brand.primaryColor);
    root.style.setProperty('--color-primary-fixed', `color-mix(in srgb, ${brand.primaryColor} 18%, white)`);
    root.style.setProperty('--color-primary-fixed-dim', `color-mix(in srgb, ${brand.primaryColor} 32%, white)`);
    root.style.setProperty('--color-inverse-primary', `color-mix(in srgb, ${brand.primaryColor} 32%, white)`);
    root.style.setProperty('--color-on-primary-fixed', `color-mix(in srgb, ${brand.primaryColor} 25%, black)`);
    root.style.setProperty('--color-on-primary-fixed-variant', `color-mix(in srgb, ${brand.primaryColor} 35%, black)`);
    root.style.setProperty('--color-on-primary', contrastingText(brand.primaryColor));
    root.style.setProperty('--color-primary-foreground', contrastingText(brand.primaryColor));
    root.style.setProperty('--color-on-primary-container', contrastingText(brand.primaryColor));
    const icon = document.querySelector<HTMLLinkElement>('link[rel="icon"]');
    if (icon) { icon.type = brand.hasFavicon ? 'image/png' : 'image/svg+xml'; icon.href = brand.hasFavicon ? brandImage('favicon', brand.version) : '/favicon.svg'; }
  }, [brand]);
  return <BrandContext.Provider value={brand}>{children}</BrandContext.Provider>;
}
export const useBrand = () => useContext(BrandContext);
