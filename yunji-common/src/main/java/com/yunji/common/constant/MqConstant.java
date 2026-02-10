package com.yunji.common.constant;

public final class MqConstant {

    private MqConstant() {}

    private static final String DEVICE_PREFIX = "device.";

    public static final String DEVICE_ONLINE = DEVICE_PREFIX + "online";
    public static final String DEVICE_OFFLINE = DEVICE_PREFIX + "offline";
    public static final String DEVICE_UPGRADE_START = DEVICE_PREFIX + "upgrade.start";
    public static final String DEVICE_UPGRADE_FINISH = DEVICE_PREFIX + "upgrade.finish";
    public static final String DEVICE_REPORT_HYGIENE = DEVICE_PREFIX + "report.status.hygiene";
    public static final String DEVICE_REPORT_TISSUE = DEVICE_PREFIX + "report.status.tissue";
    public static final String DEVICE_REPORT_VERSION = DEVICE_PREFIX + "report.version";
}
