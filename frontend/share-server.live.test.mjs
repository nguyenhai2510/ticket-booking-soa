// Read-only integration test. Run against an explicitly configured test/preview gateway.
import test from 'node:test'
import assert from 'node:assert/strict'
import { createServer } from 'node:http'
import { readFile } from 'node:fs/promises'
import { createShareHandler } from './share-server.mjs'

const gateway = process.env.EVENTPASS_TEST_GATEWAY
const publicOrigin = process.env.EVENTPASS_TEST_PUBLIC_ORIGIN
const escapeHtml = value => String(value).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c])

test('metadata reflects published events and branding through the gateway', async () => {
  assert.ok(gateway && publicOrigin, 'Set EVENTPASS_TEST_GATEWAY and EVENTPASS_TEST_PUBLIC_ORIGIN to a test environment')
  const eventsResponse = await fetch(new URL('/api/events', gateway))
  const brandResponse = await fetch(new URL('/api/events/branding', gateway))
  assert.equal(eventsResponse.status, 200)
  assert.equal(brandResponse.status, 200)
  const events = await eventsResponse.json()
  const branding = await brandResponse.json()
  assert.ok(events.length > 0, 'Test environment needs at least one published event')
  const template = await readFile(new URL('./dist/index.html', import.meta.url), 'utf8')
  const server = createServer(createShareHandler({ template, publicOrigin, gatewayOrigin: gateway }))
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve))
  try {
    const localOrigin = `http://127.0.0.1:${server.address().port}`
    for (const event of events) {
      const url = `${localOrigin}/events/${event.id}`
      const response = await fetch(url)
      const html = await response.text()
      assert.equal(response.status, 200)
      assert.ok(html.includes(`<meta property="og:title" content="${escapeHtml(event.title)}" />`))
      assert.ok(html.includes(`<meta property="og:site_name" content="${escapeHtml(branding.siteName)}" />`))
      assert.ok(html.includes(`<meta property="og:url" content="${escapeHtml(new URL(`/events/${event.id}`, publicOrigin).href)}" />`))
      assert.match(html, /<script[^>]+src="\/assets\//)
      assert.equal((await fetch(url, { method: 'HEAD' })).status, 200)
    }
    assert.equal((await fetch(`${localOrigin}/events/00000000-0000-0000-0000-000000000000`)).status, 404)
  } finally { server.close() }
})
