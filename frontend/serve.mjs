import { createServer } from 'node:http'
import { readFile } from 'node:fs/promises'
import path from 'node:path'
import { pathToFileURL } from 'node:url'
import { createShareHandler } from './share-server.mjs'

const mime = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8', '.css': 'text/css; charset=utf-8', '.svg': 'image/svg+xml', '.png': 'image/png', '.jpg': 'image/jpeg', '.jpeg': 'image/jpeg', '.webp': 'image/webp', '.ico': 'image/x-icon', '.woff2': 'font/woff2' }

export async function createWebHandler({ root, publicOrigin, gatewayOrigin, fetchImpl }) {
  root = path.resolve(root)
  const index = await readFile(path.join(root, 'index.html'))
  const share = createShareHandler({ template: index.toString('utf8'), publicOrigin, gatewayOrigin, fetchImpl })
  return async (req, res) => {
    if (!['GET', 'HEAD'].includes(req.method)) { res.writeHead(405, { Allow: 'GET, HEAD' }).end(); return }
    let pathname
    try { pathname = decodeURIComponent(new URL(req.url, 'http://localhost').pathname) } catch { res.writeHead(400).end(); return }
    if (pathname.startsWith('/events/')) return share(req, res)
    if (pathname === '/api' || pathname.startsWith('/api/')) { res.writeHead(404).end(); return }
    if (pathname.includes('\\') || pathname.split('/').some(part => part.startsWith('.'))) { res.writeHead(404).end(); return }
    const filename = path.resolve(root, `.${pathname}`)
    if (filename !== root && !filename.startsWith(`${root}${path.sep}`)) { res.writeHead(404).end(); return }
    let data, extension = path.extname(filename).toLowerCase()
    try { data = await readFile(filename) } catch {
      if (extension || pathname.startsWith('/assets/')) { res.writeHead(404).end(); return }
      data = index; extension = '.html'
    }
    res.writeHead(200, { 'Content-Type': mime[extension] || 'application/octet-stream', 'X-Content-Type-Options': 'nosniff', 'Cache-Control': pathname.startsWith('/assets/') && extension !== '.html' ? 'public, max-age=31536000, immutable' : 'no-cache' })
    res.end(req.method === 'HEAD' ? undefined : data)
  }
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const handler = await createWebHandler({ root: process.env.EVENTPASS_WEB_ROOT || 'dist', publicOrigin: process.env.EVENTPASS_PUBLIC_ORIGIN, gatewayOrigin: process.env.EVENTPASS_GATEWAY_ORIGIN || 'http://api-gateway:8080' })
  createServer(handler).listen(Number(process.env.PORT || 4173), '0.0.0.0')
}
