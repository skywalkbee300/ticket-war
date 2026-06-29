param(
  [string]$BaseUrl = $(if ($env:BASE_URL) { $env:BASE_URL } else { "http://localhost:8080" }),
  [string]$UserEmail = "sim-user@example.com",
  [string]$Password = "password",
  [string]$AdminEmail = "sim-auditor@example.com",
  [switch]$SkipAuth
)

$ErrorActionPreference = "Stop"

function Invoke-Json {
  param(
    [Parameter(Mandatory = $true)][string]$Method,
    [Parameter(Mandatory = $true)][string]$Uri,
    [hashtable]$Headers = @{},
    [object]$Body = $null
  )

  $request = @{
    Method = $Method
    Uri = $Uri
    Headers = $Headers
  }
  if ($null -ne $Body) {
    $request.ContentType = "application/json"
    $request.Body = ($Body | ConvertTo-Json -Depth 8)
  }
  Invoke-RestMethod @request
}

Write-Host "Checking backend health..." -ForegroundColor Cyan
$health = Invoke-Json -Method GET -Uri "$BaseUrl/api/v1/health"
Write-Host "Health: $($health.status)"

Write-Host "Checking public game list..." -ForegroundColor Cyan
$games = Invoke-Json -Method GET -Uri "$BaseUrl/api/v1/games"
$gameCount = if ($games.games) { $games.games.Count } elseif ($games.items) { $games.items.Count } else { 0 }
Write-Host "Games returned: $gameCount"

if ($SkipAuth) {
  Write-Host "Auth smoke checks skipped." -ForegroundColor Yellow
  exit 0
}

Write-Host "Logging in as $UserEmail..." -ForegroundColor Cyan
$login = Invoke-Json -Method POST -Uri "$BaseUrl/api/v1/auth/login" -Body @{ email = $UserEmail; password = $Password }
$userHeaders = @{ Authorization = "Bearer $($login.accessToken)" }

Write-Host "Checking my tickets..." -ForegroundColor Cyan
$tickets = Invoke-Json -Method GET -Uri "$BaseUrl/api/v1/tickets" -Headers $userHeaders
$ticketCount = if ($tickets.tickets) { $tickets.tickets.Count } else { 0 }
Write-Host "Tickets returned: $ticketCount"

Write-Host "Checking booking history..." -ForegroundColor Cyan
$bookings = Invoke-Json -Method GET -Uri "$BaseUrl/api/v1/bookings" -Headers $userHeaders
$bookingCount = if ($bookings.bookings) { $bookings.bookings.Count } elseif ($bookings.items) { $bookings.items.Count } else { 0 }
Write-Host "Bookings returned: $bookingCount"

Write-Host "Checking notifications..." -ForegroundColor Cyan
$notifications = Invoke-Json -Method GET -Uri "$BaseUrl/api/v1/notifications" -Headers $userHeaders
$notificationCount = if ($notifications.notifications) { $notifications.notifications.Count } else { 0 }
Write-Host "Notifications returned: $notificationCount"

Write-Host "Logging in as $AdminEmail..." -ForegroundColor Cyan
$adminLogin = Invoke-Json -Method POST -Uri "$BaseUrl/api/v1/auth/login" -Body @{ email = $AdminEmail; password = $Password }
$adminHeaders = @{ Authorization = "Bearer $($adminLogin.accessToken)" }

Write-Host "Checking admin audit logs..." -ForegroundColor Cyan
$auditLogs = Invoke-Json -Method GET -Uri "$BaseUrl/api/v1/admin/audit-logs" -Headers $adminHeaders
$auditCount = if ($auditLogs.items) { $auditLogs.items.Count } elseif ($auditLogs.logs) { $auditLogs.logs.Count } else { 0 }
Write-Host "Audit logs returned: $auditCount"

Write-Host ""
Write-Host "Smoke check completed." -ForegroundColor Green
