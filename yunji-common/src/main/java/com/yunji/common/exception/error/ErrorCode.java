package com.yunji.common.exception.error;

/**
 * 兼容旧命名：code()/message()/httpStatus()/retryable()/level()
 * 让老代码无需大改即可迁移到 IErrorCode
 */
@Deprecated
public interface ErrorCode extends IErrorCode {

    default int code() {
        return getCode();
    }

    default String message() {
        return getMessage();
    }

    default int httpStatus() {
        return getHttpStatus();
    }

    default boolean retryable() {
        return isRetryable();
    }

    default ErrorLevel level() {
        return getLevel();
    }
}
