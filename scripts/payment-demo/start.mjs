// Windows x64, isolated, throwaway local stack. No production env or existing DB.
import { spawn, spawnSync, execFileSync } from 'node:child_process'
import { randomBytes } from 'node:crypto'
import { existsSync, openSync, closeSync, readFileSync, writeFileSync, unlinkSync, readdirSync, mkdtempSync, rmSync } from 'node:fs'
import { createServer } from 'node:net'
import { tmpdir } from 'node:os'
import { join, resolve } from 'node:path'
import { setTimeout as delay } from 'node:timers/promises'
import pg from 'pg'
import { SMTPServer } from 'smtp-server'
import { simpleParser } from 'mailparser'

const here = import.meta.dirname
const root = resolve(here, '../..')
const work = mkdtempSync(join(tmpdir(), 'eventpass-payment-'))
const bin = join(here, 'node_modules/@embedded-postgres/windows-x64/native/bin')
const host = '127.0.0.1'
const runTests = process.argv.includes('--run-tests')
const acceptance = runTests || process.argv.includes('--acceptance')
const port = acceptance ? 55437 : 55438
const offset = acceptance ? 10000 : 0
const ports = [8761, 8081, 8082, 8083, 8080].map(p => p + offset)
const webPort = 4173 + offset
const smtpPort = 1025 + offset
const origin = 'http://127.0.0.1:' + webPort
const apiOrigin = 'http://127.0.0.1:' + ports[4]
const discovery = 'http://127.0.0.1:' + ports[0] + '/'
const prefix = acceptance ? 'acceptance.' : ''
const services = ['eureka-server', 'user-service', 'event-service', 'booking-service', 'api-gateway']
const stop = join(here, prefix + 'stop.local')
const credentials = join(here, prefix + 'accounts.local.txt')
const children = []
const secret = () => randomBytes(24).toString('hex')
const dbPassword = secret(), adminPassword = secret(), buyerPassword = secret()
const env = Object.fromEntries(Object.entries(process.env).filter(([key]) =>
  /^(PATH|PATHEXT|SYSTEMROOT|WINDIR|COMSPEC|USERPROFILE|APPDATA|LOCALAPPDATA|TEMP|TMP|JAVA_HOME|HOMEDRIVE|HOMEPATH)$/i.test(key)))
const mail = new Map()
const smtp = new SMTPServer({
  disabledCommands: ['AUTH', 'STARTTLS'], disableReverseLookup: true, size: 1048576,
  onData(stream, session, done) {
    simpleParser(stream).then(message => {
      // Capture mail locally. Never forward it or log its contents.
      const recipient = session.envelope.rcptTo[0].address
      mail.set(recipient, message.text ?? '')
      if (message.text?.includes('/bookings/')) console.log('Demo ticket email received locally')
      done()
    }, done)
  },
})
let started = false, ownsSession = false, closing = false
function postgres(tool, args) {
  execFileSync(join(bin, tool + '.exe'), args, { env, cwd: work, windowsHide: true, stdio: 'inherit' })
}
function start(name, executable, args, settings, cwd = work) {
  const log = openSync(join(work, name + '.log'), 'w')
  const child = spawn(executable, args, { cwd, env: { ...env, ...settings }, windowsHide: true, stdio: ['ignore', log, log] })
  closeSync(log)
  children.push(child)
  child.once('error', () => shutdown(1, name))
  child.once('exit', () => { if (!closing) shutdown(1, name) })
}
async function shutdown(code, failure) {
  if (closing) return
  closing = true
  if (failure) console.error('Demo stopped:', failure, 'Logs:', work)
  await Promise.all(children.map(child => new Promise(done => {
    if (!child.pid || child.exitCode !== null || child.signalCode !== null) return done()
    child.once('exit', done)
    if (!child.kill()) done()
  })))
  if (started) postgres('pg_ctl', ['-D', 'data', '-w', '-m', 'fast', 'stop'])
  if (ownsSession) for (const path of [credentials, stop]) if (existsSync(path)) unlinkSync(path)
  if (!code) rmSync(work, { recursive: true, force: true, maxRetries: 5 })
  process.exit(code)
}
async function sql(database, statement) {
  const client = new pg.Client({ host, port, user: 'postgres', password: dbPassword, database })
  await client.connect()
  try { await client.query(statement) } finally { await client.end() }
}
async function init() {
  const migrations = readFileSync(join(root, 'scripts/migrate-deployment.sh'), 'utf8').split('\n')
  for (const service of ['user', 'event', 'booking']) {
    const database = 'sim_' + service
    await sql('postgres', 'CREATE DATABASE ' + database)
    const files = migrations.find(line => line.startsWith('for file in ' + service + '-service/')).split(';')[0].split(' ').slice(3)
    if (service !== 'user') files.unshift('deployment/bootstrap/' + service + '-base.sql')
    if (service === 'event') files.push('event-service/demo/seed.sql')
    for (const file of files) await sql(database, readFileSync(join(root, file), 'utf8'))
    // Only the disposable database created above may default new events to DEMO.
    if (service === 'event') await sql(database, "ALTER TABLE events ALTER COLUMN dataset SET DEFAULT 'DEMO'")
  }
}
async function waitUntil(check, seconds = 180) {
  const end = Date.now() + seconds * 1000
  do {
    if (await check()) return
    await delay(1500)
  } while (Date.now() < end)
  throw new Error('Timed out waiting for demo service')
}
async function runSuite(script, flag) {
  await new Promise((resolve, reject) => {
    const child = spawn(process.execPath, [join(here, script), flag], {
      cwd: root, env, windowsHide: true, stdio: 'inherit', timeout: 12 * 60_000,
    })
    children.push(child)
    child.once('error', reject)
    child.once('exit', (code, signal) => {
      if (code === 0) resolve()
      else reject(new Error(script + ' stopped: ' + (signal ?? code)))
    })
  })
}
async function main() {
  // Oracle's Windows PATH shim spawns a second process. Own the actual JVM
  // so stopping the demo also releases its ports and file handles.
  const javaHome = spawnSync('java', ['-XshowSettings:properties', '-version'],
    { env, encoding: 'utf8', windowsHide: true }).stderr?.match(/java\.home = (.+)/)?.[1]?.trim()
  if (!javaHome) throw new Error('Cannot locate Java runtime')
  for (const p of [port, ...ports, webPort, smtpPort]) {
    await new Promise((ok, fail) => {
      const probe = createServer()
      probe.once('error', fail)
      probe.listen(p, host, () => probe.close(ok))
    })
  }
  const jars = services.map(service => {
    const target = join(root, service, 'target')
    const jars = readdirSync(target).filter(name => name.endsWith('.jar'))
    if (jars.length !== 1) throw new Error('Build a single executable jar for ' + service)
    return join(target, jars[0])
  })
  const vite = join(root, 'frontend/node_modules/vite/bin/vite.js')
  if (!existsSync(vite)) throw new Error('Install frontend dependencies first')
  console.log('Demo logs:', work)
  writeFileSync(join(work, 'pw'), dbPassword + '\n', { mode: 0o600 })
  postgres('initdb', ['-D', 'data', '--encoding=UTF8', '--locale=C', '-U', 'postgres', '-A', 'scram-sha-256', '--pwfile=pw'])
  unlinkSync(join(work, 'pw'))
  postgres('pg_ctl', ['-D', 'data', '-l', 'postgres.log', '-o', '-h ' + host + ' -p ' + port, '-w', 'start'])
  started = true
  await init()
  smtp.listen(smtpPort, host)
  if (existsSync(stop)) unlinkSync(stop)
  ownsSession = true
  setInterval(() => { if (existsSync(stop)) shutdown(runTests ? 1 : 0) }, 1000)
  const common = {
    SERVER_ADDRESS: host, EUREKA_SERVER_URL: discovery + 'eureka/', SMTP_PORT: String(smtpPort),
    EUREKA_INSTANCE_IP_ADDRESS: host, EUREKA_INSTANCE_PREFER_IP_ADDRESS: 'true',
    APP_CORS_ALLOWED_ORIGINS: origin, EVENTPASS_WEB_URL: origin, SMTP_HOST: host,
    EVENTPASS_INVENTORY_KEY: secret(), SPRING_JPA_HIBERNATE_DDL_AUTO: 'validate',
    SPRING_JPA_SHOW_SQL: 'false', SPRING_DATASOURCE_USERNAME: 'postgres', SPRING_DATASOURCE_PASSWORD: dbPassword,
  }
  const gateway = apiOrigin + '/api/'
  const ready = url => fetch(url, {signal: AbortSignal.timeout(3000)}).then(r => r.ok).catch(() => false)
  for (const [index, service] of services.entries()) {
    const options = { ...common, PORT: String(ports[index]), SPRING_DATASOURCE_URL: 'jdbc:postgresql://' + host + ':' + port + '/sim_' + service.split('-')[0] }
    if (service === 'user-service') Object.assign(options, {
      EVENTPASS_ADMIN_USERNAME: 'simadmin', EVENTPASS_ADMIN_PASSWORD: adminPassword,
      EVENTPASS_ADMIN_EMAIL: 'simadmin@example.test', EVENTPASS_JWT_SECRET: randomBytes(32).toString('base64'),
    })
    if (service === 'booking-service') Object.assign(options, {
      SPRING_PROFILES_ACTIVE: 'payment-demo', EVENTPASS_SIMULATOR_ENABLED: 'true',
      EVENTPASS_CHECKOUT_ENABLED: 'false', EVENTPASS_TICKET_MAIL_ENABLED: 'true',
    })
    start(service, join(javaHome, 'bin/java.exe'), ['-Xmx320m', '-jar', jars[index]], options)
    if (!index) await waitUntil(() => ready(discovery))
  }
  await waitUntil(() => ready(gateway + 'events'))
  // Event can register before User or Booking. Retry only read-only readiness
  // checks and the temporary admin login, never the buyer registration.
  await waitUntil(async () => {
    try {
      const login = await fetch(gateway + 'users/login', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ username: 'simadmin', password: adminPassword }),
        signal: AbortSignal.timeout(5000),
      })
      if (!login.ok) return false
      const { token } = await login.json()
      const orders = await fetch(gateway + 'bookings/admin/orders', {
        headers: { Authorization: 'Bearer ' + token }, signal: AbortSignal.timeout(5000),
      })
      return orders.ok
    } catch { return false }
  })
  const post = async (path, body) => {
    const res = await fetch(gateway + 'users/' + path, {method: 'POST', headers: {'Content-Type':'application/json'}, body: JSON.stringify(body)})
    if (!res.ok) throw new Error(path + ' HTTP ' + res.status)
  }
  await waitUntil(() => ready(gateway + 'events/branding'))
  async function registerBuyer(username, password) {
    const email = username + '@example.test'
    await post('register', { username, email, password })
    await waitUntil(() => mail.has(email), 30)
    const token = mail.get(email).match(/#token=([^\s]+)/)?.[1]
    if (!token) throw new Error('Verification email missing token')
    await post('verify-email', { token })
    return username + ' ' + password
  }
  const accounts = ['simadmin ' + adminPassword, await registerBuyer('simbuyer', buyerPassword)]
  if (acceptance) accounts.push(await registerBuyer('simother', secret()))
  start('frontend', process.execPath, [vite, '--host', host, '--strictPort', '--port', String(webPort)],
    { VITE_API_BASE_URL: apiOrigin, VITE_PAYMENT_SIMULATOR: 'true', VITE_GOOGLE_CLIENT_ID: '' }, join(root, 'frontend'))
  await waitUntil(() => ready(origin))
  writeFileSync(credentials, accounts.join('\n') + '\n', { mode: 0o600 })
  console.log('Demo ready', origin, 'Local credentials:', credentials)
  if (runTests) {
    await runSuite('acceptance.mjs', '--regression')
    await runSuite('check.mjs', '--acceptance')
    await shutdown(0)
  }
}
process.on('SIGINT', () => shutdown(runTests ? 1 : 0))
process.on('SIGTERM', () => shutdown(runTests ? 1 : 0))
smtp.on('error', () => shutdown(1, 'SMTP'))
main().catch(error => shutdown(1, error.message))
