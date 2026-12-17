param(
  [string]$BaseUrl='http://localhost:18085',
  [string]$Token=$env:TICKET_INTERNAL_API_TOKEN
)
$ErrorActionPreference='Stop'
if (([uri]$BaseUrl).Host -notin @('localhost','127.0.0.1')) { throw 'This smoke is restricted to local test services.' }
if ([string]::IsNullOrWhiteSpace($Token)) { throw 'TICKET_INTERNAL_API_TOKEN is required.' }
$suffix=[guid]::NewGuid().ToString('N')
$paymentId="local-cancel-first-$suffix"
$id=[DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
$headers=@{'X-Internal-Service-Token'=$Token;'X-Trace-Id'="local-$suffix"}
$cancel=Invoke-RestMethod -Method Post -Uri "$BaseUrl/internal/tickets/by-payment/$paymentId/cancel" -Headers $headers -ContentType application/json -Body (@{eventId="cancel-$suffix";reason='Local cancellation-before-issuance regression'}|ConvertTo-Json)
if($cancel.status -ne 'NOT_ISSUED') {throw 'Unexpected preissuance cancellation response.'}
$body=@{eventId="issue-$suffix";paymentRequestId=$paymentId;reservationId=$id;paymentId=$id;userId=$id;gameId=$id;seatId=$id;reservationStatus='CONFIRMED';paymentStatus='SUCCESS';deliveryMethod='MOBILE_QR';bookingChannel='ONLINE';bookingAudienceType='GENERAL'}|ConvertTo-Json
$result=Invoke-RestMethod -Method Post -Uri "$BaseUrl/internal/tickets/issue" -Headers $headers -ContentType application/json -Body $body
if($result.status -ne 'NOT_ISSUED' -or $result.ignoredReason -ne 'CANCELLED_BEFORE_ISSUANCE' -or $null -ne $result.ticketId){throw 'Late issuance was not blocked.'}
Write-Host 'PASS cancellation before issuance blocks a late confirmed snapshot. Only a local-prefixed cancellation tombstone was retained.'
