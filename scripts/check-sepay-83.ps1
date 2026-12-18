#requires -Version 7.0
# Isolated local stack only. Never use real bank details or a real SePay key here.
# Start Booking with EVENTPASS_CHECKOUT_ENABLED=true and dummy SePay settings for this test.
param([Parameter(Mandatory)][pscredential]$TestAdmin)
$ErrorActionPreference='Stop'
if ((docker port eventpass-test-postgres 5432) -ne '127.0.0.1:55432') { throw 'Expected isolated PostgreSQL' }
function Api($method,$path,$status,$token,$body) {
    $args=@{Uri="http://127.0.0.1:8080/api/$path";Method=$method;SkipHttpErrorCheck=$true;TimeoutSec=30}
    if ($token) { $args.Headers=@{Authorization="Bearer $token"} }
    if ($body) { $args.ContentType='application/json';$args.Body=ConvertTo-Json $body -Depth 8 }
    $response=Invoke-WebRequest @args
    if ($response.StatusCode -ne $status) { throw "$method $path expected $status got $($response.StatusCode): $($response.Content)" }
    if ($response.Content) { return $response.Content | ConvertFrom-Json }
}
function Webhook($body,$header,$expected) {
    $response=Invoke-WebRequest -Uri 'http://127.0.0.1:8080/api/webhooks/sepay' -Method POST -Headers @{Authorization=$header} -ContentType 'application/json' -Body ($body|ConvertTo-Json) -SkipHttpErrorCheck -TimeoutSec 30
    if ($response.StatusCode -ne $expected) { throw "Webhook expected $expected got $($response.StatusCode)" }
}
$admin=Api POST 'users/login' 200 $null @{username=$TestAdmin.UserName;password=$TestAdmin.GetNetworkCredential().Password}
$name='sepay83'+[guid]::NewGuid().ToString('N')
$password=[guid]::NewGuid().ToString('N')
$user=Api POST 'users/register' 201 $null @{username=$name;password=$password;email="$name@example.test"}
$buyer=Api POST 'users/login' 200 $null @{username=$name;password=$password}
$userId=[guid]$user.id
$seed=docker exec eventpass-test-postgres psql -U postgres -d db_user -c "UPDATE users SET email_verified=true WHERE id='$userId' AND email LIKE 'sepay83%@example.test'"
if ($seed -ne 'UPDATE 1') { throw 'Test buyer fixture mismatch' }
function New-Order {
    $event=Api POST events 201 $admin.token @{
        title="sepay $([guid]::NewGuid())";location='Test';eventDate='2030-12-31T12:00:00';
        salesStartAt=[DateTimeOffset]::UtcNow.AddMinutes(-1).ToString('o');salesEndAt=[DateTimeOffset]::UtcNow.AddHours(1).ToString('o');
        ticketCategories=@(@{name='Test';price=10000;totalQuantity=2})
    }
    $order=Api POST bookings 201 $buyer.token @{userId=$userId;eventId=$event.id;contactName='Khach Thu';contactPhone='0901234567';items=@(@{ticketCategoryId=$event.ticketCategories[0].id;quantity=1})}
    return @{order=$order;event=$event}
}
function Payload($orderId,$id) {
    return @{id=$id;gateway='VPBank';transactionDate=[DateTimeOffset]::UtcNow.ToOffset([TimeSpan]::FromHours(7)).ToString('yyyy-MM-dd HH:mm:ss');accountNumber='123456';transferType='in';transferAmount=10000;content=('EP'+$orderId.Replace('-','').ToUpperInvariant())}
}
$test=New-Order
$id=[long](Get-Random -Minimum 10000000 -Maximum 2000000000)
$payload=Payload $test.order.id $id
$info=Api GET "bookings/$($test.order.id)/payment-info" 200 $buyer.token $null
if ($info.content -ne $payload.content -or $info.amount -ne 10000 -or $info.account -ne '123456') { throw 'Payment instructions mismatch' }
Webhook $payload 'Apikey wrong' 401
Webhook $payload 'Apikey local-webhook-test-key' 201
Webhook $payload 'Apikey local-webhook-test-key' 201
$paid=Api GET "bookings/$($test.order.id)" 200 $buyer.token $null
if ($paid.status -ne 'CONFIRMED') { throw 'Webhook did not confirm' }
$count=docker exec eventpass-test-postgres psql -U postgres -d db_booking -tAc "SELECT count(*) FROM sepay_transactions WHERE provider_id=$id AND outcome='MATCHED'"
if ($count.Trim() -ne '1') { throw 'Webhook duplicate count mismatch' }
$race=New-Order
$raceId=[long](Get-Random -Minimum 2000000000 -Maximum 2100000000)
$raceBody=Payload $race.order.id $raceId
$jobs=@(
    Start-ThreadJob -ArgumentList ($raceBody|ConvertTo-Json) -ScriptBlock { param($body) (Invoke-WebRequest 'http://127.0.0.1:8080/api/webhooks/sepay' -Method POST -Headers @{Authorization='Apikey local-webhook-test-key'} -ContentType 'application/json' -Body $body -SkipHttpErrorCheck).StatusCode }
    Start-ThreadJob -ArgumentList $race.order.id,$buyer.token -ScriptBlock { param($id,$token) (Invoke-WebRequest "http://127.0.0.1:8080/api/bookings/$id/cancel" -Method POST -Headers @{Authorization="Bearer $token"} -SkipHttpErrorCheck).StatusCode }
)
$results=$jobs | Wait-Job | Receive-Job
$jobs | Remove-Job
if (201 -notin $results) { throw 'Racing webhook did not complete' }
$status=(Api GET "bookings/$($race.order.id)" 200 $buyer.token $null).status
$outcome=docker exec eventpass-test-postgres psql -U postgres -d db_booking -tAc "SELECT outcome FROM sepay_transactions WHERE provider_id=$raceId"
if (($status -eq 'CONFIRMED' -and $outcome.Trim() -ne 'MATCHED') -or ($status -eq 'CANCELLED' -and $outcome.Trim() -ne 'REVIEW') -or $status -notin @('CONFIRMED','CANCELLED')) { throw 'Invalid webhook/cancel race result' }
$expired=New-Order
$expiredId=[guid]$expired.order.id
$changed=docker exec eventpass-test-postgres psql -U postgres -d db_booking -c "UPDATE bookings SET reserved_until=CURRENT_TIMESTAMP - interval '10 seconds' WHERE id='$expiredId' AND status='RESERVED'"
if ($changed -ne 'UPDATE 1') { throw 'Expiry fixture mismatch' }
$expiryTransaction=[long](Get-Random -Minimum 100000000 -Maximum 1999999999)
$expiryPayload=Payload $expired.order.id $expiryTransaction
$jobs=@(
    Start-ThreadJob -ArgumentList ($expiryPayload|ConvertTo-Json) -ScriptBlock { param($body) (Invoke-WebRequest 'http://127.0.0.1:8080/api/webhooks/sepay' -Method POST -Headers @{Authorization='Apikey local-webhook-test-key'} -ContentType 'application/json' -Body $body -SkipHttpErrorCheck).StatusCode }
    Start-ThreadJob -ArgumentList $expired.order.id,$buyer.token -ScriptBlock { param($id,$token) (Invoke-WebRequest "http://127.0.0.1:8080/api/bookings/$id" -Method GET -Headers @{Authorization="Bearer $token"} -SkipHttpErrorCheck).StatusCode }
)
$results=$jobs | Wait-Job | Receive-Job
$jobs | Remove-Job
if (201 -notin $results -or 200 -notin $results) { throw "Expiry race failed: $results" }
$state=(Api GET "bookings/$($expired.order.id)" 200 $buyer.token $null).status
$outcome=docker exec eventpass-test-postgres psql -U postgres -d db_booking -tAc "SELECT outcome FROM sepay_transactions WHERE provider_id=$expiryTransaction"
$stock=Api GET "events/$($expired.event.id)" 200 $null $null
if ($state -ne 'CANCELLED' -or $outcome.Trim() -ne 'REVIEW' -or $stock.ticketCategories[0].availableQuantity -ne 2) { throw 'Invalid webhook/expiry race result' }
Write-Output 'PASS: payment instructions, webhook authentication, replay, webhook/cancel and webhook/expiry races via Gateway.'
