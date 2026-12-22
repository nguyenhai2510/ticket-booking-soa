import { Input } from '@/components/ui/input';
import { Button } from '@/components/ui/button';
import { NativeSelect } from '@/components/ui/native-select';
import { Textarea } from '@/components/ui/textarea';
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { paymentSimulatorEnabled, paymentSimulatorOrderUrl } from '@/lib/payment-simulator';
import { toast } from 'sonner';
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { adminOperations, type AdminOrder, type AdminTicket, type AdminTransaction, type Audit } from '@/api/adminOperations';
import { bookingService, type Booking, type IssuedTicket } from '@/api/bookingService';
import { eventService, type Event } from '@/api/eventService';

type Tab = 'orders' | 'tickets' | 'transactions';
const field = 'rounded-lg border border-outline-variant bg-white px-3 py-2 text-sm';
const money = (value: number | string) => { const [whole, decimal = ''] = String(value).split('.'); const fraction = decimal.replace(/0+$/, ''); return `${whole.replace(/\B(?=(\d{3})+(?!\d))/g, '.')}${fraction ? `,${fraction}` : ''} ₫`; };
const dt = (s?: string | null) => s ? new Date(s).toLocaleString('vi-VN') : '—';
const datasetLabel = (dataset: string | null) => dataset === 'DEMO' ? ' · Demo' : dataset === 'ACCEPTANCE' ? ' · Nghiệm thu' : dataset ? '' : ' · Chưa phân loại';

export default function Operations() {
  const [tab, setTab] = useState<Tab>('orders');
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState('');
  const [eventId, setEventId] = useState('');
  const [events, setEvents] = useState<Event[]>([]);
  const [page, setPage] = useState(0);
  const [revision, setRevision] = useState(0);
  const [more, setMore] = useState(false);
  const [orders, setOrders] = useState<AdminOrder[]>([]);
  const [tickets, setTickets] = useState<AdminTicket[]>([]);
  const [transactions, setTransactions] = useState<AdminTransaction[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(false);
  const [order, setOrder] = useState<Booking | null>(null);
  const [orderTickets, setOrderTickets] = useState<IssuedTicket[]>([]);
  const [transaction, setTransaction] = useState<AdminTransaction | null>(null);
  const [audit, setAudit] = useState<Audit[]>([]);
  const [detailError, setDetailError] = useState(false);
  const [reason, setReason] = useState('');
  const [linkBooking, setLinkBooking] = useState('');
  const [confirmed, setConfirmed] = useState(false);
  const [busy, setBusy] = useState(false);

  useEffect(() => { void eventService.getAdminEvents().then(setEvents).catch(() => toast.error('Không tải được bộ lọc sự kiện.')); }, []);
  useEffect(() => {
    let live = true;
    const run = async () => { setLoading(true); setError(false); try {
      const params = { search, status, eventId: eventId || undefined, page, size: 25 };
      if (tab === 'orders') { const r = await adminOperations.orders(params); if (live) { setOrders(r.items); setMore(r.hasNext); } }
      else if (tab === 'tickets') { const r = await adminOperations.tickets({ ...params, status: undefined }); if (live) { setTickets(r.items); setMore(r.hasNext); } }
      else { const r = await adminOperations.transactions(params); if (live) { setTransactions(r.items); setMore(r.hasNext); } }
    } catch { if (live) setError(true); } finally { if (live) setLoading(false); } };
    void run(); return () => { live = false; };
  }, [tab, search, status, eventId, page, revision]);
  const reload = () => setRevision(n => n + 1);
  const showOrder = async (id: string) => { setBusy(true); setDetailError(false); setReason(''); setConfirmed(false); try {
    const [data, issued, actions] = await Promise.all([bookingService.getBooking(id), bookingService.getTickets(id), adminOperations.orderActions(id)]);
    setOrder(data); setOrderTickets(issued); setAudit(actions);
  } catch { toast.error('Không tải được chi tiết đơn.'); } finally { setBusy(false); } };
  const showTransaction = async (row: AdminTransaction) => { setTransaction(row); setReason(''); setLinkBooking(row.booking_id || ''); setConfirmed(false); setAudit([]); setDetailError(false);
    try { setAudit(await adminOperations.transactionActions(row.provider_id)); } catch { setDetailError(true); }
  };
  const cancel = async () => { if (!order || !confirmed || !reason.trim()) { toast.error('Hãy xác nhận và nhập lý do.'); return; } setBusy(true); try {
    await adminOperations.cancel(order.id, reason); toast.success('Đã hủy đơn và trả kho.'); setOrder(null); reload();
  } catch { toast.error('Không thể hủy. Đơn có thể đã thanh toán hoặc đang thay đổi; hãy tải lại.'); } finally { setBusy(false); } };
  const resolve = async (approve: boolean) => { if (!transaction || !confirmed || !reason.trim()) { toast.error('Hãy xác nhận và nhập lý do.'); return; } setBusy(true); try {
    const response = approve ? await adminOperations.approve(transaction.provider_id, reason, linkBooking.trim()) : await adminOperations.resolve(transaction.provider_id, reason);
    const outcome = approve ? (response as unknown as { outcome?: string })?.outcome : undefined;
    toast.success(approve ? `Kết quả đối soát: ${outcome || 'đang xử lý'}.` : 'Đã ghi nhận xử lý ngoài hệ thống.'); setTransaction(null); reload();
  } catch { toast.error('Không xử lý được giao dịch. Hãy kiểm tra dữ liệu và trạng thái.'); } finally { setBusy(false); } };
  const download = async (bookingId: string, ticketId: string, format: 'png' | 'pdf') => { try {
    const blob = await bookingService.downloadTicket(bookingId, ticketId, format);
    const url = URL.createObjectURL(blob); const link = document.createElement('a'); link.href = url; link.download = `ticket-${ticketId}.${format}`; link.click(); URL.revokeObjectURL(url);
  } catch { toast.error('Không tải được vé.'); } };
  const switchTab = (value: Tab) => { setTab(value); setStatus(''); setSearch(''); setPage(0); };
  const names: Record<Tab, string> = { orders: 'Đơn hàng', tickets: 'Vé đã phát', transactions: 'Giao dịch' };
  return <div className="space-y-5 rounded-xl border bg-white p-5">
    <div><h3 className="text-lg font-bold">Vận hành bán vé</h3><p className="text-sm text-on-surface-variant">Tra cứu và xử lý đơn, vé, giao dịch.</p></div>
    <nav className="flex flex-wrap gap-2">{(Object.keys(names) as Tab[]).map(t => <Button variant="unstyled" size="auto" key={t} className={`rounded px-3 py-2 text-sm ${tab === t ? 'bg-primary text-on-primary' : 'border'}`} onClick={() => switchTab(t)}>{names[t]}</Button>)}</nav>
    <div className="flex flex-wrap gap-2"><Input className={field} placeholder="Tìm mã, email, tên hoặc nội dung" value={search} onChange={e => { setSearch(e.target.value); setPage(0); }} />
      <NativeSelect className={field} aria-label="Sự kiện" value={eventId} onChange={e => { setEventId(e.target.value); setPage(0); }}><option value="">Mọi sự kiện</option>{events.map(e => <option key={e.id} value={e.id}>{e.title || 'Bản nháp'}</option>)}</NativeSelect>
      {tab !== 'tickets' && <NativeSelect className={field} aria-label="Trạng thái" value={status} onChange={e => { setStatus(e.target.value); setPage(0); }}><option value="">Mọi trạng thái</option>{(tab === 'orders' ? ['PENDING', 'RESERVED', 'CONFIRMED', 'FAILED', 'CANCELLED', 'COMPENSATING'] : ['PENDING', 'PENDING_ADMIN', 'MATCHED', 'REVIEW', 'RESOLVED_EXTERNALLY']).map(s => <option key={s}>{s}</option>)}</NativeSelect>}
    </div>
    {loading ? <p>Đang tải…</p> : error ? <p role="alert">Không tải được dữ liệu. Kiểm tra kết nối và thử lại.</p> : <div className="overflow-x-auto"><table className="w-full text-left text-sm"><thead><tr>{(tab === 'orders' ? ['Mã đơn / khách', 'Sự kiện', 'Trạng thái', 'Tổng', 'Vé', ''] : tab === 'tickets' ? ['Mã vé', 'Mã đơn', 'Khách', 'Ngày phát', ''] : ['Mã giao dịch', 'Đơn', 'Số tiền', 'Trạng thái', '']).map((h, i) => <th className="p-2" key={i}>{h}</th>)}</tr></thead><tbody>
      {tab === 'orders' && orders.map(o => <tr className="border-t" key={o.id}><td className="p-2">{o.id}{datasetLabel(o.dataset)}<br />{o.contact_name || '—'} · {o.contact_email || '—'}</td><td>{events.find(e => e.id === o.event_id)?.title || o.event_id}</td><td>{o.status}</td><td>{money(o.total_amount)}</td><td>{o.ticket_count}</td><td><Button variant="unstyled" size="auto" className="text-brand-ink" disabled={busy} onClick={() => void showOrder(o.id)}>Chi tiết</Button>{paymentSimulatorEnabled && o.dataset === 'DEMO' && <Link className="ml-2 text-brand-ink underline" to={paymentSimulatorOrderUrl(o.id)}>Mô phỏng</Link>}</td></tr>)}
      {tab === 'tickets' && tickets.map(t => <tr className="border-t" key={t.id}><td className="p-2">{t.id}{datasetLabel(t.dataset)}</td><td>{t.booking_id}</td><td>{t.contact_name || '—'} · {t.contact_email || '—'}</td><td>{dt(t.issued_at)}</td><td><Button variant="unstyled" size="auto" className="text-brand-ink" disabled={busy} onClick={() => void showOrder(t.booking_id)}>Xem đơn/vé</Button></td></tr>)}
      {tab === 'transactions' && transactions.map(t => <tr className="border-t" key={t.provider_id}><td className="p-2">{t.provider_id}{datasetLabel(t.dataset)}<br />{dt(t.transaction_time)}</td><td>{t.booking_id || 'Chưa liên kết'}</td><td>{money(t.transfer_amount)}</td><td>{t.outcome} {t.reason && `· ${t.reason}`}</td><td><Button variant="unstyled" size="auto" className="text-brand-ink" onClick={() => void showTransaction(t)}>Chi tiết</Button></td></tr>)}
    </tbody></table>{(tab === 'orders' ? orders : tab === 'tickets' ? tickets : transactions).length === 0 && <p className="p-4">Không có kết quả.</p>}</div>}
    <div className="flex gap-3 text-sm"><Button variant="unstyled" size="auto" disabled={page <= 0 || loading} onClick={() => setPage(p => p - 1)}>← Trước</Button><span>Trang {page + 1}</span><Button variant="unstyled" size="auto" disabled={!more || loading} onClick={() => setPage(p => p + 1)}>Sau →</Button></div>
    <Dialog open={!!order} onOpenChange={open => { if (!open) setOrder(null); }}><DialogContent className="max-h-[90vh] overflow-y-auto"><DialogHeader><DialogTitle>Chi tiết đơn</DialogTitle><DialogDescription>Thông tin liên hệ, dòng vé, vé đã phát và thao tác.</DialogDescription></DialogHeader>{order && <div className="space-y-3 text-sm"><p>Mã: {order.id}</p><p>Khách: {order.contactName || '—'} · {order.contactEmail || '—'} · {order.contactPhone || '—'}</p><p>Sự kiện: {events.find(e => e.id === order.eventId)?.title || order.eventId}</p><p>Trạng thái: {order.status} · Thanh toán: {order.paymentState} · Tổng: {money(order.totalAmount)}</p><p>Hết hạn giữ: {dt(order.reservedUntil)}</p>
      <h4 className="font-bold">Dòng vé</h4><ul>{order.items.map(i => <li key={i.id}>{i.ticketCategoryId} · {i.quantity} × {money(i.price)}</li>)}</ul><h4 className="font-bold">Vé đã phát</h4>{orderTickets.length ? <ul>{orderTickets.map(t => <li key={t.id}>{t.id} · hạng {t.ticketCategoryId} · #{t.ordinal} <Button variant="unstyled" size="auto" className="text-brand-ink" onClick={() => void download(order.id, t.id, 'png')}>PNG</Button> · <Button variant="unstyled" size="auto" className="text-brand-ink" onClick={() => void download(order.id, t.id, 'pdf')}>PDF</Button></li>)}</ul> : <p>Chưa phát vé.</p>}
      {order.status === 'CONFIRMED' && <Button variant="unstyled" size="auto" className="rounded border px-3 py-2" disabled={busy} onClick={() => { setBusy(true); void bookingService.resendTicketEmail(order.id).then(() => toast.success('Đã đưa email vào hàng đợi.')).catch(() => toast.error('Không thể gửi lại email.')).finally(() => setBusy(false)); }}>Gửi lại email vé</Button>}
      {(order.status === 'PENDING' || order.status === 'RESERVED') && <div className="space-y-2 rounded border p-3"><h4 className="font-bold">Hủy đơn chờ</h4><label>Lý do<Textarea className={`${field} w-full`} maxLength={1000} value={reason} onChange={e => setReason(e.target.value)} /></label><label className="flex gap-2"><Input type="checkbox" checked={confirmed} onChange={e => setConfirmed(e.target.checked)} />Xác nhận hủy và trả kho</label><Button variant="unstyled" size="auto" className="rounded border border-red-700 px-3 py-2 text-red-700" disabled={busy} onClick={() => void cancel()}>Hủy đơn</Button></div>}
      <h4 className="font-bold">Nhật ký thao tác đơn</h4>{audit.length ? audit.map((a, i) => <p key={i}>{dt(a.created_at)} · {a.action} · {a.reason} · {a.admin_id}</p>) : <p>Chưa có thao tác.</p>}
    </div>}</DialogContent></Dialog>
    <Dialog open={!!transaction} onOpenChange={open => { if (!open) setTransaction(null); }}><DialogContent className="max-h-[90vh] overflow-y-auto"><DialogHeader><DialogTitle>Chi tiết giao dịch</DialogTitle><DialogDescription>Đối chiếu khoản chuyển và lịch sử xử lý.</DialogDescription></DialogHeader>{transaction && <div className="space-y-3 text-sm"><p>Mã: {transaction.provider_id} · {transaction.outcome} · {transaction.reason || '—'}</p><p>Ngân hàng: {transaction.gateway || '—'} · {transaction.transfer_type} · {money(transaction.transfer_amount)} · {dt(transaction.transaction_time)}</p><p>Đơn: {transaction.booking_id || 'Chưa liên kết'}</p><p>Nội dung: {transaction.content || '—'}</p><p>Tham chiếu: {transaction.reference_code || '—'}</p>{transaction.booking_id && <Button variant="unstyled" size="auto" className="rounded border px-3 py-2" onClick={() => { setTransaction(null); void showOrder(transaction.booking_id!); }}>Xem đơn</Button>}
      {transaction.outcome === 'REVIEW' && <div className="space-y-2 rounded border p-3"><label>Mã đơn để liên kết (nếu cần)<Input className={`${field} w-full`} value={linkBooking} onChange={e => setLinkBooking(e.target.value)} /></label><label>Lý do<Textarea className={`${field} w-full`} maxLength={900} value={reason} onChange={e => setReason(e.target.value)} /></label><label className="flex gap-2"><Input type="checkbox" checked={confirmed} onChange={e => setConfirmed(e.target.checked)} />Xác nhận thông tin đã đối chiếu</label><div className="flex gap-2"><Button variant="unstyled" size="auto" className="rounded bg-primary px-3 py-2 text-on-primary" disabled={busy} onClick={() => void resolve(true)}>Duyệt nếu đủ tiền và kho</Button><Button variant="unstyled" size="auto" className="rounded border px-3 py-2" disabled={busy} onClick={() => void resolve(false)}>Ghi xử lý ngoài</Button></div></div>}
      <h4 className="font-bold">Nhật ký đối soát</h4>{detailError ? <p>Không tải được nhật ký.</p> : audit.length ? audit.map((a, i) => <p key={i}>{dt(a.created_at)} · {a.action} · {a.reason} · {a.admin_id}</p>) : <p>Chưa có thao tác.</p>}
    </div>}</DialogContent></Dialog>
  </div>;
}
