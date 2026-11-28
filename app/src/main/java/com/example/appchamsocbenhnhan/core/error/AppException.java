package com.example.appchamsocbenhnhan.core.error;
public class AppException extends RuntimeException {
    private final ErrorCode code;
    public AppException(ErrorCode code, String userMessage) {
        super(userMessage);
        this.code = code;
    }
    public AppException(ErrorCode code, String userMessage, Throwable cause) {
        super(userMessage, cause);
        this.code = code;
    }
    public ErrorCode code() {
        return code;
    }
    public boolean isUserFault() {
        return code == ErrorCode.VALIDATION
                || code == ErrorCode.BUSINESS_RULE
                || code == ErrorCode.AUTH
                || code == ErrorCode.PERMISSION
                || code == ErrorCode.CONFLICT;
    }
}
