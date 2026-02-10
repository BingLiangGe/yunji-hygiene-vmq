package com.yunji.points;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONUtil;
import com.yunji.common.base.response.ResponseHelper;
import com.yunji.common.base.response.Response;
import com.yunji.common.exception.error.UnifiedErrorCode;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class THMemberService {

    private static final String BASE_URL = "https://api.example.com"; // 请替换为实际的 API 基础 URL

    // 查询会员信息
    public Response<?> getMemberInfo(String accessToken, String timestamp, String sign, String phone, String customerId, String storeCode) {
        String url = BASE_URL + "/api/v1/scrm/open/member/get";

        // 查询参数
        Map<String, Object> queryParams = new HashMap<>();
        queryParams.put("access_token", accessToken);
        queryParams.put("timestamp", timestamp);
        queryParams.put("sign", sign);

        // 请求体参数
        Map<String, Object> bodyParams = new HashMap<>();
        bodyParams.put("phone", phone);
        bodyParams.put("customerId", customerId);
        bodyParams.put("storeCode", storeCode);

        // 将请求体参数 Map 转换为 JSON 字符串
        String bodyJson = JSONUtil.toJsonStr(bodyParams);

        // 发送 POST 请求，使用 json() 方法传递 Body 数据
        HttpResponse response = HttpRequest.post(url)
                .header("Content-Type", "application/json")  // 设置请求头为 JSON
                .form(queryParams)  // 设置查询参数
                .body(bodyJson)  // 设置请求体参数
                .execute();

        // 根据响应状态码处理返回
        if (response.getStatus() == 200) {
            // 如果请求成功，返回成功的响应，解析响应体为 JSON 对象
            return ResponseHelper.success(response.body());
        } else {
            // 如果请求失败，返回失败响应，使用统一的错误码
            return ResponseHelper.failure(UnifiedErrorCode.TH_MEMBER_NOT_FOUND);
        }
    }


    // 会员注册
    public Response<?> registerMember(String accessToken, String sign, String phone, String storeCode) {
        String url = BASE_URL + "/api/v1/scrm/open/member/register";

        // 获取当前系统时间戳（单位毫秒）
        String timestamp = String.valueOf(System.currentTimeMillis());

        // 查询参数
        Map<String, Object> queryParams = new HashMap<>();
        queryParams.put("access_token", accessToken);
        queryParams.put("timestamp", timestamp);  // 当前时间戳
        queryParams.put("sign", sign);

        // 请求体参数
        Map<String, Object> bodyParams = new HashMap<>();
        bodyParams.put("phone", phone);
        bodyParams.put("storeCode", storeCode);
        bodyParams.put("timestamp", timestamp);  // 当前时间戳

        // 将请求体参数 Map 转换为 JSON 字符串
        String bodyJson = JSONUtil.toJsonStr(bodyParams);

        // 发送 POST 请求，使用 json() 方法传递 Body 数据
        HttpResponse response = HttpRequest.post(url)
                .header("Content-Type", "application/json")  // 设置请求头为 JSON
                .form(queryParams)  // 设置查询参数
                .body(bodyJson)  // 设置请求体参数
                .execute();

        // 根据响应状态码处理返回
        if (response.getStatus() == 200) {
            // 如果请求成功，返回成功的响应，解析响应体为 JSON 对象
            String responseBody = response.body();
            return ResponseHelper.success(responseBody);
        } else {
            // 如果请求失败，返回失败响应，使用统一的错误码
            return ResponseHelper.failure(UnifiedErrorCode.TH_MEMBER_REGISTER_FAILED);
        }
    }

    // 积分扣减
    public Response<?> deductPoints(String accessToken, String sign, String customerId, String storeCode, String integral, String outTradeNo, String tradeType, String relatedOrderNo) {
        String url = BASE_URL + "/api/v1/scrm/open/member-integral/sub";
        // 获取当前时间戳（单位：毫秒）
        String timestamp = String.valueOf(System.currentTimeMillis());
        // 查询参数
        Map<String, Object> queryParams = new HashMap<>();
        queryParams.put("access_token", accessToken);
        queryParams.put("timestamp", timestamp);  // 当前时间戳
        queryParams.put("sign", sign);

        // 请求体参数
        Map<String, Object> bodyParams = new HashMap<>();
        bodyParams.put("customerId", customerId);
        bodyParams.put("storeCode", storeCode);
        bodyParams.put("integral", integral);
        bodyParams.put("outTradeNo", outTradeNo);
        bodyParams.put("tradeType", tradeType);
        bodyParams.put("relatedOrderNo", relatedOrderNo);

        // 将请求体参数 Map 转换为 JSON 字符串
        String bodyJson = JSONUtil.toJsonStr(bodyParams);

        // 发送 POST 请求，使用 json() 方法传递 Body 数据
        HttpResponse response = HttpRequest.post(url)
                .header("Content-Type", "application/json")  // 设置请求头为 JSON
                .form(queryParams)  // 设置查询参数
                .body(bodyJson)  // 设置请求体参数
                .execute();

        // 根据响应状态码处理返回
        if (response.getStatus() == 200) {
            // 请求成功，解析响应体为 JSON 对象
            String responseBody = response.body();
            // 解析返回的 JSON 响应体，判断 code 值进行错误处理
            if (responseBody.contains("\"code\":200")) {
                return ResponseHelper.success(responseBody);  // 返回成功
            } else if (responseBody.contains("\"code\":30100")) {
                return ResponseHelper.failure(UnifiedErrorCode.TH_MEMBER_NOT_FOUND);  // 会员信息不存在
            } else if (responseBody.contains("\"code\":30320")) {
                return ResponseHelper.failure(UnifiedErrorCode.TH_STORE_CODE_INVALID);  // 门店编码有误
            } else if (responseBody.contains("\"code\":30321")) {
                return ResponseHelper.failure(UnifiedErrorCode.TH_INTEGRAL_INSUFFICIENT);  // 积分不足
            } else if (responseBody.contains("\"code\":30322")) {
                return ResponseHelper.failure(UnifiedErrorCode.TH_INTEGRAL_SUB_FAILED);  // 扣减失败
            } else if (responseBody.contains("\"code\":30323")) {
                return ResponseHelper.failure(UnifiedErrorCode.TH_TRADE_TYPE_INVALID);  // 交易类型有误
            } else {
                return ResponseHelper.failure(UnifiedErrorCode.TH_INTEGRAL_SUB_FAILED);  // 其他错误
            }
        } else {
            // 如果请求失败，返回失败响应
            return ResponseHelper.failure(UnifiedErrorCode.TH_INTEGRAL_SUB_FAILED);
        }
    }

    // 积分增加
    public Response<?> addPoints(String accessToken, String sign, String customerId, String storeCode, String integral, String outTradeNo, String relatedOrderNo, String originalOutTradeNo, String tradeType) {
        String url = BASE_URL + "/api/v1/scrm/open/member-integral/add";

        // 获取当前时间戳（单位：毫秒）
        String timestamp = String.valueOf(System.currentTimeMillis());

        // 查询参数
        Map<String, Object> queryParams = new HashMap<>();
        queryParams.put("access_token", accessToken);
        queryParams.put("timestamp", timestamp);  // 当前时间戳
        queryParams.put("sign", sign);

        // 请求体参数
        Map<String, Object> bodyParams = new HashMap<>();
        bodyParams.put("customerId", customerId);
        bodyParams.put("storeCode", storeCode);
        bodyParams.put("integral", integral);
        bodyParams.put("outTradeNo", outTradeNo);
        bodyParams.put("relatedOrderNo", relatedOrderNo);
        bodyParams.put("originalOutTradeNo", originalOutTradeNo);
        bodyParams.put("tradeType", tradeType);

        // 将请求体参数 Map 转换为 JSON 字符串
        String bodyJson = JSONUtil.toJsonStr(bodyParams);

        // 发送 POST 请求，使用 json() 方法传递 Body 数据
        HttpResponse response = HttpRequest.post(url)
                .header("Content-Type", "application/json")  // 设置请求头为 JSON
                .form(queryParams)  // 设置查询参数
                .body(bodyJson)  // 设置请求体参数
                .execute();

        // 根据响应状态码处理返回
        if (response.getStatus() == 200) {
            // 请求成功，解析响应体为 JSON 对象
            String responseBody = response.body();
            // 解析返回的 JSON 响应体，判断 code 值进行处理
            if (responseBody.contains("\"code\":200")) {
                return ResponseHelper.success(responseBody);  // 返回成功
            } else if (responseBody.contains("\"code\":30100")) {
                return ResponseHelper.failure(UnifiedErrorCode.TH_MEMBER_NOT_FOUND);  // 会员信息不存在
            } else if (responseBody.contains("\"code\":30320")) {
                return ResponseHelper.failure(UnifiedErrorCode.TH_STORE_CODE_INVALID);  // 门店编码有误
            } else if (responseBody.contains("\"code\":30321")) {
                return ResponseHelper.failure(UnifiedErrorCode.TH_INTEGRAL_INSUFFICIENT);  // 积分不足
            } else if (responseBody.contains("\"code\":30322")) {
                return ResponseHelper.failure(UnifiedErrorCode.TH_INTEGRAL_ADD_FAILED);  // 增加失败
            } else if (responseBody.contains("\"code\":30323")) {
                return ResponseHelper.failure(UnifiedErrorCode.TH_TRADE_TYPE_INVALID);  // 交易类型有误
            } else {
                return ResponseHelper.failure(UnifiedErrorCode.TH_INTEGRAL_ADD_FAILED);  // 其他错误
            }
        } else {
            // 如果请求失败，返回失败响应
            return ResponseHelper.failure(UnifiedErrorCode.TH_INTEGRAL_ADD_FAILED);
        }
    }

    // 帮助方法：生成请求头
    private Map<String, String> getHeaders(String accessToken) {
        Map<String, String> headers = new HashMap<>();
        headers.put("Content-Type", "application/json");
        return headers;
    }

}
