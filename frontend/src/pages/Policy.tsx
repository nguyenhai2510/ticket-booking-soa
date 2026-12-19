import { Link } from 'react-router-dom';
import { useBrand } from '@/components/BrandProvider';
export default function Policy({ kind }: { kind: 'privacy' | 'terms' }) {
  const brand = useBrand(); const title = kind === 'privacy' ? 'Chính sách bảo mật' : 'Điều khoản dịch vụ';
  const text = kind === 'privacy' ? brand.privacyPolicy : brand.termsPolicy;
  return <main className="mx-auto max-w-3xl space-y-6 p-6"><Link to="/" className="text-brand-ink">← {brand.siteName}</Link><h1 className="text-3xl font-bold">{title}</h1><div className="whitespace-pre-wrap">{text || 'Đang cập nhật'}</div></main>;
}
