@echo off
setlocal
cd /d "%~dp0" || goto failed
where java >nul 2>&1 || goto requirements
where javac >nul 2>&1 || goto requirements
where npm.cmd >nul 2>&1 || goto requirements
node -e "const [a,b]=process.versions.node.split('.').map(Number);process.exit(a>22||(a===22&&b>=13)?0:1)" || goto requirements
for %%M in (eureka-server user-service event-service booking-service api-gateway) do (
  echo Building %%M...
  pushd "%%M" || goto failed
  call mvnw.cmd package -DskipTests
  if errorlevel 1 goto failed
  popd
)
if not exist "frontend\node_modules\vite\bin\vite.js" (
  call npm.cmd --prefix frontend ci
  if errorlevel 1 goto failed
)
if not exist "scripts\payment-demo\node_modules\@embedded-postgres\windows-x64\native\bin\pg_ctl.exe" (
  call npm.cmd --prefix scripts/payment-demo ci --ignore-scripts
  if errorlevel 1 goto failed
)
echo Starting EventPass DEMO. Keep this window open.
node scripts/payment-demo/start.mjs --public-events --parallel --open
if errorlevel 1 goto failed
exit /b 0
:requirements
echo Install JDK 17 or 21 and Node.js 22.13+ with npm, then try again.
:failed
echo Demo failed. Check the first error above.
pause
exit /b 1
