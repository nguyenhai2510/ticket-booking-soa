import { eventCategories } from '@/lib/event-categories';
import { Input } from '@/components/ui/input';
import { Button } from '@/components/ui/button';
import { NativeSelect } from '@/components/ui/native-select';
import { Textarea } from '@/components/ui/textarea';
import { useEffect, useState } from 'react';
import { toast } from 'sonner';
import { eventService, eventImageSrc, type Event } from '@/api/eventService';

type Ticket = { name: string; price: number; totalQuantity: number; benefits: string };
type Fields = { title: string; description: string; category: string; imageUrl: string; location: string; mapUrl: string;
  contactInfo: string; eventDate: string; eventEndAt: string; salesStartAt: string; salesEndAt: string; terms: string;
  maxTicketsPerOrder: number; featured: boolean; tickets: Ticket[] };

const localDate = (value?: string | null) => {
  if (!value) return '';
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? '' : new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 16);
};
const inputClass = 'w-full rounded-lg border border-outline-variant bg-white px-3 py-2 text-sm';
const steps = ['Thông tin', 'Địa điểm', 'Lịch và điều khoản', 'Hạng vé', 'Xem trước'];

export default function EventWizard({ initial, onDone, onCancel }: { initial: Event | null; onDone: () => void; onCancel: () => void }) {
  const [draft, setDraft] = useState<Event | null>(initial);
  const [step, setStep] = useState(0);
  const [busy, setBusy] = useState(false);
  const [preview, setPreview] = useState('');
  const [f, setF] = useState<Fields>({
    title: initial?.title ?? '', description: initial?.description ?? '', category: initial?.category ?? '', imageUrl: initial?.imageUrl ?? '',
    location: initial?.location ?? '', mapUrl: initial?.mapUrl ?? '', contactInfo: initial?.contactInfo ?? '',
    eventDate: localDate(initial?.eventDate), eventEndAt: localDate(initial?.eventEndAt), salesStartAt: localDate(initial?.salesStartAt), salesEndAt: localDate(initial?.salesEndAt),
    terms: initial?.terms ?? '', maxTicketsPerOrder: initial?.maxTicketsPerOrder ?? 10, featured: initial?.featured ?? false,
    tickets: (initial?.ticketCategories ?? []).map(t => ({ name: t.name, price: Number(t.price), totalQuantity: t.totalQuantity, benefits: t.benefits ?? '' })),
  });
  useEffect(() => {
    if (!f.imageUrl.startsWith('/api/events/images/')) { setPreview(''); return; }
    let active = true;
    let objectUrl = '';
    void eventService.previewImage(f.imageUrl.split('/').pop()!).then(blob => {
      if (active) { objectUrl = URL.createObjectURL(blob); setPreview(objectUrl); }
    }).catch(() => { if (active) setPreview(''); });
    return () => { active = false; if (objectUrl) URL.revokeObjectURL(objectUrl); };
  }, [f.imageUrl]);
  const set = <K extends keyof Fields>(key: K, value: Fields[K]) => setF(previous => ({ ...previous, [key]: value }));
  const field = (key: keyof Fields, label: string, type = 'text') => <label className="block space-y-1 text-sm font-semibold">{label}
    <Input className={inputClass} type={type} value={String(f[key] ?? '')} onChange={e => set(key, e.target.value as never)} />
  </label>;
  const text = (key: 'description' | 'terms', label: string) => <label className="block space-y-1 text-sm font-semibold">{label}
    <Textarea className={inputClass} rows={4} value={f[key]} onChange={e => set(key, e.target.value)} />
  </label>;
  const payload = (): Partial<Event> => ({
    title: f.title, description: f.description, category: f.category, imageUrl: f.imageUrl || null,
    location: f.location, mapUrl: f.mapUrl, contactInfo: f.contactInfo, eventDate: f.eventDate || null as never, eventEndAt: f.eventEndAt || null,
    salesStartAt: f.salesStartAt ? new Date(f.salesStartAt).toISOString() : null,
    salesEndAt: f.salesEndAt ? new Date(f.salesEndAt).toISOString() : null,
    terms: f.terms, featured: f.featured, maxTicketsPerOrder: Number(f.maxTicketsPerOrder),
    ticketCategories: f.tickets.map(t => ({ ...t, id: '', availableQuantity: t.totalQuantity })),
  });
  const save = async () => {
    const result = draft ? await eventService.updateDraft(draft.id, { ...payload(), version: draft.version }) : await eventService.createDraft(payload());
    setDraft(result); return result;
  };
  const advance = async (publish = false) => {
    setBusy(true);
    try {
      const result = await save();
      if (publish) { await eventService.publishDraft(result.id); toast.success('Đã xuất bản sự kiện.'); onDone(); }
      else if (step < 4) { setStep(step + 1); toast.success('Đã lưu bản nháp.'); }
      else { toast.success('Đã lưu bản nháp.'); onDone(); }
    } catch { toast.error('Không thể lưu hoặc xuất bản. Kiểm tra thông tin bắt buộc và thử lại.'); }
    finally { setBusy(false); }
  };
  const upload = async (file?: File) => {
    if (!file) return;
    setBusy(true);
    try { const result = await eventService.uploadImage(file); set('imageUrl', result.imageUrl); }
    catch { toast.error('Không tải được ảnh. Hãy chọn ảnh hợp lệ dưới 5 MB.'); }
    finally { setBusy(false); }
  };
  const setTicket = (index: number, values: Partial<Ticket>) => set('tickets', f.tickets.map((t, i) => i === index ? { ...t, ...values } : t));

  return <div className="space-y-5">
    <ol className="flex flex-wrap gap-2 text-xs">{steps.map((name, i) => <li key={name} className={i === step ? 'font-bold text-brand-ink' : 'text-on-surface-variant'}>{i + 1}. {name}</li>)}</ol>
    {step === 0 && <div className="space-y-3">{field('title', 'Tên sự kiện')}
      <label className="block space-y-1 text-sm font-semibold">Danh mục<NativeSelect className={inputClass} value={f.category} onChange={e => set('category', e.target.value)}><option value="">Chọn danh mục</option>{eventCategories.map(category => <option key={category.id} value={category.label}>{category.label}</option>)}</NativeSelect></label>
      {text('description', 'Giới thiệu sự kiện')}
      <label className="block space-y-1 text-sm font-semibold">Tải ảnh lên (tối đa 5 MB)<Input type="file" accept="image/png,image/jpeg,image/gif" onChange={e => void upload(e.target.files?.[0])} className={inputClass} /></label>
      {(preview || f.imageUrl && draft?.publicationStatus === 'PUBLISHED') && <img className="h-32 rounded object-cover" src={preview || eventImageSrc(f.imageUrl)} alt="Ảnh sự kiện" />}
      <label className="flex gap-2 text-sm"><Input type="checkbox" checked={f.featured} onChange={e => set('featured', e.target.checked)} />Đánh dấu nổi bật</label>
    </div>}
    {step === 1 && <div className="space-y-3">{field('location', 'Địa điểm')}{field('mapUrl', 'Liên kết bản đồ', 'url')}{field('contactInfo', 'Thông tin liên hệ')}</div>}
    {step === 2 && <div className="space-y-3">{field('eventDate', 'Bắt đầu sự kiện', 'datetime-local')}{field('eventEndAt', 'Kết thúc sự kiện', 'datetime-local')}{field('salesStartAt', 'Mở bán', 'datetime-local')}{field('salesEndAt', 'Đóng bán', 'datetime-local')}{text('terms', 'Điều khoản')}</div>}
    {step === 3 && <div className="space-y-3">
      <label className="block text-sm font-semibold">Số vé tối đa mỗi đơn<Input type="number" min="1" max="1000" className={inputClass} value={f.maxTicketsPerOrder} onChange={e => set('maxTicketsPerOrder', Number(e.target.value))} /></label>
      {f.tickets.map((t, i) => <div key={i} className="space-y-2 rounded-xl border border-outline-variant p-3">
        <label className="block text-sm">Tên hạng<Input className={inputClass} value={t.name} onChange={e => setTicket(i, { name: e.target.value })} /></label>
        <label className="block text-sm">Giá (đ)<Input className={inputClass} type="number" min="1" value={t.price} onChange={e => setTicket(i, { price: Number(e.target.value) })} /></label>
        <label className="block text-sm">Số lượng<Input className={inputClass} type="number" min="1" value={t.totalQuantity} onChange={e => setTicket(i, { totalQuantity: Number(e.target.value) })} /></label>
        <label className="block text-sm">Quyền lợi<Input className={inputClass} value={t.benefits} onChange={e => setTicket(i, { benefits: e.target.value })} /></label>
        <Button variant="unstyled" size="auto" type="button" onClick={() => set('tickets', f.tickets.filter((_, n) => n !== i))} className="text-sm text-red-700">Xóa hạng vé</Button>
      </div>)}
      <Button variant="unstyled" size="auto" type="button" className="text-sm font-bold text-brand-ink" onClick={() => set('tickets', [...f.tickets, { name: '', price: 100000, totalQuantity: 100, benefits: '' }])}>+ Thêm hạng vé</Button>
    </div>}
    {step === 4 && <div className="space-y-2 rounded-xl bg-surface-container-low p-4 text-sm">{preview && <img src={preview} alt="Ảnh sự kiện" className="h-32 rounded object-cover" />}<h3 className="text-lg font-bold">{f.title || 'Chưa có tên'}</h3><p>{f.category} · {f.location}</p><p>{f.eventDate}</p><p className="whitespace-pre-wrap">{f.description}</p><p>Liên hệ: {f.contactInfo || 'Chưa có'}</p><p>Bản đồ: {f.mapUrl || 'Chưa có'}</p><p>Lịch bán: {f.salesStartAt} – {f.salesEndAt}</p><p>Giới hạn: {f.maxTicketsPerOrder} vé / đơn · {f.featured ? 'Nổi bật' : 'Thông thường'}</p><ul>{f.tickets.map((t, i) => <li key={i}>{t.name}: {t.price.toLocaleString('vi-VN')}đ · {t.totalQuantity} vé · {t.benefits}</li>)}</ul><p className="whitespace-pre-wrap">{f.terms}</p></div>}
    <div className="flex flex-wrap justify-between gap-2 border-t border-outline-variant pt-4">
      <Button variant="unstyled" size="auto" type="button" disabled={busy} onClick={step ? () => setStep(step - 1) : onCancel} className="rounded border px-4 py-2">{step ? 'Quay lại' : 'Đóng'}</Button>
      <div className="flex gap-2"><Button variant="unstyled" size="auto" type="button" disabled={busy} onClick={() => { setBusy(true); void save().then(() => { toast.success('Đã lưu bản nháp.'); onDone(); }).catch(() => toast.error('Không thể lưu nháp.')).finally(() => setBusy(false)); }} className="rounded border px-4 py-2">Lưu nháp</Button>
      <Button variant="unstyled" size="auto" type="button" disabled={busy} onClick={() => void advance(step === 4)} className="rounded bg-primary px-4 py-2 font-bold text-on-primary">{busy ? 'Đang lưu…' : step === 4 ? 'Xuất bản' : 'Lưu và tiếp'}</Button></div>
    </div>
  </div>;
}
