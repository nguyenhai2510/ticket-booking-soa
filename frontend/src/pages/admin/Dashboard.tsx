import { Input } from '@/components/ui/input';
import { NativeSelect } from '@/components/ui/native-select';
import { useEffect, useState } from 'react';
import axiosClient from '@/api/axiosClient';
import { eventService, type Event } from '@/api/eventService';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';

type Dataset = 'REAL' | 'DEMO' | 'ACCEPTANCE';
type Metric = { count: number; amount: number };
type Category = { id: string; name: string; total: number; available: number; held: number };
type Row = { id: string; title: string; total: number; available: number; held: number; paidOrders: number; revenue: number; issuedTickets: number; customers: number; categories: Category[] };
type Report = { summary: { paid_orders: number; revenue: number; customers: number; issued_tickets: number; orders: number }; unresolved: Metric; unclassified: Metric; events: Row[]; generatedAt: string };
const money = (n: number) => `${Number(n).toLocaleString('vi-VN')} ₫`;
const num = (n: number) => Number(n).toLocaleString('vi-VN');

export default function Dashboard() {
  const [dataset, setDataset] = useState<Dataset>('REAL');
  const [eventId, setEventId] = useState('');
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [events, setEvents] = useState<Event[]>([]);
  const [report, setReport] = useState<Report | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [eventsError, setEventsError] = useState(false);
  const [exporting, setExporting] = useState(false);
  const [retry, setRetry] = useState(0);
  useEffect(() => {
    let active = true;
    setEventsError(false);
    eventService.getAdminEvents().then(data => { if (active) setEvents(data); })
      .catch(() => { if (active) setEventsError(true); });
    return () => { active = false; };
  }, [retry]);
  useEffect(() => {
    let active = true;
    setReport(null); setLoading(true); setError('');
    if (from && to && from > to) { setLoading(false); setError('Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.'); return; }
    axiosClient.get<unknown, Report>('/api/bookings/admin/reports', { params: { dataset, eventId: eventId || undefined, from: from || undefined, to: to || undefined } })
      .then(data => { if (active) setReport(data); })
      .catch(() => { if (active) setError('Không tải được báo cáo. Vui lòng thử lại.'); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [dataset, eventId, from, to, retry]);
  const download = async () => {
    setExporting(true);
    try {
      const blob = await axiosClient.get<unknown, Blob>('/api/bookings/admin/reports/csv', { responseType: 'blob', params: { dataset, eventId: eventId || undefined, from: from || undefined, to: to || undefined } });
      const url = URL.createObjectURL(blob); const a = document.createElement('a'); a.href = url; a.download = 'eventpass-report.csv'; a.click(); URL.revokeObjectURL(url);
    } catch { setError('Không xuất được CSV. Vui lòng thử lại.'); }
    finally { setExporting(false); }
  };
  const cards = report ? [
    ['Doanh thu đã thanh toán', money(report.summary.revenue)], ['Đơn đã thanh toán', num(report.summary.paid_orders)],
    ['Đơn tạo trong kỳ', num(report.summary.orders)], ['Khách đã thanh toán', num(report.summary.customers)],
    ['Vé đã phát cho đơn trong kỳ', num(report.summary.issued_tickets)],
    ['Giao dịch chờ đối soát', `${num(report.unresolved.count)} · ${money(report.unresolved.amount)}`],
  ] : [];
  return <div className="space-y-6">
    <div className="flex flex-wrap items-center justify-between gap-3"><div><h1 className="text-2xl font-bold">Báo cáo tổng quan</h1><p>Doanh thu theo giao dịch khớp đầu tiên của đơn đã xác nhận.</p></div><Button onClick={() => void download()} disabled={!report || loading || exporting}>{exporting ? 'Đang xuất…' : 'Xuất CSV'}</Button></div>
    <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
      <label className="grid gap-1">Loại dữ liệu<NativeSelect className="rounded border p-2" value={dataset} onChange={e => { setDataset(e.target.value as Dataset); setEventId(''); }}><option value="REAL">Chính thức</option><option value="DEMO">Demo</option><option value="ACCEPTANCE">Nghiệm thu</option></NativeSelect></label>
      <label className="grid gap-1">Sự kiện<NativeSelect className="rounded border p-2" value={eventId} onChange={e => setEventId(e.target.value)}><option value="">Tất cả sự kiện</option>{events.filter(e => (e.dataset || 'REAL') === dataset).map(e => <option key={e.id} value={e.id}>{e.title}</option>)}</NativeSelect></label>
      <label className="grid gap-1">Từ ngày<Input className="rounded border p-2" type="date" value={from} onChange={e => setFrom(e.target.value)} /></label>
      <label className="grid gap-1">Đến ngày<Input className="rounded border p-2" type="date" value={to} onChange={e => setTo(e.target.value)} /></label>
    </div>
    <p className="text-sm">Ngày theo giờ Việt Nam, bao gồm cả ngày kết thúc. Đơn tạo trong kỳ theo ngày đặt; doanh thu theo ngày thanh toán. Tồn và vé giữ là trạng thái hiện tại, không phải lịch sử; vé giữ chỉ gồm đơn RESERVED chưa hết hạn và có thể lệch tạm thời với kho trong lúc đồng bộ.</p>
    {loading && <p role="status">Đang tải báo cáo…</p>}
    {eventsError && <p role="alert">Không tải được danh sách sự kiện để lọc. <Button variant="outline" onClick={() => setRetry(n => n + 1)}>Thử lại</Button></p>}
    {error && <div role="alert">{error} <Button variant="outline" onClick={() => setRetry(n => n + 1)}>Thử lại</Button></div>}
    {report && !loading && <>
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">{cards.map(([label,value]) => <Card key={label}><CardHeader><CardTitle className="text-sm">{label}</CardTitle></CardHeader><CardContent className="text-xl font-bold">{value}</CardContent></Card>)}</div>
      <p className="text-sm">Giao dịch chờ chưa liên kết, chưa phân loại (toàn hệ thống, không theo sự kiện): {num(report.unclassified.count)} · {money(report.unclassified.amount)}. Dữ liệu này không tính vào doanh thu hoặc tổng theo loại dữ liệu.</p>
      <Card><CardHeader><CardTitle>Xếp hạng sự kiện theo doanh thu</CardTitle></CardHeader><CardContent className="overflow-x-auto"><table className="w-full text-left text-sm"><thead><tr><th>Sự kiện</th><th>Doanh thu</th><th>Đơn thanh toán</th><th>Khách</th><th>Vé đã phát</th><th>Tổng sức chứa</th><th>Còn lại</th><th>Đang giữ</th></tr></thead><tbody>{report.events.map(e => <tr className="border-t" key={e.id}><td className="py-2">{e.title}</td><td>{money(e.revenue)}</td><td>{num(e.paidOrders)}</td><td>{num(e.customers)}</td><td>{num(e.issuedTickets)}</td><td>{num(e.total)}</td><td>{num(e.available)}</td><td>{num(e.held)}</td></tr>)}</tbody></table>{report.events.length === 0 && <p>Không có sự kiện cho bộ lọc này.</p>}</CardContent></Card>
      <Card><CardHeader><CardTitle>Tồn kho theo hạng vé</CardTitle></CardHeader><CardContent className="overflow-x-auto"><table className="w-full text-left text-sm"><thead><tr><th>Sự kiện</th><th>Hạng vé</th><th>Tổng</th><th>Còn lại</th><th>Đang giữ</th></tr></thead><tbody>{report.events.flatMap(e => e.categories.map(c => <tr className="border-t" key={c.id}><td className="py-2">{e.title}</td><td>{c.name}</td><td>{num(c.total)}</td><td>{num(c.available)}</td><td>{num(c.held)}</td></tr>))}</tbody></table></CardContent></Card>
      <p className="text-xs">Báo cáo lúc {new Date(report.generatedAt).toLocaleString('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh' })} (giờ Việt Nam). CSV dùng cùng bộ lọc; số liệu có thể thay đổi nếu phát sinh giao dịch hoặc thay đổi kho giữa hai lần tải.</p>
    </>}
  </div>;
}
