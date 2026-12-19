import { Button } from '@/components/ui/button';
import type { TicketCategory } from '@/api/eventService';
import { formatCurrency } from '@/lib/format';

type Props = {
  categories: TicketCategory[];
  quantities: Record<string, number>;
  limit: number;
  total: number;
  count: number;
  submitting: boolean;
  saleMessage: string | null;
  increment: (category: TicketCategory) => void;
  decrement: (category: TicketCategory) => void;
  onContinue: () => void;
};

export function TicketPicker({ categories, quantities, limit, total, count, submitting, saleMessage, increment, decrement, onContinue }: Props) {
  return (
    <div className="flex flex-col gap-5">
      <div>
        <h2 className="text-lg font-bold text-on-surface">Chọn vé sự kiện</h2>
        <p className="mt-1 text-sm text-on-surface-variant">Tối đa {limit} vé mỗi đơn. Bạn có thể chọn nhiều hạng.</p>
      </div>
      {saleMessage && <p role="status" className="rounded-lg bg-surface-container-low p-3 text-sm text-on-surface-variant">{saleMessage}</p>}
      {categories.length === 0 ? <p className="text-sm text-on-surface-variant">Chưa có hạng vé để đặt.</p> : categories.map(category => {
        const quantity = quantities[category.id] ?? 0;
        const available = category.availableQuantity ?? 0;
        return (
          <div key={category.id} className="rounded-xl border border-outline-variant p-4">
            <div className="flex justify-between gap-3">
              <div><h3 className="font-semibold">{category.name}</h3>{category.benefits && <p className="mt-1 text-sm">{category.benefits}</p>}<p className="mt-1 text-sm text-on-surface-variant">{available > 0 ? `Còn ${available} vé` : 'Hết vé'}</p></div>
              <span className="font-bold text-brand-ink">{formatCurrency(Number(category.price))}</span>
            </div>
            <div className="mt-3 flex items-center justify-end gap-3">
              <Button variant="unstyled" size="auto" type="button" aria-label={`Giảm số vé ${category.name}`} disabled={quantity === 0} onClick={() => decrement(category)} className="h-10 w-10 rounded-full border border-outline-variant text-xl disabled:opacity-40">−</Button>
              <span aria-live="polite" className="w-7 text-center font-semibold">{quantity}</span>
              <Button variant="unstyled" size="auto" type="button" aria-label={`Tăng số vé ${category.name}`} disabled={!!saleMessage || quantity >= available || count >= limit} onClick={() => increment(category)} className="h-10 w-10 rounded-full border border-outline-variant text-xl disabled:opacity-40">+</Button>
            </div>
          </div>
        );
      })}
      <div className="border-t border-outline-variant pt-4">
        <div className="flex justify-between gap-4"><span>Tổng tạm tính · {count} vé</span><strong className="text-xl text-brand-ink">{formatCurrency(total)}</strong></div>
        <Button variant="unstyled" size="auto" type="button" onClick={onContinue} disabled={submitting || count === 0 || !!saleMessage} className="mt-4 w-full rounded-xl bg-primary px-4 py-3 font-semibold text-on-primary disabled:opacity-50">{submitting ? 'Đang kiểm tra…' : 'Tiếp tục'}</Button>
        <p className="mt-2 text-center text-xs text-on-surface-variant">Vé được giữ trong 5 phút sau khi bạn xác nhận thông tin.</p>
      </div>
    </div>
  );
}
