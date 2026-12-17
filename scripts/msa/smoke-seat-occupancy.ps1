param([string]$BaseUrl='http://localhost:18080', [string]$Password='password')
$ErrorActionPreference='Stop'
if (([uri]$BaseUrl).Host -notin @('localhost','127.0.0.1')) {throw 'Local simulation only.'}
function Login([string]$Email) {
  $login=Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/v1/auth/login" -ContentType application/json -Body (@{email=$Email;password=$Password}|ConvertTo-Json)
  return @{Authorization="Bearer $($login.accessToken)";Origin=$BaseUrl}
}
$owner=Login 'sim-browser@example.com'
$peer=Login 'sim-resale-user@example.com'
$games=Invoke-RestMethod -Uri "$BaseUrl/api/v1/games"
$game=$games.games|Where-Object{$_.statusReason -eq 'Local operations validation scenario' -and [DateTimeOffset]$_.startsAt -gt [DateTimeOffset]::UtcNow}|Select-Object -First 1
if(-not $game){throw 'A future local simulation fixture is required.'}
$gameId=[long]$game.gameId
$list=Invoke-RestMethod -Uri "$BaseUrl/api/v1/games/$gameId/seats" -Headers $owner
$seat=$list.seats|Where-Object status -eq AVAILABLE|Select-Object -First 1
if(-not $seat){throw 'No free simulation seat.'}
$reservationId=$null;$queueToken=$null
try {
  $queue=Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/v1/queue/token" -Headers $owner -ContentType application/json -Body (@{gameId=$gameId}|ConvertTo-Json)
  $queueToken=$queue.queueToken
  if($queue.queuePosition -ne 0){throw 'Simulation queue is busy.'}
  $holdHeaders=$owner.Clone();$holdHeaders['X-Queue-Token']=$queueToken
  $held=Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/v1/reservations/hold/batch" -Headers $holdHeaders -ContentType application/json -Body (@{gameId=$gameId;seatIds=@($seat.seatId);ticketType='ADULT';deliveryMethod='MOBILE_QR'}|ConvertTo-Json)
  $reservationId=$held.holds[0].reservationId
  $ownSeats=Invoke-RestMethod -Uri "$BaseUrl/api/v1/games/$gameId/seats" -Headers $owner
  $mine=$ownSeats.seats|Where-Object seatId -eq $seat.seatId
  if($mine.status -ne 'HELD' -or -not $mine.heldByMe -or $mine.holdReservationId -ne $reservationId){throw 'Owner occupancy projection is stale.'}
  $peerSeats=Invoke-RestMethod -Uri "$BaseUrl/api/v1/games/$gameId/seats" -Headers $peer
  $theirs=$peerSeats.seats|Where-Object seatId -eq $seat.seatId
  if($theirs.status -ne 'HELD' -or $theirs.heldByMe -or $null -ne $theirs.holdReservationId -or $null -ne $theirs.holdExpiresAt){throw 'Peer occupancy is stale or leaks private hold information.'}
} finally {
  if($reservationId){$null=Invoke-RestMethod -Method Delete -Uri "$BaseUrl/api/v1/reservations/$reservationId/hold" -Headers $owner}
  if($queueToken){$headers=$owner.Clone();$headers['X-Queue-Session']=$queueToken;$null=Invoke-RestMethod -Method Delete -Uri "$BaseUrl/api/v1/queue/session?gameId=$gameId" -Headers $headers}
}
$after=Invoke-RestMethod -Uri "$BaseUrl/api/v1/games/$gameId/seats" -Headers $owner
if(($after.seats|Where-Object seatId -eq $seat.seatId).status -ne 'AVAILABLE'){throw 'Released test hold is still visible.'}
Write-Host 'PASS owner/peer occupancy and hold privacy, followed by release. No payment or PG call was created.'
