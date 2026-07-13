package com.ticketwar.paymentservice.payment.dto;

import java.util.List;

public record PublicPaymentBatchEntryResponseDto(List<PublicPaymentEntryResponseDto> payments) {}
