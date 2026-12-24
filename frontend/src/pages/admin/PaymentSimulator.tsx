import { bankMemo } from '@/lib/bank-memo';
import { useEffect, useRef, useState, type FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { isAxiosError } from 'axios';
import { FlaskConical, RefreshCw } from 'lucide-react';
import { adminOperations, type AdminOrder, type Page } from '@/api/adminOperations';
import { eventService } from '@/api/eventService';
import { simulatePayment, type SimulatorResult, type SimulatorScenario } from '@/api/paymentSimulator';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { NativeSelect } from '@/components/ui/native-select';
import { formatCurrency } from '@/lib/format';
import { parseDemoOrder, demoReference, paymentSimulatorOrderUrl, paymentSimulatorPath } from '@/lib/payment-simulator';

const scenarios: Record<SimulatorScenario, { label: string; detail: string }> = {
  SUCCESS: { label: 'Đúng số tiền', detail: 'Gửi đúng số tiền và nội dung thanh toán của đơn đang giữ vé.' },
  UNDERPAY: { label: 'Thiếu tiền', detail: 'Gửi ít hơn số tiền của đơn đang giữ vé để kiểm tra đối soát.' },
  OVERPAY: { label: 'Thừa tiền', detail: 'Gửi nhiều hơn số tiền của đơn đang giữ vé để kiểm tra đối soát.' },
  WRONG_CONTENT: { label: 'Sai nội dung', detail: 'Gửi đúng số tiền nhưng dùng nội dung không khớp với đơn đang giữ vé.' },
  DUPLICATE: { label: 'Gửi trùng giao dịch', detail: 'Gửi lại giao dịch của kịch bản Đúng số tiền đã chạy trước đó cho đơn này.' },
  LATE: { label: 'Thanh toán quá hạn', detail: 'Chỉ chạy được sau khi đơn thực sự hết thời gian giữ vé theo máy chủ.' },
};

const statuses: Record<string, string> = {
  PENDING: 'Đang tạo đơn', RESERVED: 'Đang giữ vé', CONFIRMED: 'Đã xác nhận',
  CANCELLED: 'Đã hủy', FAILED: 'Thất bại', COMPENSATING: 'Đang hoàn tác',
};

const uuid = /^[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}$/i;
const panel = 'min-w-0 rounded-2xl border border-outline-variant bg-surface p-4 sm:p-5';
const muted = 'text-sm text-on-surface-variant';
const outcomes: Record<string, string> = {
  MATCHED: 'Đã khớp thanh toán', REVIEW: 'Cần đối soát', PENDING: 'Đang xử lý',
};
const reasons: Record<string, string> = {
  INVALID_REFERENCE: 'Không tìm thấy mã đơn trong nội dung chuyển khoản.',
  AMOUNT_MISMATCH: 'Số tiền không khớp với tổng đơn.',
  OUTSIDE_RESERVATION: 'Giao dịch nằm ngoài thời hạn giữ vé.',
  INVENTORY_NOT_HELD: 'Hệ thống không còn giữ vé cho đơn này.',
  EVENT_CANCELLED: 'Sự kiện đã bị hủy.',
};

function EventName({ id }: { id: string }) {
  const [name, setName] = useState('');
  useEffect(() => {
    let active = true;
    eventService.getEventById(id).then(event => { if (active) setName(event.title); }).catch(() => {});
    return () => { active = false; };
  }, [id]);
  return <Link className="text-brand-ink underline" to={`/events/${id}`}>{name || id}</Link>;
}
const dateTime = (value: string | null) => value
  ? new Date(value).toLocaleString('vi-VN', { dateStyle: 'short', timeStyle: 'medium' })
  : '—';

function useOrders(search: string, page: number, revision: number, enabled = true) {
  const key = `${search}/${page}/${revision}`;
  const [response, setResponse] = useState<{ key: string; data: Page<AdminOrder> | null }>();
  useEffect(() => {
    if (!enabled || (search && !uuid.test(search))) return;
    let active = true;
    adminOperations.orders({ search, page, size: search ? 25 : 50 })
      .then(data => { if (active) setResponse({ key, data }); })
      .catch(() => { if (active) setResponse({ key, data: null }); });
    return () => { active = false; };
  }, [enabled, key, page, search]);
  return response?.key === key ? response.data : undefined;
}

function OrderSearch({ bookingId, onSearch }: { bookingId: string; onSearch: (id: string) => void }) {
  const [draft, setDraft] = useState(bookingId);
  const [invalid, setInvalid] = useState(false);

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const id = parseDemoOrder(draft);
    setInvalid(!uuid.test(id));
    if (uuid.test(id)) onSearch(id);
  }

  return <form onSubmit={submit} className="space-y-2">
    <label htmlFor="simulator-booking-id" className="text-sm font-semibold">Mã đơn hàng</label>
    <div className="flex flex-col gap-2 sm:flex-row">
      <Input id="simulator-booking-id" value={draft} maxLength={160} autoComplete="off" spellCheck={false}
        placeholder="Dán nội dung chuyển khoản, mã EP hoặc mã đơn" aria-invalid={invalid} aria-describedby={invalid ? 'simulator-id-error' : undefined}
        onChange={event => { setDraft(event.target.value); setInvalid(false); }} />
      <Button type="submit" variant="outline">Tra cứu</Button>
    </div>
    {invalid && <p id="simulator-id-error" role="alert" className="text-sm text-red-800">Nhập đủ 25 ký tự chuyển khoản, mã EP hoặc mã đơn.</p>}
  </form>;
}

function SimulatorControls({ bookingId, order, onRefresh }: {
  bookingId: string;
  order: AdminOrder | undefined;
  onRefresh: () => void;
}) {
  const [scenario, setScenario] = useState<SimulatorScenario>('SUCCESS');
  const [busy, setBusy] = useState(false);
  const [result, setResult] = useState<{ scenario: SimulatorScenario; data: SimulatorResult }>();
  const [error, setError] = useState('');
  const inFlight = useRef(false);
  const needsReservation = scenario !== 'DUPLICATE' && scenario !== 'LATE';
  const ready = order?.dataset === 'DEMO' && (!needsReservation || order.status === 'RESERVED');

  async function submit(event: FormEvent<HTMLFormElement>, action = scenario) {
    event.preventDefault();
    if (!order || order.dataset !== 'DEMO' || inFlight.current) return;
    if (action !== 'DUPLICATE' && action !== 'LATE' && order.status !== 'RESERVED') return;
    inFlight.current = true;
    setBusy(true);
    setError('');
    setResult(undefined);
    try {
      const data = await simulatePayment(bookingId, action);
      setResult({ scenario: action, data });
    } catch (cause) {
      const status = isAxiosError(cause) ? cause.response?.status : undefined;
      if (status === 409) {
        const message = action === 'LATE' ? 'Đơn chưa đủ điều kiện thanh toán quá hạn. Kiểm tra hạn giữ vé.'
          : action === 'DUPLICATE' ? 'Chưa có giao dịch phù hợp để gửi lại. Kiểm tra kết quả của lần chạy Đúng số tiền.'
            : 'Trạng thái hiện tại của đơn không cho phép kịch bản này.';
        setError(message);
      } else if (status === 403) {
        setError('Tài khoản hoặc đơn hàng không có quyền chạy mô phỏng.');
      } else {
        setError('Chưa xác nhận được kết quả. Hãy kiểm tra trạng thái đơn và giao dịch trước khi thử lại.');
      }
    } finally {
      onRefresh();
      setBusy(false);
      inFlight.current = false;
    }
  }

  return <section className={panel} aria-labelledby="simulator-scenario-heading">
    {order?.status === 'RESERVED' && order.dataset === 'DEMO' && <form onSubmit={event => void submit(event, 'SUCCESS')} className="mb-5 space-y-3 rounded-xl border border-primary/20 bg-primary/5 p-4">
      <h3 className="font-bold">Xác nhận thủ công · Demo</h3>
      {import.meta.env.DEV && import.meta.env.VITE_EVENT_SHOWCASE === 'true' && <div>
        <p>Nội dung chuyển khoản VPBank</p>
        <p className="break-all font-mono font-bold">{bankMemo(bookingId)}</p>
        <p className="text-sm">Hệ thống không kiểm tra tiền vào. Hãy tự đối chiếu mã và số tiền trước khi xác nhận.</p>
      </div>}
      <p className="break-all font-mono text-sm">{demoReference(bookingId)}</p>
      <p className="text-xl font-bold text-brand-ink">{formatCurrency(Number(order.total_amount))}</p>
      <label className="flex items-start gap-2 text-sm"><input className="mt-1" type="checkbox" required disabled={busy} />
        Tôi đã đối chiếu mã và số tiền mô phỏng. Xác nhận sẽ phát vé thử.</label>
      <Button type="submit" disabled={busy}>Xác nhận thanh toán mô phỏng</Button>
    </form>}
    <h3 id="simulator-scenario-heading" className="text-lg font-bold">Kịch bản thanh toán</h3>
    <form className="mt-4 space-y-3" onSubmit={submit} aria-busy={busy}>
      <label htmlFor="simulator-scenario" className="text-sm font-semibold">Chọn kịch bản</label>
      <NativeSelect id="simulator-scenario" className="w-full" value={scenario} disabled={busy}
        aria-describedby="simulator-scenario-help" onChange={event => setScenario(event.target.value as SimulatorScenario)}>
        {(Object.keys(scenarios) as SimulatorScenario[]).map(value => <option key={value} value={value}>{scenarios[value].label}</option>)}
      </NativeSelect>
      <p id="simulator-scenario-help" className={muted}>{scenarios[scenario].detail}</p>
      {order && needsReservation && !ready && <p className={muted}>Kịch bản này yêu cầu đơn đang giữ vé.</p>}
      <Button type="submit" disabled={!ready || busy} className="w-full sm:w-auto">
        <FlaskConical aria-hidden="true" />{busy ? 'Đang gửi mô phỏng…' : 'Gửi mô phỏng'}
      </Button>
    </form>
    {error && <p className="mt-4 rounded-lg bg-red-50 p-3 text-sm text-red-800" role="alert">{error}</p>}
    {result && <div className="mt-4 rounded-xl border border-outline-variant bg-surface-container-low p-4" role="status">
      <h4 className="font-bold">Kết quả · {scenarios[result.scenario].label}</h4>
      <dl className="mt-2 grid gap-2 text-sm">
        <div><dt className="font-semibold">Trạng thái xử lý</dt><dd>{outcomes[result.data.outcome] ?? result.data.outcome}</dd></div>
        {result.data.reason && <div><dt className="font-semibold">Lý do</dt><dd className="break-words">{reasons[result.data.reason] ?? result.data.reason}</dd></div>}
        <div><dt className="font-semibold">Số tiền mô phỏng</dt><dd>{formatCurrency(result.data.amount)}</dd></div>
        <div><dt className="font-semibold">Mã giao dịch</dt><dd className="break-all font-mono">{result.data.providerId}</dd></div>
        <div><dt className="font-semibold">Mã đơn</dt><dd className="break-all font-mono">{result.data.bookingId}</dd></div>
      </dl>
    </div>}
  </section>;
}

export default function PaymentSimulator() {
  const [params, setParams] = useSearchParams();
  const bookingId = params.get('bookingId')?.trim().toLowerCase() ?? '';
  const [page, setPage] = useState(0);
  const [revision, setRevision] = useState(0);
  const refresh = () => setRevision(value => value + 1);
  const recent = useOrders('', page, revision);
  const lookup = useOrders(bookingId, 0, revision, !!bookingId);
  const selected = lookup?.items.find(order => order.id.toLowerCase() === bookingId);
  const demo = selected?.dataset === 'DEMO' ? selected : undefined;
  const recentDemo = recent?.items.filter(order => order.dataset === 'DEMO');

  return <div className="mx-auto max-w-6xl space-y-5">
    <div className="flex flex-col justify-between gap-3 rounded-2xl border border-primary/25 bg-primary/5 p-4 sm:flex-row sm:items-center sm:p-5">
      <div className="flex gap-3">
        <FlaskConical className="mt-0.5 size-6 shrink-0 text-brand-ink" aria-hidden="true" />
        <p className="text-sm">Công cụ dành cho đơn Demo. Giao dịch mô phỏng dùng để kiểm thử luồng thanh toán, không chuyển tiền thật.</p>
      </div>
      <Button type="button" variant="outline" onClick={refresh}><RefreshCw aria-hidden="true" />Tải lại đơn</Button>
    </div>

    <div className="grid items-start gap-5 lg:grid-cols-2">
      <section className={panel} aria-labelledby="simulator-orders-heading">
        <h3 id="simulator-orders-heading" className="mb-4 text-lg font-bold">Chọn đơn Demo</h3>
        <OrderSearch key={bookingId} bookingId={bookingId} onSearch={id => {
          if (id === bookingId) refresh();
          else setParams({ bookingId: id });
        }} />
        <div className="mt-5 border-t border-outline-variant pt-4">
          <h4 className="mb-3 text-sm font-semibold">Đơn Demo gần đây</h4>
          {recent === undefined ? <p className={muted} role="status">Đang tải danh sách đơn…</p>
            : recent === null ? <p role="alert" className="text-sm text-red-800">Không tải được danh sách. Hãy tải lại đơn.</p>
              : recentDemo?.length ? <ul className="space-y-2">
                {recentDemo.map(order => <li key={order.id}>
                  <Link to={paymentSimulatorOrderUrl(order.id)} aria-current={bookingId === order.id ? 'true' : undefined}
                    className={`block rounded-xl border px-3 py-2 text-sm focus-visible:outline-2 focus-visible:outline-primary ${bookingId === order.id ? 'border-primary bg-primary/5' : 'border-outline-variant hover:bg-surface-container-low'}`}>
                    <span className="block break-all font-mono text-xs font-semibold">{order.id}</span>
                    <span className="mt-1 flex flex-wrap gap-x-3 text-on-surface-variant">
                      <span>{statuses[order.status] ?? order.status}</span>
                      <span>{formatCurrency(Number(order.total_amount))}</span>
                      <span>{dateTime(order.booking_time)}</span>
                    </span>
                  </Link>
                </li>)}
              </ul> : <p className={muted} role="status">Trang này chưa có đơn Demo. Bạn có thể tra cứu bằng mã đơn hoặc xem trang sau.</p>}
          <div className="mt-3 flex flex-wrap items-center gap-2">
            <Button type="button" size="sm" variant="outline" disabled={page === 0} onClick={() => setPage(value => value - 1)}>Trang trước</Button>
            <span className={muted}>Trang {page + 1}</span>
            <Button type="button" size="sm" variant="outline" disabled={!recent?.hasNext} onClick={() => setPage(value => value + 1)}>Trang sau</Button>
          </div>
        </div>
      </section>

      <div className="space-y-5">
        <section className={panel} aria-labelledby="simulator-detail-heading">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h3 id="simulator-detail-heading" className="text-lg font-bold">Chi tiết đơn</h3>
            {bookingId && <Link className="text-sm text-brand-ink underline" to={paymentSimulatorPath}>Bỏ chọn</Link>}
          </div>
          {!bookingId && <p className={`mt-3 ${muted}`}>Chọn một đơn hoặc nhập mã đơn để bắt đầu.</p>}
          {bookingId && (!uuid.test(bookingId) ? <p className="mt-3 text-sm text-red-800" role="alert">Mã đơn trong đường dẫn không hợp lệ.</p>
            : lookup === undefined ? <p className={`mt-3 ${muted}`} role="status">Đang tải đơn…</p>
              : lookup === null ? <p className="mt-3 text-sm text-red-800" role="alert">Không tải được chi tiết đơn. Hãy tải lại đơn.</p>
                : !selected ? <p className={`mt-3 ${muted}`} role="status">Không tìm thấy đơn theo mã đã nhập.</p>
                  : !demo ? <p className="mt-3 text-sm text-red-800" role="alert">Chỉ đơn Demo mới có thể chạy mô phỏng.</p>
                    : <dl className="mt-4 grid gap-x-4 gap-y-3 text-sm sm:grid-cols-2">
                      <div className="sm:col-span-2"><dt className={muted}>Mã đơn</dt><dd className="break-all font-mono font-semibold">{demo.id}</dd></div>
                      <div><dt className={muted}>Trạng thái</dt><dd className="font-semibold">{statuses[demo.status] ?? demo.status}</dd></div>
                      <div><dt className={muted}>Tổng tiền</dt><dd className="font-semibold">{formatCurrency(Number(demo.total_amount))}</dd></div>
                      <div><dt className={muted}>Thời điểm tạo</dt><dd>{dateTime(demo.booking_time)}</dd></div>
                      <div><dt className={muted}>Hết hạn giữ vé</dt><dd>{dateTime(demo.reserved_until)}</dd></div>
                      <div className="sm:col-span-2"><dt className={muted}>Sự kiện</dt><dd className="break-words"><EventName key={demo.event_id} id={demo.event_id} /></dd></div>
                      <div><dt className={muted}>Người đặt</dt><dd className="break-words">{demo.contact_name || '—'}</dd></div>
                      <div><dt className={muted}>Vé đã phát</dt><dd>{demo.ticket_count}</dd></div>
                    </dl>)}
        </section>
        {uuid.test(bookingId) && <SimulatorControls key={bookingId} bookingId={bookingId} order={demo} onRefresh={refresh} />}
      </div>
    </div>
  </div>;
}
