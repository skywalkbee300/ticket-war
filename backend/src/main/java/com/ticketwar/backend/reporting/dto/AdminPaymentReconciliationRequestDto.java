package com.ticketwar.backend.reporting.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.time.OffsetDateTime;
import java.util.List;

public record AdminPaymentReconciliationRequestDto(
    Long gameId,
    OffsetDateTime from,
    OffsetDateTime to,
    @NotEmpty List<@Valid AdminPgTransactionDto> providerTransactions) {}
