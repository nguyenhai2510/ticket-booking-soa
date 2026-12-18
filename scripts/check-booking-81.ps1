#requires -Version 7.0
# Run only against the isolated local stack and eventpass-test-postgres on 55432.
param([Parameter(Mandatory)][pscredential]$TestAdmin)
$ErrorActionPreference = 'Stop'
if ((docker port eventpass-test-postgres 5432) -ne '127.0.0.1:55432') { throw 'Expected isolated PostgreSQL' }
function Call-Api($method, $path, $status, $token, $body) {
    $args = @{ Uri="http://127.0.0.1:8080/api/$path"; Method=$method; SkipHttpErrorCheck=$true; TimeoutSec=15 }
    if ($token) { $args.Headers = @{ Authorization="Bearer $token" } }
    if ($body) { $args.ContentType='application/json'; $args.Body=ConvertTo-Json $body -Depth 8 }
    $result = Invoke-WebRequest @args
    if ($result.StatusCode -ne $status) { throw "$method $path expected $status got $($result.StatusCode): $($result.Content)" }
    if ($result.Content) { return $result.Content | ConvertFrom-Json }
}
$admin = Call-Api POST 'users/login' 200 $null @{username=$TestAdmin.UserName;password=$TestAdmin.GetNetworkCredential().Password}
$name = 'book81' + [guid]::NewGuid().ToString('N')
$login = @{username=$name;password=[guid]::NewGuid().ToString('N')}
$user = Call-Api POST 'users/register' 201 $null ($login + @{email="$name@example.test"})
$loginResult = Call-Api POST 'users/login' 200 $null $login
$buyer = $loginResult.token
$id = [guid]$user.id
$seed = docker exec eventpass-test-postgres psql -U postgres -d db_user -c "UPDATE users SET email_verified=true WHERE id='$id' AND email LIKE '%@example.test'"
if ($seed -ne 'UPDATE 1') { throw 'Fixture mismatch' }
$open = [DateTimeOffset]::UtcNow.AddMinutes(-2).ToString('o')
$close = [DateTimeOffset]::UtcNow.AddHours(1).ToString('o')
$event = Call-Api POST 'events' 201 $admin.token @{
    title="8.1 $name"; location='Test'; eventDate='2030-12-31T12:00:00'; salesStartAt=$open; salesEndAt=$close; maxTicketsPerOrder=4
    ticketCategories=@(@{name='A';price=10000;totalQuantity=6}, @{name='B';price=20000;totalQuantity=4})
}
$a = ($event.ticketCategories | Where-Object name -eq 'A').id
$b = ($event.ticketCategories | Where-Object name -eq 'B').id
$order = @{userId=$id;eventId=$event.id;contactName='Khach Thu';contactPhone='0901234567';items=@(@{ticketCategoryId=$a;quantity=1},@{ticketCategoryId=$a;quantity=1},@{ticketCategoryId=$b;quantity=1})}
$tooMany = @{userId=$id;eventId=$event.id;contactName='Khach Thu';contactPhone='0901234567';items=@(@{ticketCategoryId=$a;quantity=3},@{ticketCategoryId=$b;quantity=2})}
$wrongCategory = @{userId=$id;eventId=$event.id;contactName='Khach Thu';contactPhone='0901234567';items=@(@{ticketCategoryId=[guid]::NewGuid();quantity=1})}
$null = Call-Api POST 'bookings' 400 $buyer $tooMany
$null = Call-Api POST 'bookings' 400 $buyer $wrongCategory
$closed = Call-Api POST 'events' 201 $admin.token @{
    title="Closed $name";location='Test';eventDate='2030-12-31T12:00:00';
    salesStartAt=[DateTimeOffset]::UtcNow.AddHours(-2).ToString('o');salesEndAt=[DateTimeOffset]::UtcNow.AddHours(-1).ToString('o');
    ticketCategories=@(@{name='C';price=10000;totalQuantity=3})
}
$closedOrder = @{userId=$id;eventId=$closed.id;contactName='Khach Thu';contactPhone='0901234567';items=@(@{ticketCategoryId=$closed.ticketCategories[0].id;quantity=1})}
$null = Call-Api POST 'bookings' 400 $buyer $closedOrder
$closedAgain = Call-Api GET "events/$($closed.id)" 200 $null $null
if ($closedAgain.ticketCategories[0].availableQuantity -ne 3) { throw 'Closed event stock changed' }
$unchanged = Call-Api GET "events/$($event.id)" 200 $null $null
if (($unchanged.ticketCategories | Where-Object id -eq $a).availableQuantity -ne 6 -or ($unchanged.ticketCategories | Where-Object id -eq $b).availableQuantity -ne 4) { throw 'Rejected orders changed inventory' }
$before = [DateTimeOffset]::UtcNow
$booking = Call-Api POST 'bookings' 201 $buyer $order
if ($booking.status -ne 'RESERVED' -or $booking.totalAmount -ne 40000 -or $booking.items.Count -ne 2) { throw 'Incorrect order or prices' }
$expiry = [DateTimeOffset]$booking.reservedUntil
if (($expiry - $before).TotalSeconds -lt 299 -or ($expiry - $before).TotalSeconds -gt 310) { throw 'Unexpected reservation deadline' }
$again = Call-Api GET "bookings/$($booking.id)" 200 $buyer $null
if ([DateTimeOffset]$again.reservedUntil -ne $expiry) { throw 'Deadline changed on read' }
$null = Call-Api POST 'bookings' 409 $buyer $order
$detail = Call-Api GET "events/$($event.id)" 200 $null $null
if (($detail.ticketCategories | Where-Object id -eq $a).availableQuantity -ne 4 -or ($detail.ticketCategories | Where-Object id -eq $b).availableQuantity -ne 3) { throw 'Incorrect inventory' }
$null = Call-Api POST "bookings/$($booking.id)/cancel" 200 $buyer $null
Write-Output 'PASS: sale window, limit, foreign category, server price, 5-minute deadline, duplicate order, multi-category inventory and cancellation.'
