package com.ticketwar.backend.auth.docs;

public final class AuthSwaggerExamples {
    private AuthSwaggerExamples() {
    }

    public static final String BAD_REQUEST =
            """
            {
              "type": "urn:ticketwar:error:common-invalid-request",
              "title": "Bad Request",
              "status": 400,
              "detail": "잘못된 요청입니다.",
              "instance": "/api/v1/auth/signup",
              "code": "COMMON_INVALID_REQUEST",
              "traceId": "9f8d7c6b5a4e3210"
            }
            """;

    public static final String VALIDATION_FAILED =
            """
            {
              "type": "urn:ticketwar:error:validation-invalid-input",
              "title": "Bad Request",
              "status": 400,
              "detail": "요청 값 검증에 실패했습니다.",
              "instance": "/api/v1/auth/signup",
              "code": "VALIDATION_INVALID_INPUT",
              "traceId": "9f8d7c6b5a4e3210",
              "errorCount": 2,
              "errors": [
                {
                  "field": "email",
                  "code": "VALIDATION_INVALID_EMAIL_FORMAT",
                  "message": "이메일 형식이 올바르지 않습니다."
                },
                {
                  "field": "password",
                  "code": "VALIDATION_PASSWORD_LENGTH",
                  "message": "비밀번호는 8자 이상 100자 이하이어야 합니다."
                }
              ]
            }
            """;

    public static final String DUPLICATE_EMAIL =
            """
            {
              "type": "urn:ticketwar:error:auth-duplicate-email",
              "title": "Conflict",
              "status": 409,
              "detail": "이미 사용 중인 이메일입니다.",
              "instance": "/api/v1/auth/signup",
              "code": "AUTH_DUPLICATE_EMAIL",
              "traceId": "9f8d7c6b5a4e3210"
            }
            """;

    public static final String UNAUTHORIZED =
            """
            {
              "type": "urn:ticketwar:error:common-unauthorized",
              "title": "Unauthorized",
              "status": 401,
              "detail": "인증이 필요합니다.",
              "instance": "/api/v1/auth/login",
              "code": "COMMON_UNAUTHORIZED",
              "traceId": "9f8d7c6b5a4e3210"
            }
            """;

    public static final String INVALID_REFRESH_TOKEN =
            """
            {
              "type": "urn:ticketwar:error:auth-invalid-refresh-token",
              "title": "Unauthorized",
              "status": 401,
              "detail": "유효하지 않은 리프레시 토큰입니다.",
              "instance": "/api/v1/auth/refresh",
              "code": "AUTH_INVALID_REFRESH_TOKEN",
              "traceId": "9f8d7c6b5a4e3210"
            }
            """;

    public static final String INTERNAL_SERVER_ERROR =
            """
            {
              "type": "urn:ticketwar:error:common-internal-server-error",
              "title": "Internal Server Error",
              "status": 500,
              "detail": "서버 내부 오류가 발생했습니다.",
              "instance": "/api/v1/auth/login",
              "code": "COMMON_INTERNAL_SERVER_ERROR",
              "traceId": "9f8d7c6b5a4e3210"
            }
            """;

    public static final String LOGIN_SUCCESS =
            """
            {
              "accessToken": "<JWT>",
              "tokenType": "Bearer",
              "expiresIn": 3600
            }
            """;

    public static final String REFRESH_SUCCESS =
            """
            {
              "accessToken": "<JWT>",
              "tokenType": "Bearer",
              "expiresIn": 3600
            }
            """;

    public static final String SIGNUP_SUCCESS =
            """
            {
              "userId": 1,
              "email": "user1@test.com",
              "role": "USER"
            }
            """;
}
