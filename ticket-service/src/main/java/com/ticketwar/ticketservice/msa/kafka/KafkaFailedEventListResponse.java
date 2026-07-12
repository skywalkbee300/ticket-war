package com.ticketwar.ticketservice.msa.kafka;

import java.util.List;

public record KafkaFailedEventListResponse(List<KafkaFailedEventSummaryResponse> items) {}
