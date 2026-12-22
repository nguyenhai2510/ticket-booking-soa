import test from 'node:test'
import assert from 'node:assert/strict'
import { createServer } from 'node:http'
import { createShareHandler } from './share-server.mjs'
import { readFile } from 'node:fs/promises'

const id = 'cf71aae0-1234-4bbb-aaaa-123456789abc'
const template = '<html><head><title>old</title><meta name="description" content="old" /><meta property="og:title" content="old" /></head><body><div id="root"></div></body></html>'

async function serve(event, brand = { siteName: 'Nhà tổ chức' }) {
  const fetchImpl = async url => new Response(JSON.stringify(url.pathname.endsWith('/branding') ? brand : event), { status: event ? 200 : 404 })
  const server = createServer(createShareHandler({ template, publicOrigin: 'https://tickets.example', gatewayOrigin: 'http://localhost:8080', fetchImpl }))
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve))
  return { server, url: `http://127.0.0.1:${server.address().port}/events/${id}` }
}

test('renders escaped metadata and public image in actual HTML without JavaScript', async () => {
  const { server, url } = await serve({ title: 'Đêm "nhạc" & vui', description: '<b>Xin chào</b>', imageUrl: `/api/events/images/${id}`, publicationStatus: 'PUBLISHED' })
  try {
    const response = await fetch(url, { headers: { Host: 'attacker.example' } })
    const html = await response.text()
    assert.equal(response.status, 200)
    assert.match(html, /Đêm &quot;nhạc&quot; &amp; vui/)
    assert.match(html, /og:description" content="Xin chào"/)
    assert.match(html, new RegExp(`https://tickets.example/api/events/images/${id}`))
    assert.doesNotMatch(html, /attacker\.example|content="old"/)
    assert.match(html, /id="root"/)
  } finally { server.close() }
})

test('does not disclose drafts or emit unsafe image URLs', async () => {
  const draft = await serve({ title: 'Bí mật', publicationStatus: 'DRAFT' })
  try { assert.equal((await fetch(draft.url)).status, 404) } finally { draft.server.close() }
  const published = await serve({ title: 'Sự kiện', imageUrl: 'javascript:alert(1)', publicationStatus: 'PUBLISHED' })
  try { assert.doesNotMatch(await (await fetch(published.url)).text(), /og:image|javascript:/) } finally { published.server.close() }
})

test('demo poster is a public image on the configured origin', async () => {
  const { server, url } = await serve({ title: 'Demo', imageUrl: '/demo-poster.svg', publicationStatus: 'PUBLISHED' })
  try { assert.match(await (await fetch(url)).text(), /og:image" content="https:\/\/tickets\.example\/demo-poster\.svg"/) } finally { server.close() }
})

test('returns 404 for missing events and rejects malformed paths', async () => {
  const { server, url } = await serve(null)
  try {
    assert.equal((await fetch(url)).status, 404)
    assert.equal((await fetch(url.replace(id, 'invalid'))).status, 404)
  } finally { server.close() }
})

test('built Vite document keeps its script and stylesheet while replacing default tags', async () => {
  const built = await readFile(new URL('./dist/index.html', import.meta.url), 'utf8')
  const handler = createShareHandler({ template: built, publicOrigin: 'https://tickets.example', gatewayOrigin: 'http://localhost:8080', fetchImpl: async url => new Response(JSON.stringify(url.pathname.endsWith('/branding') ? { siteName: 'Test' } : { title: 'Sự kiện thử', publicationStatus: 'PUBLISHED' })) })
  const server = createServer(handler)
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve))
  try {
    const html = await (await fetch(`http://127.0.0.1:${server.address().port}/events/${id}`)).text()
    assert.match(html, /<script[^>]+src="\/assets\//)
    assert.match(html, /<link[^>]+href="\/assets\//)
    assert.equal((html.match(/property="og:title"/g) || []).length, 1)
    assert.match(html, /Sự kiện thử/)
  } finally { server.close() }
})

test('returns 503 when the gateway is unavailable', async () => {
  const handler = createShareHandler({ template, publicOrigin: 'https://tickets.example', gatewayOrigin: 'http://localhost:8080', fetchImpl: async () => { throw new Error('offline') } })
  const server = createServer(handler)
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve))
  try { assert.equal((await fetch(`http://127.0.0.1:${server.address().port}/events/${id}`)).status, 503) } finally { server.close() }
})
