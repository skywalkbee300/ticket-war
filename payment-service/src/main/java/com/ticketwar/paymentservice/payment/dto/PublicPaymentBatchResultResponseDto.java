package com.ticketwar.paymentservice.payment.dto;

import java.util.List;

public record PublicPaymentBatchResultResponseDto(List<PublicPaymentResultResponseDto> payments) {}
