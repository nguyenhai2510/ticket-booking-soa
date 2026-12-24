import { readFileSync, existsSync, mkdirSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'

// Only invoked for the disposable Event database started with --showcase.
export async function seedShowcase(root, execute) {
  const items = JSON.parse(readFileSync(join(root, 'frontend/src/lib/showcase.json'), 'utf8'))
  const cache = join(root, 'frontend/src/assets/showcase')
  mkdirSync(cache, { recursive: true })
  await Promise.all(items.map(async item => {
    if (!/^\d+\.(png|jpg)$/.test(item.file) || new URL(item.photo).origin !== 'https://images.vietnam.travel') {
      throw new Error('Invalid showcase photo')
    }
    const file = join(cache, item.file)
    if (existsSync(file)) return
    try {
      const res = await fetch(item.photo, { redirect: 'error', signal: AbortSignal.timeout(45000) })
      if (!res.ok) throw new Error('Unavailable image')
      const bytes = Buffer.from(await res.arrayBuffer())
      const magic = item.file.endsWith('.jpg') ? 'ffd8ff' : '89504e'
      if (bytes.subarray(0, 3).toString('hex') !== magic || bytes.length > 8000000) throw new Error('Invalid image')
      writeFileSync(file, bytes)
    } catch {
      console.warn('Using fallback photo for', item.title)
    }
  }))
  for (const [index, item] of items.entries()) {
    const image = existsSync(join(cache, item.file)) ? '/src/assets/showcase/' + item.file : '/event-placeholder.svg'
    await execute({
      text: `INSERT INTO events (id, title, description, location, event_date, event_end_at, image_url,
        max_tickets_per_order, sales_start_at, sales_end_at, publication_status, category, terms,
        featured, draft_revision, version, created_at, dataset)
        SELECT $1, $2, $3, $4, starts, starts + interval '3 hours', $5, 5, CURRENT_TIMESTAMP - interval '1 day',
          (starts AT TIME ZONE 'Asia/Ho_Chi_Minh') - interval '1 hour', 'PUBLISHED', $6,
          'Vé mô phỏng không có giá trị vào cửa. Không chuyển tiền.', $7, 0, 0,
          CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Ho_Chi_Minh', 'DEMO'
        FROM (SELECT (CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Ho_Chi_Minh')::date + $8::int + time '19:30' AS starts) AS schedule`,
      values: [item.id, item.title, item.description, item.location, image, item.category, index === 0, 7 + index * 4],
    })
    for (const [tier, name, price, capacity, benefits] of [
      [1, 'Tiêu chuẩn', item.price, 240, 'Một lượt tham dự · Vé trải nghiệm'],
      [2, 'Ưu tiên', item.price * 2, 60, 'Lối vào ưu tiên · Vé trải nghiệm'],
    ]) {
      await execute({
        text: `INSERT INTO ticket_categories (id, event_id, name, price, total_quantity, available_quantity, version, benefits)
          VALUES ($1, $2, $3, $4, $5, $5, 0, $6)`,
        values: [item.id.replace('1240', '124' + tier), item.id, name, price, capacity, benefits],
      })
    }
  }
}
