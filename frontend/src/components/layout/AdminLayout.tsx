import { useEffect } from 'react';
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { CalendarDays, ChartNoAxesColumn, FlaskConical, Images, ReceiptText, Settings, Users } from 'lucide-react';
import { useBrand } from '@/components/BrandProvider';
import { brandImage } from '@/api/brandService';
import { paymentSimulatorEnabled } from '@/lib/payment-simulator';

const items = [
  { path: 'dashboard', label: 'Báo cáo', icon: ChartNoAxesColumn },
  { path: 'events', label: 'Sự kiện', icon: CalendarDays },
  { path: 'sliders', label: 'Banner', icon: Images },
  { path: 'users', label: 'Người dùng', icon: Users },
  { path: 'operations', label: 'Đơn và giao dịch', icon: ReceiptText },
  ...(paymentSimulatorEnabled ? [{ path: 'payment-simulator', label: 'Mô phỏng thanh toán', icon: FlaskConical }] : []),
  { path: 'branding', label: 'Thương hiệu', icon: Settings },
];
export default function AdminLayout() {
  const brand = useBrand(); const location = useLocation(); const navigate = useNavigate();
  useEffect(() => {
    if (!localStorage.getItem('userId')) navigate('/login', { replace: true, state: { from: location.pathname + location.search } });
    else if (localStorage.getItem('userRole') !== 'ADMIN') navigate('/', { replace: true });
  }, [location.pathname, location.search, navigate]);
  const title = items.find(item => location.pathname === `/admin/${item.path}`)?.label || 'Quản trị';
  return <div className="flex h-screen w-full flex-col overflow-hidden bg-background text-on-background md:flex-row">
    <aside className="z-40 flex w-full shrink-0 flex-col border-b border-outline-variant bg-surface-container-low p-2 md:h-screen md:w-64 md:border-b-0 md:border-r md:p-4">
      <a href="/" className="flex items-center gap-3 px-3 py-3 text-xl font-bold text-brand-ink">
        {brand.hasLogo ? <img className="h-10 w-10 object-contain" src={brandImage('logo', brand.version)} alt="" /> : <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-primary text-on-primary">✦</span>}{brand.siteName}
      </a>
      <nav aria-label="Quản trị" className="flex gap-1 overflow-x-auto md:flex-col md:overflow-visible">
        {items.map(({ path, label, icon: Icon }) => <NavLink key={path} to={`/admin/${path}`} className={({ isActive }) => `flex shrink-0 items-center gap-3 rounded-lg px-3 py-2 text-sm focus-visible:outline-2 focus-visible:outline-primary ${isActive ? 'bg-primary-container font-bold text-on-primary-container' : 'text-on-surface-variant hover:bg-surface-container-highest'}`}><Icon size={19} aria-hidden="true" />{label}</NavLink>)}
      </nav>
    </aside>
    <main className="flex min-h-0 flex-1 flex-col overflow-hidden"><header className="border-b border-outline-variant bg-surface px-6 py-4"><h2 className="text-xl font-bold">{title}</h2></header><div className="flex-1 overflow-y-auto p-4 md:p-6"><Outlet /></div></main>
  </div>;
}
