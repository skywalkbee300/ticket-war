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

function Assert-PathExists {
  param([Parameter(Mandatory = $true)][string]$Path)
  if (-not (Test-Path (Resolve-RepoPath $Path))) {
    Add-Failure "Missing required path: $Path"
  }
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

Write-Host "MSA event/DB boundary contract check" -ForegroundColor Cyan
Write-Host "Repository: $RepoRoot"

Assert-PathExists "backend/src/main/resources/db/migration/V43__create_domain_event_consumer_inbox.sql"
Assert-PathExists "backend/src/main/java/com/ticketwar/backend/msa/event/consumer/DomainEventConsumerInboxService.java"
Assert-PathExists "backend/src/main/java/com/ticketwar/backend/msa/event/consumer/DomainEventConsumerInboxRepository.java"
Assert-PathExists "docs/msa-event-db-boundary-v2.md"

Assert-TextContains "backend/src/main/resources/db/migration/V43__create_domain_event_consumer_inbox.sql" @(
  "domain_event_consumer_inbox",
  "event_id",
  "consumer_name",
  "UNIQUE (event_id, consumer_name)"
)

Assert-TextContains "docs/msa-event-db-boundary-v2.md" @(
  "domain_event_consumer_inbox",
  "payment.succeeded.v1",
  "reservation.confirmed.v1",
  "ticket.cancelled.v1",
  "reservation consumer",
  "consumer inbox",
  "Shared DB",
  "payment_schema",
  "event_relay_schema"
)

Assert-TextContains "docs/msa-db-ownership-v1.md" @(
  "domain_event_consumer_inbox",
  "전환 공통 테이블"
)

Assert-TextContains "scripts/msa/check-shared-db-ownership.ps1" @(
  "domain_event_consumer_inbox"
)

if ($Failures.Count -gt 0) {
  Write-Host ""
  Write-Host "MSA event/DB boundary contract failed:" -ForegroundColor Red
  foreach ($failure in $Failures) {
    Write-Host " - $failure" -ForegroundColor Red
  }
  exit 1
}

Write-Host ""
Write-Host "MSA event/DB boundary contract passed." -ForegroundColor Green
