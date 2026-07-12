package com.ticketwar.notificationservice.msa.kafka;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/kafka/failed-events")
public class KafkaFailedEventOperationsController {

  private final KafkaFailedEventStore failedEventStore;
  private final KafkaFailedEventRetryService retryService;

  public KafkaFailedEventOperationsController(
      KafkaFailedEventStore failedEventStore, KafkaFailedEventRetryService retryService) {
    this.failedEventStore = failedEventStore;
    this.retryService = retryService;
  }

  @GetMapping
  public ResponseEntity<KafkaFailedEventListResponse> list(
      @RequestParam(name = "status", required = false) KafkaFailedEventStatus status,
      @RequestParam(name = "limit", defaultValue = "50") int limit) {
    return ResponseEntity.ok(
        new KafkaFailedEventListResponse(
            failedEventStore.findAll(status, limit).stream()
                .map(KafkaFailedEventSummaryResponse::from)
                .toList()));
  }

  @GetMapping("/{failedEventId}")
  public ResponseEntity<KafkaFailedEventDetailResponse> get(@PathVariable Long failedEventId) {
    return ResponseEntity.of(
        failedEventStore.findById(failedEventId).map(KafkaFailedEventDetailResponse::from));
  }

  @PostMapping("/{failedEventId}/retry")
  public ResponseEntity<KafkaFailedEventRetryResponse> retry(@PathVariable Long failedEventId) {
    var failedEvent = failedEventStore.findById(failedEventId);
    if (failedEvent.isEmpty()) {
      return ResponseEntity.notFound().build();
    }
    return ResponseEntity.ok(retryService.retry(failedEvent.get()));
  }
}
