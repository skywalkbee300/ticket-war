package com.ticketwar.backend.reporting.service;

import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.payment.repository.PaymentRepository;
import com.ticketwar.backend.reporting.dto.AdminPaymentReconciliationItemDto;
import com.ticketwar.backend.reporting.dto.AdminPaymentReconciliationRequestDto;
import com.ticketwar.backend.reporting.dto.AdminPaymentReconciliationResponseDto;
import com.ticketwar.backend.reporting.dto.AdminPaymentReconciliationSummaryDto;
import com.ticketwar.backend.reporting.dto.AdminPgTransactionDto;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AdminPaymentReconciliationService {

  private final PaymentRepository paymentRepository;

  public AdminPaymentReconciliationService(PaymentRepository paymentRepository) {
    this.paymentRepository = paymentRepository;
  }

  public AdminPaymentReconciliationResponseDto reconcile(
      AdminPaymentReconciliationRequestDto request) {
    List<Payment> internalPayments =
        paymentRepository.findReconciliationPayments(
            request.gameId(), request.from(), request.to());
    Map<String, Payment> internalByRequestId = new HashMap<>();
    for (Payment payment : internalPayments) {
      internalByRequestId.put(payment.getPaymentRequestId(), payment);
    }

    List<AdminPaymentReconciliationItemDto> items = new ArrayList<>();
    Set<String> seenProviderRequestIds = new HashSet<>();
    for (AdminPgTransactionDto providerTransaction : request.providerTransactions()) {
      String paymentRequestId = providerTransaction.paymentRequestId().trim();
      if (!seenProviderRequestIds.add(paymentRequestId)) {
        items.add(
            item(
                providerTransaction,
                null,
                "DUPLICATE_PROVIDER",
                "동일 결제 요청 ID가 PG 거래 목록에 중복 포함되었습니다."));
        continue;
      }

      Payment internal = internalByRequestId.get(paymentRequestId);
      if (internal == null) {
        items.add(item(providerTransaction, null, "MISSING_INTERNAL", "PG 거래와 매칭되는 내부 결제가 없습니다."));
        continue;
      }

      String providerStatus = normalizeProviderStatus(providerTransaction.status());
      String internalStatus = normalizeInternalStatus(internal.getStatus());
      if (internal.getAmount().intValue() != providerTransaction.amount().intValue()) {
        items.add(item(providerTransaction, internal, "AMOUNT_MISMATCH", "PG 금액과 내부 결제 금액이 다릅니다."));
      } else if (!internalStatus.equals(providerStatus)) {
        items.add(item(providerTransaction, internal, "STATUS_MISMATCH", "PG 상태와 내부 결제 상태가 다릅니다."));
      } else {
        items.add(item(providerTransaction, internal, "MATCHED", "정상 매칭되었습니다."));
      }
    }

    for (Payment internal : internalPayments) {
      if (!seenProviderRequestIds.contains(internal.getPaymentRequestId())) {
        items.add(
            new AdminPaymentReconciliationItemDto(
                internal.getPaymentRequestId(),
                null,
                "MISSING_PROVIDER",
                normalizeInternalStatus(internal.getStatus()),
                null,
                internal.getAmount(),
                null,
                "내부 결제와 매칭되는 PG 거래가 없습니다."));
      }
    }

    AdminPaymentReconciliationSummaryDto summary = summarize(items);
    return new AdminPaymentReconciliationResponseDto(summary, items, toCsv(items));
  }

  private AdminPaymentReconciliationItemDto item(
      AdminPgTransactionDto providerTransaction, Payment internal, String result, String message) {
    return new AdminPaymentReconciliationItemDto(
        providerTransaction.paymentRequestId().trim(),
        providerTransaction.providerTransactionId(),
        result,
        internal == null ? null : normalizeInternalStatus(internal.getStatus()),
        normalizeProviderStatus(providerTransaction.status()),
        internal == null ? null : internal.getAmount(),
        providerTransaction.amount(),
        message);
  }

  private AdminPaymentReconciliationSummaryDto summarize(
      List<AdminPaymentReconciliationItemDto> items) {
    int matched = 0;
    int missingInternal = 0;
    int missingProvider = 0;
    int amountMismatch = 0;
    int statusMismatch = 0;
    int duplicateProvider = 0;
    for (AdminPaymentReconciliationItemDto item : items) {
      switch (item.result()) {
        case "MATCHED" -> matched++;
        case "MISSING_INTERNAL" -> missingInternal++;
        case "MISSING_PROVIDER" -> missingProvider++;
        case "AMOUNT_MISMATCH" -> amountMismatch++;
        case "STATUS_MISMATCH" -> statusMismatch++;
        case "DUPLICATE_PROVIDER" -> duplicateProvider++;
        default -> {}
      }
    }
    return new AdminPaymentReconciliationSummaryDto(
        matched,
        missingInternal,
        missingProvider,
        amountMismatch,
        statusMismatch,
        duplicateProvider,
        items.size() - matched);
  }

  private String toCsv(List<AdminPaymentReconciliationItemDto> items) {
    StringBuilder builder =
        new StringBuilder(
            "paymentRequestId,providerTransactionId,result,internalStatus,providerStatus,internalAmount,providerAmount,message\n");
    for (AdminPaymentReconciliationItemDto item : items) {
      builder
          .append(csv(item.paymentRequestId()))
          .append(',')
          .append(csv(item.providerTransactionId()))
          .append(',')
          .append(csv(item.result()))
          .append(',')
          .append(csv(item.internalStatus()))
          .append(',')
          .append(csv(item.providerStatus()))
          .append(',')
          .append(item.internalAmount() == null ? "" : item.internalAmount())
          .append(',')
          .append(item.providerAmount() == null ? "" : item.providerAmount())
          .append(',')
          .append(csv(item.message()))
          .append('\n');
    }
    return builder.toString();
  }

  private String csv(String value) {
    if (value == null) {
      return "";
    }
    return "\"" + value.replace("\"", "\"\"") + "\"";
  }

  private String normalizeInternalStatus(PaymentStatus status) {
    return switch (status) {
      case SUCCESS -> "PAID";
      case CANCELLED -> "REFUNDED";
      case FAILED -> "FAILED";
      case TIMEOUT -> "TIMEOUT";
      case READY -> "PENDING";
    };
  }

  private String normalizeProviderStatus(String status) {
    if (status == null || status.isBlank()) {
      return "UNKNOWN";
    }
    return switch (status.trim().toUpperCase()) {
      case "SUCCESS", "PAID", "APPROVED" -> "PAID";
      case "CANCELLED", "CANCELED", "REFUNDED", "REFUND_COMPLETED" -> "REFUNDED";
      case "FAIL", "FAILED" -> "FAILED";
      case "TIMEOUT" -> "TIMEOUT";
      case "READY", "PENDING" -> "PENDING";
      default -> status.trim().toUpperCase();
    };
  }
}
