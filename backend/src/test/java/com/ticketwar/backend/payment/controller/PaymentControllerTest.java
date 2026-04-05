package com.ticketwar.backend.payment.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.payment.dto.PaymentBatchActionRequestDto;
import com.ticketwar.backend.payment.dto.PaymentBatchResultResponseDto;
import com.ticketwar.backend.payment.dto.PaymentEntryRequestDto;
import com.ticketwar.backend.payment.dto.PaymentEntryResponseDto;
import com.ticketwar.backend.payment.dto.PaymentFailRequestDto;
import com.ticketwar.backend.payment.dto.PaymentResultResponseDto;
import com.ticketwar.backend.payment.dto.PaymentWebhookResponseDto;
import com.ticketwar.backend.payment.service.PaymentService;
import com.ticketwar.backend.payment.service.PaymentWebhookService;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

@ExtendWith(MockitoExtension.class)
class PaymentControllerTest {

  @Mock private PaymentService paymentService;
  @Mock private PaymentWebhookService paymentWebhookService;

  private PaymentController controller;

  @BeforeEach
  void setUp() {
    controller = new PaymentController(paymentService, paymentWebhookService);
  }

  @Test
  void cancel_shouldDelegateToService() {
    Long userId = 10L;
    String paymentRequestId = "pay_1";
    PaymentResultResponseDto serviceResponse =
        new PaymentResultResponseDto(
            paymentRequestId,
            "CANCELLED",
            "CANCELLED",
            "AVAILABLE",
            OffsetDateTime.parse("2026-04-05T22:10:00+09:00"));
    when(paymentService.cancel(userId, paymentRequestId, "사용자 취소")).thenReturn(serviceResponse);

    ResponseEntity<PaymentResultResponseDto> response =
        controller.cancel(userId, paymentRequestId, new PaymentFailRequestDto("사용자 취소"));

    assertEquals(200, response.getStatusCode().value());
    assertEquals("CANCELLED", response.getBody().paymentStatus());
    verify(paymentService).cancel(userId, paymentRequestId, "사용자 취소");
  }

  @Test
  void cancelBatch_shouldDelegateToService() {
    Long userId = 10L;
    PaymentBatchActionRequestDto request =
        new PaymentBatchActionRequestDto(List.of("pay_1", "pay_2"), "사용자 배치 취소");
    PaymentBatchResultResponseDto serviceResponse =
        new PaymentBatchResultResponseDto(
            List.of(
                new PaymentResultResponseDto(
                    "pay_1",
                    "CANCELLED",
                    "CANCELLED",
                    "AVAILABLE",
                    OffsetDateTime.parse("2026-04-05T22:10:00+09:00")),
                new PaymentResultResponseDto(
                    "pay_2",
                    "CANCELLED",
                    "CANCELLED",
                    "AVAILABLE",
                    OffsetDateTime.parse("2026-04-05T22:10:01+09:00"))));
    when(paymentService.cancelBatch(userId, request.paymentRequestIds(), request.reason()))
        .thenReturn(serviceResponse);

    ResponseEntity<PaymentBatchResultResponseDto> response =
        controller.cancelBatch(userId, request);

    assertEquals(200, response.getStatusCode().value());
    assertEquals(2, response.getBody().payments().size());
    verify(paymentService).cancelBatch(userId, request.paymentRequestIds(), request.reason());
  }

  @Test
  void webhook_shouldDelegateToWebhookService() {
    String rawBody =
        "{\"eventId\":\"evt_1\",\"paymentRequestId\":\"pay_1\",\"eventType\":\"PAYMENT_SUCCEEDED\"}";
    PaymentWebhookResponseDto serviceResponse =
        new PaymentWebhookResponseDto(
            "evt_1",
            "pay_1",
            "PAYMENT_SUCCEEDED",
            true,
            false,
            null,
            "SUCCESS",
            "CONFIRMED",
            "BOOKED",
            OffsetDateTime.parse("2026-04-05T22:10:00+09:00"));
    jakarta.servlet.http.HttpServletRequest request =
        org.mockito.Mockito.mock(jakarta.servlet.http.HttpServletRequest.class);
    when(paymentWebhookService.handle(request, rawBody)).thenReturn(serviceResponse);

    ResponseEntity<PaymentWebhookResponseDto> response = controller.webhook(request, rawBody);

    assertEquals(200, response.getStatusCode().value());
    assertEquals("PAYMENT_SUCCEEDED", response.getBody().eventType());
    verify(paymentWebhookService).handle(request, rawBody);
  }

  @Test
  void entryAndSuccessPaths_shouldDelegateToService() {
    Long userId = 10L;
    PaymentEntryRequestDto entryRequest = new PaymentEntryRequestDto(1L, 101L, 120000, "idem-1");
    PaymentEntryResponseDto entryResponse =
        new PaymentEntryResponseDto(
            "pay_entry",
            1001L,
            101L,
            "READY",
            "PAYMENT_PENDING",
            "HELD",
            OffsetDateTime.parse("2026-04-05T22:15:00+09:00"));
    when(paymentService.entry(userId, entryRequest)).thenReturn(entryResponse);

    ResponseEntity<PaymentEntryResponseDto> entryResult = controller.entry(userId, entryRequest);
    assertEquals(200, entryResult.getStatusCode().value());
    assertEquals("READY", entryResult.getBody().paymentStatus());
    verify(paymentService).entry(userId, entryRequest);

    PaymentResultResponseDto successResponse =
        new PaymentResultResponseDto(
            "pay_entry",
            "SUCCESS",
            "CONFIRMED",
            "BOOKED",
            OffsetDateTime.parse("2026-04-05T22:16:00+09:00"));
    when(paymentService.success(userId, "pay_entry")).thenReturn(successResponse);

    ResponseEntity<PaymentResultResponseDto> successResult =
        controller.success(userId, "pay_entry");
    assertEquals(200, successResult.getStatusCode().value());
    assertEquals("SUCCESS", successResult.getBody().paymentStatus());
    verify(paymentService).success(userId, "pay_entry");
  }

  @Test
  void failAndBatchFlows_shouldDelegateToService() {
    Long userId = 10L;
    PaymentBatchActionRequestDto batchRequest =
        new PaymentBatchActionRequestDto(List.of("pay_1", "pay_2"), "사용자 결제 취소");
    PaymentBatchResultResponseDto batchResponse =
        new PaymentBatchResultResponseDto(
            List.of(
                new PaymentResultResponseDto(
                    "pay_1",
                    "FAILED",
                    "FAILED",
                    "AVAILABLE",
                    OffsetDateTime.parse("2026-04-05T22:20:00+09:00"))));
    when(paymentService.failBatch(userId, batchRequest.paymentRequestIds(), batchRequest.reason()))
        .thenReturn(batchResponse);
    when(paymentService.successBatch(userId, batchRequest.paymentRequestIds()))
        .thenReturn(batchResponse);

    ResponseEntity<PaymentBatchResultResponseDto> failBatchResult =
        controller.failBatch(userId, batchRequest);
    assertEquals(200, failBatchResult.getStatusCode().value());
    verify(paymentService)
        .failBatch(userId, batchRequest.paymentRequestIds(), batchRequest.reason());

    ResponseEntity<PaymentBatchResultResponseDto> successBatchResult =
        controller.successBatch(userId, batchRequest);
    assertEquals(200, successBatchResult.getStatusCode().value());
    verify(paymentService).successBatch(userId, batchRequest.paymentRequestIds());

    PaymentResultResponseDto failResponse =
        new PaymentResultResponseDto(
            "pay_1",
            "FAILED",
            "FAILED",
            "AVAILABLE",
            OffsetDateTime.parse("2026-04-05T22:20:00+09:00"));
    when(paymentService.fail(userId, "pay_1", "사용자 결제 취소")).thenReturn(failResponse);
    ResponseEntity<PaymentResultResponseDto> failResult =
        controller.fail(userId, "pay_1", new PaymentFailRequestDto("사용자 결제 취소"));
    assertEquals(200, failResult.getStatusCode().value());
    verify(paymentService).fail(userId, "pay_1", "사용자 결제 취소");
  }
}
