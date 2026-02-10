package com.yunji.common.exception.error;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * 统一异常码：MMSSNN（6位）
 *
 * MM 模块：
 * 10=通用、11=鉴权、12=用户、20=柜子设备、21=库存、30=扫码、40=订单、
 * 50=支付、60=运营风控、70=第三方、90=系统
 *
 * 每个错误码携带：
 * - httpStatus：建议HTTP状态码
 * - retryable：是否建议重试
 * - level：建议日志级别（WARN/ERROR）
 */
public enum UnifiedErrorCode implements IErrorCode {

    // -------------------- 20 全局成功码（200000 ~ 200099 预留段）--------------------
    OK(200000, "成功", 200, false, ErrorLevel.INFO),
    CREATED(200001, "创建成功", 201, false, ErrorLevel.INFO),
    ACCEPTED(200002, "请求已受理", 202, false, ErrorLevel.INFO),
    NO_CONTENT(200003, "操作成功（无返回数据）", 204, false, ErrorLevel.INFO),


    // -------------------- 10 通用参数/请求（10xxxx）--------------------
    COMMON_PARAM_INVALID(100101, "参数校验失败（必填缺失/格式错误）", 400, false, ErrorLevel.WARN),
    COMMON_JSON_PARSE_ERROR(100102, "JSON 解析失败", 400, false, ErrorLevel.WARN),
    COMMON_TIME_RANGE_INVALID(100103, "时间范围非法（start > end）", 400, false, ErrorLevel.WARN),
    COMMON_PAGE_PARAM_INVALID(100104, "分页参数非法", 400, false, ErrorLevel.WARN),
    COMMON_REQUEST_BODY_EMPTY(100105, "请求体为空", 400, false, ErrorLevel.WARN),
    COMMON_UPLOAD_FAILED(100106, "文件/图片上传失败", 500, true, ErrorLevel.ERROR),
    COMMON_TERMINAL_NOT_SUPPORTED(100107, "不支持的终端/渠道", 400, false, ErrorLevel.WARN),
    COMMON_VERSION_TOO_LOW_FORCE_UPGRADE(100108, "版本过低强制升级", 426, false, ErrorLevel.WARN),

    // -------------------- 11 鉴权/权限（11xxxx）--------------------
    AUTH_NOT_LOGIN(110101, "未登录 / token 缺失", 401, false, ErrorLevel.WARN),
    AUTH_TOKEN_INVALID(110102, "token 无效", 401, false, ErrorLevel.WARN),
    AUTH_TOKEN_EXPIRED(110103, "token 过期", 401, false, ErrorLevel.WARN),
    AUTH_FORBIDDEN(110104, "无权限访问资源", 403, false, ErrorLevel.WARN),
    AUTH_ACCOUNT_DISABLED(110105, "账号被禁用", 403, false, ErrorLevel.WARN),
    AUTH_DUPLICATE_SUBMIT(110106, "重复提交（防抖/幂等拦截）", 429, true, ErrorLevel.WARN),
    AUTH_SIGNATURE_VERIFY_FAILED(110107, "CSRF/签名校验失败", 403, false, ErrorLevel.WARN),

    // -------------------- 12 用户/扫码主体（12xxxx）--------------------
    USER_NOT_FOUND(120101, "用户不存在", 404, false, ErrorLevel.WARN),
    USER_STATUS_ABNORMAL(120102, "用户状态异常（封禁/注销）", 403, false, ErrorLevel.WARN),
    USER_PHONE_NOT_BOUND(120103, "用户手机号未绑定", 409, false, ErrorLevel.WARN),
    USER_BLACKLISTED(120104, "黑名单用户（风控）", 403, false, ErrorLevel.WARN),
    USER_CONCURRENT_ORDER_TOO_MUCH(120105, "同一用户并发下单过多（限流）", 429, true, ErrorLevel.WARN),

    // -------------------- 30 扫码入口（30xxxx）--------------------
    SCAN_CODE_EMPTY(300101, "扫码码值为空", 400, false, ErrorLevel.WARN),
    SCAN_CODE_INVALID(300102, "二维码无效（格式不对/不识别）", 400, false, ErrorLevel.WARN),
    SCAN_CODE_EXPIRED(300103, "二维码已过期", 410, false, ErrorLevel.WARN),
    SCAN_CODE_USED(300104, "二维码已被使用（一次性码）", 409, false, ErrorLevel.WARN),
    SCAN_CODE_CABINET_NOT_MATCH(300105, "二维码与柜子不匹配（码被篡改）", 400, false, ErrorLevel.WARN),
    SCAN_RATE_TOO_HIGH(300106, "扫码频率过高（防刷）", 429, true, ErrorLevel.WARN),
    SCAN_LOCATION_ABNORMAL(300107, "扫码定位异常", 400, false, ErrorLevel.WARN),
    SCAN_SESSION_CREATE_FAILED(300108, "扫码会话创建失败（写库/写缓存失败）", 500, true, ErrorLevel.ERROR),

    // -------------------- 20 柜子/设备（20xxxx）--------------------
    DEVICE_CABINET_NOT_FOUND(200101, "柜子不存在", 404, false, ErrorLevel.WARN),
    DEVICE_CABINET_NOT_BOUND(200102, "柜子未绑定（未投放/未激活）", 409, false, ErrorLevel.WARN),
    DEVICE_CABINET_DISABLED(200103, "柜子被停用（维修/下线）", 403, false, ErrorLevel.WARN),
    DEVICE_TENANT_NOT_MATCH(200104, "柜子不属于当前站点/租户（多租户隔离）", 403, false, ErrorLevel.WARN),
    DEVICE_OFFLINE(200105, "设备不在线", 503, true, ErrorLevel.WARN),
    DEVICE_BUSY(200106, "设备忙（正在出货/补货/升级中）", 409, true, ErrorLevel.WARN),
    DEVICE_LOW_POWER(200107, "设备低电压/低电量（禁止开门/出货）", 409, false, ErrorLevel.WARN),
    DEVICE_COMM_TIMEOUT(200108, "设备通讯超时", 504, true, ErrorLevel.ERROR),
    DEVICE_DATA_INVALID(200109, "设备返回数据非法（CRC/签名/协议字段错误）", 502, true, ErrorLevel.ERROR),
    DEVICE_FIRMWARE_INCOMPATIBLE(200110, "设备固件版本不兼容（需升级）", 426, false, ErrorLevel.WARN),
    DEVICE_DOOR_STATUS_ABNORMAL(200111, "门状态异常（门未关/门传感器异常）", 409, false, ErrorLevel.WARN),
    DEVICE_SENSOR_ABNORMAL(200112, "红外/光电传感器异常（影响出货判定）", 409, false, ErrorLevel.WARN),
    DEVICE_MOTOR_LOCK_ABNORMAL(200113, "电机/锁控异常（开锁失败）", 409, true, ErrorLevel.ERROR),
    DEVICE_RETURN_FAIL_CODE(200114, "设备返回失败码（透传封装）", 502, true, ErrorLevel.ERROR),
    DEVICE_COMMAND_SEND_FAILED(200115, "指令下发失败（channel不存在/写失败）", 502, true, ErrorLevel.ERROR),
    DEVICE_COMMAND_IDEMPOTENT_CONFLICT(200116, "指令幂等冲突（同一eventId重复下发）", 409, false, ErrorLevel.WARN),

    // -------------------- 21 库存/格子/商品（21xxxx）--------------------
    STOCK_RECORD_NOT_FOUND(210101, "库存记录不存在", 404, false, ErrorLevel.WARN),
    STOCK_NOT_ENOUGH(210102, "库存不足（剩余=0）", 409, false, ErrorLevel.WARN),
    STOCK_FREEZE_FAILED(210103, "库存冻结失败（并发扣减冲突）", 409, true, ErrorLevel.WARN),
    STOCK_DEDUCT_FAILED(210104, "库存扣减失败（版本号不一致/乐观锁失败）", 409, true, ErrorLevel.WARN),
    STOCK_ROLLBACK_FAILED(210105, "库存回滚失败（需要人工介入）", 500, true, ErrorLevel.ERROR),
    STOCK_REPLENISH_ORDER_INVALID(210106, "补货单不存在/状态非法", 409, false, ErrorLevel.WARN),
    STOCK_REPLENISHING(210107, "柜子处于补货中（禁止用户购买）", 409, true, ErrorLevel.WARN),
    STOCK_DELIVERY_CONFIRM_FAILED(210108, "出货确认失败（设备未确认出货）", 502, true, ErrorLevel.ERROR),
    STOCK_DELIVERY_JUDGE_ABNORMAL(210109, "出货判定异常（传感器数据冲突）", 409, true, ErrorLevel.ERROR),
    PRODUCT_CONFIG_ABNORMAL(210110, "商品配置异常（价格为空/为0/超范围）", 500, false, ErrorLevel.ERROR),

    // -------------------- 40 订单（40xxxx）--------------------
    ORDER_CREATE_FAILED(400101, "订单创建失败", 500, true, ErrorLevel.ERROR),
    ORDER_NOT_FOUND(400102, "订单不存在", 404, false, ErrorLevel.WARN),
    ORDER_STATUS_INVALID(400103, "订单状态非法（已支付还重复支付）", 409, false, ErrorLevel.WARN),
    ORDER_TIMEOUT_CLOSED(400104, "订单已超时关闭", 410, false, ErrorLevel.WARN),
    ORDER_AMOUNT_ABNORMAL(400105, "订单金额异常（前后端不一致/签名校验失败）", 400, false, ErrorLevel.ERROR),
    ORDER_IDEMPOTENT_CONFLICT(400106, "订单幂等冲突（同一业务单重复创建）", 409, false, ErrorLevel.WARN),
    ORDER_LOCK_FAILED(400107, "订单锁获取失败（并发控制）", 423, true, ErrorLevel.WARN),
    ORDER_CANNOT_CANCEL_DELIVERING(400108, "出货中不允许取消", 409, false, ErrorLevel.WARN),
    ORDER_CANCEL_FAILED(400109, "订单取消失败", 500, true, ErrorLevel.ERROR),
    ORDER_REFUNDING_OR_FAILED(400110, "订单退款中/退款失败", 409, true, ErrorLevel.WARN),
    ORDER_CABINET_NOT_MATCH(400111, "订单与柜子不匹配（防篡改）", 400, false, ErrorLevel.WARN),
    ORDER_USER_NOT_MATCH(400112, "订单与用户不匹配（越权）", 403, false, ErrorLevel.WARN),
    ORDER_DELIVERY_FAILED_NEED_REFUND(400113, "出货失败需退款（触发补偿流程）", 502, true, ErrorLevel.ERROR),
    ORDER_COMPENSATE_TASK_FAILED(400114, "补偿任务执行失败（需重试/人工）", 500, true, ErrorLevel.ERROR),

    // -------------------- 50 支付（50xxxx）--------------------
    PAY_CREATE_FAILED(500101, "发起支付失败（下单到三方）", 502, true, ErrorLevel.ERROR),
    PAY_CHANNEL_NOT_SUPPORTED(500102, "支付渠道不支持", 400, false, ErrorLevel.WARN),
    PAY_SIGN_FAILED(500103, "支付参数签名失败", 400, false, ErrorLevel.ERROR),
    PAY_MCH_ORDER_NO_CONFLICT(500104, "支付订单号重复（商户单号冲突）", 409, false, ErrorLevel.WARN),
    PAY_IN_PROGRESS(500105, "支付中（需轮询/等待回调）", 409, true, ErrorLevel.WARN),
    PAY_FAILED(500106, "支付失败（明确失败）", 502, true, ErrorLevel.ERROR),
    PAY_TIMEOUT_CLOSE(500107, "支付超时未完成（关单）", 504, true, ErrorLevel.ERROR),
    PAY_NOTIFY_SIGN_VERIFY_FAILED(500108, "支付回调验签失败", 400, false, ErrorLevel.ERROR),
    PAY_NOTIFY_DUPLICATED(500109, "支付回调重复通知（必须幂等）", 200, false, ErrorLevel.WARN),
    PAY_NOTIFY_ORDER_NOT_FOUND(500110, "支付回调订单不存在", 404, true, ErrorLevel.WARN),
    PAY_AMOUNT_NOT_MATCH(500111, "支付金额不一致（风控拦截）", 400, false, ErrorLevel.ERROR),
    PAY_CLOSE_FAILED(500112, "关单失败", 502, true, ErrorLevel.ERROR),
    REFUND_CREATE_FAILED(500113, "退款发起失败", 502, true, ErrorLevel.ERROR),
    REFUND_IN_PROGRESS(500114, "退款中", 409, true, ErrorLevel.WARN),
    REFUND_FAILED(500115, "退款失败", 502, true, ErrorLevel.ERROR),
    REFUND_NOTIFY_SIGN_VERIFY_FAILED(500116, "退款回调验签失败", 400, false, ErrorLevel.ERROR),
    PROFIT_SHARING_FAILED_OR_PROGRESS(500117, "分账失败/分账中", 502, true, ErrorLevel.ERROR),
    PAY_CHANNEL_RATE_LIMIT(500118, "支付通道限流/触发风控", 429, true, ErrorLevel.WARN),

    // -------------------- 60 运营/风控/限流（60xxxx）--------------------
    RISK_BLOCK_FRAUD_ORDER(600101, "风控拦截：疑似刷单/频繁支付", 403, false, ErrorLevel.WARN),
    RISK_BLOCK_DEVICE_MULTI_ORDER(600102, "风控拦截：同一设备短时间多单", 403, false, ErrorLevel.WARN),
    RATE_LIMIT_SYSTEM_BUSY(600103, "限流：系统繁忙请稍后", 429, true, ErrorLevel.WARN),
    CIRCUIT_BREAKER_PAY_UNAVAILABLE(600104, "触发熔断：支付通道不可用", 503, true, ErrorLevel.ERROR),
    DEGRADE_DEVICE_STATUS_CACHE_FAILED(600105, "触发降级：设备状态查询走缓存失败", 503, true, ErrorLevel.ERROR),
    RISK_BLACK_PROD_HIT(600106, "黑产特征命中（设备指纹/UA/IP）", 403, false, ErrorLevel.WARN),

    // -------------------- 70 第三方依赖（70xxxx）--------------------
    TP_REDIS_UNAVAILABLE(700101, "Redis 不可用", 503, true, ErrorLevel.ERROR),
    TP_MQ_UNAVAILABLE(700102, "MQ 不可用（Kafka/RabbitMQ）", 503, true, ErrorLevel.ERROR),
    TP_DB_UNAVAILABLE(700103, "数据库不可用/连接耗尽", 503, true, ErrorLevel.ERROR),
    TP_OSS_UNAVAILABLE(700104, "对象存储不可用", 503, true, ErrorLevel.ERROR),
    TP_PAY_GATEWAY_TIMEOUT(700105, "第三方支付网关超时", 504, true, ErrorLevel.ERROR),
    TP_PAY_UNKNOWN_STATUS(700106, "第三方支付返回未知状态（需对账）", 502, true, ErrorLevel.ERROR),
    TP_SMS_FAILED(700107, "短信服务失败", 502, true, ErrorLevel.ERROR),
    TP_MAP_LOCATION_FAILED(700108, "地图/定位服务失败", 502, true, ErrorLevel.ERROR),

    // -------------------- 70xx 天虹开放平台（建议子模块：11会员、12积分、13校验）--------------------
    TH_MEMBER_NOT_FOUND(701101, "天虹：会员信息不存在", 404, false, ErrorLevel.WARN),
    TH_MEMBER_REGISTER_FAILED(701102, "天虹：会员注册失败，请重试", 502, true, ErrorLevel.WARN),

    TH_STORE_CODE_INVALID(701201, "天虹：门店编码有误", 400, false, ErrorLevel.ERROR),
    TH_INTEGRAL_INSUFFICIENT(701202, "天虹：积分不足", 409, false, ErrorLevel.WARN),
    TH_INTEGRAL_SUB_FAILED(701203, "天虹：积分扣减失败", 502, true, ErrorLevel.ERROR),
    TH_TRADE_TYPE_INVALID(701204, "天虹：交易类型有误", 400, false, ErrorLevel.ERROR),
    TH_INTEGRAL_ADD_FAILED(701205, "天虹：积分增加失败", 502, true, ErrorLevel.ERROR),

    TH_ORDER_VERIFY_FAILED(701301, "天虹：订单校验失败", 400, false, ErrorLevel.WARN),

    // 第三方兜底
    TP_UNKNOWN(709999, "第三方服务异常", 502, true, ErrorLevel.ERROR),

    // -------------------- 90 系统级（90xxxx）--------------------
    SYS_INTERNAL_ERROR(900101, "系统内部错误（兜底）", 500, false, ErrorLevel.ERROR),
    SYS_NPE_OR_UNCAUGHT(900102, "空指针/未捕获异常", 500, false, ErrorLevel.ERROR),
    SYS_THREADPOOL_REJECTED(900103, "线程池繁忙/任务拒绝", 503, true, ErrorLevel.ERROR),
    SYS_IO_ERROR(900104, "IO 异常", 500, true, ErrorLevel.ERROR),
    SYS_DATA_INCONSISTENT(900105, "数据一致性异常（关键表不一致）", 500, true, ErrorLevel.ERROR),
    SYS_DISTRIBUTED_LOCK_ERROR(900106, "分布式锁异常", 500, true, ErrorLevel.ERROR),
    SYS_CONFIG_MISSING(900107, "配置缺失（支付配置/设备配置）", 500, false, ErrorLevel.ERROR),
    SYS_SERIALIZE_ERROR(900108, "序列化/反序列化异常", 500, false, ErrorLevel.ERROR);

    private final int code;
    private final String message;
    private final int httpStatus;
    private final boolean retryable;
    private final ErrorLevel level;

    UnifiedErrorCode(int code, String message, int httpStatus, boolean retryable, ErrorLevel level) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
        this.retryable = retryable;
        this.level = level;
    }

    @Override
    public int getCode() { return code; }

    @Override
    public String getMessage() { return message; }

    @Override
    public int getHttpStatus() { return httpStatus; }

    @Override
    public boolean isRetryable() { return retryable; }

    @Override
    public ErrorLevel getLevel() { return level; }

    // ----------- 便捷：code -> enum 查找 -----------
    private static final Map<Integer, UnifiedErrorCode> LOOKUP;

    static {
        Map<Integer, UnifiedErrorCode> map = new HashMap<>();
        for (UnifiedErrorCode e : values()) {
            map.put(e.code, e);
        }
        LOOKUP = Collections.unmodifiableMap(map);
    }

    public static UnifiedErrorCode of(int code) {
        UnifiedErrorCode e = LOOKUP.get(code);
        return e != null ? e : SYS_INTERNAL_ERROR;
    }
}
