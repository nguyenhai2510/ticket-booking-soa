import { Ticket } from 'lucide-react';
import { brandImage } from '@/api/brandService';
import { useBrand } from '@/components/BrandProvider';
export function BrandIcon() {
  const brand = useBrand();
  return brand.hasLogo ? <img src={brandImage('logo', brand.version)} className="h-9 w-9 object-contain" alt="" /> : <Ticket className="h-7 w-7" aria-hidden="true" />;
}
