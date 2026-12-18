#requires -Version 7.0
# Run only with the isolated EventPass test stack and local SMTP sink.
param([Parameter(Mandatory)][pscredential]$TestAdmin)
$ErrorActionPreference = 'Stop'
$portMapping = docker port eventpass-test-postgres 5432
if ($portMapping -ne '127.0.0.1:55432') { throw 'Expected isolated PostgreSQL on 55432' }
function Invoke-AccessCheck($port,$method,$path,$expected,$token=$null,$payload=$null) {
    $config = @{Uri="http://127.0.0.1:$port/api/$path"; Method=$method; TimeoutSec=15; SkipHttpErrorCheck=$true}
    if ($token) { $config.Headers = @{Authorization="Bearer $token"} }
    if ($payload) { $config.ContentType='application/json'; $config.Body=ConvertTo-Json $payload -Depth 8 }
    $response = Invoke-WebRequest @config
    if ($response.StatusCode -ne $expected) { throw "$port $method $path expected $expected got $($response.StatusCode)" }
    Write-Host "$port $method $path $expected"
    if ($response.Content) { return ($response.Content | ConvertFrom-Json) }
}
$admin = Invoke-AccessCheck 8080 POST users/login 200 $null @{username=$TestAdmin.UserName;password=$TestAdmin.GetNetworkCredential().Password}
if ($admin.role -ne 'ADMIN') {throw 'Test admin required'}
$root = $admin.token
$buyers = foreach ($index in 1,2) {
    $name = 'buyer'+[guid]::NewGuid().ToString('N')
    $login = @{username=$name;password=[guid]::NewGuid().ToString('N')}
    $buyer = Invoke-AccessCheck 8080 POST users/register 201 $null ($login + @{email="$name@example.test";role='ADMIN'})
    if ($buyer.role -ne 'USER') {throw 'Registration must ignore role'}
    Invoke-AccessCheck 8080 POST users/login 200 $null $login
}
$a,$b=$buyers
$target="users/$($b.id)"
foreach ($port in 8080,8081) {
    $null=Invoke-AccessCheck $port GET users/me 401 'invalid'
    $null=Invoke-AccessCheck $port PUT $target 403 $a.token @{role='ADMIN'}
}
foreach ($port in 8080,8082) {
    $null=Invoke-AccessCheck $port POST events 401 $null @{title='Anonymous'}
    $null=Invoke-AccessCheck $port POST events 403 $a.token @{title='Forbidden'}
}
$null=Invoke-AccessCheck 8082 POST inventory/reserve 403 $root @{items=@()}
$null=Invoke-AccessCheck 8080 POST inventory/reserve 404 $root @{items=@()}
$event=Invoke-AccessCheck 8080 POST events 201 $root @{
    title="QA $name";location='Test';eventDate='2030-12-31T12:00:00';
    salesStartAt=[DateTimeOffset]::UtcNow.AddMinutes(-5).ToString('o');salesEndAt=[DateTimeOffset]::UtcNow.AddHours(1).ToString('o')
    ticketCategories=@(@{name='QA';price=10000;totalQuantity=5;availableQuantity=5})
}
$detail=Invoke-AccessCheck 8080 GET "events/$($event.id)" 200
if ($detail.title -ne $event.title) {throw 'Wrong event detail'}
$order=@{userId=$a.id;eventId=$event.id;contactName='Khach Thu';contactPhone='0901234567';items=@(@{ticketCategoryId=$event.ticketCategories[0].id;quantity=1})}
$null=Invoke-AccessCheck 8080 POST bookings 403 $a.token $order
# Seed verification only for the new test buyer. Email delivery has a separate GreenMail suite.
$id=[guid]$a.id
$seed=docker exec eventpass-test-postgres psql -U postgres -d db_user -c "UPDATE users SET email_verified=true WHERE id='$id' AND email LIKE '%@example.test'"
if ($seed -ne 'UPDATE 1') {throw 'Fixture mismatch'}
$booking=Invoke-AccessCheck 8080 POST bookings 201 $a.token $order
if ($booking.status -ne 'RESERVED') {throw 'Reservation failed'}
$path="bookings/$($booking.id)"
foreach ($port in 8080,8083) {
    $null=Invoke-AccessCheck $port GET $path 401
    $null=Invoke-AccessCheck $port GET $path 401 'invalid'
    $null=Invoke-AccessCheck $port GET $path 404 $b.token
    $null=Invoke-AccessCheck $port POST "$path/cancel" 404 $b.token
    $null=Invoke-AccessCheck $port POST "$path/confirm-payment" 403 $a.token
    $null=Invoke-AccessCheck $port POST "$path/confirm-payment" 403 $a.token @{paymentMethod="MOCK"}
    $null=Invoke-AccessCheck $port GET $path 200 $root
}
$current=Invoke-AccessCheck 8080 GET $path 200 $a.token
if ($current.status -ne 'RESERVED') {throw 'Unexpected order change'}
$null=Invoke-AccessCheck 8080 POST "$path/cancel" 200 $a.token
$detail=Invoke-AccessCheck 8080 GET "events/$($event.id)" 200
if ($detail.ticketCategories[0].availableQuantity -ne 5) {throw 'Stock not restored'}
$null=Invoke-AccessCheck 8080 GET "$target/access-history" 403 $a.token
$null=Invoke-AccessCheck 8080 PUT $target 200 $root @{locked=$true}
foreach ($port in 8080,8081) {
    $null=Invoke-AccessCheck $port GET users/me 401 $b.token
    $null=Invoke-AccessCheck $port POST users/login 401 $null $login
}
$null=Invoke-AccessCheck 8082 POST events 401 $b.token @{title='Locked'}
$null=Invoke-AccessCheck 8083 GET $path 401 $b.token
$null=Invoke-AccessCheck 8080 PUT $target 200 $root @{locked=$false;role='ADMIN'}
$null=Invoke-AccessCheck 8080 GET users/me 401 $b.token
$promoted=Invoke-AccessCheck 8080 POST users/login 200 $null $login
if ($promoted.role -ne 'ADMIN') {throw 'Role not applied'}
$null=Invoke-AccessCheck 8080 PUT $target 200 $root @{role='USER'}
$null=Invoke-AccessCheck 8080 GET users/me 401 $promoted.token
$history=Invoke-AccessCheck 8080 GET "$target/access-history" 200 $root
if ($history.Count -ne 3 -or $history[0].actor -ne $admin.id -or !$history[2].new_locked -or $history[0].new_role -ne 'USER') {throw 'Audit mismatch'}
Write-Host 'PASS'
