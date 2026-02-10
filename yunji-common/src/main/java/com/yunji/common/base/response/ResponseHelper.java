package com.yunji.common.base.response;

import com.yunji.common.constant.HTTPStatus;
import com.yunji.common.exception.error.ErrorLevel;
import com.yunji.common.exception.error.IErrorCode;
import com.yunji.common.exception.error.UnifiedErrorCode;
import com.github.pagehelper.PageInfo;
import java.util.List;
import java.util.Map;

/**
 * @description : 扩展的 ResponseHelper，支持处理 UnifiedErrorCode 错误码
 */
public class ResponseHelper {

    private ResponseHelper() {
    }

    // ------------------------ 原有的代码 ------------------------
    // 处理成功或失败的通用方法
    public static <T> Response<T> handle(boolean success, String errorMsg) {
        if (!success)
            return ResponseHelper.failure(errorMsg);
        return success();
    }

    // 成功返回分页数据
    public static <E> Response<List<E>> successWithPage(List<E> data) {
        return successWithPage(data, new PageInfo<>(data).getTotal());
    }

    // 成功返回分页数据并带有总数
    public static <E> Response<List<E>> successWithPage(List<E> data, long total) {
        PageResponse<E> rspData = new PageResponse<>();
        rspData.setCode(HTTPStatus.SUCCESS);
        rspData.setMsg("查询成功");
        rspData.setData(data);
        rspData.setTotal(total);
        return rspData;
    }

    // 成功响应，默认无数据
    public static <T> Response<T> success() {
        return success(null);
    }

    // 成功响应，返回数据
    public static <T> Response<T> success(T data) {
        return success(data, "操作成功");
    }

    // 成功响应，带有自定义消息
    public static <T> Response<T> success(T data, String message) {
        return build(data, Boolean.TRUE, HTTPStatus.SUCCESS, message);
    }

    // 失败响应，默认错误码
    public static <T> Response<T> failure() {
        return failure(HTTPStatus.FAILURE, "操作失败");
    }

    // 失败响应，带有自定义错误消息
    public static <T> Response<T> failure(String message) {
        return failure(HTTPStatus.FAILURE, message);
    }

    // 失败响应，带有自定义错误码和消息
    public static <T> Response<T> failure(int code, String message) {
        return build(null, Boolean.FALSE, code, message);
    }

    // ------------------------ 新增的代码 ------------------------

    // 失败响应，支持 UnifiedErrorCode 错误码
    public static <T> Response<T> failure(UnifiedErrorCode errorCode) {
        return build(null, Boolean.FALSE, errorCode.getHttpStatus(), errorCode.getMessage());
    }

    // 失败响应，支持 UnifiedErrorCode 错误码和自定义消息
    public static <T> Response<T> failure(UnifiedErrorCode errorCode, String message) {
        return build(null, Boolean.FALSE, errorCode.getHttpStatus(), message != null ? message : errorCode.getMessage());
    }

    // 失败响应，带有错误码和日志级别
    public static <T> Response<T> failureWithLevel(UnifiedErrorCode errorCode, String message, ErrorLevel level) {
        Response<T> response = build(null, Boolean.FALSE, errorCode.getHttpStatus(), message != null ? message : errorCode.getMessage());
        return response;
    }

    public static <T> Response<T> failure(IErrorCode errorCode, String message) {
        return build(null, Boolean.FALSE, errorCode.getHttpStatus(), message != null ? message : errorCode.getMessage());
    }


    // 构建响应
    private static <T> Response<T> build(T data, boolean success, int code, String message) {
        Response<T> resp;
        // 处理国际化或其他复杂的逻辑，构建不同的数据响应对象
        if (data instanceof List) {
            resp = (Response<T>) new ListResponse<>();
        } else if (data instanceof Map) {
            resp = (Response<T>) new MapResponse<>();
        } else {
            resp = new DataResponse<>();
            resp.setMsg(""); // 空消息处理
        }
        resp.setCode(code);
        resp.setSuccess(success);
        resp.setData(data);
        resp.setMsg(message);
        return resp;
    }

}
