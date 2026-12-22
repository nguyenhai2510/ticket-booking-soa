$ErrorActionPreference = 'Stop'
$taskName = 'eventpass-migration-test-' + [guid]::NewGuid().ToString('N').Substring(0, 12)
$taskRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$created = $false

function Invoke-CheckedDocker([string[]]$Arguments, [bool]$ExpectSuccess = $true) {
    $output = & docker @Arguments 2>&1
    $code = $LASTEXITCODE
    if (($code -eq 0) -ne $ExpectSuccess) {
        throw "Unexpected Docker exit $code for $($Arguments[0]); output: $($output -join "`n")"
    }
    return ($output -join "`n")
}

try {
    $null = Invoke-CheckedDocker @('run', '-d', '--name', $taskName, '-e', 'POSTGRES_PASSWORD=local-test-only',
        '--mount', "type=bind,source=$taskRoot,target=/workspace,readonly", 'postgres:15-alpine')
    $created = $true
    $ready = $false
    for ($attempt = 0; $attempt -lt 30; $attempt++) {
        & docker exec $taskName pg_isready -U postgres *> $null
        if ($LASTEXITCODE -eq 0) { $ready = $true; break }
        Start-Sleep -Seconds 1
    }
    if (-not $ready) { throw 'PostgreSQL test container did not become ready' }
    foreach ($database in @('test_user', 'test_event', 'test_booking')) {
        $null = Invoke-CheckedDocker @('exec', $taskName, 'createdb', '-U', 'postgres', $database)
    }
    $taskEnv = @('-e', 'PGPASSWORD=local-test-only', '-e', 'EVENTPASS_USER_DSN=postgresql://postgres@127.0.0.1/test_user',
        '-e', 'EVENTPASS_EVENT_DSN=postgresql://postgres@127.0.0.1/test_event', '-e', 'EVENTPASS_BOOKING_DSN=postgresql://postgres@127.0.0.1/test_booking')
    $migration = @('exec') + $taskEnv + @($taskName, 'sh', '/workspace/scripts/migrate-deployment.sh')
    $null = Invoke-CheckedDocker ($migration + 'fresh')
    $null = Invoke-CheckedDocker ($migration + 'upgrade')
    $freshFailure = Invoke-CheckedDocker ($migration + 'fresh') $false
    if ($freshFailure -notmatch 'Fresh mode requires an empty schema') { throw 'Fresh mode failed for the wrong reason' }
    $insert = "INSERT INTO bookings (id,user_id,event_id,status,total_amount,booking_time) VALUES ('00000000-0000-4000-8000-000000000001','00000000-0000-4000-8000-000000000002','00000000-0000-4000-8000-000000000003','RESERVED',1,now())"
    $null = Invoke-CheckedDocker @('exec', $taskName, 'psql', '-U', 'postgres', '-d', 'test_booking', '-v', 'ON_ERROR_STOP=1', '-c', $insert)
    $upgradeFailure = Invoke-CheckedDocker ($migration + 'upgrade') $false
    if ($upgradeFailure -notmatch 'open bookings require reconciliation') { throw 'Upgrade preflight failed for the wrong reason' }
    $count = Invoke-CheckedDocker @('exec', $taskName, 'psql', '-U', 'postgres', '-d', 'test_booking', '-tAc', "SELECT count(*) FROM bookings WHERE id='00000000-0000-4000-8000-000000000001'")
    if ($count.Trim() -ne '1') { throw 'Preflight did not preserve the test booking' }
    Write-Output 'PASS: fresh, repeat upgrade, nonempty fresh refusal, outstanding booking refusal and preservation.'
}
finally {
    if ($created) { & docker rm -f $taskName *> $null }
}
