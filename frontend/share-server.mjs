import { createServer } from 'node:http'
import { readFile } from 'node:fs/promises'
import { pathToFileURL } from 'node:url'

const eventPath = /^\/events\/([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})\/?$/i
const escapeHtml = value => String(value).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c])
const plain = (value, max) => String(value || '').replace(/<[^>]*>/g, ' ').replace(/\s+/g, ' ').trim().slice(0, max)

function imageUrl(value, origin) {
  if (!value || typeof value !== 'string') return null
  if (/^\/api\/events\/images\/[0-9a-f-]{36}$/i.test(value)) return `${origin}${value}`
  if (value === '/demo-poster.svg') return `${origin}${value}`
  try { const url = new URL(value); return url.protocol === 'https:' && !url.username && !url.password ? url.href : null } catch { return null }
}

export function createShareHandler({ template, publicOrigin, gatewayOrigin, fetchImpl = fetch }) {
  const publicUrl = new URL(publicOrigin)
  const gatewayUrl = new URL(gatewayOrigin)
  if (!['http:', 'https:'].includes(publicUrl.protocol) || publicUrl.pathname !== '/' || publicUrl.search || publicUrl.hash || publicUrl.username || publicUrl.password) throw new Error('Invalid public origin')
  if (!['http:', 'https:'].includes(gatewayUrl.protocol) || gatewayUrl.username || gatewayUrl.password) throw new Error('Invalid gateway origin')
  const origin = publicUrl.origin
  return async (req, res) => {
    const match = new URL(req.url, 'http://localhost').pathname.match(eventPath)
    if (!match || !['GET', 'HEAD'].includes(req.method)) { res.writeHead(404).end(); return }
    let event, brand
    try {
      const options = { signal: AbortSignal.timeout(4000), redirect: 'error' }
      const [eventResponse, brandResponse] = await Promise.all([
        fetchImpl(new URL(`/api/events/${match[1]}`, gatewayUrl), options),
        fetchImpl(new URL('/api/events/branding', gatewayUrl), options),
      ])
      if (!eventResponse.ok) { res.writeHead(eventResponse.status === 404 ? 404 : 503, { 'Cache-Control': 'no-store' }).end(); return }
      event = await eventResponse.json()
      brand = brandResponse.ok ? await brandResponse.json() : {}
    } catch { res.writeHead(503, { 'Cache-Control': 'no-store' }).end(); return }
    if (!event || event.publicationStatus === 'DRAFT') { res.writeHead(404).end(); return }
    const site = plain(brand.siteName, 120) || 'EventPass'
    const title = plain(event.title, 160) || site
    const description = plain(event.description, 200) || 'Khám phá sự kiện và đặt vé trực tuyến.'
    const url = `${origin}/events/${match[1]}`
    const image = imageUrl(event.imageUrl, origin)
    const meta = [
      `<title>${escapeHtml(`${title} · ${site}`)}</title>`,
      `<meta name="description" content="${escapeHtml(description)}" />`,
      `<meta property="og:type" content="website" />`,
      `<meta property="og:site_name" content="${escapeHtml(site)}" />`,
      `<meta property="og:title" content="${escapeHtml(title)}" />`,
      `<meta property="og:description" content="${escapeHtml(description)}" />`,
      `<meta property="og:url" content="${escapeHtml(url)}" />`,
      ...(image ? [`<meta property="og:image" content="${escapeHtml(image)}" />`, '<meta name="twitter:card" content="summary_large_image" />'] : ['<meta name="twitter:card" content="summary" />']),
      `<meta name="twitter:title" content="${escapeHtml(title)}" />`,
      `<meta name="twitter:description" content="${escapeHtml(description)}" />`,
    ].join('\n    ')
    const html = template.replace(/<title>[^<]*<\/title>|<meta\s+(?:name="description"|property="og:[^"]+")[^>]*\/>/g, '').replace('</head>', `${meta}\n  </head>`)
    res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8', 'Cache-Control': 'no-store', 'X-Content-Type-Options': 'nosniff' })
    res.end(req.method === 'HEAD' ? undefined : html)
  }
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const template = await readFile(process.env.EVENTPASS_INDEX_HTML || 'dist/index.html', 'utf8')
  const handler = createShareHandler({ template, publicOrigin: process.env.EVENTPASS_PUBLIC_ORIGIN, gatewayOrigin: process.env.EVENTPASS_GATEWAY_ORIGIN || 'http://127.0.0.1:8080' })
  createServer(handler).listen(Number(process.env.EVENTPASS_SHARE_PORT || 4174), '127.0.0.1')
}
