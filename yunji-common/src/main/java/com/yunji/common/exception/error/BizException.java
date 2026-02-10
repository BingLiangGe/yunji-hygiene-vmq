package com.yunji.common.exception.error;

import com.yunji.common.exception.error.IErrorCode;

public class BizException extends RuntimeException {
    private IErrorCode errorCode;

    public BizException(IErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public IErrorCode getErrorCode() {
        return errorCode;  // 确保返回 UnifiedErrorCode 类型
    }
}
