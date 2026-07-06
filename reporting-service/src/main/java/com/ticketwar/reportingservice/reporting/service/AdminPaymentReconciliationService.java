package com.ticketwar.reportingservice.reporting.service;

import com.ticketwar.reportingservice.reporting.dto.AdminPaymentReconciliationItemDto;
import com.ticketwar.reportingservice.reporting.dto.AdminPaymentReconciliationRequestDto;
import com.ticketwar.reportingservice.reporting.dto.AdminPaymentReconciliationResponseDto;
import com.ticketwar.reportingservice.reporting.dto.AdminPaymentReconciliationSummaryDto;
import com.ticketwar.reportingservice.reporting.dto.AdminPgTransactionDto;
import com.ticketwar.reportingservice.reporting.port.ReportingReadPort;
import com.ticketwar.reportingservice.reporting.projection.ReportingPaymentMethodType;
import com.ticketwar.reportingservice.reporting.projection.ReportingPaymentSnapshot;
import com.ticketwar.reportingservice.reporting.projection.ReportingPaymentStatus;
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

  private final ReportingReadPort reportingReadPort;

  public AdminPaymentReconciliationService(ReportingReadPort reportingReadPort) {
    this.reportingReadPort = reportingReadPort;
  }

  public AdminPaymentReconciliationResponseDto reconcile(
      AdminPaymentReconciliationRequestDto request) {
    List<ReportingPaymentSnapshot> internalPayments =
        reportingReadPort.findReconciliationPayments(
            request.gameId(), request.from(), request.to());
    Map<String, ReportingPaymentSnapshot> internalByRequestId = new HashMap<>();
    for (ReportingPaymentSnapshot payment : internalPayments) {
      internalByRequestId.put(payment.paymentRequestId(), payment);
    }

    List<AdminPaymentReconciliationItemDto> items = new ArrayList<>();
    Set<String> seenProviderRequestIds = new HashSet<>();
    Set<String> seenProviderTransactionIds = new HashSet<>();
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
      String providerTransactionId = trimToNull(providerTransaction.providerTransactionId());
      if (providerTransactionId != null && !seenProviderTransactionIds.add(providerTransactionId)) {
        items.add(
            item(
                providerTransaction,
                null,
                "DUPLICATE_PROVIDER",
                "동일 PG 거래 ID가 PG 거래 목록에 중복 포함되었습니다."));
        continue;
      }

      ReportingPaymentSnapshot internal = internalByRequestId.get(paymentRequestId);
      if (internal == null) {
        items.add(item(providerTransaction, null, "MISSING_INTERNAL", "PG 거래와 매칭되는 내부 결제가 없습니다."));
        continue;
      }

      String providerStatus = normalizeProviderStatus(providerTransaction.status());
      String internalStatus = normalizeInternalStatus(internal.status());
      String internalTransactionId = trimToNull(internal.providerTransactionId());
      String providerPaymentMethod =
          normalizePaymentMethod(providerTransaction.paymentMethodType());
      String internalPaymentMethod =
          internal.paymentMethodType() == null
              ? ReportingPaymentMethodType.UNKNOWN.name()
              : internal.paymentMethodType().name();
      if (internal.amount().intValue() != providerTransaction.amount().intValue()) {
        items.add(item(providerTransaction, internal, "AMOUNT_MISMATCH", "PG 금액과 내부 결제 금액이 다릅니다."));
      } else if (!internalStatus.equals(providerStatus)) {
        items.add(item(providerTransaction, internal, "STATUS_MISMATCH", "PG 상태와 내부 결제 상태가 다릅니다."));
      } else if (internalTransactionId != null
          && providerTransactionId != null
          && !internalTransactionId.equals(providerTransactionId)) {
        items.add(
            item(
                providerTransaction,
                internal,
                "TRANSACTION_ID_MISMATCH",
                "PG 거래 ID와 내부 결제 거래 ID가 다릅니다."));
      } else if (!ReportingPaymentMethodType.UNKNOWN.name().equals(providerPaymentMethod)
          && !ReportingPaymentMethodType.UNKNOWN.name().equals(internalPaymentMethod)
          && !internalPaymentMethod.equals(providerPaymentMethod)) {
        items.add(
            item(
                providerTransaction,
                internal,
                "PAYMENT_METHOD_MISMATCH",
                "PG 결제수단과 내부 결제수단이 다릅니다."));
      } else {
        items.add(item(providerTransaction, internal, "MATCHED", "정상 매칭되었습니다."));
      }
    }

    for (ReportingPaymentSnapshot internal : internalPayments) {
      if (!seenProviderRequestIds.contains(internal.paymentRequestId())) {
        items.add(
            new AdminPaymentReconciliationItemDto(
                internal.paymentRequestId(),
                null,
                "MISSING_PROVIDER",
                normalizeInternalStatus(internal.status()),
                null,
                internal.amount(),
                null,
                internal.paymentMethodType() == null
                    ? ReportingPaymentMethodType.UNKNOWN.name()
                    : internal.paymentMethodType().name(),
                null,
                "내부 결제와 매칭되는 PG 거래가 없습니다."));
      }
    }

    AdminPaymentReconciliationSummaryDto summary = summarize(items);
    return new AdminPaymentReconciliationResponseDto(summary, items, toCsv(items));
  }

  private AdminPaymentReconciliationItemDto item(
      AdminPgTransactionDto providerTransaction,
      ReportingPaymentSnapshot internal,
      String result,
      String message) {
    return new AdminPaymentReconciliationItemDto(
        providerTransaction.paymentRequestId().trim(),
        providerTransaction.providerTransactionId(),
        result,
        internal == null ? null : normalizeInternalStatus(internal.status()),
        normalizeProviderStatus(providerTransaction.status()),
        internal == null ? null : internal.amount(),
        providerTransaction.amount(),
        internal == null || internal.paymentMethodType() == null
            ? null
            : internal.paymentMethodType().name(),
        normalizePaymentMethod(providerTransaction.paymentMethodType()),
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
    int transactionIdMismatch = 0;
    int paymentMethodMismatch = 0;
    for (AdminPaymentReconciliationItemDto item : items) {
      switch (item.result()) {
        case "MATCHED" -> matched++;
        case "MISSING_INTERNAL" -> missingInternal++;
        case "MISSING_PROVIDER" -> missingProvider++;
        case "AMOUNT_MISMATCH" -> amountMismatch++;
        case "STATUS_MISMATCH" -> statusMismatch++;
        case "DUPLICATE_PROVIDER" -> duplicateProvider++;
        case "TRANSACTION_ID_MISMATCH" -> transactionIdMismatch++;
        case "PAYMENT_METHOD_MISMATCH" -> paymentMethodMismatch++;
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
        transactionIdMismatch,
        paymentMethodMismatch,
        items.size() - matched);
  }

  private String toCsv(List<AdminPaymentReconciliationItemDto> items) {
    StringBuilder builder =
        new StringBuilder(
            "paymentRequestId,providerTransactionId,result,internalStatus,providerStatus,internalAmount,providerAmount,internalPaymentMethodType,providerPaymentMethodType,message\n");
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
          .append(csv(item.internalPaymentMethodType()))
          .append(',')
          .append(csv(item.providerPaymentMethodType()))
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

  private String normalizeInternalStatus(ReportingPaymentStatus status) {
    return switch (status) {
      case SUCCESS -> "PAID";
      case CANCELLED -> "REFUNDED";
      case FAILED -> "FAILED";
      case TIMEOUT -> "TIMEOUT";
      case READY -> "PENDING";
      case UNKNOWN -> "UNKNOWN";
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

  private String normalizePaymentMethod(String paymentMethodType) {
    return ReportingPaymentMethodType.from(paymentMethodType).name();
  }

  private String trimToNull(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return value.trim();
  }
}
