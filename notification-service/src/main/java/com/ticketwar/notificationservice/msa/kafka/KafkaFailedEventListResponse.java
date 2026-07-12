package com.ticketwar.notificationservice.msa.kafka;

import java.util.List;

public record KafkaFailedEventListResponse(List<KafkaFailedEventSummaryResponse> items) {}
