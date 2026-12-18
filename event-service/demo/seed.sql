-- Explicit opt-in only. Insert missing fixtures; never update or delete existing rows.
-- Execute with psql -v ON_ERROR_STOP=1 against the Event database, after migrations.
BEGIN;
SELECT pg_advisory_xact_lock(80910204);
DO $seed$
DECLARE
  item record;
  event_id uuid;
  ticket_id uuid;
  existing_key text;
  existing_dataset text;
  local_now timestamp := CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Ho_Chi_Minh';
BEGIN
  FOR item IN SELECT * FROM (VALUES
    (1, 'draft',      'Bản nháp',        'DRAFT',     'DEMO'),
    (2, 'upcoming',   'Sắp mở bán',      'PUBLISHED', 'DEMO'),
    (3, 'on-sale',    'Đang mở bán',     'PUBLISHED', 'DEMO'),
    (4, 'sold-out',   'Hết vé',          'PUBLISHED', 'DEMO'),
    (5, 'closed',     'Đã đóng bán',     'PUBLISHED', 'DEMO'),
    (6, 'completed',  'Đã hoàn tất',     'PUBLISHED', 'DEMO'),
    (7, 'cancelled',  'Đã hủy',          'CANCELLED', 'DEMO'),
    (8, 'acceptance', 'Nghiệm thu thật', 'DRAFT',     'ACCEPTANCE')
  ) AS v(n, seed_key, label, publication, dataset)
  LOOP
    event_id := ('10400000-0000-4000-8000-' || lpad(item.n::text, 12, '0'))::uuid;
    ticket_id := ('10410000-0000-4000-8000-' || lpad(item.n::text, 12, '0'))::uuid;
    SELECT demo_seed_key, dataset INTO existing_key, existing_dataset FROM events WHERE id = event_id;
    IF FOUND THEN
      IF existing_key IS DISTINCT FROM item.seed_key OR existing_dataset IS DISTINCT FROM item.dataset THEN
        RAISE EXCEPTION 'Seed event ID collision for %; no rows changed', item.seed_key;
      END IF;
      CONTINUE; -- Preserve all edits, inventory, orders and transactions on replay.
    END IF;
    IF EXISTS (SELECT 1 FROM events WHERE demo_seed_key = item.seed_key) OR
       EXISTS (SELECT 1 FROM ticket_categories WHERE id = ticket_id) THEN
      RAISE EXCEPTION 'Seed key or ticket ID collision for %; no rows changed', item.seed_key;
    END IF;
    INSERT INTO events (id, title, description, location, event_date, event_end_at, image_url,
      max_tickets_per_order, sales_start_at, sales_end_at, publication_status, category, contact_info,
      terms, featured, draft_revision, version, created_at, cancelled_at, dataset, demo_seed_key)
    VALUES (event_id, CASE WHEN item.dataset = 'DEMO' THEN '[DEMO] ' ELSE '[NGHIỆM THU] ' END || item.label,
      CASE WHEN item.dataset = 'DEMO' THEN 'Dữ liệu minh họa, không phải sự kiện thật.' ELSE 'Bản nháp dành riêng cho nghiệm thu thực tế. Quản trị viên cần hoàn thiện trước khi xuất bản.' END,
      'Địa điểm mẫu',
      local_now + CASE WHEN item.seed_key = 'completed' THEN interval '-2 days' ELSE interval '30 days' END,
      local_now + CASE WHEN item.seed_key = 'completed' THEN interval '-2 days' + interval '3 hours' ELSE interval '30 days 3 hours' END,
      CASE WHEN item.dataset = 'DEMO' THEN '/demo-poster.svg' ELSE NULL END, 5,
      CURRENT_TIMESTAMP + CASE WHEN item.seed_key = 'upcoming' THEN interval '5 days' ELSE interval '-10 days' END,
      CURRENT_TIMESTAMP + CASE WHEN item.seed_key IN ('closed','completed') THEN interval '-3 days' ELSE interval '20 days' END,
      item.publication, 'Sự kiện mẫu', 'demo@example.test', 'Dữ liệu minh họa.', false, 0, 0,
      local_now, CASE WHEN item.publication = 'CANCELLED' THEN CURRENT_TIMESTAMP ELSE NULL END,
      item.dataset, item.seed_key);
    -- Sold-out is an intentionally zero-capacity fixture; it does not fabricate sales or holds.
    INSERT INTO ticket_categories (id, event_id, name, price, total_quantity, available_quantity, version, benefits)
    VALUES (ticket_id, event_id, 'Vé tiêu chuẩn', 100000,
      CASE WHEN item.seed_key = 'sold-out' THEN 0 ELSE 100 END,
      CASE WHEN item.seed_key = 'sold-out' THEN 0 ELSE 100 END, 0, 'Mẫu minh họa');
  END LOOP;
END
$seed$;
COMMIT;
