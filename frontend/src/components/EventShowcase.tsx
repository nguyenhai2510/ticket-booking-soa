import { useEffect, useState, type ReactNode } from 'react';
import { ArrowLeft, ArrowRight, ArrowUpRight, CalendarDays, Clock3, MapPin, Search, Ticket } from 'lucide-react';
import { Link } from 'react-router-dom';
import { eventImageSrc, eventService, type Event } from '@/api/eventService';
import { clearSession } from '@/api/session';
import { BrandIcon } from '@/components/BrandIcon';
import { useBrand } from '@/components/BrandProvider';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { categorizeEvent, eventCategories, matchesEventFilter, type EventCategory } from '@/lib/event-categories';
import { cleanDescription, formatCurrency, formatEventDate } from '@/lib/format';
import { getShowcase } from '@/lib/showcase';

type ShowcaseInfo = NonNullable<ReturnType<typeof getShowcase>>;

export function ShowcaseLayout({ children }: { children: ReactNode }) {
  const brand = useBrand();
  const signedIn = Boolean(localStorage.getItem('userId'));

  return (
    <div className="flex min-h-screen flex-col bg-surface text-on-surface">
      <header className="border-b border-outline-variant/60 bg-white">
        <div className="mx-auto flex min-h-16 max-w-container-max flex-wrap items-center justify-between gap-x-4 gap-y-2 px-4 py-2 sm:px-gutter">
          <Link to="/" className="inline-flex min-h-11 items-center gap-2 rounded-md text-xl font-bold tracking-tight text-brand-ink sm:text-2xl">
            <BrandIcon />
            {brand.siteName}
          </Link>
          <nav aria-label="Điều hướng chính" className="flex flex-wrap items-center gap-1 sm:gap-3">
            <Link to="/" className="hidden rounded-lg px-3 py-3 text-sm font-semibold text-brand-ink hover:bg-surface-container-low sm:inline-flex">Khám phá</Link>
            {signedIn ? (
              <>
                {localStorage.getItem('userRole') === 'ADMIN' && <Link to="/admin/payment-simulator" className="rounded-lg px-3 py-3 text-sm font-semibold text-brand-ink">Mô phỏng thanh toán</Link>}
                <Link to="/profile" className="rounded-lg px-3 py-3 text-sm font-semibold text-brand-ink hover:bg-surface-container-low">Vé của tôi</Link>
                <Link to="/login" onClick={clearSession} className="rounded-lg bg-primary px-3 py-3 text-sm font-semibold text-on-primary hover:bg-primary/90">Đăng xuất</Link>
              </>
            ) : (
              <>
                <Link to="/register" className="rounded-lg px-2 py-3 text-sm font-semibold text-brand-ink hover:bg-surface-container-low">Đăng ký</Link>
                <Link to="/login" className="rounded-lg bg-primary px-4 py-3 text-sm font-semibold text-on-primary hover:bg-primary/90">Đăng nhập</Link>
              </>
            )}
          </nav>
        </div>
      </header>
      <div className="border-b border-outline-variant/70 bg-surface-container-low text-brand-ink">
        <p className="mx-auto max-w-container-max px-4 py-2.5 text-xs leading-relaxed sm:px-gutter sm:text-sm"><strong>Trải nghiệm đặt vé</strong> · Sự kiện có thật, lịch đặt thử và giá vé mô phỏng. Không chuyển tiền.</p>
      </div>
      {children}
      <footer className="mt-auto border-t border-outline-variant/60 bg-white">
        <div className="mx-auto flex max-w-container-max flex-wrap items-center justify-between gap-x-8 gap-y-4 px-4 py-7 text-sm text-on-surface-variant sm:px-gutter">
          <span className="inline-flex items-center gap-2 font-bold text-brand-ink"><BrandIcon /> {brand.siteName}</span>
          <nav aria-label="Chính sách" className="flex flex-wrap gap-5">
            <Link to="/privacy" className="hover:underline">Bảo mật</Link>
            <Link to="/terms" className="hover:underline">Điều khoản</Link>
            {brand.contactEmail && <a href={`mailto:${brand.contactEmail}`} className="hover:underline">Liên hệ</a>}
          </nav>
        </div>
      </footer>
    </div>
  );
}

function eventCategoryLabel(event: Event) {
  return eventCategories.find(category => category.id === categorizeEvent(event))?.label;
}

function ShowcaseArtwork({ event, className, priority = false, framed = false }: { event: Event; className: string; priority?: boolean; framed?: boolean }) {
  const image = event.imageUrl ? eventImageSrc(event.imageUrl) : '/event-placeholder.svg';

  return (
    <div className={`relative isolate grid min-w-0 place-items-center overflow-hidden bg-on-primary-fixed ${className}`}>
      <img alt="" aria-hidden="true" src={image} loading={priority ? 'eager' : 'lazy'} className="pointer-events-none absolute inset-0 h-full w-full scale-125 object-cover opacity-40 blur-2xl" />
      <img
        className={`absolute inset-0 h-full w-full ${framed || event.category === 'Conference' ? 'object-contain' : 'object-cover'}`}
        alt={`Ảnh sự kiện ${event.title}`}
        src={image}
        loading={priority ? 'eager' : 'lazy'}
        fetchPriority={priority ? 'high' : undefined}
        onError={e => {
          if (!e.currentTarget.src.endsWith('/event-placeholder.svg')) e.currentTarget.src = '/event-placeholder.svg';
        }}
      />
    </div>
  );
}

function PublishedDate({ value }: { value: string }) {
  return <span data-testid="showcase-published-date">Lịch công bố · {value}</span>;
}

function ShowcaseHero({ event, info }: { event: Event; info?: ShowcaseInfo }) {
  return (
    <section data-testid="showcase-hero" aria-label="Sự kiện nổi bật" className="relative isolate grid overflow-hidden rounded-[1.75rem] bg-[#170e3d] text-white shadow-xl shadow-primary/10 md:grid-cols-[1.08fr_1fr]">
      <div className="absolute inset-0 -z-10 bg-[radial-gradient(ellipse_at_top_left,#432a86,transparent_72%)]" />
      <div className="flex min-w-0 flex-col justify-center gap-4 px-6 py-8 sm:px-9 sm:py-10 lg:p-14">
        <p className="flex flex-wrap items-center gap-x-2 text-xs font-bold tracking-wide text-primary-fixed">
          Sự kiện nổi bật <span aria-hidden="true">·</span> {eventCategoryLabel(event)}
        </p>
        <h1 className="max-w-[17ch] text-3xl leading-[1.08] font-extrabold tracking-tight text-balance sm:text-4xl lg:text-5xl xl:text-6xl">{event.title}</h1>
        {event.description && <p className="max-w-[52ch] text-sm leading-relaxed text-primary-fixed sm:text-base">{cleanDescription(event.description)}</p>}
        <div className="grid gap-2 text-sm leading-snug">
          {info && <div className="flex items-start gap-2.5"><CalendarDays aria-hidden="true" className="mt-0.5 size-4 shrink-0 text-primary-fixed-dim" /><PublishedDate value={info.originalDate} /></div>}
          <div className="flex items-start gap-2.5"><MapPin aria-hidden="true" className="mt-0.5 size-4 shrink-0 text-primary-fixed-dim" /><span>{event.location}</span></div>
        </div>
        <div className="mt-2 flex flex-wrap items-center gap-x-5 gap-y-3">
          <Link to={`/events/${event.id}`} className="inline-flex min-h-11 items-center gap-2 rounded-xl bg-white px-4 py-2 text-sm font-bold text-[#201147] hover:bg-primary-fixed focus-visible:outline-white">
            Xem sự kiện <ArrowRight aria-hidden="true" className="size-4" />
          </Link>
          <a href="#showcase-events" className="rounded px-2 py-3 text-sm font-semibold text-primary-fixed underline decoration-white/40 underline-offset-4 hover:decoration-white focus-visible:outline-white">Xem tất cả</a>
        </div>
      </div>
      <ShowcaseArtwork event={event} priority framed className="aspect-video md:aspect-auto md:min-h-[24rem]" />
    </section>
  );
}

function ShowcaseCard({ event, info }: { event: Event; info?: ShowcaseInfo }) {
  const prices = (event.ticketCategories ?? []).map(ticket => Number(ticket.price));
  const minimum = prices.length ? Math.min(...prices) : null;

  return (
    <article data-testid="showcase-event-card" data-event-id={event.id} className="group flex min-w-0 flex-col overflow-hidden rounded-2xl border border-outline-variant/75 bg-white shadow-sm transition-shadow hover:shadow-lg hover:shadow-primary/10 focus-within:ring-2 focus-within:ring-primary focus-within:ring-offset-2">
      <ShowcaseArtwork event={event} className="h-[14rem]" />
      <div className="flex flex-1 flex-col p-5">
        <span className="mb-2 w-fit rounded-full bg-surface-container-low px-2.5 py-1 text-xs font-semibold text-brand-ink">{eventCategoryLabel(event)}</span>
        <h3 className="text-lg leading-snug font-bold tracking-tight text-on-surface group-hover:text-brand-ink">{event.title}</h3>
        <div className="mt-3 grid gap-2 text-sm text-on-surface-variant">
          {info && <div className="flex items-start gap-2"><CalendarDays aria-hidden="true" className="mt-0.5 size-4 shrink-0 text-brand-ink" /><PublishedDate value={info.originalDate} /></div>}
          <div className="flex items-start gap-2"><MapPin aria-hidden="true" className="mt-0.5 size-4 shrink-0 text-brand-ink" /><span>{event.location}</span></div>
        </div>
        <div className="mt-auto pt-4">
          <div className="flex flex-wrap items-center justify-between gap-x-3 gap-y-2 border-t border-outline-variant/70 pt-3">
            <div className="grid gap-0.5">
              <span className="text-xs text-on-surface-variant">Giá vé mô phỏng</span>
              <span className="font-bold text-brand-ink">{minimum === null ? 'Chưa có giá' : minimum === 0 ? 'Miễn phí' : `Từ ${formatCurrency(minimum)}`}</span>
            </div>
            <Link to={`/events/${event.id}`} aria-label={`Chi tiết ${event.title}`} className="inline-flex min-h-11 items-center gap-1.5 rounded-lg px-2 text-sm font-bold text-brand-ink hover:bg-surface-container-low">
              Chi tiết <ArrowRight aria-hidden="true" className="size-4" />
            </Link>
          </div>
        </div>
      </div>
    </article>
  );
}

export function ShowcaseHome() {
  const [events, setEvents] = useState<Array<{ event: Event; info?: ShowcaseInfo }>>([]);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);
  const [attempt, setAttempt] = useState(0);
  const [query, setQuery] = useState('');
  const [category, setCategory] = useState<EventCategory | 'All'>('All');

  useEffect(() => {
    let active = true;
    eventService.getEvents().then(response => {
      if (!active) return;
      setEvents((Array.isArray(response) ? response : []).flatMap(event => {
        const info = getShowcase(event.id);
        return event.dataset === 'DEMO' ? [{ event, info }] : [];
      }));
    }).catch(() => {
      if (active) setFailed(true);
    }).finally(() => {
      if (active) setLoading(false);
    });
    return () => { active = false; };
  }, [attempt]);

  const featured = events.find(item => item.event.featured && item.info)
    ?? events.find(item => item.event.featured)
    ?? events[0];
  const filtered = events.filter(({ event }) => matchesEventFilter(event, query, category));

  return (
    <ShowcaseLayout>
      <main className="mx-auto w-full max-w-container-max px-4 pt-6 pb-14 sm:px-gutter sm:pt-8" data-testid="showcase-home">
        {featured && <ShowcaseHero {...featured} />}
        <section id="showcase-events" className={featured ? 'mt-10 scroll-mt-8 sm:mt-14' : 'scroll-mt-8'} aria-labelledby="showcase-heading">
          <div className="mb-5 flex flex-wrap items-end justify-between gap-4">
            <div>
              {featured ? <h2 id="showcase-heading" className="text-2xl font-extrabold tracking-tight sm:text-3xl">Khám phá sự kiện</h2> : <h1 id="showcase-heading" className="text-2xl font-extrabold tracking-tight sm:text-3xl">Khám phá sự kiện</h1>}
              {!loading && !failed && <p role="status" className="mt-1 text-sm text-on-surface-variant">{filtered.length} sự kiện</p>}
            </div>
            <div className="relative w-full sm:w-80" role="search">
              <Search aria-hidden="true" className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-brand-ink" />
              <Input type="search" aria-label="Tìm kiếm sự kiện hoặc địa điểm" placeholder="Tìm sự kiện, địa điểm…" value={query} onChange={event => setQuery(event.target.value)} className="h-11 rounded-xl border-outline-variant bg-white pl-9" />
            </div>
          </div>
          {events.length > 0 && (
            <div className="mb-6 flex flex-wrap gap-2" role="group" aria-label="Lọc theo danh mục">
              {[{ id: 'All' as const, label: 'Tất cả' }, ...eventCategories.filter(item => events.some(({ event }) => categorizeEvent(event) === item.id))].map(item => (
                <Button key={item.id} variant="unstyled" size="auto" type="button" aria-pressed={category === item.id} onClick={() => setCategory(item.id)} className={`min-h-11 rounded-full border px-4 py-2 text-sm font-semibold ${category === item.id ? 'border-primary bg-primary text-on-primary' : 'border-outline-variant bg-white text-on-surface-variant hover:bg-surface-container-low'}`}>
                  {item.label}
                </Button>
              ))}
            </div>
          )}
          {loading && <p role="status" className="rounded-xl border border-outline-variant bg-white p-6 text-on-surface-variant">Đang tải danh sách sự kiện…</p>}
          {failed && (
            <div className="rounded-xl border border-outline-variant bg-white p-6">
              <p role="alert" className="text-on-surface-variant">Không thể tải danh sách sự kiện.</p>
              <Button className="mt-3 bg-primary text-on-primary" onClick={() => { setFailed(false); setLoading(true); setAttempt(value => value + 1); }}>Thử lại</Button>
            </div>
          )}
          {!loading && !failed && (filtered.length > 0 ? (
            <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3" data-testid="showcase-event-grid">
              {filtered.map(item => <ShowcaseCard key={item.event.id} {...item} />)}
            </div>
          ) : (
            <div className="rounded-xl border border-outline-variant bg-white p-6 text-on-surface-variant">
              <p>{events.length ? 'Không tìm thấy sự kiện phù hợp.' : 'Chưa có sự kiện để khám phá.'}</p>
              {events.length > 0 && <Button variant="link" className="mt-2 px-0" onClick={() => { setQuery(''); setCategory('All'); }}>Xóa bộ lọc</Button>}
            </div>
          ))}
        </section>
      </main>
    </ShowcaseLayout>
  );
}

export function ShowcaseDetail({ event, info, booking }: { event: Event; info?: ShowcaseInfo; booking?: ReactNode }) {
  const categories = event.ticketCategories ?? [];

  return (
    <ShowcaseLayout>
      <main className="mx-auto w-full max-w-container-max px-4 pt-3 pb-14 sm:px-gutter" data-testid="showcase-detail">
        <Link to="/" className="my-2 inline-flex min-h-11 items-center gap-2 rounded px-2 text-sm font-semibold text-brand-ink hover:bg-surface-container-low"><ArrowLeft aria-hidden="true" className="size-4" /> Tất cả sự kiện</Link>
        <section className="grid overflow-hidden rounded-[1.75rem] bg-[#170e3d] text-white shadow-xl shadow-primary/10 md:grid-cols-[1.08fr_1fr]" aria-labelledby="showcase-event-title">
          <div className="flex min-w-0 flex-col justify-center gap-4 bg-[radial-gradient(ellipse_at_top_left,#432a86,transparent_72%)] px-6 py-8 sm:px-9 sm:py-10 lg:p-14">
            <p className="text-sm font-semibold text-primary-fixed">{eventCategoryLabel(event)}</p>
            <h1 id="showcase-event-title" className="text-3xl leading-[1.08] font-extrabold tracking-tight text-balance sm:text-4xl lg:text-5xl">{event.title}</h1>
            <div className="mt-2 grid gap-3 text-sm sm:text-base">
              {info && <div className="flex items-start gap-2.5"><CalendarDays aria-hidden="true" className="mt-0.5 size-5 shrink-0 text-primary-fixed-dim" /><PublishedDate value={info.originalDate} /></div>}
              <div className="flex items-start gap-2.5"><MapPin aria-hidden="true" className="mt-0.5 size-5 shrink-0 text-primary-fixed-dim" /><span>{event.location}</span></div>
            </div>
          </div>
          <ShowcaseArtwork event={event} priority framed className="aspect-video md:aspect-auto md:min-h-[24rem]" />
        </section>
        <div className="mt-8 grid items-start gap-5 md:grid-cols-[1.35fr_1fr] lg:gap-7">
          <section className="rounded-2xl border border-outline-variant/75 bg-white p-5 sm:p-7" aria-labelledby="showcase-about">
            <h2 id="showcase-about" className="text-xl font-bold tracking-tight sm:text-2xl">Giới thiệu sự kiện</h2>
            <p className="mt-4 max-w-[65ch] whitespace-pre-line leading-relaxed text-on-surface-variant">{cleanDescription(event.description) || 'Thông tin giới thiệu đang được cập nhật.'}</p>
            {info && <div className="mt-6 grid gap-3 border-t border-outline-variant/70 pt-5 text-sm text-on-surface-variant">
              <a href={info.source} target="_blank" rel="noreferrer" data-testid="showcase-source" className="inline-flex min-h-11 w-fit items-center gap-2 rounded text-sm font-semibold text-brand-ink underline underline-offset-4 hover:text-on-surface">Nguồn thông tin sự kiện <ArrowUpRight className="size-4" aria-hidden="true" /><span className="sr-only"> (mở trong thẻ mới)</span></a>
              <p>Ảnh · {info.photoCredit}</p>
            </div>}
          </section>
          <section className="min-w-0 rounded-2xl border border-outline-variant/75 bg-white p-5 sm:p-7" aria-labelledby="showcase-demo-tickets">
            <h2 id="showcase-demo-tickets" className="flex items-center gap-2 text-xl font-bold tracking-tight sm:text-2xl"><Ticket aria-hidden="true" className="size-5 shrink-0 text-brand-ink" /> Vé mô phỏng</h2>
            <div className="mt-4 flex items-start gap-2 rounded-xl bg-surface-container-low p-3 text-sm text-on-surface-variant">
              <Clock3 aria-hidden="true" className="mt-0.5 size-4 shrink-0 text-brand-ink" />
              <div className="grid gap-0.5"><span className="font-semibold">Thời gian mô phỏng</span><time dateTime={event.eventDate}>{formatEventDate(event.eventDate)}</time></div>
            </div>
            {booking ? <div className="mt-4" data-testid="showcase-simulator-booking">{booking}</div> : (
              <>
                <p className="mt-4 text-sm text-on-surface-variant">Giá vé và số chỗ dùng để minh họa. Việc đặt vé chỉ mở trong phiên mô phỏng thanh toán.</p>
                {categories.length > 0 && (
                  <ul className="mt-4 divide-y divide-outline-variant/70 border-t border-outline-variant/70">
                    {categories.map(category => <li key={category.id} className="flex flex-wrap justify-between gap-x-3 gap-y-1 py-3 text-sm"><span>{category.name}</span><strong className="text-brand-ink">{formatCurrency(Number(category.price))}</strong></li>)}
                  </ul>
                )}
              </>
            )}
          </section>
        </div>
      </main>
    </ShowcaseLayout>
  );
}
