import { Button } from '@/components/ui/button';
import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { bookingService, type Booking } from '@/api/bookingService';
import { useRequireAuth } from '@/hooks/useRequireAuth';
import { formatCurrency } from '@/lib/format';
import { IssuedTickets } from '@/components/IssuedTickets';
import { paymentSimulatorEnabled } from '@/lib/payment-simulator';

export default function PaymentSuccess() {
  useRequireAuth();
  const { bookingId } = useParams<{ bookingId: string }>();
  const navigate = useNavigate();
  const [booking, setBooking] = useState<Booking | null>(null);
  const [error, setError] = useState(false);
  const [sending, setSending] = useState(false);
  const [mailNotice, setMailNotice] = useState('');

  const resend = async () => {
    if (!bookingId) return;
    setSending(true);
    try {
      await bookingService.resendTicketEmail(bookingId);
      setMailNotice('Đã xếp yêu cầu gửi lại. Thư sẽ được gửi khi dịch vụ email hoạt động.');
    } catch {
      setMailNotice('Không thể yêu cầu gửi lại email. Vui lòng kiểm tra đơn và quyền quản trị.');
    } finally { setSending(false); }
  };

  useEffect(() => {
    if (!bookingId) return;
    let active = true;
    const refresh = () => bookingService.getBooking(bookingId).then(value => {
      if (!active) return;
      if (value.status !== 'CONFIRMED') navigate(`/checkout/${bookingId}`, { replace: true });
      else { setBooking(value); setError(false); }
    }).catch(() => { if (active) setError(true); });
    void refresh();
    const timer = window.setInterval(() => { void refresh(); }, 10000);
    return () => { active = false; window.clearInterval(timer); };
  }, [bookingId, navigate]);

  return <main className="flex min-h-screen items-center justify-center bg-surface px-4 py-12 text-on-surface">
    <section className="w-full max-w-lg rounded-2xl border border-outline-variant bg-white p-8 text-center shadow-sm">
      {error ? <><h1 className="text-xl font-bold">Không thể tải đơn hàng</h1><p className="mt-3 text-sm">Vui lòng đăng nhập và kiểm tra lại đường dẫn.</p></> : booking ? <>
        <div aria-hidden="true" className="mx-auto flex h-16 w-16 items-center justify-center rounded-full bg-green-100 text-3xl text-green-700">✓</div>
        <h1 className="mt-5 text-2xl font-bold">{paymentSimulatorEnabled && booking.dataset === 'DEMO'
          ? 'Đã xác nhận thanh toán mô phỏng' : 'Thanh toán đã được xác nhận'}</h1>
        {paymentSimulatorEnabled && booking.dataset === 'DEMO' && <p className="mt-2 font-semibold text-brand-ink">Vé dùng để thử nghiệm. Không có tiền thật được chuyển.</p>}
        <p className="mt-3 text-on-surface-variant">Đơn của bạn đã được ghi nhận. Thông tin vé sẽ có sau khi vé được phát hành.</p>
        {booking.paymentState === 'REVIEW' && <p role="status" className="mt-4 rounded-xl bg-amber-50 p-4 text-sm text-amber-900">Có giao dịch khác cần đối soát. Vui lòng liên hệ ban tổ chức và không chuyển thêm.</p>}
        {booking.paymentState === 'PROCESSING' && <p role="status" className="mt-4 rounded-xl bg-amber-50 p-4 text-sm text-amber-900">Có giao dịch khác đang được xử lý. Vui lòng không chuyển thêm.</p>}
        <div className="mt-5 rounded-xl bg-surface-container-low p-4 text-sm"><p className="break-all">Mã đơn: <strong>{booking.id}</strong></p><p className="mt-2">Tổng tiền: <strong>{formatCurrency(Number(booking.totalAmount))}</strong></p></div>
        <IssuedTickets bookingId={booking.id} eventId={booking.eventId} />
        {localStorage.getItem('userRole') === 'ADMIN' && <div className="mt-5">
          <Button variant="unstyled" size="auto" type="button" disabled={sending} onClick={() => void resend()} className="rounded-xl border border-outline-variant px-5 py-3 disabled:opacity-50">{sending ? 'Đang xử lý…' : 'Gửi lại email xác nhận'}</Button>
          {mailNotice && <p role="status" className="mt-2 text-sm">{mailNotice}</p>}
        </div>}
      </> : <p>Đang kiểm tra trạng thái đơn…</p>}
      <div className="mt-6 flex flex-wrap justify-center gap-3"><Link to="/profile" className="inline-block rounded-xl bg-primary px-6 py-3 font-semibold text-on-primary">Xem đơn của tôi</Link><Link to="/" className="inline-block rounded-xl border border-outline-variant px-6 py-3">Về trang chủ</Link></div>
    </section>
  </main>;
}
