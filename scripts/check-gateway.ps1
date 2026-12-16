$ErrorActionPreference = 'Stop'
$deadline = (Get-Date).AddSeconds(90)
$expected = 'API-GATEWAY','BOOKING-SERVICE','EVENT-SERVICE','USER-SERVICE'
do {
    try {
        $registry = Invoke-RestMethod http://127.0.0.1:8761/eureka/apps -Headers @{Accept='application/json'} -TimeoutSec 5
        $up = $registry.applications.application.instance | Where-Object status -eq 'UP'
        $missing = $expected | Where-Object { $_ -notin $up.app }
        if ($missing) { throw "Waiting for $missing" }
        $result = Invoke-WebRequest http://127.0.0.1:8080/api/events -UseBasicParsing -TimeoutSec 5
        if ($result.StatusCode -ne 200 -or $result.Content -notmatch '^\s*\[') { throw 'Expected event array' }
        $events = $result.Content | ConvertFrom-Json
        $up | Select-Object app,status
        Write-Output "GET /api/events HTTP 200, events = $($events.Count)"
        return
    } catch {
        if ((Get-Date) -ge $deadline) { throw }
        Write-Verbose $_.Exception.Message
        Start-Sleep -Seconds 3
    }
} while ($true)
