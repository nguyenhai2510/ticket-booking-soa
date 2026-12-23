// Windows x64. Run in a fresh checkout; npm ci replaces installed dependencies.
import { spawnSync } from 'node:child_process'
import { resolve } from 'node:path'

const root = resolve(import.meta.dirname, '../..')
const [major, minor] = process.versions.node.split('.').map(Number)
if (process.platform !== 'win32' || process.arch !== 'x64' || major < 22 || (major === 22 && minor < 13)) {
  throw new Error('Use Windows x64 with Node.js 22.13 or newer')
}
function run(directory, command, args) {
  console.log('Running', directory, command, ...args)
  const result = spawnSync(command, args, {
    cwd: resolve(root, directory), windowsHide: true, stdio: 'inherit',
  })
  if (result.error) throw result.error
  if (result.status !== 0) process.exit(result.status ?? 1)
}
run('.', 'java.exe', ['-version'])
for (const service of ['eureka-server', 'user-service', 'event-service', 'booking-service', 'api-gateway']) {
  run(service, 'cmd.exe', ['/d', '/c', 'mvnw.cmd', '-q', 'package', '-DskipTests'])
}
run('frontend', 'cmd.exe', ['/d', '/c', 'npm.cmd', 'ci'])
run('scripts/payment-demo', 'cmd.exe', ['/d', '/c', 'npm.cmd', 'ci', '--ignore-scripts'])
run('.', process.execPath, ['scripts/payment-demo/start.mjs', '--run-tests'])
console.log('PASS Sprint 12.2 simulator suites and shutdown')
