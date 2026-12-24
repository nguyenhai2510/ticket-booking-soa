import { Input } from '@/components/ui/input';
import { Button } from '@/components/ui/button';
import { BrandIcon } from '@/components/BrandIcon';
import { useBrand } from '@/components/BrandProvider';
import { userService } from '@/api/userService';
import { clearSession } from '@/api/session';
import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { isAxiosError } from 'axios';
import { toast } from 'sonner';
import { eventService, eventImageSrc, type Event, type TicketCategory } from '@/api/eventService';
import { bookingService } from '@/api/bookingService';
import { getUserId } from '@/hooks/useRequireAuth';
import { getApiErrorMessage } from '@/lib/apiError';
import { formatCurrency, formatEventDate, cleanDescription } from '@/lib/format';
import { Dialog, DialogContent, DialogDescription, DialogTitle } from '@/components/ui/dialog';
import { setPageMetadata } from '@/lib/page-metadata';
import { TicketPicker } from '@/components/TicketPicker';
import { ShowcaseDetail, ShowcaseLayout } from '@/components/EventShowcase';
import { getShowcase } from '@/lib/showcase';
import { paymentSimulatorEnabled } from '@/lib/payment-simulator';
import type { User } from '@/api/userService';

const eventShowcaseEnabled = import.meta.env.VITE_EVENT_SHOWCASE === 'true';

export default function EventDetail() {
  const { id } = useParams<{ id: string }>();
  return <EventDetailPage id={id} key={eventShowcaseEnabled ? id : undefined} />;
}

function EventDetailPage({ id }: { id?: string }) {
  const brand = useBrand();
  const navigate = useNavigate();

  const [event, setEvent] = useState<Event | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadFailed, setLoadFailed] = useState(false);
  const [loadAttempt, setLoadAttempt] = useState(0);
  const [submitting, setSubmitting] = useState(false);
  const [quantities, setQuantities] = useState<Record<string, number>>({});
  const [selectionOpen, setSelectionOpen] = useState(false);
  const [confirmationOpen, setConfirmationOpen] = useState(false);
  const [account, setAccount] = useState<User | null>(null);
  const [contactName, setContactName] = useState('');
  const [contactPhone, setContactPhone] = useState('');

  const userId = localStorage.getItem('userId');

  const handleLogout = () => {
    clearSession();
    navigate('/login');
  };

  useEffect(() => {
    if (!id) return;
    if (eventShowcaseEnabled) window.scrollTo(0, 0);
    let mounted = true;

    const run = async () => {
      try {
        setLoading(true);
        setEvent(null);
        const data = await eventService.getEventById(id);
        if (!mounted) return;
        setEvent(data);
        const initial: Record<string, number> = {};
        (data.ticketCategories ?? []).forEach((c) => {
          initial[c.id] = 0;
        });
        setQuantities(initial);
      } catch (e) {
        if (!mounted) return;
        if (eventShowcaseEnabled) setLoadFailed(!isAxiosError(e) || e.response?.status !== 404);
        else toast.error(getApiErrorMessage(e, 'Không thể tải sự kiện'));
      } finally {
        if (!mounted) return;
        setLoading(false);
      }
    };

    run();
    return () => {
      mounted = false;
    };
  }, [id, loadAttempt]);

  useEffect(() => {
    if (!event) return;
    setPageMetadata(document, window.location.origin, brand.siteName, { ...event, imageUrl: event.imageUrl ? eventImageSrc(event.imageUrl) : null });
    return () => setPageMetadata(document, window.location.origin, brand.siteName);
  }, [event, brand.siteName]);

  const lineItems = useMemo(() => {
    if (!event?.ticketCategories) return [];
    return event.ticketCategories
      .filter((c) => (quantities[c.id] ?? 0) > 0)
      .map((c) => ({
        category: c,
        quantity: quantities[c.id],
        subtotal: Number(c.price) * quantities[c.id],
      }));
  }, [event, quantities]);

  const total = useMemo(
    () => lineItems.reduce((sum, line) => sum + line.subtotal, 0),
    [lineItems],
  );

  const count = lineItems.reduce((sum, line) => sum + line.quantity, 0);
  const canBookShowcase = paymentSimulatorEnabled && event?.dataset === 'DEMO' && event.id === id;
  const limit = event?.maxTicketsPerOrder ?? 10;
  const now = Date.now();
  const saleMessage = event?.publicationStatus === 'CANCELLED' ? 'Sự kiện đã bị hủy.'
    : event?.eventDate && now >= Date.parse(`${event.eventDate}+07:00`) ? 'Sự kiện đã bắt đầu, ngừng bán vé.'
    : !event?.salesStartAt || !event.salesEndAt || !Number.isFinite(Date.parse(event.salesStartAt)) || !Number.isFinite(Date.parse(event.salesEndAt)) ? 'Sự kiện chưa có lịch mở bán hợp lệ.'
    : now < Date.parse(event.salesStartAt) ? 'Sự kiện chưa mở bán.'
      : now >= Date.parse(event.salesEndAt) ? 'Sự kiện đã đóng bán.' : null;

  const incrementQuantity = (category: TicketCategory) => {
    setQuantities(prev => {
      const current = prev[category.id] ?? 0;
      const selected = Object.values(prev).reduce((sum, quantity) => sum + quantity, 0);
      return current < (category.availableQuantity ?? 0) && selected < limit
        ? { ...prev, [category.id]: current + 1 } : prev;
    });
  };

  const decrementQuantity = (category: TicketCategory) => {
    setQuantities(prev => ({ ...prev, [category.id]: Math.max(0, (prev[category.id] ?? 0) - 1) }));
  };

  const handleContinue = async () => {
    if (eventShowcaseEnabled && !canBookShowcase) return;
    const userId = getUserId();
    if (!userId || !event?.id) {
      toast.error('Vui lòng đăng nhập để đặt vé');
      navigate('/login', { state: { from: `/events/${id}` } });
      return;
    }

    if (lineItems.length === 0) {
      toast.error('Vui lòng chọn ít nhất một vé');
      return;
    }

    setSubmitting(true);
    try {
      const account = await userService.me();
      if (!account.emailVerified) {
        toast.warning('Vui lòng xác minh email trước khi đặt vé. Bạn có thể gửi lại liên kết trong hồ sơ.');
        navigate('/profile');
        return;
      }
      setAccount(account);
      setSelectionOpen(false);
      setConfirmationOpen(true);
    } catch (e) {
      toast.error(getApiErrorMessage(e, 'Không thể kiểm tra tài khoản. Vui lòng thử lại.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleBook = async (formEvent: FormEvent<HTMLFormElement>) => {
    formEvent.preventDefault();
    if (eventShowcaseEnabled && !canBookShowcase) return;
    if (!account || !event || submitting || count === 0) return;
    const name = contactName.trim();
    const phone = contactPhone.trim();
    if (!name || !/^[0-9+() .-]{8,25}$/.test(phone) || phone.replace(/\D/g, '').length < 8 || phone.replace(/\D/g, '').length > 15) {
      toast.error('Vui lòng nhập họ tên và số điện thoại hợp lệ.');
      return;
    }
    setSubmitting(true);
    try {
      const booking = await bookingService.createBooking({
        userId: account.id,
        eventId: event.id,
        contactName: name,
        contactPhone: phone,
        contactEmail: account.email,
        expectedTotal: total,
        items: lineItems.map((line) => ({
          ticketCategoryId: line.category.id,
          quantity: line.quantity,
        })),
      });

      const status = String(booking?.status ?? '').toUpperCase();

      if (status === 'RESERVED') {
        toast.success('Đặt vé thành công! Đang chuyển sang trang thanh toán.');
        navigate(`/checkout/${booking.id}`);
        return;
      }

      if (status === 'FAILED') {
        toast.error('Đặt vé thất bại. Hạng vé này đã hết chỗ.');
        return;
      }

      toast.error(`Đặt vé chưa hoàn tất (trạng thái: ${status || 'không xác định'}).`);
    } catch (e) {
      toast.error(getApiErrorMessage(e, 'Không thể đặt vé. Vui lòng thử lại sau.'));
    } finally {
      setSubmitting(false);
    }
  };

  if (eventShowcaseEnabled && (loading || !event || event.id !== id || event.dataset !== 'DEMO')) {
    const pending = loading && !!id;
    return (
      <ShowcaseLayout>
        <main className="mx-auto w-full max-w-container-max px-4 py-12 sm:px-gutter">
          {pending ? <p role="status">Đang tải thông tin sự kiện…</p> : (
            <>
              <h1 role={loadFailed ? 'alert' : undefined} className="text-2xl font-bold">{loadFailed ? 'Không thể tải thông tin sự kiện' : 'Không tìm thấy sự kiện'}</h1>
              <div className="mt-4 flex flex-wrap items-center gap-3">
                {loadFailed && <Button className="bg-primary text-on-primary" onClick={() => { setLoadFailed(false); setLoading(true); setLoadAttempt(value => value + 1); }}>Thử lại</Button>}
                <Link to="/" className="rounded-lg px-3 py-2 text-sm font-semibold text-brand-ink hover:bg-surface-container-low">Tất cả sự kiện</Link>
              </div>
            </>
          )}
        </main>
      </ShowcaseLayout>
    );
  }

  if (loading) {
    return (
      <div className="min-h-screen bg-surface flex flex-col items-center justify-center gap-4">
        <div className="w-12 h-12 border-4 border-primary border-t-transparent rounded-full animate-spin"></div>
        <p className="text-on-surface-variant font-label-md">Đang tải thông tin chi tiết sự kiện...</p>
      </div>
    );
  }

  if (!event) {
    return (
      <div className="min-h-screen bg-surface flex flex-col items-center justify-center gap-4">
        <span className="material-symbols-outlined text-error text-6xl">event_busy</span>
        <h3 className="font-h3 text-h3 font-bold text-on-surface">Không tìm thấy sự kiện</h3>
        <Button variant="unstyled" size="auto"
          onClick={() => navigate('/')}
          className="bg-primary text-on-primary font-label-md px-6 py-2.5 rounded-xl hover:bg-primary-container transition-colors shadow-sm active:scale-95 duration-100"
        >
          Quay lại trang chủ
        </Button>
      </div>
    );
  }

  const categories = event.ticketCategories ?? [];

  const ticketPicker = <TicketPicker categories={categories} quantities={quantities} limit={limit} total={total} count={count} submitting={submitting} saleMessage={saleMessage} increment={incrementQuantity} decrement={decrementQuantity} onContinue={handleContinue} />;

  const confirmationDialog = (
    <Dialog open={confirmationOpen} onOpenChange={open => { if (!submitting) setConfirmationOpen(open); }}>
      <DialogContent className="max-h-[90dvh] w-[calc(100%-2rem)] overflow-y-auto rounded-2xl bg-white p-6 shadow-xl">
        <DialogTitle className="text-xl font-bold">Xác nhận thông tin đặt vé</DialogTitle>
        <DialogDescription className="mt-1 text-sm text-on-surface-variant">{eventShowcaseEnabled ? 'Kiểm tra thông tin trước khi giữ vé mô phỏng trong 5 phút.' : 'Kiểm tra thông tin trước khi giữ vé trong 5 phút.'}</DialogDescription>
        <form onSubmit={handleBook} className="mt-5 flex flex-col gap-4">
          <label className="text-sm font-semibold">Họ và tên<Input required maxLength={120} autoComplete="name" value={contactName} onChange={e => setContactName(e.target.value)} className="mt-1 block w-full rounded-lg border border-outline-variant px-3 py-2 font-normal" /></label>
          <label className="text-sm font-semibold">Email đã xác minh<Input readOnly value={account?.email ?? ''} type="email" className="mt-1 block w-full rounded-lg border border-outline-variant bg-surface-container-low px-3 py-2 font-normal" /></label>
          <label className="text-sm font-semibold">Số điện thoại<Input required type="tel" autoComplete="tel" minLength={8} maxLength={25} value={contactPhone} onChange={e => setContactPhone(e.target.value)} className="mt-1 block w-full rounded-lg border border-outline-variant px-3 py-2 font-normal" /></label>
          <div className="rounded-xl bg-surface-container-low p-4 text-sm">
            <h3 className="font-semibold">{event.title}</h3>
            {lineItems.map(line => <div key={line.category.id} className="mt-2 flex justify-between gap-3"><span>{line.category.name} × {line.quantity}</span><span>{formatCurrency(line.subtotal)}</span></div>)}
            <div className="mt-3 flex justify-between border-t border-outline-variant pt-3 font-bold"><span>{eventShowcaseEnabled ? 'Tổng tiền mô phỏng' : 'Tổng tạm tính'}</span><span>{formatCurrency(total)}</span></div>
          </div>
          <p className="text-xs text-on-surface-variant">{eventShowcaseEnabled ? 'Giá và số chỗ dùng để mô phỏng. Không chuyển tiền.' : 'Giá và tình trạng vé được kiểm tra lại khi xác nhận; không có phụ phí.'}</p>
          <div className="flex gap-3"><Button variant="unstyled" size="auto" type="button" disabled={submitting} onClick={() => setConfirmationOpen(false)} className="flex-1 rounded-xl border border-outline-variant px-4 py-3">Quay lại</Button><Button variant="unstyled" size="auto" type="submit" disabled={submitting} className="flex-1 rounded-xl bg-primary px-4 py-3 font-semibold text-on-primary disabled:opacity-50">{submitting ? 'Đang giữ vé…' : 'Xác nhận và giữ vé'}</Button></div>
        </form>
      </DialogContent>
    </Dialog>
  );

  if (eventShowcaseEnabled) {
    return <ShowcaseDetail event={event} info={getShowcase(event.id)} booking={canBookShowcase ? <>{ticketPicker}{confirmationDialog}</> : undefined} />;
  }

  return (
    <div className="bg-surface text-on-surface font-body-base antialiased min-h-screen flex flex-col pt-16">
      {/* TopNavBar */}
      <header className="fixed top-0 w-full z-50 flex justify-between items-center px-gutter h-16 mx-auto bg-surface/80 backdrop-blur-md border-b border-outline-variant shadow-sm transition-all duration-300">
        <div className="max-w-container-max mx-auto w-full flex justify-between items-center">
          {/* Brand */}
          <div className="flex items-center gap-inline-gap lg:gap-8">
            <a
              className="font-h2 text-h2 font-bold text-brand-ink flex items-center gap-2 mr-4 cursor-pointer"
              href="/"
            >
              <BrandIcon />
              {brand.siteName}
            </a>
          </div>

          {/* Navigation Links */}
          <nav className="hidden md:flex items-center gap-inline-gap lg:gap-6">
            <a href="/" className="font-label-md text-label-md text-on-surface-variant hover:text-brand-ink hover:bg-surface-container-low px-3 py-1 rounded-md transition-colors cursor-pointer">Khám phá</a>
            <a href="/" className="font-label-md text-label-md text-brand-ink border-b-2 border-primary pb-1 px-3 py-1 rounded-md transition-colors cursor-pointer">Sự kiện</a>
          </nav>

          {/* Actions */}
          <div className="flex items-center gap-inline-gap">
            {userId ? (
              <>
                <Button variant="unstyled" size="auto"
                  onClick={() => navigate('/profile')}
                  className="hidden lg:flex items-center justify-center bg-primary text-on-primary font-label-md text-label-md px-4 py-2 rounded-lg hover:bg-primary-container hover:text-on-primary-container transition-colors shadow-sm active:scale-95 duration-100"
                >
                  Lịch sử mua vé
                </Button>
                <div className="flex items-center gap-2">
                  <Button variant="unstyled" size="auto" aria-label="Đơn của tôi"
                    onClick={() => navigate('/profile')}
                    className="p-2 text-on-surface-variant hover:text-brand-ink hover:bg-surface-container-low rounded-full transition-colors"
                  >
                    <span className="material-symbols-outlined">shopping_cart</span>
                  </Button>
                  <Button variant="unstyled" size="auto"
                    onClick={handleLogout}
                    title="Đăng xuất"
                    className="p-2 text-on-surface-variant hover:text-error hover:bg-surface-container-low rounded-full transition-colors"
                  >
                    <span className="material-symbols-outlined">logout</span>
                  </Button>
                  <Button variant="unstyled" size="auto" aria-label="Hồ sơ của tôi"
                    onClick={() => navigate('/profile')}
                    className="ml-2 w-8 h-8 rounded-full overflow-hidden border border-outline-variant hover:border-primary transition-colors"
                  >
                    <span className="material-symbols-outlined" aria-hidden="true">account_circle</span>
                  </Button>
                </div>
              </>
            ) : (
              <div className="flex items-center gap-2">
                <Button variant="unstyled" size="auto"
                  onClick={() => navigate('/login')}
                  className="px-4 py-2 rounded-lg text-brand-ink border border-primary hover:bg-surface-container-low font-label-md text-label-md transition-colors"
                >
                  Đăng nhập
                </Button>
                <Button variant="unstyled" size="auto"
                  onClick={() => navigate('/register')}
                  className="px-4 py-2 rounded-lg bg-primary text-on-primary hover:bg-primary-container transition-colors font-label-md text-label-md shadow-sm"
                >
                  Đăng ký
                </Button>
              </div>
            )}
          </div>
        </div>
      </header>

      {/* Main Content */}
      <main className="flex-grow w-full max-w-container-max mx-auto pb-28 lg:pb-section-padding">

        {/* Cover Banner Section */}
        <div className="relative w-full h-[320px] md:h-[420px] overflow-hidden bg-on-background flex items-center justify-center">
          {/* Blurred Background cover */}
          {event.imageUrl ? (
            <div
              className="absolute inset-0 w-full h-full bg-center bg-cover opacity-35 blur-md scale-110"
              style={{ backgroundImage: `url('${eventImageSrc(event.imageUrl)}')` }}
            ></div>
          ) : (
            <div className="absolute inset-0 w-full h-full bg-gradient-to-br from-primary-container to-secondary-container opacity-40"></div>
          )}

          <div className="relative z-10 w-full max-w-[1000px] px-gutter flex flex-col md:flex-row items-center gap-8 text-white">
            {/* Poster Card */}
            <div className="w-40 h-52 md:w-52 md:h-68 rounded-xl overflow-hidden shadow-2xl border border-surface-variant flex-shrink-0">
              {event.imageUrl ? (
                <img alt={event.title} className="w-full h-full object-cover" src={eventImageSrc(event.imageUrl)} onError={e => { e.currentTarget.onerror = null; e.currentTarget.src = '/event-placeholder.svg'; }} />
              ) : (
                <div className="w-full h-full bg-surface-container flex flex-col items-center justify-center text-on-surface-variant gap-2">
                  <span className="material-symbols-outlined text-4xl text-brand-ink">event</span>
                  <span className="text-[12px] uppercase font-semibold">{brand.siteName}</span>
                </div>
              )}
            </div>

            {/* Event Title & Info */}
            <div className="text-center md:text-left">
              <div className="inline-flex items-center gap-2 bg-primary/20 backdrop-blur-sm border border-primary/30 px-3 py-1 rounded-full mb-4">
                <span className="material-symbols-outlined text-[16px] text-primary-fixed" style={{ fontVariationSettings: "'FILL' 1" }}>confirmation_number</span>
                <span className="font-label-sm text-label-sm text-primary-fixed uppercase tracking-wider">{event.dataset === 'DEMO' ? 'Dữ liệu demo' : event.dataset === 'ACCEPTANCE' ? 'Sự kiện nghiệm thu' : 'Sự kiện chính thức'}</span>
              </div>
              <h1 className="font-h1 text-h1 mb-2 text-white drop-shadow-md font-bold text-2xl md:text-4xl">{event.title}</h1>
              {event.description && (
                <p className="font-body-lg text-body-lg text-surface-container-low mb-6 max-w-2xl line-clamp-2 md:line-clamp-3">{cleanDescription(event.description)}</p>
              )}
              <div className="flex flex-wrap items-center justify-center md:justify-start gap-4 font-label-md text-label-md text-surface-container-lowest">
                <div className="flex items-center gap-2">
                  <span className="material-symbols-outlined text-[20px]">calendar_month</span>
                  <span>{formatEventDate(event.eventDate)}</span>
                </div>
                <div className="flex items-center gap-2">
                  <span className="material-symbols-outlined text-[20px]">location_on</span>
                  <span className="truncate">{event.location}</span>
                </div>
              </div>
            </div>
          </div>
        </div>

        {/* 2-Column Details & Sticky Booking box */}
        <div className="flex flex-col lg:flex-row gap-gutter mt-8 px-gutter">

          {/* Left Column - Details */}
          <div className="w-full lg:w-[65%] flex flex-col gap-stack-gap">
            {/* Tabs */}
            <div className="border-b border-outline-variant flex gap-6">
              <Button variant="unstyled" size="auto" className="font-label-md text-label-md text-brand-ink border-b-2 border-primary pb-3 px-1 font-bold">Giới thiệu</Button>
            </div>

            {/* Description Tab Content */}
            <div className="py-4 font-body-base text-body-base text-secondary flex flex-col gap-4">
              <h3 className="font-h3 text-h3 text-on-surface font-bold text-xl">Mô tả sự kiện</h3>
              <p className="leading-relaxed">
                {cleanDescription(event.description) || 'Không có mô tả chi tiết cho sự kiện này. Vui lòng liên hệ ban tổ chức để biết thêm thông tin.'}
              </p>
              {event.contactInfo && <p>Liên hệ: {event.contactInfo}</p>}
              {event.mapUrl && /^https?:\/\//i.test(event.mapUrl) && <a href={event.mapUrl} target="_blank" rel="noreferrer" className="text-brand-ink underline">Xem bản đồ</a>}
              {event.terms && <div><h4 className="font-bold">Điều khoản</h4><p className="whitespace-pre-wrap">{event.terms}</p></div>}

              <div className="grid grid-cols-1 md:grid-cols-2 gap-4 mt-6">
                <div className="bg-surface-container-low p-4 rounded-xl border border-outline-variant flex gap-3">
                  <span className="material-symbols-outlined text-brand-ink text-[28px]">schedule</span>
                  <div>
                    <h4 className="font-label-md text-label-md text-on-surface font-semibold mb-0.5">Thời gian tổ chức</h4>
                    <p className="font-body-sm text-body-sm text-on-surface-variant">{formatEventDate(event.eventDate)}</p>
                  </div>
                </div>
              </div>
            </div>
          </div>

          <aside className="hidden w-full lg:block lg:w-[35%]">
            <div className="sticky top-24 rounded-xl border border-outline-variant bg-surface-container-lowest p-6 shadow-sm">
              {ticketPicker}
            </div>
          </aside>
        </div>

      </main>

      <div className="fixed inset-x-0 bottom-0 z-40 flex items-center justify-between gap-3 border-t border-outline-variant bg-white px-4 py-3 shadow-lg lg:hidden">
        <div><div className="text-xs text-on-surface-variant">{count ? `${count} vé đã chọn` : 'Giá vé từ'}</div><strong className="text-brand-ink">{formatCurrency(count ? total : (categories.length ? Math.min(...categories.map(c => Number(c.price))) : 0))}</strong></div>
        <Button variant="unstyled" size="auto" type="button" disabled={!categories.length || !!saleMessage} onClick={() => setSelectionOpen(true)} className="rounded-xl bg-primary px-7 py-3 font-semibold text-on-primary disabled:opacity-50">Chọn vé</Button>
      </div>

      <Dialog open={selectionOpen} onOpenChange={setSelectionOpen}>
          <DialogContent className="left-0 top-auto bottom-0 w-full max-w-none translate-x-0 translate-y-0 max-h-[90dvh] overflow-y-auto rounded-t-3xl bg-white p-5 shadow-xl lg:hidden">
            <div className="mb-3"><DialogTitle className="font-bold">Chọn vé</DialogTitle></div>
            <DialogDescription className="sr-only">Chọn số lượng cho từng hạng vé.</DialogDescription>
            {ticketPicker}
          </DialogContent>
      </Dialog>

      {confirmationDialog}

      {/* Footer */}
      <footer className="w-full py-8 px-gutter flex flex-col md:flex-row justify-between items-center max-w-container-max mx-auto bg-surface-container-highest border-t border-outline-variant mt-auto">
        <div className="font-h3 text-h3 text-on-surface mb-4 md:mb-0 font-bold flex items-center gap-2">
          <BrandIcon />
          {brand.siteName}
        </div>
        <div className="flex gap-4 mb-4 md:mb-0">
          <a href="/privacy" className="hover:underline">Bảo mật</a>
          <a href="/terms" className="hover:underline">Điều khoản</a>
          {brand.contactEmail && <a href={`mailto:${brand.contactEmail}`} className="hover:underline">Liên hệ</a>}
        </div>
        <div className="font-body-sm text-body-sm text-on-surface-variant">
          © 2026 {brand.siteName}. Bảo lưu mọi quyền.
        </div>
      </footer>
    </div>
  );
}
