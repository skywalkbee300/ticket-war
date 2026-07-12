package com.ticketwar.reservationservice.msa.kafka;

import java.util.List;

public record KafkaFailedEventListResponse(List<KafkaFailedEventSummaryResponse> items) {}
