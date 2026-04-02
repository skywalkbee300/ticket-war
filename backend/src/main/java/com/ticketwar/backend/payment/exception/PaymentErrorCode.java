package com.ticketwar.backend.payment.exception;

import com.ticketwar.backend.global.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum PaymentErrorCode implements ErrorCode {
    PAYMENT_NOT_FOUND("PAYMENT_NOT_FOUND", HttpStatus.NOT_FOUND, "결제 요청을 찾을 수 없습니다."),
    PAYMENT_NOT_OWNED("PAYMENT_NOT_OWNED", HttpStatus.FORBIDDEN, "본인의 결제 요청만 처리할 수 있습니다."),
    PAYMENT_ALREADY_FINALIZED("PAYMENT_ALREADY_FINALIZED", HttpStatus.CONFLICT, "이미 완료된 결제 요청입니다."),
    PAYMENT_HOLD_EXPIRED("PAYMENT_HOLD_EXPIRED", HttpStatus.CONFLICT, "Hold가 만료되어 결제를 진행할 수 없습니다."),
    PAYMENT_INVALID_STATE("PAYMENT_INVALID_STATE", HttpStatus.CONFLICT, "현재 결제 상태에서는 처리할 수 없습니다.");

    private final String code;
    private final HttpStatus httpStatus;
    private final String message;

    PaymentErrorCode(String code, HttpStatus httpStatus, String message) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.message = message;
    }

    @Override
    public String getCode() {
        return code;
    }

    @Override
    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    @Override
    public String getMessage() {
        return message;
    }
}
