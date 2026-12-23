import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { chromium } from 'playwright-core'
import { createEvent } from './create-event.mjs'
import { verifyCsv } from './verify-csv.mjs'

const regression = process.argv.includes('--regression')
const web = 'http://127.0.0.1:14173'
const api = 'http://127.0.0.1:18080/api/'
const [admin, buyer] = readFileSync(new URL('acceptance.accounts.local.txt', import.meta.url), 'utf8')
  .trim().split(/\r?\n/).map(line => {
    const [username, password] = line.split(' ')
    return { username, password }
  })

async function login(browser, account, mobile = false) {
  const page = await browser.newPage({
    serviceWorkers: 'block',
    ...(mobile && { viewport: { width: 390, height: 844 }, isMobile: true, hasTouch: true }),
  })
  await page.route('**/*', route => {
    const url = route.request().url()
    return url.startsWith(web + '/') || url.startsWith(api) ? route.continue() : route.abort()
  })
  page.setDefaultTimeout(20000)
  await page.goto(web + '/login', { waitUntil: 'domcontentloaded' })
  await page.locator('input[type=text]').first().fill(account.username)
  await page.locator('input[type=password]').fill(account.password)
  const response = page.waitForResponse(api + 'users/login')
  await page.locator('button[type=submit]').click()
  await page.waitForURL(web + '/')
  return { page, user: await (await response).json() }
}

async function checkMobile(browser, event) {
  const { page } = await login(browser, buyer, true)
  async function checkWidth() {
    assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= document.documentElement.clientWidth),
      'Horizontal overflow at 390px')
  }
  try {
    await page.goto(web + '/events/' + event.id)
    await page.getByRole('button', { name: /Tăng số vé/ }).first().tap()
    await checkWidth()
    await page.getByRole('button', { name: 'Tiếp tục' }).first().tap()
    await page.locator('input[autocomplete=name]').waitFor()
    await checkWidth()
    console.log('PASS mobile touch and layout on event and contact screens')
  } finally {
    await page.context().close()
  }
}

async function openWithKeyboard(page, button) {
  await button.waitFor()
  for (let i = 0; i < 100; i++) {
    await page.keyboard.press('Tab')
    if (await button.evaluate(el => el === document.activeElement)) {
      await page.keyboard.press('Enter')
      return
    }
  }
  assert.fail('Order details unreachable by Tab')
}

async function downloadTickets(page) {
  const names = new Set()
  const images = []
  for (const format of ['PNG', 'PDF']) {
    const buttons = page.getByRole('button', { name: 'Tải ' + format })
    await buttons.nth(1).waitFor()
    assert.equal(await buttons.count(), 2)
    for (const button of await buttons.all()) {
      const pending = page.waitForEvent('download')
      await button.click()
      const download = await pending
      const data = readFileSync(await download.path())
      const name = download.suggestedFilename().split('.')[0]
      if (format === 'PNG') {
        assert.equal(data.subarray(0, 8).toString('hex'), '89504e470d0a1a0a')
        names.add(name)
        images.push(data)
      } else {
        assert.equal(data.toString('ascii', 0, 4), '%PDF')
        assert.ok(names.delete(name))
      }
    }
  }
  assert.equal(names.size, 0)
  assert.ok(!images[0].equals(images[1]))
}

const browser = await chromium.launch({ channel: 'chrome', headless: true })
try {
  const { page: operator, user } = await login(browser, admin)
  assert.equal(user.role, 'ADMIN')
  const event = await createEvent(user.token)
  console.log('PASS published DEMO', event.id)
  if (regression) await checkMobile(browser, event)
  const { page, user: customer } = await login(browser, buyer)
  await page.goto(web + '/events/' + event.id)
  const plus = page.getByRole('button', { name: /Tăng số vé/ }).first()
  await plus.click()
  await plus.click()
  await page.getByRole('button', { name: 'Tiếp tục' }).first().click()
  await page.locator('input[autocomplete=name]').fill('Demo Buyer')
  await page.locator('input[type=tel]').fill('0900000000')
  const reservation = page.waitForResponse(r => r.url() === api + 'bookings' && r.request().method() === 'POST')
  await page.getByRole('button', { name: 'Xác nhận và giữ vé' }).click()
  const order = await (await reservation).json()
  assert.equal(order.dataset, 'DEMO')
  assert.equal(order.eventId, event.id)
  await page.waitForURL(web + '/checkout/' + order.id)
  await page.getByText('Thanh toán mô phỏng', { exact: true }).waitFor()
  await page.context().close()
  console.log('PASS buyer closed checkout before confirmation', order.id)

  await operator.goto(web + '/admin/payment-simulator?bookingId=' + order.id)
  await operator.locator('#simulator-scenario').selectOption('SUCCESS')
  await operator.getByRole('button', { name: 'Gửi mô phỏng' }).click()
  await operator.getByText('Đã khớp thanh toán', { exact: true }).waitFor()
  const { page: profile, user: returning } = await login(browser, buyer)
  assert.equal(returning.id, customer.id)
  await profile.goto(web + '/profile')
  const card = profile.locator('div.group').filter({ hasText: event.title })
  await card.getByText('Đã thanh toán', { exact: true }).waitFor()
  const detail = card.getByRole('button', { name: /Chi tiết hoá đơn/ })
  if (regression) await openWithKeyboard(profile, detail)
  else await detail.click()
  await profile.waitForURL(web + '/bookings/' + order.id + '/success')
  await downloadTickets(profile)
  console.log('PASS fresh login, profile, two distinct PNGs and both PDFs')
  const updated = await (await fetch(api + 'events/' + event.id, { redirect: 'error' })).json()
  assert.equal(updated.ticketCategories[0].availableQuantity, 18)
  console.log('PASS stock and CSV', await verifyCsv(user.token, {
    eventId: event.id, bookingId: order.id, quantity: 2, amount: 50000,
  }))
} finally {
  await browser.close()
}
