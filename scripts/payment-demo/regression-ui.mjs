import assert from 'node:assert/strict'
import { randomUUID } from 'node:crypto'
import { mkdtempSync, readFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { chromium, devices } from 'playwright-core'

const web = 'http://127.0.0.1:14173'
const apiOrigin = 'http://127.0.0.1:18080'
const api = apiOrigin + '/api/'
const [admin, buyer] = readFileSync(new URL('acceptance.accounts.local.txt', import.meta.url), 'utf8')
  .trim().split(/\r?\n/).map(line => line.trim().split(/\s+/))
const screenshots = mkdtempSync(join(tmpdir(), 'eventpass-regression-ui-'))
const emptyText = 'Không tìm thấy sự kiện nào'
const eventTitle = 'DEMO 12.2 ' + randomUUID()

async function newPage(browser, options = {}) {
  const context = await browser.newContext({ reducedMotion: 'reduce', serviceWorkers: 'block', ...options })
  await context.route('**/*', route => {
    const url = route.request().url()
    return url.startsWith(web + '/') || url.startsWith(api) ? route.continue() : route.abort()
  })
  const page = await context.newPage()
  page.setDefaultTimeout(15000)
  return page
}

async function capture(page, name, options = {}) {
  await page.screenshot({ path: join(screenshots, name + '.png'), animations: 'disabled', ...options })
}

async function login(page, account, role) {
  await page.goto(web + '/login')
  try {
    await page.getByLabel('Tên đăng nhập hoặc email').fill(account[0])
    await page.getByLabel('Mật khẩu', { exact: true }).fill(account[1])
    const [response] = await Promise.all([
      page.waitForResponse(api + 'users/login'),
      page.getByRole('button', { name: 'Đăng nhập', exact: true }).click(),
    ])
    assert.equal(response.status(), 200)
    assert.equal((await response.json()).role, role)
    await page.waitForURL(web + '/')
  } catch {
    throw new Error(`Acceptance login failed for role ${role}`)
  }
}

async function tabTo(page, control) {
  await control.waitFor()
  for (let step = 0; step < 40; step++) {
    if (await control.evaluate(element => document.activeElement === element)) return
    await page.keyboard.press('Tab')
  }
  assert.fail('Keyboard navigation could not reach ' + control)
}

async function wizard(page) {
  await page.goto(web + '/admin/events')
  await page.getByRole('button', { name: 'Thêm sự kiện mới' }).click()
  const dialog = page.getByRole('dialog', { name: 'Thêm sự kiện mới' })
  const next = dialog.getByRole('button', { name: 'Lưu và tiếp' })
  await dialog.getByLabel('Tên sự kiện').fill(eventTitle)
  await dialog.getByLabel('Danh mục').selectOption('Âm nhạc')
  await dialog.getByLabel('Giới thiệu sự kiện').fill('Sự kiện kiểm thử trình duyệt cục bộ.')
  await next.click()
  await dialog.getByLabel('Địa điểm', { exact: true }).fill('Demo Venue 12.2')
  await next.click()

  const hour = 3600000
  const now = Date.now()
  // The Chrome context below uses Asia/Ho_Chi_Minh for the wizard's local fields.
  const localTime = hours => new Date(now + (hours + 7) * hour).toISOString().slice(0, 16)
  await dialog.getByLabel('Bắt đầu sự kiện').fill(localTime(48))
  await dialog.getByLabel('Kết thúc sự kiện').fill(localTime(50))
  await dialog.getByLabel('Mở bán').fill(localTime(-1))
  await dialog.getByLabel('Đóng bán').fill(localTime(24))
  await next.click()
  await dialog.getByRole('button', { name: /Thêm hạng vé/ }).click()
  await dialog.getByLabel('Tên hạng').fill('General Admission')
  await dialog.getByLabel('Giá (đ)').fill('25000')
  await dialog.getByLabel('Số lượng').fill('20')
  await next.click()
  await dialog.getByRole('heading', { name: eventTitle }).waitFor()
  await dialog.getByText(/General Admission:.*20 vé/).waitFor()
  await capture(page, 'admin-wizard-preview')
  const [publication] = await Promise.all([
    page.waitForResponse(r => r.url().endsWith('/publish') && r.request().method() === 'POST'),
    dialog.getByRole('button', { name: 'Xuất bản' }).click(),
  ])
  assert.equal(publication.status(), 200, 'Publish status')
  await dialog.waitFor({ state: 'hidden' })
  const draftUrl = new URL(publication.url())
  const id = draftUrl.pathname.split('/').at(-2)
  const response = await fetch(api + 'events/' + id, { redirect: 'error', signal: AbortSignal.timeout(10000) })
  assert.equal(response.status, 200, 'Published event is public')
  const event = await response.json()
  assert.equal(event.title, eventTitle)
  assert.equal(event.dataset, 'DEMO')
  assert.equal(event.lifecycleStatus, 'ON_SALE')
  console.log('PASS five-step admin wizard and live DEMO publication')
  return event
}

async function homeStates(page, event) {
  const endpoint = apiOrigin + '/api/events'
  const release = Promise.withResolvers()
  const cors = { 'access-control-allow-origin': web }
  await page.route(endpoint, async route => {
    await release.promise
    await route.fulfill({ json: [], headers: cors })
  })
  try {
    await page.goto(web + '/', { waitUntil: 'domcontentloaded' })
    await page.getByText('Đang tải danh sách sự kiện...').waitFor()
    await capture(page, 'desktop-home-loading')
  } finally {
    release.resolve()
  }
  const empty = page.getByRole('heading', { name: emptyText })
  await empty.waitFor()
  await capture(page, 'desktop-home-empty')
  await page.unroute(endpoint)
  await page.route(endpoint, route => route.fulfill({ status: 503, json: {}, headers: cors }))
  await page.reload({ waitUntil: 'domcontentloaded' })
  const retry = page.getByRole('button', { name: 'Thử lại' })
  await retry.waitFor()
  assert.equal(await empty.isVisible(), false)
  await tabTo(page, retry)
  await capture(page, 'desktop-home-error')
  await page.unroute(endpoint)
  await page.keyboard.press('Enter')
  await page.getByRole('link', { name: event.title, exact: true }).waitFor()
  assert.equal(await retry.isVisible(), false)
  console.log('PASS home loading, empty and HTTP 503 fixtures with keyboard retry to live data')
}

async function desktopSearch(page, event) {
  const search = page.getByRole('textbox', { name: 'Tìm kiếm sự kiện hoặc địa điểm' })
  const eventLink = page.getByRole('link', { name: event.title, exact: true })
  await tabTo(page, search)
  await page.keyboard.insertText(event.title)
  await eventLink.waitFor()
  assert.equal(await page.getByRole('article').count(), 1)
  await page.keyboard.press('Control+A')
  await page.keyboard.insertText(event.location)
  await eventLink.waitFor()
  const filters = page.getByRole('main').locator('button[aria-pressed]')
  const sports = filters.and(page.getByRole('button', { name: 'Thể thao', exact: true }))
  await tabTo(page, sports)
  await page.keyboard.press('Space')
  assert.equal(await sports.getAttribute('aria-pressed'), 'true')
  await page.getByRole('heading', { name: emptyText }).waitFor()
  const music = filters.and(page.getByRole('button', { name: 'Âm nhạc', exact: true }))
  await tabTo(page, music)
  await page.keyboard.press('Space')
  assert.equal(await music.getAttribute('aria-pressed'), 'true')
  await tabTo(page, eventLink)
  // Third-party requests are blocked. Each name must shape into one local glyph.
  const glyphs = await page.evaluate(async () => {
    const faces = await document.fonts.load('24px "Material Symbols Outlined"')
    const ctx = document.createElement('canvas').getContext('2d')
    ctx.font = '24px "Material Symbols Outlined"'
    const names = [...document.querySelectorAll('.material-symbols-outlined')].map(el => el.textContent.trim())
    return { loaded: faces.length, names, broken: names.filter(name => ctx.measureText(name).width > 25) }
  })
  assert.ok(glyphs.loaded && glyphs.names.includes('calendar_today') && glyphs.names.includes('music_note'))
  assert.deepEqual(glyphs.broken, [])
  await capture(page, 'desktop-home-filter')
  await page.keyboard.press('Enter')
  await page.waitForURL(web + '/events/' + event.id)
  await page.getByRole('heading', { name: event.title }).waitFor()
  await page.getByRole('heading', { name: 'Chọn vé sự kiện' }).waitFor()
  await capture(page, 'desktop-event')
  console.log('PASS desktop search by title and venue, category filter, keyboard focus and event navigation')
}

async function banner(page, visitor, event) {
  await page.getByRole('navigation', { name: 'Quản trị' }).getByRole('link', { name: 'Banner' }).click()
  await page.getByRole('button', { name: 'Thêm slide mới' }).click()
  const dialog = page.getByRole('dialog', { name: 'Thêm slide mới' })
  const submit = dialog.getByRole('button', { name: 'Thêm slide', exact: true })
  await submit.click()
  await dialog.getByText('Tiêu đề không được để trống').waitFor()
  await dialog.getByLabel('Liên kết nhanh từ sự kiện có sẵn').selectOption(event.id)
  const title = 'Banner ' + event.title
  await dialog.getByLabel(/Tiêu đề Slide/).fill(title)
  // The out-of-origin image is blocked by newPage, so the local fallback is exercised.
  await dialog.getByLabel(/URL Ảnh banner/).fill('https://banner-fixture.invalid/unavailable.png')
  await submit.click()
  await dialog.waitFor({ state: 'hidden' })
  const row = page.getByRole('row').filter({ hasText: title })
  await row.getByText('Hiển thị', { exact: true }).waitFor()
  try {
    await visitor.goto(web + '/')
    const link = visitor.getByRole('region', { name: 'Tin nổi bật' }).getByRole('link').filter({ hasText: title })
    await link.waitFor()
    assert.equal(await link.getAttribute('href'), '/events/' + event.id)
    await link.locator('img[src="/event-placeholder.svg"]').waitFor()
    await capture(visitor, 'desktop-public-banner')
  } finally {
    await row.getByTitle('Xóa', { exact: true }).click()
    await page.getByRole('button', { name: 'Xác nhận xóa' }).click()
    await row.waitFor({ state: 'hidden' })
  }
  await visitor.reload()
  const response = await fetch(api + 'events/branding/banners', { redirect: 'error' })
  assert.equal(response.status, 200)
  assert.ok(!(await response.json()).some(slide => slide.title === title))
  console.log('PASS banner form validation, publication, fallback image and removal')
}

async function mobileSelection(page, event) {
  let orderAttempts = 0
  await page.route(api + 'bookings', route => {
    if (route.request().method() !== 'POST') return route.fallback()
    orderAttempts++
    return route.abort()
  })
  await page.goto(web + '/admin/events')
  await page.waitForURL(web + '/')
  assert.equal(await page.getByRole('navigation', { name: 'Quản trị' }).count(), 0)
  await page.goto(web + '/profile')
  await page.getByRole('heading', { name: 'Lịch sử đặt vé' }).waitFor()
  await page.goto(web + '/events/' + event.id)
  await page.getByRole('heading', { name: event.title }).waitFor()
  assert.equal(await page.evaluate(() => matchMedia('(pointer: coarse)').matches), true)
  await page.getByRole('button', { name: 'Chọn vé', exact: true }).tap()
  const picker = page.getByRole('dialog', { name: 'Chọn vé', exact: true })
  const next = picker.getByRole('button', { name: 'Tiếp tục' })
  assert.equal(await next.isDisabled(), true)
  const category = event.ticketCategories[0]
  const increment = picker.getByRole('button', { name: 'Tăng số vé ' + category.name })
  await increment.tap()
  await increment.tap()
  await picker.getByText('Tổng tạm tính · 2 vé').waitFor()
  await capture(page, 'mobile-ticket-selection', { mask: [page.locator('header')] })
  await next.tap()
  const confirmation = page.getByRole('dialog', { name: 'Xác nhận thông tin đặt vé' })
  await confirmation.getByText(category.name + ' × 2', { exact: true }).waitFor()
  await confirmation.getByText((category.price * 2).toLocaleString('vi-VN') + 'đ').last().waitFor()
  assert.equal(await confirmation.getByLabel('Email đã xác minh').getAttribute('readonly'), '')
  assert.equal(await confirmation.getByLabel('Số điện thoại').getAttribute('required'), '')
  await capture(page, 'mobile-confirmation', { mask: [page.locator('header'), confirmation.locator('input')] })
  for (let step = 0; step < 8; step++) {
    await page.keyboard.press('Tab')
    assert.ok(await confirmation.evaluate(dialog => dialog.contains(document.activeElement)))
  }
  await page.keyboard.press('Escape')
  await confirmation.waitFor({ state: 'hidden' })
  assert.equal(page.url(), web + '/events/' + event.id)
  assert.equal(orderAttempts, 0, 'Mobile regression must stop before submitting a booking')
  console.log('PASS mobile profile and admin redirect, touch selection, confirmation, focus trap and Escape')
}

const browser = await chromium.launch({ channel: 'chrome', headless: true })
try {
  console.log('Screenshots:', screenshots)
  const desktop = { viewport: { width: 1440, height: 900 }, timezoneId: 'Asia/Ho_Chi_Minh' }
  const operator = await newPage(browser, desktop)
  const visitor = await newPage(browser, desktop)
  await visitor.goto(web + '/admin/events')
  await visitor.waitForURL(web + '/login')
  await visitor.getByLabel('Tên đăng nhập hoặc email').waitFor()
  await capture(visitor, 'desktop-login')
  await visitor.goto(web + '/register')
  await visitor.getByLabel('Email', { exact: true }).waitFor()
  await capture(visitor, 'desktop-register')
  await login(operator, admin, 'ADMIN')
  const event = await wizard(operator)
  await homeStates(visitor, event)
  await desktopSearch(visitor, event)
  await banner(operator, visitor, event)
  const phone = await newPage(browser, devices['Pixel 7'])
  await login(phone, buyer, 'USER')
  await mobileSelection(phone, event)
} finally {
  await browser.close()
}
