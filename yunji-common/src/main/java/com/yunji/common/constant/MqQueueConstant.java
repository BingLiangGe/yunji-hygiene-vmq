package com.yunji.common.constant;

public final class MqQueueConstant {

    private MqQueueConstant() {}

    public static final String Q_DEVICE         = "device.queue";
    public static final String Q_DEVICE_UPGRADE = "device.upgrade.queue";
    public static final String Q_DEVICE_HYGIENE = "device.hygiene.queue";
    public static final String Q_DEVICE_TISSUE  = "device.tissue.queue";
    public static final String Q_DEVICE_VERSION = "device.version.queue";

    public static final String Q_GLOBAL_DEAD    = "global.dead.queue";
    public static final String EX_GLOBAL_DEAD   = "global.dead.exchange";
}
