#requires -Version 7.0
# Only run against the isolated local stack and eventpass-test-postgres.
param([Parameter(Mandatory)][pscredential]$TestAdmin)
$ErrorActionPreference = 'Stop'
if ((docker port eventpass-test-postgres 5432) -ne '127.0.0.1:55432') { throw 'Expected isolated PostgreSQL on 55432' }
function Api($method, $path, $status, $token, $body) {
    $args = @{Uri="http://127.0.0.1:8080/api/$path";Method=$method;TimeoutSec=30;SkipHttpErrorCheck=$true}
    if ($token) { $args.Headers=@{Authorization="Bearer $token"} }
    if ($body) { $args.ContentType='application/json'; $args.Body=ConvertTo-Json $body -Depth 8 }
    $response=Invoke-WebRequest @args
    if ($response.StatusCode -ne $status) { throw "$method $path expected $status, got $($response.StatusCode)" }
    if ($response.Content) { return $response.Content | ConvertFrom-Json }
}
$admin=Api POST users/login 200 $null @{username=$TestAdmin.UserName;password=$TestAdmin.GetNetworkCredential().Password}
$event=Api POST events 201 $admin.token @{
    title="8.2 test $([guid]::NewGuid())";location='Test';eventDate='2030-12-31T12:00:00';
    salesStartAt=[DateTimeOffset]::UtcNow.AddMinutes(-1).ToString('o');salesEndAt=[DateTimeOffset]::UtcNow.AddHours(1).ToString('o');
    ticketCategories=@(@{name='Last tickets';price=10000;totalQuantity=10})
}
$buyers=foreach ($n in 1..20) {
    $name='race82'+[guid]::NewGuid().ToString('N')
    $password=[guid]::NewGuid().ToString('N')
    $user=Api POST users/register 201 $null @{username=$name;password=$password;email="$name@example.test"}
    $auth=Api POST users/login 200 $null @{username=$name;password=$password}
    $id=[guid]$user.id
    $seed=docker exec eventpass-test-postgres psql -U postgres -d db_user -c "UPDATE users SET email_verified=true WHERE id='$id' AND email LIKE 'race82%@example.test'"
    if ($seed -ne 'UPDATE 1') { throw 'Verification fixture mismatch' }
    @{id=$id;token=$auth.token}
}
$eventId=$event.id
$categoryId=$event.ticketCategories[0].id
$results=$buyers | ForEach-Object -ThrottleLimit 20 -Parallel {
    $body=@{userId=$_.id;eventId=$using:eventId;contactName='Khach Thu';contactPhone='0901234567';items=@(@{ticketCategoryId=$using:categoryId;quantity=1})} | ConvertTo-Json -Depth 6
    $response=Invoke-WebRequest -Uri 'http://127.0.0.1:8080/api/bookings' -Method POST -Headers @{Authorization="Bearer $($_.token)"} -ContentType 'application/json' -Body $body -TimeoutSec 60 -SkipHttpErrorCheck
    [int]$response.StatusCode
}
$success=@($results | Where-Object {$_ -eq 201}).Count
$refused=@($results | Where-Object {$_ -eq 400}).Count
if ($success -ne 10 -or $refused -ne 10) { throw "Expected 10 accepted, 10 out-of-stock; got $($results -join ',')" }
$detail=Api GET "events/$eventId" 200 $null $null
if ($detail.ticketCategories[0].availableQuantity -ne 0) { throw 'Inventory did not reach zero' }
Write-Output 'PASS: 20 concurrent Gateway requests for 10 tickets: 10 accepted, 10 refused, zero available.'
