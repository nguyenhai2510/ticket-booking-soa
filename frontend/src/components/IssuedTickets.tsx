import { Button } from '@/components/ui/button';
import { useCallback, useEffect, useState } from 'react';
import { bookingService, type IssuedTicket } from '@/api/bookingService';
import { toast } from 'sonner';
import { eventService } from '@/api/eventService';

function TicketCard({ bookingId, ticket, categoryName }: { bookingId: string; ticket: IssuedTicket; categoryName?: string }) {
  const [image, setImage] = useState('');
  const [imageFailed, setImageFailed] = useState(false);
  const [attempt, setAttempt] = useState(0);
  const [downloading, setDownloading] = useState(false);

  useEffect(() => {
    let active = true;
    let url = '';
    bookingService.downloadTicket(bookingId, ticket.id, 'png').then(blob => {
      if (!active) return;
      url = URL.createObjectURL(blob); setImage(url); setImageFailed(false);
    }).catch(() => { if (active) setImageFailed(true); });
    return () => { active = false; if (url) URL.revokeObjectURL(url); };
  }, [bookingId, ticket.id, attempt]);

  const download = async (format: 'png' | 'pdf') => {
    setDownloading(true);
    try {
      const blob = await bookingService.downloadTicket(bookingId, ticket.id, format);
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a'); link.href = url; link.download = `eventpass-${ticket.id}.${format}`;
      document.body.appendChild(link); link.click(); link.remove();
      window.setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch { toast.error('Không thể tải vé. Vui lòng thử lại.'); }
    finally { setDownloading(false); }
  };

  return <article className="rounded-xl border border-outline-variant p-4 text-left">
    <p className="font-semibold">{categoryName ?? `Hạng vé ${ticket.ticketCategoryId.slice(0, 8)}`} · vé {ticket.ordinal}</p>
    <p className="mt-1 break-all text-xs text-on-surface-variant">Mã vé: {ticket.id}</p>
    <div className="my-4 flex min-h-40 items-center justify-center rounded-xl bg-surface-container-low p-3">
      {image ? <img src={image} alt={`Mã QR vé ${ticket.ordinal}`} className="w-full max-w-48" /> : imageFailed ? <Button variant="unstyled" size="auto" type="button" onClick={() => setAttempt(value => value + 1)} className="text-brand-ink underline">Không tải được QR. Thử lại</Button> : <span className="text-sm">Đang tải mã QR…</span>}
    </div>
    <div className="flex gap-2"><Button variant="unstyled" size="auto" type="button" disabled={downloading} onClick={() => void download('png')} className="flex-1 rounded-lg border border-primary px-3 py-2 text-brand-ink disabled:opacity-50">Tải PNG</Button><Button variant="unstyled" size="auto" type="button" disabled={downloading} onClick={() => void download('pdf')} className="flex-1 rounded-lg bg-primary px-3 py-2 text-on-primary disabled:opacity-50">Tải PDF</Button></div>
  </article>;
}

export function IssuedTickets({ bookingId, eventId }: { bookingId: string; eventId: string }) {
  const [tickets, setTickets] = useState<IssuedTicket[] | null>(null);
  const [failed, setFailed] = useState(false);
  const [categoryNames, setCategoryNames] = useState<Record<string, string>>({});
  const load = useCallback(async () => {
    try { setTickets(await bookingService.getTickets(bookingId)); setFailed(false); }
    catch { setFailed(true); }
  }, [bookingId]);
  useEffect(() => { void load(); }, [load]);
  useEffect(() => {
    let active = true;
    eventService.getEventById(eventId).then(event => {
      if (active) setCategoryNames(Object.fromEntries((event.ticketCategories ?? []).map(category => [category.id, category.name])));
    }).catch(() => {});
    return () => { active = false; };
  }, [eventId]);

  return <section className="mt-6 border-t border-outline-variant pt-5 text-left">
    <h2 className="text-lg font-bold">Vé của bạn</h2>
    <p className="mt-1 text-sm text-on-surface-variant">Mỗi mã QR tương ứng một vé. Hãy giữ mã riêng tư.</p>
    {failed ? <p className="mt-4 text-sm">Không tải được danh sách vé. <Button variant="unstyled" size="auto" type="button" onClick={() => void load()} className="text-brand-ink underline">Thử lại</Button></p>
      : tickets === null ? <p className="mt-4 text-sm">Đang tải vé…</p>
        : tickets.length === 0 ? <p className="mt-4 text-sm">Chưa thấy vé. Hãy kiểm tra lại hoặc liên hệ ban tổ chức nếu tình trạng kéo dài. <Button variant="unstyled" size="auto" type="button" onClick={() => void load()} className="text-brand-ink underline">Kiểm tra lại</Button></p>
          : <div className="mt-4 grid gap-3 sm:grid-cols-2">{tickets.map(ticket => <TicketCard key={ticket.id} bookingId={bookingId} ticket={ticket} categoryName={categoryNames[ticket.ticketCategoryId]} />)}</div>}
  </section>;
}
