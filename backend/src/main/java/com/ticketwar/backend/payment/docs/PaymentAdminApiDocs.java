package com.ticketwar.backend.payment.docs;

import com.ticketwar.backend.payment.dto.AdminPaymentBatchCancelRequestDto;
import com.ticketwar.backend.payment.dto.AdminPaymentCancelRequestDto;
import com.ticketwar.backend.payment.dto.PaymentBatchResultResponseDto;
import com.ticketwar.backend.payment.dto.PaymentResultResponseDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;

@Tag(name = "결제 운영 API", description = "운영자 결제 취소/환불 보상 API")
public interface PaymentAdminApiDocs {

  @Operation(summary = "운영자 결제 취소/환불", description = "운영자가 결제를 취소하고 좌석을 반환합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "운영자 결제 취소/환불 성공",
            content =
                @Content(
                    schema = @Schema(implementation = PaymentResultResponseDto.class),
                    examples = @ExampleObject(value = PaymentSwaggerExamples.PAYMENT_CANCELLED))),
        @ApiResponse(
            responseCode = "401",
            description = "인증 필요",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(
            responseCode = "403",
            description = "관리자 권한 없음",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
      })
  ResponseEntity<PaymentResultResponseDto> cancelByAdmin(
      @Parameter(hidden = true) @AuthenticationPrincipal Long adminId,
      @Parameter(hidden = true) Authentication authentication,
      @Parameter(
              description = "결제 요청 ID",
              required = true,
              example = "pay_8e6a5f594afc4f2f8af72a721c5f9dc9")
          @PathVariable
          String paymentRequestId,
      @Valid AdminPaymentCancelRequestDto request);

  @Operation(summary = "운영자 배치 결제 취소/환불", description = "운영자가 여러 결제 요청을 한 번에 취소합니다.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "운영자 배치 결제 취소/환불 성공",
            content =
                @Content(
                    schema = @Schema(implementation = PaymentBatchResultResponseDto.class),
                    examples =
                        @ExampleObject(value = PaymentSwaggerExamples.PAYMENT_CANCELLED_BATCH))),
        @ApiResponse(
            responseCode = "401",
            description = "인증 필요",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(
            responseCode = "403",
            description = "관리자 권한 없음",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
      })
  ResponseEntity<PaymentBatchResultResponseDto> cancelBatchByAdmin(
      @Parameter(hidden = true) @AuthenticationPrincipal Long adminId,
      @Parameter(hidden = true) Authentication authentication,
      @Valid AdminPaymentBatchCancelRequestDto request);
}
