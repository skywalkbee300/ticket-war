package com.ticketwar.backend.global.docs;

public final class SwaggerExampleValues {
    private SwaggerExampleValues() {
    }

    public static final String BAD_REQUEST =
            "{\"success\":false,\"code\":\"COMMON_INVALID_REQUEST\",\"message\":\"잘못된 요청입니다.\",\"data\":null}";
    public static final String VALIDATION_FAILED =
            "{\"success\":false,\"code\":\"VALIDATION_PASSWORD_LENGTH\",\"message\":\"비밀번호는 4자 이상 100자 이하이어야 합니다.\",\"data\":null}";
    public static final String UNAUTHORIZED =
            "{\"success\":false,\"code\":\"COMMON_UNAUTHORIZED\",\"message\":\"인증이 필요합니다.\",\"data\":null}";
    public static final String FORBIDDEN =
            "{\"success\":false,\"code\":\"COMMON_FORBIDDEN\",\"message\":\"접근 권한이 없습니다.\",\"data\":null}";
    public static final String DUPLICATE_EMAIL =
            "{\"success\":false,\"code\":\"AUTH_DUPLICATE_EMAIL\",\"message\":\"이미 사용 중인 이메일입니다.\",\"data\":null}";
    public static final String NOT_FOUND =
            "{\"success\":false,\"code\":\"COMMON_NOT_FOUND\",\"message\":\"요청한 대상을 찾을 수 없습니다.\",\"data\":null}";
    public static final String INTERNAL_SERVER_ERROR =
            "{\"success\":false,\"code\":\"COMMON_INTERNAL_SERVER_ERROR\",\"message\":\"서버 내부 오류가 발생했습니다.\",\"data\":null}";

    public static final String HEALTH_SUCCESS =
            "{\"success\":true,\"code\":\"SUCCESS\",\"message\":\"요청이 정상 처리되었습니다.\",\"data\":{\"status\":\"UP\"}}";
    public static final String SECURE_PROBE_SUCCESS =
            "{\"success\":true,\"code\":\"SUCCESS\",\"message\":\"요청이 정상 처리되었습니다.\",\"data\":{\"message\":\"authenticated\"}}";
    public static final String LOGIN_SUCCESS =
            "{\"success\":true,\"code\":\"SUCCESS\",\"message\":\"요청이 정상 처리되었습니다.\",\"data\":{\"accessToken\":\"<JWT>\",\"tokenType\":\"Bearer\",\"expiresIn\":3600}}";
    public static final String SIGNUP_SUCCESS =
            "{\"success\":true,\"code\":\"SUCCESS\",\"message\":\"요청이 정상 처리되었습니다.\",\"data\":{\"userId\":1,\"email\":\"user1@test.com\",\"role\":\"USER\"}}";
}
