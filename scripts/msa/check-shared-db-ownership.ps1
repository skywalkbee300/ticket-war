param()

$ErrorActionPreference = "Stop"

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$RepoRoot = Resolve-Path (Join-Path $ScriptDir "..\..")
$Failures = New-Object System.Collections.Generic.List[string]

function Resolve-RepoPath {
  param([Parameter(Mandatory = $true)][string]$Path)
  return Join-Path $RepoRoot $Path
}

function Add-Failure {
  param([Parameter(Mandatory = $true)][string]$Message)
  $Failures.Add($Message)
}

function Assert-TextContains {
  param(
    [Parameter(Mandatory = $true)][string]$Path,
    [Parameter(Mandatory = $true)][string[]]$Terms
  )

  $resolved = Resolve-RepoPath $Path
  if (-not (Test-Path $resolved)) {
    Add-Failure "Missing text file: $Path"
    return
  }

  $content = Get-Content -Raw -Path $resolved
  foreach ($term in $Terms) {
    if ($content -notmatch [regex]::Escape($term)) {
      Add-Failure "$Path must contain '$term'"
    }
  }
}

function Get-ServiceSourceText {
  param([Parameter(Mandatory = $true)][string]$ServiceName)

  $sourceRoot = Resolve-RepoPath "$ServiceName/src/main/java"
  if (-not (Test-Path $sourceRoot)) {
    Add-Failure "Missing source root: $ServiceName/src/main/java"
    return ""
  }

  return (Get-ChildItem -Path $sourceRoot -Recurse -Filter "*.java" |
      ForEach-Object { Get-Content -Raw -Path $_.FullName }) -join "`n"
}

function Test-TableReference {
  param(
    [Parameter(Mandatory = $true)][string]$Content,
    [Parameter(Mandatory = $true)][string]$TableName
  )

  return $Content -match "(?<![A-Za-z0-9_])$([regex]::Escape($TableName))(?![A-Za-z0-9_])"
}

function Test-TableWriteReference {
  param(
    [Parameter(Mandatory = $true)][string]$Content,
    [Parameter(Mandatory = $true)][string]$TableName
  )

  $escaped = [regex]::Escape($TableName)
  return $Content -match "(?is)\bINSERT\s+INTO\s+$escaped\b" `
      -or $Content -match "(?is)\bUPDATE\s+$escaped\b" `
      -or $Content -match "(?is)\bDELETE\s+FROM\s+$escaped\b"
}

$knownTables = @(
  "admin_audit_logs",
  "booking_access_grants",
  "booking_ops_approval_requests",
  "booking_ops_contents",
  "booking_ops_csv_jobs",
  "booking_ops_notices",
  "domain_event_consumer_inbox",
  "game_settlements",
  "games",
  "group_booking_requests",
  "legal_documents",
  "membership_benefits",
  "membership_plans",
  "membership_subscriptions",
  "notification_preferences",
  "notification_request_outbox",
  "payment_domain_event_outbox",
  "payment_service_webhook_events",
  "payments",
  "pricing_policies",
  "promotion_codes",
  "reservation_domain_event_outbox",
  "reservations",
  "resale_offers",
  "resale_waitlist_entries",
  "seats",
  "stadium_reservation_policies",
  "stadium_seat_template_rules",
  "stadium_seat_templates",
  "support_inquiries",
  "ticket_domain_event_outbox",
  "tickets",
  "user_agreement_consents",
  "user_notifications",
  "users"
)

$serviceAllowList = @{
  "notification-service" = @(
    "notification_preferences",
    "notification_request_outbox",
    "user_notifications",
    "users"
  )
  "reporting-service" = @(
    "admin_audit_logs",
    "game_settlements",
    "games",
    "payments",
    "reservations",
    "seats",
    "stadium_reservation_policies",
    "support_inquiries",
    "user_notifications"
  )
  "payment-service" = @(
    "payment_domain_event_outbox",
    "payment_service_webhook_events",
    "payments",
    "reservations"
  )
  "reservation-service" = @(
    "reservation_domain_event_outbox",
    "reservations",
    "seats"
  )
  "ticket-service" = @(
    "payments",
    "reservations",
    "ticket_domain_event_outbox",
    "tickets"
  )
}

$serviceWriteAllowList = @{
  "notification-service" = @(
    "notification_preferences",
    "notification_request_outbox",
    "user_notifications"
  )
  "reporting-service" = @(
    "admin_audit_logs",
    "game_settlements"
  )
  "payment-service" = @(
    "payment_domain_event_outbox",
    "payment_service_webhook_events",
    "payments"
  )
  "reservation-service" = @(
    "reservation_domain_event_outbox",
    "reservations",
    "seats"
  )
  "ticket-service" = @(
    "ticket_domain_event_outbox",
    "tickets"
  )
}

Write-Host "Shared DB ownership contract check" -ForegroundColor Cyan
Write-Host "Repository: $RepoRoot"

Assert-TextContains "docs/msa-db-ownership-v1.md" @(
  "Shared DB",
  "domain_event_consumer_inbox",
  "notification-service",
  "reporting-service",
  "payment-service",
  "reservation-service",
  "ticket-service",
  "소유 테이블",
  "허용 참조",
  "쓰기 허용",
  "차단 기준"
)

foreach ($entry in $serviceAllowList.GetEnumerator()) {
  $serviceName = $entry.Key
  $allowedTables = $entry.Value
  $content = Get-ServiceSourceText $serviceName
  if ([string]::IsNullOrWhiteSpace($content)) {
    continue
  }

  if ($content -match "com\.ticketwar\.backend") {
    Add-Failure "$serviceName must not import backend monolith packages directly"
  }

  foreach ($table in $knownTables) {
    if ((Test-TableReference $content $table) -and ($allowedTables -notcontains $table)) {
      Add-Failure "$serviceName references table '$table' outside its shared DB ownership allowlist"
    }
  }

  $writeAllowedTables = $serviceWriteAllowList[$serviceName]
  foreach ($table in $knownTables) {
    if ((Test-TableWriteReference $content $table) -and ($writeAllowedTables -notcontains $table)) {
      Add-Failure "$serviceName writes table '$table' outside its shared DB write allowlist"
    }
  }
}

if ($Failures.Count -gt 0) {
  Write-Host ""
  Write-Host "Shared DB ownership contract failed:" -ForegroundColor Red
  foreach ($failure in $Failures) {
    Write-Host " - $failure" -ForegroundColor Red
  }
  exit 1
}

Write-Host ""
Write-Host "Shared DB ownership contract passed: $($serviceAllowList.Count) services" -ForegroundColor Green
