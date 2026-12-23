import assert from 'node:assert/strict'
import { randomBytes } from 'node:crypto'
import { chromium } from 'playwright-core'

// Keep links and credentials inside the launcher process. Never expose the inbox over HTTP.
export async function checkAccount(mail, waitUntil) {
  const web = 'http://127.0.0.1:14173'
  const api = 'http://127.0.0.1:18080/api/users/'
  const username = 'simreset'
  const email = username + '@example.test'
  const original = randomBytes(20).toString('hex')
  const replacement = randomBytes(20).toString('hex')
  const browser = await chromium.launch({ channel: 'chrome', headless: true })
  let stage = 'register'
  try {
    const page = await browser.newPage({ serviceWorkers: 'block' })
    page.setDefaultTimeout(15000)
    await page.route('**/*', route => {
      const url = route.request().url()
      return url.startsWith(web + '/') || url.startsWith('http://127.0.0.1:18080/api/') ? route.continue() : route.abort()
    })
    async function openMail(action) {
      const prefix = web + '/' + action + '#token='
      await waitUntil(() => mail.get(email)?.includes(prefix), 30)
      const link = mail.get(email).split(/\s+/).find(word => word.startsWith(prefix))
      mail.delete(email)
      await page.goto(link)
    }
    async function submit() {
      await page.locator('form button:not([type=button])').last().click()
      await page.locator('main p[role=status]').waitFor()
      assert.equal(new URL(page.url()).hash.length, 0)
    }
    const login = password => fetch(api + 'login', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ username, password }), redirect: 'error', signal: AbortSignal.timeout(10000),
    })
    const profile = token => fetch(api + 'me', {
      headers: { Authorization: 'Bearer ' + token }, redirect: 'error', signal: AbortSignal.timeout(10000),
    })
    await page.goto(web + '/register')
    for (const [name, value] of Object.entries({ username, email, password: original, confirmPassword: original })) {
      await page.locator('input[name=' + name + ']').fill(value)
    }
    await page.locator('button[type=submit]').click()
    await page.waitForURL(web + '/login')
    stage = 'verify email'
    await openMail('verify-email')
    await submit()
    const session = await (await login(original)).json()
    assert.equal((await (await profile(session.token)).json()).emailVerified, true)
    stage = 'request password reset'
    await page.goto(web + '/forgot-password')
    await page.locator('input[name=email]').fill(email)
    await submit()
    stage = 'reset password'
    await openMail('reset-password')
    await page.locator('input[name=password]').fill(replacement)
    await page.locator('input[name=confirm]').fill(replacement)
    await submit()
    stage = 'invalidate old session'
    assert.equal((await profile(session.token)).status, 401)
    assert.equal((await login(original)).status, 401)
    assert.equal((await login(replacement)).status, 200)
    console.log('PASS Chrome registration, verification, reset, old JWT and password rejected')
  } catch {
    // Playwright errors may include private form values and email links.
    throw new Error('Account regression failed at ' + stage)
  } finally {
    await browser.close()
  }
}
