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

function Assert-ServiceKafkaDependency {
  param([Parameter(Mandatory = $true)][string]$Service)

  Assert-TextContains "$Service/build.gradle" @("org.springframework.kafka:spring-kafka")
  Assert-TextContains "$Service/src/main/resources/application.yml" @(
    "spring:",
    "kafka:",
    "bootstrap-servers: `${KAFKA_BOOTSTRAP_SERVERS:localhost:9092}"
  )
}

$producerServices = @(
  @{ Name = "payment-service"; Package = "paymentservice"; TopicEnv = "PAYMENT_EVENTS_TOPIC"; Topic = "payment.events.v1"; Outbox = "payment_domain_event_outbox" },
  @{ Name = "reservation-service"; Package = "reservationservice"; TopicEnv = "RESERVATION_EVENTS_TOPIC"; Topic = "reservation.events.v1"; Outbox = "reservation_domain_event_outbox" },
  @{ Name = "ticket-service"; Package = "ticketservice"; TopicEnv = "TICKET_EVENTS_TOPIC"; Topic = "ticket.events.v1"; Outbox = "ticket_domain_event_outbox" }
)

$consumerServices = @(
  @{ Name = "reservation-service"; Package = "reservationservice"; Consumer = "KafkaReservationEventConsumer"; GroupEnv = "RESERVATION_KAFKA_GROUP_ID"; TopicsEnv = "RESERVATION_KAFKA_TOPICS" },
  @{ Name = "ticket-service"; Package = "ticketservice"; Consumer = "KafkaTicketEventConsumer"; GroupEnv = "TICKET_KAFKA_GROUP_ID"; TopicsEnv = "TICKET_KAFKA_TOPICS" },
  @{ Name = "notification-service"; Package = "notificationservice"; Consumer = "KafkaNotificationEventConsumer"; GroupEnv = "NOTIFICATION_KAFKA_GROUP_ID"; TopicsEnv = "NOTIFICATION_KAFKA_TOPICS" },
  @{ Name = "reporting-service"; Package = "reportingservice"; Consumer = "KafkaReportingEventConsumer"; GroupEnv = "REPORTING_KAFKA_GROUP_ID"; TopicsEnv = "REPORTING_KAFKA_TOPICS" }
)

Write-Host "Kafka MSA v2 cutover contract check" -ForegroundColor Cyan
Write-Host "Repository: $RepoRoot"

Assert-PathExists "docs/msa-kafka-v2-cutover.md"
Assert-PathExists "docs/msa-kafka-topics-v2.json"
Assert-TextContains "docs/msa-kafka-v2-cutover.md" @(
  "Kafka Broker",
  "Topic 계약",
  "Producer Relay",
  "Consumer Inbox",
  "Saga/DLQ 운영 기준",
  "MSA_KAFKA_RELAY_ENABLED=true",
  "MSA_KAFKA_CONSUMER_ENABLED=true"
)
Assert-TextContains "docs/msa-kafka-topics-v2.json" @(
  "payment.events.v1",
  "reservation.events.v1",
  "ticket.events.v1",
  "notification.commands.v1",
  "reporting.events.v1",
  "domain_event_consumer_inbox"
)

Assert-TextContains "docker-compose.yml" @(
  "kafka:",
  "apache/kafka:3.9.1",
  "KAFKA_BOOTSTRAP_SERVERS",
  "KAFKA_AUTO_CREATE_TOPICS_ENABLE",
  "MSA_KAFKA_RELAY_ENABLED",
  "MSA_KAFKA_RELAY_PROCESSING_TIMEOUT_SECONDS",
  "MSA_KAFKA_CONSUMER_ENABLED",
  "MSA_KAFKA_CONSUMER_PROCESSING_TIMEOUT_SECONDS",
  "PAYMENT_EVENTS_TOPIC",
  "RESERVATION_EVENTS_TOPIC",
  "TICKET_EVENTS_TOPIC",
  "RESERVATION_KAFKA_TOPICS",
  "TICKET_KAFKA_TOPICS",
  "NOTIFICATION_KAFKA_TOPICS",
  "REPORTING_KAFKA_TOPICS",
  "condition: service_healthy"
)

Assert-TextContains "compose.local.env.example" @(
  "KAFKA_PORT=",
  "KAFKA_BOOTSTRAP_SERVERS=",
  "MSA_KAFKA_RELAY_ENABLED=",
  "MSA_KAFKA_RELAY_PROCESSING_TIMEOUT_SECONDS=",
  "MSA_KAFKA_CONSUMER_ENABLED=",
  "MSA_KAFKA_CONSUMER_PROCESSING_TIMEOUT_SECONDS=",
  "PAYMENT_EVENTS_TOPIC=payment.events.v1",
  "RESERVATION_EVENTS_TOPIC=reservation.events.v1",
  "TICKET_EVENTS_TOPIC=ticket.events.v1",
  "RESERVATION_KAFKA_TOPICS=",
  "TICKET_KAFKA_TOPICS=",
  "NOTIFICATION_KAFKA_TOPICS=",
  "REPORTING_KAFKA_TOPICS="
)

foreach ($service in $producerServices) {
  Assert-ServiceKafkaDependency $service.Name
  $base = "$($service.Name)/src/main/java/com/ticketwar/$($service.Package)/msa/kafka"
  Assert-PathExists "$base/KafkaDomainEventOutboxRelay.java"
  Assert-PathExists "$base/KafkaDomainEventOutboxRepository.java"
  Assert-PathExists "$base/KafkaDomainEventEnvelope.java"
  Assert-PathExists "$base/KafkaEventRelayProperties.java"
  Assert-TextContains "$base/KafkaDomainEventOutboxRepository.java" @(
    $service.Outbox,
    "FOR UPDATE SKIP LOCKED",
    "Clock clock",
    "DEAD_LETTER",
    "status = 'PROCESSING'",
    "processingExpiredAt"
  )
  Assert-TextContains "$base/KafkaDomainEventOutboxRelay.java" @(
    "KafkaTemplate<String, String>",
    "PlatformTransactionManager",
    "TransactionDefinition.PROPAGATION_REQUIRES_NEW",
    "TransactionTemplate",
    "@Scheduled",
    "objectMapper.writeValueAsString",
    "markPublished",
    "markFailed"
  )
  Assert-TextContains "$($service.Name)/src/main/resources/application.yml" @(
    "app:",
    "msa:",
    "kafka:",
    "relay:",
    "enabled: `${MSA_KAFKA_RELAY_ENABLED:false}",
    "topic: `${$($service.TopicEnv):$($service.Topic)}",
    "processing-timeout-seconds: `${MSA_KAFKA_RELAY_PROCESSING_TIMEOUT_SECONDS:300}"
  )
}

foreach ($service in $consumerServices) {
  Assert-ServiceKafkaDependency $service.Name
  $base = "$($service.Name)/src/main/java/com/ticketwar/$($service.Package)/msa/kafka"
  Assert-PathExists "$base/$($service.Consumer).java"
  Assert-PathExists "$base/KafkaConsumerInboxStore.java"
  Assert-PathExists "$base/KafkaDomainEventEnvelope.java"
  Assert-PathExists "$base/KafkaEventConsumerProperties.java"
  Assert-TextContains "$base/$($service.Consumer).java" @(
    "@KafkaListener",
    "KafkaConsumerInboxStore",
    "inboxStore.start",
    "markProcessed",
    "markFailed"
  )
  Assert-TextContains "$base/KafkaConsumerInboxStore.java" @(
    "domain_event_consumer_inbox",
    "ON CONFLICT (event_id, consumer_name) DO NOTHING",
    "KafkaConsumerInboxStatus.PROCESSED",
    "KafkaConsumerInboxStatus.PROCESSING",
    "processingTimeoutSeconds",
    "isProcessingExpired",
    "@Transactional"
  )
  Assert-TextContains "$($service.Name)/src/main/resources/application.yml" @(
    "consumer:",
    "enabled: `${MSA_KAFKA_CONSUMER_ENABLED:false}",
    "group-id: `${$($service.GroupEnv):",
    "topics: `${$($service.TopicsEnv):",
    "processing-timeout-seconds: `${MSA_KAFKA_CONSUMER_PROCESSING_TIMEOUT_SECONDS:300}"
  )
}

Assert-TextContains ".github/workflows/ci.yml" @("Check Kafka MSA v2 cutover contract")
Assert-TextContains "scripts/release-candidate/check-release-candidate.ps1" @(
  "docs/msa-kafka-v2-cutover.md",
  "scripts/msa/check-kafka-msa-v2-cutover.ps1",
  "Kafka MSA v2 cutover contract"
)

if ($Failures.Count -gt 0) {
  Write-Host ""
  Write-Host "Kafka MSA v2 cutover contract failed:" -ForegroundColor Red
  foreach ($failure in $Failures) {
    Write-Host " - $failure" -ForegroundColor Red
  }
  exit 1
}

Write-Host ""
Write-Host "Kafka MSA v2 cutover contract passed" -ForegroundColor Green
