import test from 'node:test'
import assert from 'node:assert/strict'
import { createServer } from 'node:http'
import { mkdtemp, mkdir, writeFile, rm } from 'node:fs/promises'
import { tmpdir } from 'node:os'
import path from 'node:path'
import { createWebHandler } from './serve.mjs'

test('serves SPA routes and assets, delegates event metadata, rejects invalid paths', async () => {
  const root = await mkdtemp(path.join(tmpdir(), 'eventpass-web-'))
  await mkdir(path.join(root, 'assets'))
  await writeFile(path.join(root, 'index.html'), '<html><head><title>default</title></head><body><div id="root"></div></body></html>')
  await writeFile(path.join(root, 'assets', 'app.js'), 'ok')
  const id = '12345678-1234-4234-8234-123456789abc'
  const fetchImpl = async url => new Response(JSON.stringify(url.pathname.endsWith('/branding') ? { siteName: 'Thương hiệu' } : { title: 'Sự kiện', publicationStatus: 'PUBLISHED' }))
  const server = createServer(await createWebHandler({ root, publicOrigin: 'https://tickets.example', gatewayOrigin: 'http://gateway:8080', fetchImpl }))
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve))
  const origin = `http://127.0.0.1:${server.address().port}`
  try {
    const home = await fetch(`${origin}/profile`)
    assert.equal(home.status, 200); assert.match(await home.text(), /id="root"/)
    const asset = await fetch(`${origin}/assets/app.js`)
    assert.equal(asset.status, 200); assert.match(asset.headers.get('content-type'), /javascript/); assert.match(asset.headers.get('cache-control'), /immutable/)
    const event = await fetch(`${origin}/events/${id}`)
    assert.equal(event.status, 200); assert.match(await event.text(), /og:title" content="Sự kiện"/)
    assert.equal((await fetch(`${origin}/assets/missing.js`)).status, 404)
    assert.equal((await fetch(`${origin}/api/events`)).status, 404)
    assert.equal((await fetch(`${origin}/%2e%2e%2fsecret`)).status, 404)
    assert.equal((await fetch(`${origin}/profile`, { method: 'POST' })).status, 405)
    const head = await fetch(`${origin}/profile`, { method: 'HEAD' }); assert.equal(head.status, 200); assert.equal(await head.text(), '')
  } finally { server.close(); await rm(root, { recursive: true, force: true }) }
})
