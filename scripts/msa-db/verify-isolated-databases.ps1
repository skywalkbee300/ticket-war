param(
  [string]$SourceContainer = "ticket-war-postgres",
  [string]$SourceDatabase = $(if ($env:DB_NAME) { $env:DB_NAME } else { "ticket_war" }),
  [string]$SourceUsername = $(if ($env:DB_USERNAME) { $env:DB_USERNAME } else { "ticket_user" })
)

$ErrorActionPreference = "Stop"

function Invoke-Count {
  param(
    [Parameter(Mandatory = $true)][string]$Container,
    [Parameter(Mandatory = $true)][string]$Database,
    [Parameter(Mandatory = $true)][string]$Username,
    [Parameter(Mandatory = $true)][string]$Query
  )
  $value = & docker exec $Container psql -v ON_ERROR_STOP=1 -At -U $Username -d $Database -c $Query
  if ($LASTEXITCODE -ne 0) {
    throw "Count query failed in $Container."
  }
  return [long]($value | Select-Object -Last 1)
}

function Assert-CountEqual {
  param(
    [Parameter(Mandatory = $true)][string]$Name,
    [Parameter(Mandatory = $true)][string]$TargetContainer,
    [Parameter(Mandatory = $true)][string]$TargetDatabase,
    [Parameter(Mandatory = $true)][string]$TargetUsername,
    [Parameter(Mandatory = $true)][string]$SourceQuery,
    [Parameter(Mandatory = $true)][string]$TargetQuery
  )
  $sourceCount = Invoke-Count $SourceContainer $SourceDatabase $SourceUsername $SourceQuery
  $targetCount = Invoke-Count $TargetContainer $TargetDatabase $TargetUsername $TargetQuery
  if ($sourceCount -ne $targetCount) {
    throw "$Name count mismatch: shared=$sourceCount isolated=$targetCount"
  }
  Write-Host "PASS $Name count=$sourceCount" -ForegroundColor Green
}

Write-Host "MSA isolated database verification" -ForegroundColor Cyan

Assert-CountEqual "payments" "ticket-war-payment-db" `
  $(if ($env:PAYMENT_ISOLATED_DB_NAME) { $env:PAYMENT_ISOLATED_DB_NAME } else { "ticket_payment" }) `
  $(if ($env:PAYMENT_ISOLATED_DB_USERNAME) { $env:PAYMENT_ISOLATED_DB_USERNAME } else { "ticket_payment_user" }) `
  "SELECT COUNT(*) FROM payments" "SELECT COUNT(*) FROM payments"

Assert-CountEqual "reservations" "ticket-war-reservation-db" `
  $(if ($env:RESERVATION_ISOLATED_DB_NAME) { $env:RESERVATION_ISOLATED_DB_NAME } else { "ticket_reservation" }) `
  $(if ($env:RESERVATION_ISOLATED_DB_USERNAME) { $env:RESERVATION_ISOLATED_DB_USERNAME } else { "ticket_reservation_user" }) `
  "SELECT COUNT(*) FROM reservations" "SELECT COUNT(*) FROM reservations"

Assert-CountEqual "tickets" "ticket-war-ticket-db" `
  $(if ($env:TICKET_ISOLATED_DB_NAME) { $env:TICKET_ISOLATED_DB_NAME } else { "ticket_ticket" }) `
  $(if ($env:TICKET_ISOLATED_DB_USERNAME) { $env:TICKET_ISOLATED_DB_USERNAME } else { "ticket_ticket_user" }) `
  "SELECT COUNT(*) FROM tickets" "SELECT COUNT(*) FROM tickets"

Assert-CountEqual "notification contacts" "ticket-war-notification-db" `
  $(if ($env:NOTIFICATION_ISOLATED_DB_NAME) { $env:NOTIFICATION_ISOLATED_DB_NAME } else { "ticket_notification" }) `
  $(if ($env:NOTIFICATION_ISOLATED_DB_USERNAME) { $env:NOTIFICATION_ISOLATED_DB_USERNAME } else { "ticket_notification_user" }) `
  "SELECT COUNT(*) FROM users" "SELECT COUNT(*) FROM notification_user_contacts"

Assert-CountEqual "reporting games" "ticket-war-reporting-db" `
  $(if ($env:REPORTING_ISOLATED_DB_NAME) { $env:REPORTING_ISOLATED_DB_NAME } else { "ticket_reporting" }) `
  $(if ($env:REPORTING_ISOLATED_DB_USERNAME) { $env:REPORTING_ISOLATED_DB_USERNAME } else { "ticket_reporting_user" }) `
  "SELECT COUNT(*) FROM games" "SELECT COUNT(*) FROM reporting_games"

Write-Host "MSA isolated database verification passed." -ForegroundColor Green
