import assert from 'node:assert/strict'
import { setTimeout as delay } from 'node:timers/promises'

// No credentials, redirects or writes. Only request assets on the given origin.
async function check(origin) {
  const url = new URL(origin)
  assert.equal(url.origin, origin, 'Supply an origin without path or trailing slash')
  assert.ok(url.protocol === 'https:' ||
    (url.protocol === 'http:' && ['localhost', '127.0.0.1', '[::1]'].includes(url.hostname)),
  'HTTP is only allowed on loopback')
  assert.notEqual(process.env.NODE_TLS_REJECT_UNAUTHORIZED, '0', 'TLS verification required')

  async function get(path, type, status = 200) {
    const target = new URL(path, origin)
    assert.equal(target.origin, origin, 'Unexpected asset origin')
    const request = () => fetch(target, {
      headers: path.startsWith('/api/') ? { Origin: origin } : {},
      redirect: 'error', signal: AbortSignal.timeout(10000),
    })
    let response = await request()
    while ([500, 502, 503, 504].includes(response.status) && Date.now() < deadline) {
      console.log('WAIT', target.pathname, response.status)
      await response.body?.cancel()
      await delay(5000)
      response = await request()
    }
    assert.equal(response.status, status, target.pathname + ' HTTP ' + response.status)
    if (type) assert.match(response.headers.get('content-type') || '', type, target.pathname)
    return response
  }

  const home = await (await get('/', /^text\/html/)).text()
  const script = home.match(/<script[^>]+src="(\/assets\/[^"]+\.js)"/)?.[1]
  assert.ok(script, 'Missing Vite entry script')
  const bundle = await get(script, /javascript/)
  await bundle.body.cancel()
  for (const path of ['/verify-email', '/reset-password', '/admin/operations']) {
    const page = await get(path, /^text\/html/)
    assert.ok(await page.text() === home, 'SPA fallback ' + path)
  }
  console.log('PASS SPA and JavaScript')
  for (const path of ['/api/users/me', '/api/bookings/mine', '/api/events/admin']) {
    await get(path, null, 401)
  }
  const json = /^application\/json/
  const brand = await (await get('/api/events/branding', json)).json()
  assert.ok(brand.siteName, 'Missing site name')
  const events = await (await get('/api/events', json)).json()
  assert.ok(Array.isArray(events), 'Expected public event list')
  console.log('PASS public APIs and anonymous access checks')
  if (!events.length) {
    console.log('SKIP metadata: no published event')
    return
  }
  const event = events[0]
  assert.match(event.id, /^[a-f0-9-]{36}$/i)
  const path = '/events/' + event.id
  const html = await (await get(path, /^text\/html/)).text()
  assert.ok(html.includes('property="og:url" content="' + origin + path + '"'),
    'Incorrect og:url. Check EVENTPASS_WEB_URL and recreate the frontend container')
  assert.match(html, /property="og:title" content="[^"]+"/)
  if (event.imageUrl?.startsWith('/')) {
    const image = await get(event.imageUrl, /^image\//)
    await image.body.cancel()
    assert.ok(html.includes('property="og:image" content="' + origin + event.imageUrl + '"'), 'Incorrect og:image')
  }
  console.log('PASS public event metadata')
}

const deadline = process.argv[3] === '--wait' ? Date.now() + 120000 : 0
check(process.argv[2]).catch(error => {
  console.error('FAIL', error.cause?.code || error.message)
  process.exitCode = 1
})
