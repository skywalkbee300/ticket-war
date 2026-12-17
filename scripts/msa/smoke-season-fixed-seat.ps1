$ErrorActionPreference = 'Stop'

$baseUrl = 'http://127.0.0.1:18084'
$token = (& docker exec ticket-war-reservation-service printenv RESERVATION_INTERNAL_API_TOKEN)
if ($LASTEXITCODE -ne 0 -or [string]::IsNullOrWhiteSpace($token)) {
  throw 'Start the local isolated reservation-service with its internal token configured.'
}
$tokenHeader = (& docker exec ticket-war-reservation-service printenv RESERVATION_INTERNAL_API_TOKEN_HEADER)
if ([string]::IsNullOrWhiteSpace($tokenHeader)) { $tokenHeader = 'X-Internal-Service-Token' }
$internal = @{ $tokenHeader = $token }

function Invoke-SeasonSmokeRequest($Path, $Body, $Headers, [int]$ExpectedStatus = 200) {
  try {
    $response = Invoke-WebRequest -Uri "$baseUrl$Path" -Method Post -Headers $Headers `
      -ContentType 'application/json; charset=utf-8' -Body ($Body | ConvertTo-Json -Depth 6 -Compress) `
      -UseBasicParsing -TimeoutSec 10
  } catch {
    if ($null -ne $_.Exception.Response -and [int]$_.Exception.Response.StatusCode -eq $ExpectedStatus) { return }
    throw
  }
  if ([int]$response.StatusCode -ne $ExpectedStatus) {
    throw "$Path returned $($response.StatusCode), expected $ExpectedStatus."
  }
  $response.Content | ConvertFrom-Json
}

$tag = 'SeasonSeatSmoke' + [Guid]::NewGuid().ToString('N')
$key = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds() * 100
$starts = [DateTimeOffset]::UtcNow.AddDays(2).ToOffset([TimeSpan]::FromHours(9))
$nextStarts = [DateTimeOffset]::new($starts.Year + 1, 1, 3, 18, 0, 0, [TimeSpan]::FromHours(9))
$user = $key + 50
$subscription = $key + 60
$seatIds = @(1..5 | ForEach-Object { $key + $_ })
$catalog = @(0..4 | ForEach-Object {
  $time = if ($_ -eq 3) { $nextStarts } else { $starts }
  @{
    seatId = $seatIds[$_]; gameId = $key + 10 + $_
    homeTeam = if ($_ -eq 2) { "$tag-Away" } else { $tag }
    seasonYear = $time.Year; startsAt = $time.ToString('o'); stadiumName = $tag
    section = '101'; rowLabel = 'A'; seatNumber = 1; price = 12000; status = 'AVAILABLE'
  }
})
$claim = @{
  subscriptionId = $subscription; userId = $user; homeTeam = $tag; seasonYear = $starts.Year
  stadiumName = $tag; section = '101'; rowLabel = 'A'; seatNumber = 1
}
$gateway = @{
  'X-Gateway-Service-Token' = $token
  'X-Authenticated-User-Id' = "$user"
  'X-Authenticated-User-Role' = 'USER'
  'X-Authenticated-Game-Id' = "$($catalog[0].gameId)"
}

try {
  Invoke-SeasonSmokeRequest '/internal/season-seats/catalog' @{ seats = $catalog[0..3] } $internal | Out-Null
  $assigned = Invoke-SeasonSmokeRequest '/internal/season-seats' $claim $internal
  if ($assigned.fixedSeat.subscriptionId -ne $subscription) { throw 'Unexpected fixed seat assignment.' }
  Invoke-SeasonSmokeRequest '/internal/season-seats' $claim $internal | Out-Null
  $otherClaim = $claim.Clone()
  $otherClaim.subscriptionId = $subscription + 1
  $otherClaim.userId = $user + 1
  Invoke-SeasonSmokeRequest '/internal/season-seats' $otherClaim $internal 409

  # The last home game is synchronized only after the assignment exists.
  $owners = @(Invoke-SeasonSmokeRequest '/internal/season-seats/catalog' @{ seats = $catalog } $internal)
  $expected = @($seatIds[0], $seatIds[1], $seatIds[4]) | Sort-Object
  $actual = @($owners | ForEach-Object { $_.seatId }) | Sort-Object
  if (($expected -join ',') -ne ($actual -join ',')) { throw 'Season seat projection scope did not match.' }
  Invoke-SeasonSmokeRequest '/api/v1/reservations/hold' @{
    gameId = $catalog[0].gameId; seatId = $seatIds[0]; expectedPriceSnapshot = 12000
  } $gateway 409
  Write-Host 'Season seat smoke passed: idempotency, duplicate rejection, home-only scope, future game, ordinary hold denied.'
} finally {
  $idList = $seatIds -join ','
  $cleanup = @"
BEGIN;
DELETE FROM reservation_season_seats WHERE home_team = '$tag' AND subscription_id IN ($subscription,$($subscription + 1));
DELETE FROM reservations WHERE user_id = $user AND seat_id IN ($idList);
DELETE FROM reservation_seat_inventory WHERE seat_id IN ($idList);
DELETE FROM reservation_seat_catalog WHERE seat_id IN ($idList);
DELETE FROM reservation_seat_identity WHERE seat_id IN ($idList) AND stadium_name = '$tag';
COMMIT;
"@
  & docker exec ticket-war-reservation-db psql -v ON_ERROR_STOP=1 -q -U ticket_reservation_user -d ticket_reservation -c $cleanup
  if ($LASTEXITCODE -ne 0) { throw 'Failed to clean up isolated season-seat smoke fixtures.' }
}
