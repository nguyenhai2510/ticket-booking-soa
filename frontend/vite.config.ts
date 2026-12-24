import { readRecipient, transferQr } from './vietqr.ts'
import { defineConfig, type Plugin } from 'vite'
import { readFile } from 'node:fs/promises'
import react from '@vitejs/plugin-react'
import { fileURLToPath } from 'node:url'

// Development only. Never import the bank image into Vite assets or public/.
function localBankQr(): Plugin {
  return {
    name: 'eventpass-local-bank-qr',
    apply: 'serve',
    configureServer(server) {
      if (process.env.VITE_EVENT_SHOWCASE !== 'true' || process.env.VITE_PAYMENT_SIMULATOR !== 'true') return
      server.middlewares.use('/local-bank-qr', async (req, res) => {
        res.setHeader('Cache-Control', 'private, no-store')
        res.setHeader('Cross-Origin-Resource-Policy', 'same-origin')
        res.setHeader('X-Content-Type-Options', 'nosniff')
        const id = /^\/([a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12})$/i.exec(req.url ?? '')?.[1]
        const authorization = req.headers.authorization
        if (req.method !== 'GET' || !id || req.socket.remoteAddress !== '127.0.0.1'
          || req.headers.host !== '127.0.0.1:4173' || !authorization?.startsWith('Bearer ')) {
          res.writeHead(403).end()
          return
        }
        try {
          const info = await fetch(`http://127.0.0.1:8080/api/bookings/${id}/payment-info`, {
            headers: { authorization }, redirect: 'error', signal: AbortSignal.timeout(5000),
          })
          const payment = info.ok ? await info.json() : null
          if (payment?.bank !== 'SIMULATOR' || payment.content !== 'EP' + id.replace(/-/g, '').toUpperCase()
            || !(Date.parse(payment.expiresAt) > Date.now())) {
            res.writeHead(403).end()
            return
          }
          const config = new URL('../scripts/payment-demo/bank-qr-path.local.txt', import.meta.url)
          const path = await readFile(config, 'utf8').catch(error => {
            if (error.code === 'ENOENT') return null
            throw error
          })
          if (path === null) {
            res.writeHead(204).end()
            return
          }
          const recipient = readRecipient(await readFile(path.trim()))
          const qr = transferQr(recipient, payment.amount, id)
          res.writeHead(200, { 'Content-Type': 'application/json' }).end(JSON.stringify(qr))
        } catch {
          res.writeHead(503).end()
        }
      })
    },
  }
}


export default defineConfig({
  plugins: [react(), localBankQr()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  optimizeDeps: {
    include: ['react-is'],
  },
})
