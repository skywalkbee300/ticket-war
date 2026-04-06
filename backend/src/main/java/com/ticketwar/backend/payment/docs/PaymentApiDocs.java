package com.ticketwar.backend.payment.docs;

import com.ticketwar.backend.payment.dto.PaymentBatchActionRequestDto;
import com.ticketwar.backend.payment.dto.PaymentBatchEntryRequestDto;
import com.ticketwar.backend.payment.dto.PaymentBatchEntryResponseDto;
import com.ticketwar.backend.payment.dto.PaymentBatchResultResponseDto;
import com.ticketwar.backend.payment.dto.PaymentEntryRequestDto;
import com.ticketwar.backend.payment.dto.PaymentEntryResponseDto;
import com.ticketwar.backend.payment.dto.PaymentFailRequestDto;
import com.ticketwar.backend.payment.dto.PaymentResultResponseDto;
import com.ticketwar.backend.payment.dto.PaymentWebhookResponseDto;
import com.ticketwar.backend.payment.dto.RefundablePaymentListResponseDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "결제 API", description = "결제 진입/성공/실패 처리 API")
public interface PaymentApiDocs {

  @Operation(summary = "결제 진입", description = "결제 단계에 진입하면서 좌석 Hold를 생성(또는 재사용)합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "결제 진입 성공",
            content =
                @Content(
                    schema = @Schema(implementation = PaymentEntryResponseDto.class),
                    examples =
                        @ExampleObject(value = PaymentSwaggerExamples.PAYMENT_ENTRY_SUCCESS)))
      })
  ResponseEntity<PaymentEntryResponseDto> entry(
      @Parameter(hidden = true) @AuthenticationPrincipal Long userId,
      @Valid PaymentEntryRequestDto request);

  @Operation(summary = "배치 결제 진입", description = "여러 좌석 결제를 한 번에 진입합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "배치 결제 진입 성공",
            content =
                @Content(
                    schema = @Schema(implementation = PaymentBatchEntryResponseDto.class),
                    examples =
                        @ExampleObject(value = PaymentSwaggerExamples.PAYMENT_ENTRY_BATCH_SUCCESS)))
      })
  ResponseEntity<PaymentBatchEntryResponseDto> entryBatch(
      @Parameter(hidden = true) @AuthenticationPrincipal Long userId,
      @Valid PaymentBatchEntryRequestDto request);

  @Operation(summary = "환불 가능 결제 목록 조회", description = "현재 시점 기준으로 사용자 환불 가능 결제 목록을 조회합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "환불 가능 결제 목록 조회 성공",
            content =
                @Content(
                    schema = @Schema(implementation = RefundablePaymentListResponseDto.class),
                    examples =
                        @ExampleObject(value = PaymentSwaggerExamples.PAYMENT_REFUNDABLE_LIST)))
      })
  ResponseEntity<RefundablePaymentListResponseDto> refundablePayments(
      @Parameter(hidden = true) @AuthenticationPrincipal Long userId,
      @RequestParam(required = false) Long gameId);

  @Operation(summary = "결제 성공", description = "결제 성공을 반영하고 예약을 확정합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "결제 성공 반영",
            content =
                @Content(
                    schema = @Schema(implementation = PaymentResultResponseDto.class),
                    examples = @ExampleObject(value = PaymentSwaggerExamples.PAYMENT_SUCCESS))),
        @ApiResponse(
            responseCode = "409",
            description = "상태 충돌",
            content =
                @Content(
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = {
                      @ExampleObject(name = "Hold 만료", value = PaymentSwaggerExamples.HOLD_EXPIRED),
                      @ExampleObject(
                          name = "이미 완료됨",
                          value = PaymentSwaggerExamples.PAYMENT_ALREADY_FINALIZED)
                    }))
      })
  ResponseEntity<PaymentResultResponseDto> success(
      @Parameter(hidden = true) @AuthenticationPrincipal Long userId,
      @PathVariable String paymentRequestId);

  @Operation(summary = "배치 결제 성공", description = "여러 결제 요청의 성공을 한 번에 반영합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "배치 결제 성공 반영",
            content =
                @Content(
                    schema = @Schema(implementation = PaymentBatchResultResponseDto.class),
                    examples =
                        @ExampleObject(value = PaymentSwaggerExamples.PAYMENT_SUCCESS_BATCH)))
      })
  ResponseEntity<PaymentBatchResultResponseDto> successBatch(
      @Parameter(hidden = true) @AuthenticationPrincipal Long userId,
      @Valid PaymentBatchActionRequestDto request);

  @Operation(summary = "결제 실패", description = "결제 실패를 반영하고 Hold를 해제합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "결제 실패 반영",
            content =
                @Content(
                    schema = @Schema(implementation = PaymentResultResponseDto.class),
                    examples = @ExampleObject(value = PaymentSwaggerExamples.PAYMENT_FAILED)))
      })
  ResponseEntity<PaymentResultResponseDto> fail(
      @Parameter(hidden = true) @AuthenticationPrincipal Long userId,
      @PathVariable String paymentRequestId,
      @Valid PaymentFailRequestDto request);

  @Operation(summary = "배치 결제 실패", description = "여러 결제 요청의 실패를 한 번에 반영합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "배치 결제 실패 반영",
            content =
                @Content(
                    schema = @Schema(implementation = PaymentBatchResultResponseDto.class),
                    examples = @ExampleObject(value = PaymentSwaggerExamples.PAYMENT_FAILED_BATCH)))
      })
  ResponseEntity<PaymentBatchResultResponseDto> failBatch(
      @Parameter(hidden = true) @AuthenticationPrincipal Long userId,
      @Valid PaymentBatchActionRequestDto request);

  @Operation(summary = "결제 취소/환불", description = "사용자 결제 요청을 취소하고 좌석을 반환합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "결제 취소/환불 반영",
            content =
                @Content(
                    schema = @Schema(implementation = PaymentResultResponseDto.class),
                    examples = @ExampleObject(value = PaymentSwaggerExamples.PAYMENT_CANCELLED))),
        @ApiResponse(
            responseCode = "409",
            description = "취소 가능 시각 초과",
            content =
                @Content(
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples =
                        @ExampleObject(
                            value = PaymentSwaggerExamples.PAYMENT_REFUND_DEADLINE_PASSED)))
      })
  ResponseEntity<PaymentResultResponseDto> cancel(
      @Parameter(hidden = true) @AuthenticationPrincipal Long userId,
      @PathVariable String paymentRequestId,
      @Valid PaymentFailRequestDto request);

  @Operation(summary = "배치 결제 취소/환불", description = "여러 결제 요청을 한 번에 취소하고 좌석을 반환합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "배치 결제 취소/환불 반영",
            content =
                @Content(
                    schema = @Schema(implementation = PaymentBatchResultResponseDto.class),
                    examples =
                        @ExampleObject(value = PaymentSwaggerExamples.PAYMENT_CANCELLED_BATCH))),
        @ApiResponse(
            responseCode = "409",
            description = "취소 가능 시각 초과",
            content =
                @Content(
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples =
                        @ExampleObject(
                            value = PaymentSwaggerExamples.PAYMENT_REFUND_DEADLINE_PASSED)))
      })
  ResponseEntity<PaymentBatchResultResponseDto> cancelBatch(
      @Parameter(hidden = true) @AuthenticationPrincipal Long userId,
      @Valid PaymentBatchActionRequestDto request);

  @Operation(summary = "결제 웹훅 처리", description = "PG 웹훅 서명을 검증하고 결제 상태를 멱등하게 반영합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "웹훅 처리 성공(중복 이벤트 포함)",
            content =
                @Content(
                    schema = @Schema(implementation = PaymentWebhookResponseDto.class),
                    examples = {
                      @ExampleObject(
                          name = "정상 반영",
                          value = PaymentSwaggerExamples.PAYMENT_WEBHOOK_SUCCESS),
                      @ExampleObject(
                          name = "중복 이벤트",
                          value = PaymentSwaggerExamples.PAYMENT_WEBHOOK_DUPLICATE)
                    })),
        @ApiResponse(
            responseCode = "400",
            description = "유효하지 않은 이벤트 페이로드",
            content =
                @Content(
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples =
                        @ExampleObject(
                            value = PaymentSwaggerExamples.PAYMENT_WEBHOOK_INVALID_EVENT))),
        @ApiResponse(
            responseCode = "401",
            description = "웹훅 서명/타임스탬프 검증 실패",
            content =
                @Content(
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples =
                        @ExampleObject(
                            value = PaymentSwaggerExamples.PAYMENT_WEBHOOK_INVALID_SIGNATURE)))
      })
  ResponseEntity<PaymentWebhookResponseDto> webhook(
      @Parameter(hidden = true) HttpServletRequest request, String rawBody);
}
