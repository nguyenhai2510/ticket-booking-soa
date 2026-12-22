# Requires Docker and local <prefix>-{eureka-server,api-gateway,user-service,event-service,booking-service} images.
param([string]$ImagePrefix = 'ticket-booking-soa', [switch]$DatabaseOnly)
$ErrorActionPreference = 'Stop'
$network = 'ep114-' + [guid]::NewGuid().ToString('N').Substring(0,12)
$containers = @()
$password = [guid]::NewGuid().ToString('N')
$webhook = [guid]::NewGuid().ToString("N")
$admin = 'Drill-' + [guid]::NewGuid().ToString('N')
$inventory = [guid]::NewGuid().ToString('N')
$jwt = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes([guid]::NewGuid().ToString('N')))
function Invoke-DrillDocker {
    & docker @args
    if ($LASTEXITCODE -ne 0) { throw "Docker failed at $($args[0])" }
}
function Start-DrillContainer($name, $image, $settings) {
    $id = Invoke-DrillDocker run -d --network $network --hostname $name --network-alias $name @settings $image
    $script:containers += $id
    return $id
}
Push-Location (Join-Path $PSScriptRoot '..')
try {
    $null = Invoke-DrillDocker network create --internal $network
    $db = @('-e',"POSTGRES_PASSWORD=$password",'-e',"PGPASSWORD=$password",'-e','PGUSER=postgres')
    $source = Start-DrillContainer drill-source postgres:15-alpine $db
    $target = Start-DrillContainer drill-target postgres:15-alpine $db
    foreach ($id in $source,$target) {
        for ($i=0; $i -lt 40; $i++) {
            docker exec $id pg_isready -h 127.0.0.1 -U postgres *> $null
            if (!$LASTEXITCODE) { break }
            Start-Sleep 1
        }
        if ($LASTEXITCODE) { throw 'Postgres unavailable' }
    }
    # Copy only migrations and fixtures, never the repository's env files.
    $paths = @('scripts','deployment/bootstrap','event-service/demo','event-service/migrations',
        'booking-service/migrations','user-service/src/main/resources/db/migration')
    foreach ($path in $paths) {
        Invoke-DrillDocker exec $source mkdir -p "/workspace/$path"
        Invoke-DrillDocker cp "$path/." "${source}:/workspace/$path"
    }
    $clock = [Diagnostics.Stopwatch]::StartNew()
    Invoke-DrillDocker exec -e PGHOST=drill-source $source sh /workspace/scripts/tests/recovery.sh
    if (!$DatabaseOnly) {
        $null = Start-DrillContainer eureka-server "$ImagePrefix-eureka-server" @('-e','JAVA_TOOL_OPTIONS=-Xmx200m')
        $common = @('-e','EUREKA_SERVER_URL=http://eureka-server:8761/eureka/','-e','JAVA_TOOL_OPTIONS=-Xmx350m')
        $null = Start-DrillContainer api-gateway "$ImagePrefix-api-gateway" $common
        foreach ($service in 'user','event','booking') {
            $options = $common + @('-e',"SPRING_DATASOURCE_URL=jdbc:postgresql://drill-target:5432/restore_$service",
                '-e','SPRING_DATASOURCE_USERNAME=postgres','-e',"SPRING_DATASOURCE_PASSWORD=$password",
                '-e','SPRING_JPA_HIBERNATE_DDL_AUTO=validate','-e',"EVENTPASS_INVENTORY_KEY=$inventory",
                '-e','EVENTPASS_CHECKOUT_ENABLED=false','-e','EVENTPASS_TICKET_MAIL_ENABLED=false',
                '-e','SMTP_HOST=mail.invalid','-e','EVENTPASS_WEB_URL=https://example.test')
            if ($service -eq 'booking') {
                $options += @('-e',"EVENTPASS_SEPAY_API_KEY=$webhook",'-e','EVENTPASS_SEPAY_BANK=DRILL','-e','EVENTPASS_SEPAY_ACCOUNT=TEST')
            }
            if ($service -eq 'user') {
                $options += @('-e',"EVENTPASS_JWT_SECRET=$jwt",'-e','EVENTPASS_ADMIN_USERNAME=drilladmin',
                    '-e','EVENTPASS_ADMIN_EMAIL=admin@example.test','-e',"EVENTPASS_ADMIN_PASSWORD=$admin")
            }
            $null = Start-DrillContainer "$service-service" "$ImagePrefix-$service-service" $options
        }
        Invoke-DrillDocker run --rm --network $network -e "DRILL_PASSWORD=$admin" -e "DRILL_WEBHOOK=$webhook" --mount "type=bind,source=$PSScriptRoot/tests,target=/tests,readonly" node:22-alpine node /tests/recovery.mjs
    }
    Write-Output "Elapsed including fixtures and eight backups: $($clock.Elapsed.TotalSeconds) seconds"
} finally {
    if ($containers.Count) { docker rm -fv @containers | Out-Null }
    docker network rm $network | Out-Null
    Pop-Location
}
