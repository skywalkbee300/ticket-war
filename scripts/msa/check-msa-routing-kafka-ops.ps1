param()

$ErrorActionPreference = "Stop"
$RepoRoot = Resolve-Path (Join-Path (Split-Path -Parent $MyInvocation.MyCommand.Path) "..\..")
$Failures = New-Object System.Collections.Generic.List[string]

function Assert-Contains {
  param([string]$Path, [string[]]$Terms)
  $resolved = Join-Path $RepoRoot $Path
  if (-not (Test-Path $resolved)) {
    $Failures.Add("Missing path: $Path")
    return
  }
  $content = Get-Content -Raw $resolved
  foreach ($term in $Terms) {
    if ($content -notmatch [regex]::Escape($term)) {
      $Failures.Add("$Path must contain '$term'")
    }
  }
}

Write-Host "MSA routing/Kafka operations check" -ForegroundColor Cyan

Assert-Contains "gateway/nginx.cutover.conf.template" @(
  "auth_request /_gateway/auth/reporting",
  "proxy_pass http://reporting_upstream",
  "X-Authenticated-User-Role",
  "REPORTING_INTERNAL_API_TOKEN"
)
Assert-Contains "docker-compose.gateway-cutover.yml" @(
  "/opt/ticket-war/nginx.cutover.conf.template",
  "envsubst"
)
Assert-Contains "backend/src/main/java/com/ticketwar/backend/msa/ops/AdminMsaKafkaOpsController.java" @(
  "/api/v1/admin/msa/kafka",
  "Role.OPS_ADMIN",
  "failed-events/{serviceName}/{failedEventId}/retry"
)
Assert-Contains "backend/src/main/java/com/ticketwar/backend/msa/ops/KafkaConsumerLagService.java" @(
  "listConsumerGroupOffsets",
  "OffsetSpec.latest",
  "ticketwar.msa.kafka.consumer.lag"
)

$consumerServices = @(
  @{ Name = "reservation-service"; Package = "reservationservice" },
  @{ Name = "ticket-service"; Package = "ticketservice" },
  @{ Name = "notification-service"; Package = "notificationservice" },
  @{ Name = "reporting-service"; Package = "reportingservice" }
)
foreach ($service in $consumerServices) {
  $base = "$($service.Name)/src/main/java/com/ticketwar/$($service.Package)/msa/kafka"
  Assert-Contains "$base/KafkaDeadLetterConfig.java" @(
    "DeadLetterPublishingRecoverer",
    "DefaultErrorHandler",
    "TopicPartition",
    "getTopicSuffix",
    "setFailIfSendResultIsError"
  )
  Assert-Contains "$($service.Name)/src/main/resources/application.yml" @(
    "dead-letter:",
    "MSA_KAFKA_DLT_ENABLED",
    "MSA_KAFKA_DLT_MAX_RETRIES"
  )
}

Assert-Contains "docs/msa-routing-kafka-ops-v1.md" @(
  "Gateway cutover",
  "Dead-letter topic",
  "Operations API",
  "Rollback"
)
Assert-Contains "docs/msa-kafka-topics-v2.json" @(
  '"deadLetterTopicPattern": "{topic}.dead-letter.v1"'
)
Assert-Contains "compose.local.env.example" @(
  "MSA_KAFKA_DLT_TOPIC_SUFFIX=.dead-letter.v1"
)

if ($Failures.Count -gt 0) {
  Write-Host "MSA routing/Kafka operations check failed:" -ForegroundColor Red
  $Failures | ForEach-Object { Write-Host " - $_" -ForegroundColor Red }
  exit 1
}

Write-Host "MSA routing/Kafka operations check passed" -ForegroundColor Green
