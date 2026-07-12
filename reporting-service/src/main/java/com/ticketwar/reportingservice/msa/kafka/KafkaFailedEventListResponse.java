package com.ticketwar.reportingservice.msa.kafka;

import java.util.List;

public record KafkaFailedEventListResponse(List<KafkaFailedEventSummaryResponse> items) {}
