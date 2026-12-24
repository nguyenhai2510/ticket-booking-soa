import { bankMemo } from '@/lib/bank-memo';
import { Button } from '@/components/ui/button';
import { useBrand } from '@/components/BrandProvider';
import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { toast } from 'sonner';
import { bookingService, type Booking, type PaymentInstructions } from '@/api/bookingService';
import { eventService, type Event } from '@/api/eventService';
import { useRequireAuth } from '@/hooks/useRequireAuth';
import { useReservationCountdown } from '@/hooks/useReservationCountdown';
import { getApiErrorMessage } from '@/lib/apiError';
import { formatCurrency, formatEventDate } from '@/lib/format';
import { currentToken } from '@/api/session';
import { QRCodeSVG } from 'qrcode.react';
import { demoQrText, demoReference, paymentSimulatorEnabled } from '@/lib/payment-simulator';

function DemoCode({ id, reference, amount, copy }: {
  id: string; reference: string; amount: number; copy: (value: string) => Promise<void>;
}) {
  const local = import.meta.env.DEV && import.meta.env.VITE_EVENT_SHOWCASE === 'true';
  const [qr, setQr] = useState<{ payload: string; memo: string } | null | 'error' | undefined>(local ? undefined : null);
  useEffect(() => {
    if (!local) return;
    const controller = new AbortController();
    const token = currentToken();
    fetch('/local-bank-qr/' + id, {
      headers: { Authorization: 'Bearer ' + token }, signal: controller.signal, redirect: 'error', cache: 'no-store',
    }).then(async response => {
      if (response.status === 204) return null;
      if (!response.ok) throw new Error();
      const data = await response.json();
      if (data.amount !== amount || data.memo !== bankMemo(id) || !data.payload) throw new Error();
      return data;
    }).then(data => { if (!controller.signal.aborted) setQr(data); })
      .catch(() => { if (!controller.signal.aborted) setQr('error'); });
    return () => controller.abort();
  }, [id, amount, local]);

  if (qr === undefined) return <p role="status">Đang tạo mã QR…</p>;
  if (qr === 'error') return <p role="alert">Không thể tạo VietQR. Không chuyển tiền. Hãy tải lại trang hoặc kiểm tra ảnh QR VPBank gốc.</p>;
  const memo = qr?.memo ?? reference;
  return <>
    <div className="space-y-2 text-center">
      <p className="font-bold text-brand-ink">{qr ? 'VietQR · VPBank' : 'QR mô phỏng · Chỉ xem thông tin đơn'}</p>
      <QRCodeSVG value={qr?.payload ?? demoQrText(reference, amount)} size={qr ? 280 : 210} level="M" marginSize={4}
        role="img" aria-label={qr ? 'Mã QR ngân hàng VPBank' : 'Mã QR đơn hàng mô phỏng'} className="mx-auto h-auto max-w-full" />
    </div>
    <div className="min-w-0 space-y-3 text-sm">
      <div><p className="text-on-surface-variant">{qr ? 'Số tiền' : 'Số tiền mô phỏng'}</p>
        <p className="mt-1 text-2xl font-bold text-brand-ink">{formatCurrency(amount)}</p></div>
      <div><p className="text-on-surface-variant">{qr ? 'Nội dung chuyển khoản' : 'Mã tham chiếu'}</p>
        <p className="my-1 break-all font-mono font-semibold">{memo}</p>
        <Button type="button" variant="outline" onClick={() => void copy(memo)}>Sao chép mã</Button></div>
      {qr && <p className="rounded-lg bg-amber-50 p-2 font-bold text-amber-950">QR ngân hàng thật. Chỉ quét để xem, không xác nhận chuyển tiền khi demo.</p>}
      <p>Gửi mã cho quản trị viên để nhận vé thử. Hệ thống không tự kiểm tra tiền vào.</p>
    </div>
  </>;
}

export default function Checkout() {
  const brand = useBrand();
  useRequireAuth();
  const { bookingId } = useParams<{ bookingId: string }>();
  const navigate = useNavigate();
  const [booking, setBooking] = useState<Booking | null>(null);
  const [event, setEvent] = useState<Event | null>(null);
  const [paymentInfo, setPaymentInfo] = useState<{ bookingId: string; instructions: PaymentInstructions } | null>(null);
  const payment = paymentInfo?.bookingId === bookingId ? paymentInfo?.instructions ?? null : null;
  const demo = payment?.bank === 'SIMULATOR';
  const demoContext = demo || (paymentSimulatorEnabled && booking?.dataset === 'DEMO');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [syncError, setSyncError] = useState(false);
  const [paymentError, setPaymentError] = useState(false);
  const [imageError, setImageError] = useState(false);
  const [paymentAttempt, setPaymentAttempt] = useState(0);
  const [cancelling, setCancelling] = useState(false);
  const [confirmCancel, setConfirmCancel] = useState(false);
  const [clockOffset, setClockOffset] = useState(0);
  const [lastCheckedAt, setLastCheckedAt] = useState(0);
  const sequence = useRef(0);
  const inFlight = useRef(0);
  const cancelInProgress = useRef(false);

  const load = useCallback(async (initial = false) => {
    if (!bookingId || cancelInProgress.current || inFlight.current) return;
    const request = ++sequence.current;
    const started = Date.now();
    inFlight.current = request;
    try {
      const result = await bookingService.getBooking(bookingId);
      if (request !== sequence.current) return;
      const serverTime = result.serverTime ? Date.parse(result.serverTime) : NaN;
      if (Number.isFinite(serverTime)) setClockOffset(started - serverTime);
      setBooking(result);
      setLastCheckedAt(Date.now());
      setError('');
      setSyncError(false);
      if (result.status === 'CONFIRMED') navigate(`/bookings/${bookingId}/success`, { replace: true });
    } catch (e) {
      if (request !== sequence.current) return;
      if (initial) setError(getApiErrorMessage(e, 'Không thể tải đơn đặt vé.'));
      else setSyncError(true);
    } finally {
      if (inFlight.current === request) inFlight.current = 0;
      if (request === sequence.current) setLoading(false);
    }
  }, [bookingId, navigate]);

  useEffect(() => {
    void load(true);
    const timer = window.setInterval(() => { void load(); }, 5000);
    const refresh = () => { if (document.visibilityState === 'visible') { setSyncError(true); void load(); } };
    document.addEventListener('visibilitychange', refresh);
    return () => { sequence.current++; inFlight.current = 0; window.clearInterval(timer); document.removeEventListener('visibilitychange', refresh); };
  }, [load]);

  useEffect(() => {
    if (!booking?.eventId) return;
    let active = true;
    eventService.getEventById(booking.eventId).then(value => { if (active) setEvent(value); }).catch(() => { if (active) setEvent(null); });
    return () => { active = false; };
  }, [booking?.eventId]);

  const isReserved = booking?.status === 'RESERVED';
  const { display, isExpired } = useReservationCountdown(isReserved ? booking?.reservedUntil : null, clockOffset);
  const validServerTime = !!booking?.serverTime && Number.isFinite(Date.parse(booking.serverTime));
  const stale = Date.now() - lastCheckedAt > 10000;
  const mayShowPayment = !!bookingId && isReserved && !isExpired && validServerTime && !syncError && !stale && !cancelling && !confirmCancel && booking?.paymentState === 'WAITING';

  useEffect(() => {
    if (!mayShowPayment || !bookingId) return;
    let active = true;
    bookingService.getPaymentInfo(bookingId).then(value => {
      if (active) { setPaymentInfo({ bookingId, instructions: value }); setPaymentError(false); setImageError(false); }
    }).catch(() => { if (active) { setPaymentInfo(null); setPaymentError(true); } });
    return () => { active = false; };
  }, [bookingId, mayShowPayment, paymentAttempt]);

  const cancel = async () => {
    if (!bookingId || cancelling) return;
    cancelInProgress.current = true;
    sequence.current++;
    inFlight.current = 0;
    setCancelling(true);
    try {
      const result = await bookingService.cancelBooking(bookingId);
      setBooking(result);
      setPaymentInfo(null);
      setConfirmCancel(false);
      toast.success('Đã hủy đơn đặt vé.');
    } catch (e) {
      toast.error(getApiErrorMessage(e, 'Không thể hủy đơn. Vui lòng kiểm tra trạng thái.'));
    } finally {
      cancelInProgress.current = false;
      setCancelling(false);
      void load();
    }
  };

  const copy = async (value: string) => {
    try { await navigator.clipboard.writeText(value); toast.success('Đã sao chép.'); }
    catch { toast.error('Không thể sao chép tự động. Bạn có thể chọn và sao chép thông tin.'); }
  };

  if (loading) return <main className="p-8 text-center">Đang tải đơn đặt vé…</main>;
  if (!booking) return <main className="p-8 text-center"><p>{error || 'Không tìm thấy đơn đặt vé.'}</p><Link to="/" className="text-brand-ink underline">Về trang chủ</Link></main>;

  const review = booking.paymentState === 'REVIEW';
  const processing = booking.paymentState === 'PROCESSING';
  const paymentMatches = !!payment && !!booking.reservedUntil
    && Number.isFinite(Date.parse(payment.expiresAt))
    && Date.parse(payment.expiresAt) === Date.parse(booking.reservedUntil)
    && Number(payment.amount) === Number(booking.totalAmount);
  const showInstructions = mayShowPayment && payment && paymentMatches;

  return (
    <div className="min-h-screen bg-surface text-on-surface">
      <header className="border-b border-outline-variant bg-white px-6 py-4"><div className="mx-auto flex max-w-6xl items-center justify-between"><Link to="/" className="text-xl font-bold text-brand-ink">{brand.siteName}</Link><Link to="/" className="text-sm text-on-surface-variant">Về trang chủ</Link></div></header>
      <main className="mx-auto max-w-6xl px-4 py-8 sm:px-6">
        <h1 className="text-3xl font-bold">Thanh toán đơn hàng</h1>
        <p className="mt-2 text-sm text-on-surface-variant">Trạng thái được cập nhật tự động.{payment && !demo && ' Nếu đã chuyển khoản, vui lòng chờ và không chuyển thêm.'}</p>
        <div className="mt-6 grid gap-6 lg:grid-cols-[minmax(0,1fr)_360px]">
          <div className="space-y-5">
            {isReserved && <section className="rounded-2xl border border-primary/20 bg-primary/5 p-5 text-center"><p className="text-sm">Thời gian giữ vé còn lại</p><p className="mt-1 font-mono text-4xl font-bold text-brand-ink" aria-live="off">{display}</p><p className="mt-2 text-xs text-on-surface-variant">Thời hạn được tính theo máy chủ và không thay đổi khi tải lại.</p></section>}
            {(syncError || stale) && <div role="alert" className="rounded-xl bg-amber-50 p-4 text-amber-900">Không thể cập nhật trạng thái. Kiểm tra kết nối và thử lại. <Button variant="unstyled" size="auto" type="button" onClick={() => void load()} className="underline">Thử lại</Button></div>}
            {review && <div role="status" className="rounded-xl bg-amber-50 p-4 text-amber-900">Giao dịch cần được đối soát. Vui lòng liên hệ ban tổ chức.{!demoContext && ' Không chuyển thêm.'}</div>}
            {processing && !review && <div role="status" className="rounded-xl bg-primary/5 p-4">Đang xử lý giao dịch. Vui lòng chờ hệ thống cập nhật.{!demoContext && ' Không chuyển thêm.'}</div>}
            {isReserved && (!validServerTime || booking.paymentState === 'UNAVAILABLE' || !booking.paymentState) && <div role="status" className="rounded-xl bg-amber-50 p-4 text-amber-900">Chưa thể xác minh thông tin thanh toán hoặc thời gian giữ vé. Vui lòng không chuyển khoản.</div>}
            {booking.status === 'CANCELLED' && <div role="status" className="rounded-xl border border-outline-variant bg-white p-5"><h2 className="font-bold">Đơn đã kết thúc</h2>{!demoContext && <p className="mt-2 text-sm">Nếu bạn đã chuyển tiền, hãy chờ cập nhật hoặc liên hệ ban tổ chức. Không chuyển thêm.</p>}</div>}
            {booking.status === 'FAILED' && <div role="status" className="rounded-xl bg-white p-5">Không thể giữ vé cho đơn này. Vui lòng chọn lại vé.</div>}
            {isReserved && isExpired && !review && !processing && <div role="status" className="rounded-xl bg-amber-50 p-4 text-amber-900">Đã hết thời gian giữ vé. Đang kiểm tra trạng thái với máy chủ.</div>}
            {mayShowPayment && demoContext && <section className="space-y-3 rounded-2xl border border-primary/25 bg-primary/5 p-5 sm:p-6" aria-labelledby="demo-payment-heading">
              <h2 id="demo-payment-heading" className="text-lg font-bold">Thanh toán mô phỏng</h2>
              {showInstructions && demo && paymentSimulatorEnabled && booking.dataset === 'DEMO'
                && booking.id === bookingId && payment.content === demoReference(booking.id) ? (
                <div className="grid items-center gap-5 rounded-xl border border-outline-variant/60 bg-white p-4 sm:grid-cols-[minmax(220px,288px)_minmax(0,1fr)]">
                  <DemoCode key={booking.id + ':' + payment.amount} id={booking.id} reference={payment.content} amount={payment.amount} copy={copy} />
                </div>
              ) : <div role="status" className="text-sm">Chưa xác minh được mã QR mô phỏng. <Button variant="link" size="auto" type="button" onClick={() => setPaymentAttempt(value => value + 1)}>Thử lại</Button></div>}
              <p className="text-sm text-on-surface-variant">Chờ quản trị viên xác nhận trong mục <strong>Mô phỏng thanh toán</strong>. Trang này tự cập nhật khi đơn được xác nhận.</p>
            </section>}
            {mayShowPayment && !demoContext && <section className="rounded-2xl border border-outline-variant bg-white p-5 sm:p-6">
              <h2 className="text-lg font-bold">{showInstructions ? 'Chuyển khoản bằng mã QR' : 'Thông tin thanh toán'}</h2>
              {showInstructions ? <div className="mt-4 grid gap-5 sm:grid-cols-[200px_1fr]">
                <div>{imageError ? <p className="rounded-xl bg-surface-container-low p-4 text-sm">Không tải được ảnh QR. Dùng thông tin chuyển khoản bên cạnh.</p> : <img src={payment.qrUrl} alt="Mã QR chuyển khoản cho đơn này" onError={() => setImageError(true)} className="mx-auto w-full max-w-[200px] rounded-xl border border-outline-variant" referrerPolicy="no-referrer" />}</div>
                <dl className="space-y-3 text-sm">
                  {([['Ngân hàng', payment.bank], ['Số tài khoản', payment.account], ['Số tiền', String(payment.amount)], ['Nội dung chuyển khoản', payment.content]] as const).map(([label, value]) => <div key={label} className="flex justify-between gap-3 border-b border-outline-variant/50 pb-2"><div><dt className="text-on-surface-variant">{label}</dt><dd className="mt-1 break-all font-semibold">{label === 'Số tiền' ? formatCurrency(Number(value)) : value}</dd></div><Button variant="unstyled" size="auto" type="button" onClick={() => void copy(value)} aria-label={`Sao chép ${label.toLowerCase()}`} className="self-center text-brand-ink underline">Sao chép</Button></div>)}
                </dl>
              </div> : <div role="status" className="mt-4 rounded-xl bg-surface-container-low p-4 text-sm">{paymentError || (payment && !paymentMatches) ? 'Chưa thể xác minh thông tin thanh toán. Vui lòng thử lại sau.' : 'Đang tải thông tin thanh toán…'} {(paymentError || (payment && !paymentMatches)) && <Button variant="unstyled" size="auto" type="button" className="text-brand-ink underline" onClick={() => setPaymentAttempt(value => value + 1)}>Thử lại</Button>}</div>}
            </section>}
            {isReserved && !isExpired && !review && !processing && !syncError && !stale && <section className="rounded-2xl border border-outline-variant bg-white p-5"><p className="text-sm text-on-surface-variant">{demoContext ? 'Hủy đơn để giải phóng vé đang giữ.' : 'Chỉ hủy nếu bạn chưa chuyển tiền. Nếu đã chuyển, hãy chờ cập nhật để tránh phát sinh đối soát.'}</p>{confirmCancel ? <div className="mt-3 flex gap-3"><Button variant="unstyled" size="auto" type="button" disabled={cancelling} onClick={() => setConfirmCancel(false)} className="rounded-lg border border-outline-variant px-4 py-2">Quay lại</Button><Button variant="unstyled" size="auto" type="button" disabled={cancelling} onClick={() => void cancel()} className="rounded-lg bg-error px-4 py-2 text-white">{cancelling ? 'Đang hủy…' : 'Xác nhận hủy đơn'}</Button></div> : <Button variant="unstyled" size="auto" type="button" onClick={() => setConfirmCancel(true)} className="mt-3 rounded-lg border border-outline-variant px-4 py-2">Hủy đơn</Button>}</section>}
          </div>
          <aside className="rounded-2xl border border-outline-variant bg-white p-5 sm:p-6"><h2 className="text-lg font-bold">Tóm tắt đơn hàng</h2><p className="mt-3 font-semibold">{event?.title ?? 'Sự kiện'}</p>{event && <p className="mt-1 text-sm text-on-surface-variant">{import.meta.env.VITE_EVENT_SHOWCASE === 'true' && 'Lịch mô phỏng · '}{formatEventDate(event.eventDate)} · {event.location}</p>}<p className="mt-3 break-all text-xs text-on-surface-variant">Mã đơn: {booking.id}</p><div className="mt-4 space-y-3 border-t border-outline-variant pt-4">{booking.items.map(item => <div key={item.id} className="flex justify-between gap-3 text-sm"><span>{event?.ticketCategories?.find(category => category.id === item.ticketCategoryId)?.name ?? `Hạng vé ${item.ticketCategoryId.slice(0, 8)}`} × {item.quantity}</span><strong>{formatCurrency(Number(item.price) * item.quantity)}</strong></div>)}</div><div className="mt-5 flex justify-between border-t border-outline-variant pt-4 font-bold"><span>Tổng cộng</span><span className="text-brand-ink">{formatCurrency(Number(booking.totalAmount))}</span></div><p className="mt-2 text-xs text-on-surface-variant">Không có phụ phí.</p></aside>
        </div>
      </main>
    </div>
  );
}
