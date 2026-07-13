package com.ticketwar.paymentservice.payment.dto;

import java.util.List;

public record PublicRefundablePaymentListResponseDto(
    List<PublicRefundablePaymentItemResponseDto> payments) {}
