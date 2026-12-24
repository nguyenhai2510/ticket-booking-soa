import assert from 'node:assert/strict'
import { randomUUID } from 'node:crypto'

// Name, venue, filter, local start/end, summary, public source, simulated base price (k VND).
const catalog = [
  ["Xuân Thì – Nguyễn Đình Tuấn Dũng","Hà Nội · SOL8 Live Stage","Music","02-12 20:00","02-12 23:00","Đêm nhạc đầu xuân tại số 8 Nguyễn Công Hoan, Giảng Võ.","https://ticketbox.vn/hba-nguyen-dinh-tuan-dung-26977",350],
  ["Vietnam Trail Marathon","Mộc Châu, Sơn La","Sports","01-16 06:00","01-16 18:00","Đường chạy địa hình qua những lối mòn trên cao nguyên Mộc Châu.","https://vietnamtrailseries.com/trail-marathon/",480],
  ["HawaExpo 2027","SECC, TP. Hồ Chí Minh","Arts","03-03 09:00","03-06 17:00","Khám phá thiết kế nội thất và sản phẩm gỗ xuất khẩu tại nhà A.","https://secc.com.vn/events",120],
  ["Ra Giêng cho cưới hôn?","Vũng Tàu","Comedy","01-01 18:30","01-01 21:30","Hài kịch về một gia đình đón Tết với ba nếp sinh hoạt vùng miền.","https://ticketbox.vn/ra-gieng-vung-tau-san-khau-moi-26944",200],
  ["The 41st Golden Disc Awards","VEC, Đông Anh, Hà Nội","Music","01-09 18:00","01-10 22:00","Hai ngày dành cho người hâm mộ âm nhạc Hàn Quốc tại Trung tâm Triển lãm Việt Nam.","https://ticketbox.vn/the-41st-golden-disc-awards-26900",900],
  ["HortEx Vietnam 2027","SECC, TP. Hồ Chí Minh","Conference","03-17 09:00","03-19 17:00","Hội thảo và triển lãm về trồng trọt, hoa và công nghệ chế biến.","https://secc.com.vn/events",150],
  ["Food & Hospitality Vietnam","SECC, TP. Hồ Chí Minh","Other","03-24 09:00","03-26 17:00","Không gian gặp gỡ của ngành thực phẩm, nhà hàng, khách sạn và làm bánh.","https://secc.com.vn/events",100],
  ["IRONMAN 70.3 Đà Nẵng","Đà Nẵng","Sports","05-09 05:00","05-09 17:00","Thử thách ba môn phối hợp gồm bơi, đạp xe và chạy bộ.","https://www.ironman.com/races/im703-danang/register",750],
  ["Petfair Vietnam 2027","SECC, TP. Hồ Chí Minh","Other","06-23 09:00","06-25 17:00","Triển lãm ngành thú cưng với các sản phẩm và dịch vụ chăm sóc vật nuôi.","https://secc.com.vn/events",80],
  ["Vietnam Mountain Marathon","Sa Pa, Lào Cai","Sports","09-23 06:00","09-26 18:00","Các cung chạy qua ruộng bậc thang và thung lũng quanh Sa Pa, từ 10 km đến 100 dặm.","https://vietnamtrailseries.com/mountain-marathon/",650],
]
const warning = 'DEMO độc lập. Giờ, lịch bán, giá, quyền lợi và số lượng vé dùng để mô phỏng. Không chuyển tiền. Vé không có giá trị vào cửa.'
const tiers = [['Tiêu chuẩn', 240, 1], ['Ưu tiên', 80, 1.5], ['VIP', 30, 2]]
const names = ['An Nguyễn', 'Minh Trần', 'Lan Lê', 'Quân Đỗ', 'Linh Hoàng', 'Tú Phạm', 'Hà Vũ', 'Khánh Bùi', 'Mai Lý', 'Nam Lâm']

// Only called during initialization of the new disposable Event database.
export async function seedCatalog(client) {
  const events = []
  await client.query('BEGIN')
  try {
    const check = await client.query("SELECT current_database() AS db, count(*) AS n FROM events")
    assert.equal(check.rows[0].db, 'sim_event')
    assert.equal(Number(check.rows[0].n), 0)
    await client.query(`UPDATE site_branding SET site_name='EventPass DEMO',
      contact_email='hello@example.test', terms_policy=$1,
      privacy_policy='Chỉ dùng thông tin giả. Dữ liệu phiên thử được lưu tạm trên máy này.' WHERE id=1`, [warning])
    for (const [i, [title, location, category, start, end, summary, source, price]] of catalog.entries()) {
      const id = randomUUID()
      const poster = '/public-demo/' + i + '.svg'
      const from = '2027-' + start
      const until = '2027-' + end
      const close = Date.parse(from.replace(' ', 'T') + ':00+07:00') - 3600000
      const open = Math.min(Date.now() - 86400000, close - 30 * 86400000)
      const description = summary + '\n\n' + warning + '\nNguồn lịch sự kiện: ' + source
      await client.query(`INSERT INTO events (id,title,location,category,event_date,event_end_at,
        sales_start_at,sales_end_at,description,image_url,publication_status,dataset,featured,
        max_tickets_per_order,draft_revision,version,created_at,contact_info,terms)
        VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,'PUBLISHED','DEMO',$11,5,0,0,
        CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Ho_Chi_Minh','hello@example.test',$12)`,
      [id, '[DEMO] ' + title, location, category, from, until, new Date(open), new Date(close),
        description, poster, i < 3, warning])
      for (const [name, quantity, factor] of tiers) {
        await client.query(`INSERT INTO ticket_categories
          (id,event_id,name,price,total_quantity,available_quantity,version,benefits)
          VALUES ($1,$2,$3,$4,$5,$5,0,$6)`,
        [randomUUID(), id, name, price * 1000 * factor, quantity, 'Trải nghiệm hạng ' + name + ' trong bản thử.'])
      }
      if (i < 3) {
        await client.query(`INSERT INTO site_banners
          (id,title,image_url,link_url,display_order,is_active,updated_by)
          VALUES ($1,$2,$3,$4,$5,true,$6)`,
        [randomUUID(), '[DEMO] ' + title, poster, '/events/' + id, i, '00000000-0000-4000-8000-000000000001'])
      }
      events.push(id)
    }
    await client.query('COMMIT')
    return events
  } catch (error) {
    await client.query('ROLLBACK')
    throw error
  }
}

export async function populate(gateway, ids, register, secret, adminPassword, buyerPassword) {
  assert.ok(['http://127.0.0.1:8080/api/', 'http://127.0.0.1:18080/api/'].includes(gateway))
  async function api(path, token, body, expected = 200) {
    const res = await fetch(gateway + path, {
      method: body ? 'POST' : 'GET', redirect: 'error', signal: AbortSignal.timeout(20000),
      headers: { 'Content-Type': 'application/json', ...(token && { Authorization: 'Bearer ' + token }) },
      body: JSON.stringify(body),
    })
    assert.equal(res.status, expected, path + ' HTTP ' + res.status)
    return res.json()
  }
  const login = (username, password) => api('users/login', null, { username, password })
  const admin = await login('simadmin', adminPassword)
  const buyers = [await login('simbuyer', buyerPassword)]
  for (let i = 1; i < names.length; i++) {
    const username = 'simguest' + i
    const password = secret()
    await register(username, password)
    buyers.push(await login(username, password))
  }
  let paid = 0, tickets = 0, revenue = 0, reviews = 0
  for (const [index, eventId] of ids.entries()) {
    const event = await api('events/' + eventId)
    assert.equal(event.dataset, 'DEMO')
    if (event.lifecycleStatus !== 'ON_SALE') continue
    const categories = event.ticketCategories.sort((a, b) => a.price - b.price)
    assert.equal(categories.length, 3)
    for (let j = 0; j < 3; j++) {
      const k = (index + j) % buyers.length
      const buyer = buyers[k]
      const tier = categories[j]
      const quantity = 1 + (index + j) % 3
      const booking = await api('bookings', buyer.token, {
        userId: buyer.id, eventId, contactName: names[k], contactPhone: '090000000' + k,
        items: [{ ticketCategoryId: tier.id, quantity }],
      }, 201)
      const review = j === 2 && index % 3 === 0
      const result = await api('bookings/admin/payment-simulator', admin.token,
        { bookingId: booking.id, scenario: review ? 'UNDERPAY' : 'SUCCESS' })
      assert.equal(result.outcome, review ? 'REVIEW' : 'MATCHED')
      if (review) { reviews++; continue }
      const issued = await api('bookings/' + booking.id + '/tickets', buyer.token)
      assert.equal(new Set(issued.map(ticket => ticket.id)).size, quantity)
      assert.equal(booking.totalAmount, tier.price * quantity)
      paid++
      tickets += quantity
      revenue += booking.totalAmount
    }
  }
  console.log('DEMO', { events: ids.length, customers: buyers.length, paid, tickets, revenue, reviews })
}
