import { userService, type User } from '@/api/userService';
import { toast } from 'sonner';
import { clearSession } from '@/api/session';
import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useRequireAuth } from '@/hooks/useRequireAuth';
import { formatCurrency, formatEventDate } from '@/lib/format';
import { eventService, eventImageSrc, type Event } from '@/api/eventService';
import { bookingService } from '@/api/bookingService';

interface LocalBooking {
  id: string;
  eventId: string;
  totalAmount: number;
  status: string;
  bookingTime?: string;
  items?: Array<{
    ticketCategoryId: string;
    quantity: number;
    price: number;
  }>;
}

export default function Profile() {
  useRequireAuth();
  const navigate = useNavigate();
  
  const [account, setAccount] = useState<User>();
  const [sending, setSending] = useState(false);
  useEffect(() => {
    userService.me().then(setAccount).catch(() => toast.error('Không thể tải hồ sơ.'));
  }, []);

  async function resend() {
    setSending(true);
    try {
      const latest = await userService.me();
      setAccount(latest);
      if (latest.emailVerified) return;
      await userService.resendVerification();
      toast.success('Kiểm tra hộp thư và thư rác. Mỗi phút chỉ gửi một liên kết xác minh.');
    } catch {
      toast.error('Không thể yêu cầu gửi lại. Hãy thử lại sau.');
    } finally {
      setSending(false);
    }
  }

  const [activeTab, setActiveTab] = useState<'upcoming' | 'past'>('upcoming');
  const [realBookings, setRealBookings] = useState<LocalBooking[]>([]);
  const [ordersLoading, setOrdersLoading] = useState(true);
  const [ordersError, setOrdersError] = useState(false);
  const [eventsMap, setEventsMap] = useState<Record<string, Event>>({});

  const username = localStorage.getItem('username') || 'Khách hàng';
  const userRole = localStorage.getItem('userRole') || 'USER';
  const isAdmin = userRole === 'ADMIN';

  const handleLogout = () => {
    clearSession();
    navigate('/login');
  };

  useEffect(() => {
    let active = true;
    bookingService.getMyBookings().then(bookings => {
      if (!active) return;
      setRealBookings(bookings);
      const ids = Array.from(new Set(bookings.map(booking => booking.eventId)));
      ids.forEach(id => {
        eventService.getEventById(id).then(event => {
          if (active) setEventsMap(previous => ({ ...previous, [id]: event }));
        }).catch(() => {});
      });
    }).catch(() => { if (active) setOrdersError(true); })
      .finally(() => { if (active) setOrdersLoading(false); });
    return () => { active = false; };
  }, []);

  const bookingLabel = (status: string) => ({
    RESERVED: 'Đang giữ vé', PENDING: 'Đang xử lý', CONFIRMED: 'Đã thanh toán',
    CANCELLED: 'Đã hủy hoặc hết hạn', FAILED: 'Không thể giữ vé', COMPENSATING: 'Đang xử lý',
  }[status] ?? status);

  const getTicketCategoryNames = (b: LocalBooking) => {
    if (!b.items || b.items.length === 0) return 'Chưa có thông tin hạng vé';
    const event = eventsMap[b.eventId];
    if (!event || !event.ticketCategories) return 'Không tải được tên hạng vé';
    return b.items
      .map((item) => {
        const cat = event.ticketCategories?.find((c) => c.id === item.ticketCategoryId);
        return `${cat?.name || 'Vé'} x${item.quantity}`;
      })
      .join(', ');
  };

  const now = new Date();

  const upcomingBookings = realBookings.filter((b) => {
    const event = eventsMap[b.eventId];
    if (!event) return true; // Default to upcoming while loading event
    return new Date(event.eventDate) >= now;
  });

  const pastBookings = realBookings.filter((b) => {
    const event = eventsMap[b.eventId];
    if (!event) return false;
    return new Date(event.eventDate) < now;
  });

  return (
    <div className="bg-surface text-on-surface font-body-base antialiased min-h-screen flex flex-col pt-16">
      
      {/* TopNavBar */}
      <header className="fixed top-0 w-full z-50 flex justify-between items-center px-gutter h-16 mx-auto bg-surface/80 backdrop-blur-md border-b border-outline-variant shadow-sm transition-colors duration-200">
        <div className="max-w-container-max mx-auto w-full flex justify-between items-center">
          {/* Brand */}
          <div className="flex items-center gap-inline-gap lg:gap-8">
            <a 
              className="font-h2 text-h2 font-bold text-primary flex items-center gap-2 mr-4 cursor-pointer" 
              onClick={() => navigate('/')}
            >
              <span className="material-symbols-outlined" style={{ fontVariationSettings: "'FILL' 1" }}>confirmation_number</span>
              EventPass
            </a>
          </div>

          {/* Navigation Links */}
          <nav className="hidden md:flex items-center gap-inline-gap lg:gap-6">
            <a onClick={() => navigate('/')} className="font-label-md text-label-md text-on-surface-variant hover:text-primary hover:bg-surface-container-low px-3 py-1 rounded-md transition-colors cursor-pointer">Khám phá</a>
            <a onClick={() => navigate('/')} className="font-label-md text-label-md text-on-surface-variant hover:text-primary hover:bg-surface-container-low px-3 py-1 rounded-md transition-colors cursor-pointer">Sự kiện</a>
          </nav>

          {/* Actions */}
          <div className="flex items-center gap-inline-gap">
            <button 
              onClick={() => navigate('/')}
              className="hidden lg:flex items-center justify-center bg-primary text-on-primary font-label-md text-label-md px-4 py-2 rounded-lg hover:bg-primary-container hover:text-on-primary-container transition-colors shadow-sm active:scale-95 duration-100"
            >
              Mua thêm vé
            </button>
            <div className="flex items-center gap-2">
              <button 
                onClick={handleLogout}
                title="Đăng xuất"
                className="p-2 text-on-surface-variant hover:text-error hover:bg-surface-container-low rounded-full transition-colors"
              >
                <span className="material-symbols-outlined">logout</span>
              </button>
              <div className="w-8 h-8 rounded-full overflow-hidden ml-2 border border-outline-variant">
                <img 
                  alt="User Avatar" 
                  className="w-full h-full object-cover" 
                  src="https://lh3.googleusercontent.com/aida-public/AB6AXuCGCqEHhsyu61P0bSptPMsjiaRNuKURx44ic-SI3VpM4xb0uf1AMal_Jvs1xn92EcdwsasaAFPyCVBztg0PhkzNSnUxp_logdTbUSgxIh_99NxidRUME9DTnlPdV5W9PJ5UqtPNv02IJcnXqPlMtGsaPceQxkeQm9RFo3fwxTMMsrsqk1kCE25PDHcr9COZxVN5BKuADYF4aseXXUctUrmCeA9o55C0_2aGnMSUzYnLNRkptPs5sMwEo28Nq71m8pZKlnNnBlLbBA"
                />
              </div>
            </div>
          </div>
        </div>
      </header>

      {/* Main Layout Container */}
      <div className="flex-1 flex max-w-container-max mx-auto w-full px-gutter py-8 gap-8">
        
        {/* SideNavBar */}
        <aside className="flex flex-col w-64 p-stack-gap sticky top-24 bg-surface-container-low rounded-xl border border-outline-variant shadow-sm h-fit hidden md:flex">
          <div className="flex flex-col items-center mb-8 pt-4">
            <div className="w-20 h-20 rounded-full overflow-hidden border-2 border-primary mb-3">
              <img 
                alt="User Profile" 
                className="w-full h-full object-cover" 
                src="https://lh3.googleusercontent.com/aida-public/AB6AXuCGCqEHhsyu61P0bSptPMsjiaRNuKURx44ic-SI3VpM4xb0uf1AMal_Jvs1xn92EcdwsasaAFPyCVBztg0PhkzNSnUxp_logdTbUSgxIh_99NxidRUME9DTnlPdV5W9PJ5UqtPNv02IJcnXqPlMtGsaPceQxkeQm9RFo3fwxTMMsrsqk1kCE25PDHcr9COZxVN5BKuADYF4aseXXUctUrmCeA9o55C0_2aGnMSUzYnLNRkptPs5sMwEo28Nq71m8pZKlnNnBlLbBA"
              />
            </div>
            <h2 className="font-h3 text-h3 text-primary text-center font-bold">{username}</h2>
            <p className="mt-2 text-center break-all">{account?.email}</p>
            {account && (account.emailVerified ?
              <p className="mt-2 text-center text-green-700">Email đã xác minh</p> :
              <div className="mt-4 rounded-xl bg-violet-50 p-4">
                <p>Xác minh email để đặt vé. Liên kết có hiệu lực 24 giờ.</p>
                <button className="mt-2 py-2 font-semibold text-violet-700" disabled={sending} onClick={resend}>
                  {sending ? 'Đang xử lý…' : 'Gửi lại email xác minh'}
                </button>
              </div>)}
            <a className="mt-4 block text-center font-semibold text-violet-700" href="/change-password">Đổi mật khẩu</a>
          </div>
          
          <nav className="flex flex-col gap-2 flex-1">
            <a className="flex items-center gap-3 px-4 py-3 bg-primary text-on-primary rounded-lg font-bold transition-all duration-200" href="#">
              <span className="material-symbols-outlined text-lg">confirmation_number</span>
              <span className="font-label-md text-label-md">Đơn của tôi</span>
            </a>
            <a className="flex items-center gap-3 px-4 py-3 text-on-surface-variant hover:bg-surface-container-highest transition-all rounded-lg cursor-pointer">
              <span className="material-symbols-outlined text-lg">favorite</span>
              <span className="font-label-md text-label-md">Sự kiện đã lưu</span>
            </a>
            <a className="flex items-center gap-3 px-4 py-3 text-on-surface-variant hover:bg-surface-container-highest transition-all rounded-lg cursor-pointer">
              <span className="material-symbols-outlined text-lg">payments</span>
              <span className="font-label-md text-label-md">Phương thức thanh toán</span>
            </a>
            <a className="flex items-center gap-3 px-4 py-3 text-on-surface-variant hover:bg-surface-container-highest transition-all rounded-lg cursor-pointer">
              <span className="material-symbols-outlined text-lg">settings</span>
              <span className="font-label-md text-label-md">Cài đặt tài khoản</span>
            </a>
            {isAdmin && (
              <>
                <div className="my-2 border-t border-outline-variant/40" />
                <a
                  onClick={() => navigate('/admin')}
                  className="flex items-center gap-3 px-4 py-3 bg-primary-container/30 text-primary rounded-lg font-bold hover:bg-primary-container/60 transition-all duration-200 cursor-pointer"
                >
                  <span className="material-symbols-outlined text-lg" style={{ fontVariationSettings: "'FILL' 1" }}>
                    admin_panel_settings
                  </span>
                  <span className="font-label-md text-label-md">Quản trị hệ thống</span>
                </a>
              </>
            )}
          </nav>
        </aside>

        {/* Main Content Area */}
        <main className="flex-1 flex flex-col gap-stack-gap min-w-0">
          <div className="flex flex-col sm:flex-row sm:items-end justify-between mb-4 border-b border-outline-variant pb-4 gap-4">
            <div>
              <h1 className="font-h1 text-h1 text-on-surface font-bold text-2xl md:text-3xl">Lịch sử đặt vé</h1>
              <p className="font-body-base text-body-base text-on-surface-variant mt-2">Xem và tiếp tục các đơn đặt vé của bạn.</p>
            </div>
            
            <div className="flex gap-2 bg-surface-container-low p-1 rounded-xl border border-outline-variant h-fit">
              <button 
                onClick={() => setActiveTab('upcoming')}
                className={`px-4 py-1.5 rounded-lg font-label-md text-label-md font-semibold transition-all ${
                  activeTab === 'upcoming' 
                    ? 'bg-surface-container-lowest text-primary shadow-sm' 
                    : 'text-on-surface-variant hover:text-on-surface'
                }`}
              >
                Sắp diễn ra
              </button>
              <button 
                onClick={() => setActiveTab('past')}
                className={`px-4 py-1.5 rounded-lg font-label-md text-label-md font-semibold transition-all ${
                  activeTab === 'past' 
                    ? 'bg-surface-container-lowest text-primary shadow-sm' 
                    : 'text-on-surface-variant hover:text-on-surface'
                }`}
              >
                Đã diễn ra
              </button>
            </div>
          </div>

          <div className="flex flex-col gap-4">
            {ordersLoading ? <p role="status">Đang tải đơn đặt vé…</p> : ordersError ? <p role="alert">Không thể tải danh sách đơn. Vui lòng tải lại trang.</p> : activeTab === 'upcoming' ? (
              upcomingBookings.length > 0 ? (
                upcomingBookings.map((b) => {
                  const event = eventsMap[b.eventId];
                  return (
                    <div key={b.id} className="flex flex-col sm:flex-row bg-surface-container-lowest border border-outline-variant rounded-xl shadow-sm hover:shadow-md transition-shadow overflow-hidden group">
                      <div className="w-full sm:w-48 h-48 sm:h-auto shrink-0 bg-surface-container overflow-hidden flex items-center justify-center">
                        {event?.imageUrl ? (
                          <img 
                            alt={event.title} 
                            className="w-full h-full object-cover group-hover:scale-105 transition-transform duration-500" 
                            src={eventImageSrc(event.imageUrl)}
                          />
                        ) : (
                          <div className="w-full h-full bg-primary flex flex-col items-center justify-center text-on-primary p-4">
                            <span className="material-symbols-outlined text-5xl opacity-40">local_activity</span>
                            <span className="text-[10px] uppercase font-bold tracking-wider mt-2">Đơn đặt vé</span>
                          </div>
                        )}
                      </div>
                      <div className="p-card-padding flex flex-col flex-grow justify-center gap-3">
                        <div className="flex justify-between items-start mb-1 gap-4">
                          <h3 className="font-h3 text-h3 text-on-surface group-hover:text-primary font-bold transition-colors text-lg line-clamp-1">
                            {event?.title || 'Đang tải thông tin...'}
                          </h3>
                          <span className="bg-primary/10 text-primary px-3 py-1 rounded-full font-label-sm text-label-sm whitespace-nowrap font-bold">
                            {bookingLabel(b.status)}
                          </span>
                        </div>
                        
                        <div className="flex flex-col gap-1.5">
                          <div className="flex items-center gap-2 text-on-surface-variant">
                            <span className="material-symbols-outlined text-[16px]">qr_code_scanner</span>
                            <span className="font-body-sm text-body-sm select-all font-mono">Mã đơn: {b.id}</span>
                          </div>
                          {event?.eventDate && (
                            <div className="flex items-center gap-2 text-on-surface-variant">
                              <span className="material-symbols-outlined text-[16px]">calendar_month</span>
                              <span className="font-body-sm text-body-sm">{formatEventDate(event.eventDate)}</span>
                            </div>
                          )}
                          {event?.location && (
                            <div className="flex items-center gap-2 text-on-surface-variant">
                              <span className="material-symbols-outlined text-[16px]">location_on</span>
                              <span className="font-body-sm text-body-sm line-clamp-1">{event.location}</span>
                            </div>
                          )}
                          <div className="flex items-center gap-2 text-on-surface-variant">
                            <span className="material-symbols-outlined text-[16px]">payments</span>
                            <span className="font-body-sm text-body-sm font-semibold text-primary">Tổng tiền: {formatCurrency(b.totalAmount)}</span>
                          </div>
                        </div>
                        
                        <div className="mt-auto flex items-center justify-between border-t border-outline-variant pt-3">
                          <div className="flex flex-col">
                            <span className="font-label-sm text-label-sm text-on-surface-variant uppercase tracking-wider text-[10px]">Hạng vé</span>
                            <span className="font-body-base text-body-base font-bold text-on-surface">
                              {getTicketCategoryNames(b)}
                            </span>
                          </div>
                          <button 
                            onClick={() => navigate(`/checkout/${b.id}`)}
                            className="text-primary font-label-md text-label-md font-bold hover:underline flex items-center gap-1 cursor-pointer"
                          >
                            Chi tiết hoá đơn <span className="material-symbols-outlined text-sm">arrow_forward</span>
                          </button>
                        </div>
                      </div>
                    </div>
                  );
                })
              ) : (
                <div className="flex flex-col items-center justify-center py-12 px-4 border border-dashed border-outline-variant rounded-xl bg-surface-container-lowest text-center">
                  <span className="material-symbols-outlined text-4xl text-on-surface-variant/60 mb-2">event_busy</span>
                  <p className="font-label-md text-label-md text-on-surface-variant">Không có đơn nào cho sự kiện sắp diễn ra</p>
                  <button 
                    onClick={() => navigate('/')}
                    className="mt-4 bg-primary text-on-primary font-label-md text-label-md px-4 py-2 rounded-lg hover:bg-primary-container hover:text-on-primary-container transition-colors shadow-sm"
                  >
                    Khám phá sự kiện
                  </button>
                </div>
              )
            ) : (
              pastBookings.length > 0 ? (
                pastBookings.map((b) => {
                  const event = eventsMap[b.eventId];
                  return (
                    <div key={b.id} className="flex flex-col sm:flex-row bg-surface-container-lowest border border-outline-variant rounded-xl shadow-sm hover:shadow-md transition-shadow overflow-hidden group opacity-80">
                      <div className="w-full sm:w-48 h-48 sm:h-auto shrink-0 bg-surface-container overflow-hidden flex items-center justify-center grayscale">
                        {event?.imageUrl ? (
                          <img 
                            alt={event.title} 
                            className="w-full h-full object-cover group-hover:scale-105 transition-transform duration-500" 
                            src={eventImageSrc(event.imageUrl)}
                          />
                        ) : (
                          <div className="w-full h-full bg-primary flex flex-col items-center justify-center text-on-primary p-4">
                            <span className="material-symbols-outlined text-5xl opacity-40">local_activity</span>
                            <span className="text-[10px] uppercase font-bold tracking-wider mt-2">Đơn đặt vé</span>
                          </div>
                        )}
                      </div>
                      <div className="p-card-padding flex flex-col flex-grow justify-center gap-3">
                        <div className="flex justify-between items-start mb-1 gap-4">
                          <h3 className="font-h3 text-h3 text-on-surface group-hover:text-primary font-bold transition-colors text-lg line-clamp-1 line-through decoration-outline">
                            {event?.title || 'Đang tải thông tin...'}
                          </h3>
                          <span className="bg-surface-container-highest text-on-surface-variant px-3 py-1 rounded-full font-label-sm text-label-sm whitespace-nowrap font-bold">
                            {bookingLabel(b.status)}
                          </span>
                        </div>
                        
                        <div className="flex flex-col gap-1.5">
                          <div className="flex items-center gap-2 text-on-surface-variant">
                            <span className="material-symbols-outlined text-[16px]">qr_code_scanner</span>
                            <span className="font-body-sm text-body-sm select-all font-mono">Mã đơn: {b.id}</span>
                          </div>
                          {event?.eventDate && (
                            <div className="flex items-center gap-2 text-on-surface-variant">
                              <span className="material-symbols-outlined text-[16px]">calendar_month</span>
                              <span className="font-body-sm text-body-sm">{formatEventDate(event.eventDate)}</span>
                            </div>
                          )}
                          {event?.location && (
                            <div className="flex items-center gap-2 text-on-surface-variant">
                              <span className="material-symbols-outlined text-[16px]">location_on</span>
                              <span className="font-body-sm text-body-sm line-clamp-1">{event.location}</span>
                            </div>
                          )}
                          <div className="flex items-center gap-2 text-on-surface-variant">
                            <span className="material-symbols-outlined text-[16px]">payments</span>
                            <span className="font-body-sm text-body-sm font-semibold text-primary">Tổng tiền: {formatCurrency(b.totalAmount)}</span>
                          </div>
                        </div>
                        
                        <div className="mt-auto flex items-center justify-between border-t border-outline-variant pt-3">
                          <div className="flex flex-col">
                            <span className="font-label-sm text-label-sm text-on-surface-variant uppercase tracking-wider text-[10px]">Hạng vé</span>
                            <span className="font-body-base text-body-base font-bold text-on-surface">
                              {getTicketCategoryNames(b)}
                            </span>
                          </div>
                          <button 
                            onClick={() => navigate(`/checkout/${b.id}`)}
                            className="text-primary font-label-md text-label-md font-bold hover:underline flex items-center gap-1 cursor-pointer"
                          >
                            Chi tiết hoá đơn <span className="material-symbols-outlined text-sm">arrow_forward</span>
                          </button>
                        </div>
                      </div>
                    </div>
                  );
                })
              ) : (
                <div className="flex flex-col items-center justify-center py-12 px-4 border border-dashed border-outline-variant rounded-xl bg-surface-container-lowest text-center">
                  <span className="material-symbols-outlined text-4xl text-on-surface-variant/60 mb-2">history</span>
                  <p className="font-label-md text-label-md text-on-surface-variant">Bạn chưa tham gia sự kiện nào trước đây</p>
                </div>
              )
            )}
          </div>
        </main>
        
      </div>
    </div>
  );
}
