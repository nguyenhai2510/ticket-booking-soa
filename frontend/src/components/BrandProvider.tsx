import { createContext, useContext, useEffect, useState, type ReactNode } from 'react';
import { brandImage, brandService, defaultBranding, type Branding } from '@/api/brandService';
import { brandInk, contrastingText } from '@/lib/brand-colors';
import { setPageMetadata } from '@/lib/page-metadata';
const BrandContext = createContext<Branding>(defaultBranding);
export function BrandProvider({ children }: { children: ReactNode }) {
  const [brand, setBrand] = useState(defaultBranding);
  useEffect(() => { let live = true; brandService.get().then(value => { if (live) setBrand(value); }).catch(() => {}); return () => { live = false; }; }, []);
  useEffect(() => {
    if (!/^\/events\/[^/]+\/?$/.test(window.location.pathname)) setPageMetadata(document, window.location.origin, brand.siteName);
    const root = document.documentElement; root.style.setProperty('--color-primary', brand.primaryColor);
    root.style.setProperty('--color-brand-ink', brandInk(brand.primaryColor));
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
