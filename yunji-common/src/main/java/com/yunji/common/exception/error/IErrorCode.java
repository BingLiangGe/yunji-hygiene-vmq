package com.yunji.common.exception.error;

/**
 * 统一错误码接口
 */
public interface IErrorCode {

    int getCode();

    String getMessage();

    /**
     * 建议 HTTP 状态码（你们如果保持 http 永远 200，也可以忽略它）
     */
    int getHttpStatus();

    /**
     * 是否建议重试（第三方超时/设备离线等）
     */
    boolean isRetryable();

    /**
     * 建议日志级别
     */
    ErrorLevel getLevel();
}
