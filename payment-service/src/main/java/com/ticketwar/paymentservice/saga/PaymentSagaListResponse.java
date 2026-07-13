package com.ticketwar.paymentservice.saga;

import java.time.OffsetDateTime;
import java.util.List;

public record PaymentSagaListResponse(List<PaymentSagaRecord> items, OffsetDateTime observedAt) {}
