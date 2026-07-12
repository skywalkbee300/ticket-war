package com.ticketwar.reportingservice.msa.kafka;

public record KafkaFailedEventRetryResponse(
    Long failedEventId,
    String eventId,
    String consumerName,
    String status,
    boolean processed,
    String message) {}
