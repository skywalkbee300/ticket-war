package com.ticketwar.backend.global.docs;

public final class SecureProbeSwaggerExamples {
    private SecureProbeSwaggerExamples() {
    }

    public static final String SECURE_PROBE_SUCCESS =
            """
            {
              "message": "authenticated"
            }
            """;

    public static final String UNAUTHORIZED =
            """
            {
              "type": "urn:ticketwar:error:common-unauthorized",
              "title": "Unauthorized",
              "status": 401,
              "detail": "인증이 필요합니다.",
              "instance": "/api/v1/secure/probe",
              "code": "COMMON_UNAUTHORIZED",
              "traceId": "9f8d7c6b5a4e3210"
            }
            """;

    public static final String FORBIDDEN =
            """
            {
              "type": "urn:ticketwar:error:common-forbidden",
              "title": "Forbidden",
              "status": 403,
              "detail": "접근 권한이 없습니다.",
              "instance": "/api/v1/secure/probe",
              "code": "COMMON_FORBIDDEN",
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
              "instance": "/api/v1/secure/probe",
              "code": "COMMON_INTERNAL_SERVER_ERROR",
              "traceId": "9f8d7c6b5a4e3210"
            }
            """;
}
