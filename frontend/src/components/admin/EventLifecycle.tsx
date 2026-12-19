import { Input } from '@/components/ui/input';
import { Button } from '@/components/ui/button';
import { Textarea } from '@/components/ui/textarea';
import { useEffect, useState } from 'react';
import { toast } from 'sonner';
import { eventService, type Event } from '@/api/eventService';

type History = Awaited<ReturnType<typeof eventService.changeHistory>>;
const inputClass = 'w-full rounded border border-outline-variant bg-white px-3 py-2 text-sm';
const local = (value?: string | null) => value ? value.slice(0, 16) : '';

export default function EventLifecycle({ event, onDone }: { event: Event; onDone: () => void }) {
  const [current, setCurrent] = useState(event);
  const [eventDate, setEventDate] = useState(local(event.eventDate));
  const [eventEndAt, setEventEndAt] = useState(local(event.eventEndAt));
  const [location, setLocation] = useState(event.location || '');
  const [mapUrl, setMapUrl] = useState(event.mapUrl || '');
  const [reason, setReason] = useState('');
  const [confirmed, setConfirmed] = useState(false);
  const [busy, setBusy] = useState(false);
  const [history, setHistory] = useState<History>([]);
  const [historyError, setHistoryError] = useState(false);
  const [quantities, setQuantities] = useState<Record<string, number>>(() => Object.fromEntries((event.ticketCategories || []).map(c => [c.id, c.totalQuantity])));
  const loadHistory = async () => { try { setHistory(await eventService.changeHistory(event.id)); setHistoryError(false); } catch { setHistoryError(true); } };
  useEffect(() => { void loadHistory(); }, [event.id]); // eslint-disable-line react-hooks/exhaustive-deps
  const updateCapacity = async (categoryId: string) => {
    setBusy(true);
    try {
      const category = await eventService.updateCapacity(event.id, categoryId, quantities[categoryId]);
      setCurrent(prev => ({ ...prev, ticketCategories: prev.ticketCategories?.map(c => c.id === categoryId ? category : c) }));
      toast.success('Đã cập nhật sức chứa.');
    } catch { toast.error('Không thể cập nhật. Sức chứa không được thấp hơn số vé đã giữ hoặc phát.'); }
    finally { setBusy(false); }
  };
  const submit = async (cancel: boolean) => {
    if (!confirmed || !reason.trim()) { toast.error('Hãy nhập lý do và xác nhận.'); return; }
    setBusy(true);
    try {
      const data = { version: current.version, confirmed, reason, eventDate: eventDate || null, eventEndAt: eventEndAt || null, location, mapUrl };
      const result = cancel ? await eventService.cancelPublished(event.id, data) : await eventService.changeSchedule(event.id, data);
      setCurrent(result); setReason(''); setConfirmed(false); await loadHistory();
      toast.success(cancel ? 'Đã hủy sự kiện và đưa thông báo vào hàng đợi.' : 'Đã lưu thay đổi và đưa thông báo vào hàng đợi.');
    } catch { toast.error('Không thể cập nhật. Hãy kiểm tra lịch, lý do và tải lại nếu sự kiện vừa thay đổi.'); }
    finally { setBusy(false); }
  };
  return <div className="space-y-5 text-sm">
    <h3 className="font-bold">{current.title}</h3>
    {current.publicationStatus === 'PUBLISHED' && <>
      <section className="space-y-3"><h4 className="font-semibold">Sức chứa từng hạng</h4>
        {current.ticketCategories?.map(c => <div className="flex items-center gap-2" key={c.id}>
          <label className="flex-1">{c.name} · Đã giữ/phát: {c.totalQuantity - c.availableQuantity}
            <Input aria-label={`Sức chứa ${c.name}`} className={inputClass} type="number" min="0" value={quantities[c.id] ?? ''} onChange={e => setQuantities(q => ({ ...q, [c.id]: Number(e.target.value) }))} />
          </label><Button variant="unstyled" size="auto" type="button" className="rounded border px-3 py-2" disabled={busy} onClick={() => void updateCapacity(c.id)}>Lưu</Button>
        </div>)}
      </section>
      <section className="space-y-3 border-t pt-4"><h4 className="font-semibold">Đổi lịch, địa điểm hoặc hủy</h4>
        <label className="block">Bắt đầu<Input className={inputClass} type="datetime-local" value={eventDate} onChange={e => setEventDate(e.target.value)} /></label>
        <label className="block">Kết thúc<Input className={inputClass} type="datetime-local" value={eventEndAt} onChange={e => setEventEndAt(e.target.value)} /></label>
        <label className="block">Địa điểm<Input className={inputClass} value={location} onChange={e => setLocation(e.target.value)} /></label>
        <label className="block">Bản đồ<Input className={inputClass} value={mapUrl} onChange={e => setMapUrl(e.target.value)} /></label>
        <label className="block">Lý do<Textarea className={inputClass} maxLength={1000} value={reason} onChange={e => setReason(e.target.value)} /></label>
        <label className="flex gap-2"><Input type="checkbox" checked={confirmed} onChange={e => setConfirmed(e.target.checked)} />Tôi xác nhận thao tác và thông báo cho khách liên quan.</label>
        <div className="flex flex-wrap gap-2"><Button variant="unstyled" size="auto" type="button" disabled={busy} className="rounded bg-primary px-3 py-2 text-on-primary" onClick={() => void submit(false)}>Lưu thay đổi</Button>
          <Button variant="unstyled" size="auto" type="button" disabled={busy} className="rounded border border-red-700 px-3 py-2 text-red-700" onClick={() => void submit(true)}>Hủy sự kiện</Button></div>
      </section>
    </>}
    <section className="space-y-2 border-t pt-4"><h4 className="font-semibold">Lịch sử thay đổi</h4>
      {historyError ? <p>Không tải được lịch sử.</p> : history.length === 0 ? <p>Chưa có thay đổi.</p> : <ul className="space-y-2">{history.map(h => <li key={h.id} className="rounded border p-2">
        <p>{h.created_at} · {h.kind === 'CANCELLED' ? 'Hủy' : 'Thay đổi'} · Người thực hiện: {h.actor_id}</p><p>Lý do: {h.reason}</p>
        {h.kind !== 'CANCELLED' && <><p>Bắt đầu: {h.old_event_date || '—'} → {h.new_event_date || '—'}</p><p>Kết thúc: {h.old_event_end_at || '—'} → {h.new_event_end_at || '—'}</p><p>Địa điểm: {h.old_location || '—'} → {h.new_location || '—'}</p><p>Bản đồ: {h.old_map_url || '—'} → {h.new_map_url || '—'}</p></>}
      </li>)}</ul>}
    </section><Button variant="unstyled" size="auto" type="button" className="rounded border px-3 py-2" onClick={onDone}>Đóng</Button>
  </div>;
}
